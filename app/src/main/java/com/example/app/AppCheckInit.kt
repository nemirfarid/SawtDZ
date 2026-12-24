package com.example.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AppCheckInit"

// Firebase App Check SDK contract keys — do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
internal const val PLAY_STORE_INSTALLER_PACKAGE = "com.android.vending"
private const val TOKEN_REFRESH_TIMEOUT_MS = 10_000L

enum class AppCheckProviderMode(val labelFr: String) {
    DEBUG("Mode Test · Debug"),
    PLAY_INTEGRITY("Play Store · Play Integrity")
}

data class AppCheckDiagnosticStatus(
    val isInitialized: Boolean,
    val providerMode: AppCheckProviderMode,
    val isDebugBuild: Boolean,
    val isInstalledFromPlayStore: Boolean,
    val installerPackage: String?,
    val firebaseProjectId: String?,
    val debugToken: String?,
    val lastError403AtMs: Long?,
    val lastRefreshOk: Boolean?,
    val lastRefreshMessage: String?,
    val lastRefreshAtMs: Long?
)

object AppCheckRuntime {
    const val APP_CHECK_403_USER_MESSAGE =
        "Le Studio IA n'est pas encore autorisé sur ce téléphone. Utilisez le mode Hors-ligne, ou ajoutez le jeton de diagnostic dans Firebase."

    private val initLock = Any()

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var activeProviderMode: AppCheckProviderMode = AppCheckProviderMode.DEBUG

    @Volatile
    private var cachedInstallerPackage: String? = null

    @Volatile
    private var cachedFromPlayStore: Boolean = false

    @Volatile
    private var cachedProjectId: String? = null

    @Volatile
    private var lastError403AtMs: Long? = null

    @Volatile
    private var lastRefreshOk: Boolean? = null

    @Volatile
    private var lastRefreshMessage: String? = null

    @Volatile
    private var lastRefreshAtMs: Long? = null

    /**
     * Pure JVM rule: use Debug provider for debug builds OR any APK not installed from Google Play Store;
     * keep Play Integrity exclusively for Play Store release builds.
     */
    fun resolveProviderMode(isDebugBuild: Boolean, isFromPlayStore: Boolean): AppCheckProviderMode {
        return if (isDebugBuild || !isFromPlayStore) {
            AppCheckProviderMode.DEBUG
        } else {
            AppCheckProviderMode.PLAY_INTEGRITY
        }
    }

    fun isInstalledFromPlayStore(context: Context): Boolean {
        val installer = readInstallerPackage(context)
        return installer == PLAY_STORE_INSTALLER_PACKAGE
    }

    private fun readInstallerPackage(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
        }.getOrNull()
    }

    /**
     * Configures Firebase App Check strictly once at startup before any Firebase AI Logic / Gemini calls.
     * Debug / non-Play-Store installs use DebugAppCheckProviderFactory with a synchronously persisted
     * debug token (Intent extra if supplied, otherwise a generated UUID saved locally).
     * Play Store release builds keep PlayIntegrityAppCheckProviderFactory.
     */
    fun configureOnce(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        synchronized(initLock) {
            try {
                if (FirebaseApp.getApps(appContext).isEmpty()) {
                    FirebaseApp.initializeApp(appContext)
                }
                val firebaseApp = FirebaseApp.getInstance()
                cachedProjectId = firebaseApp.options.projectId

                val installer = readInstallerPackage(appContext)
                val fromPlayStore = installer == PLAY_STORE_INSTALLER_PACKAGE
                val mode = resolveProviderMode(
                    isDebugBuild = BuildConfig.DEBUG,
                    isFromPlayStore = fromPlayStore
                )

                // Always allow a fresh Intent debug token before factory installation (test harness contract).
                if (!initialized && mode == AppCheckProviderMode.DEBUG) {
                    persistOrEnsureDebugToken(appContext, firebaseApp.persistenceKey, intent)
                }

                if (initialized) {
                    Log.d(TAG, "Firebase App Check already initialized ($activeProviderMode); skipping duplicate setup.")
                    return
                }

                activeProviderMode = mode
                cachedInstallerPackage = installer
                cachedFromPlayStore = fromPlayStore

                when (mode) {
                    AppCheckProviderMode.DEBUG -> {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        Log.d(TAG, "DebugAppCheckProviderFactory installed (installer=${installer ?: "direct/test"}).")
                    }
                    AppCheckProviderMode.PLAY_INTEGRITY -> {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            PlayIntegrityAppCheckProviderFactory.getInstance()
                        )
                        Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed (Play Store release).")
                    }
                }
                initialized = true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize Firebase App Check", e)
            }
        }
    }

    private fun persistOrEnsureDebugToken(
        context: Context,
        persistenceKey: String,
        intent: Intent?
    ) {
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
        val existingToken = prefs.getString(DEBUG_SECRET_KEY, null)?.trim()

        val tokenToPersist = when {
            !intentToken.isNullOrEmpty() -> intentToken
            !existingToken.isNullOrEmpty() -> existingToken
            else -> UUID.randomUUID().toString()
        }

        if (tokenToPersist != existingToken) {
            // CRITICAL: synchronous commit() avoids race condition before DebugAppCheckProviderFactory reads it.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, tokenToPersist)
                .commit()
            Log.d(TAG, "App Check debug token persisted locally.")
        }
    }

    fun readCurrentDebugToken(context: Context): String? {
        return runCatching {
            val appContext = context.applicationContext ?: context
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            prefs.getString(DEBUG_SECRET_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun getDiagnosticStatus(context: Context): AppCheckDiagnosticStatus {
        val appContext = context.applicationContext ?: context
        val installer = cachedInstallerPackage ?: readInstallerPackage(appContext)
        val fromPlay = if (initialized) cachedFromPlayStore else (installer == PLAY_STORE_INSTALLER_PACKAGE)
        val mode = if (initialized) activeProviderMode else resolveProviderMode(BuildConfig.DEBUG, fromPlay)
        val projectId = cachedProjectId ?: runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) FirebaseApp.initializeApp(appContext)
            FirebaseApp.getInstance().options.projectId
        }.getOrNull()
        val debugToken = if (mode == AppCheckProviderMode.DEBUG) readCurrentDebugToken(appContext) else null

        return AppCheckDiagnosticStatus(
            isInitialized = initialized,
            providerMode = mode,
            isDebugBuild = BuildConfig.DEBUG,
            isInstalledFromPlayStore = fromPlay,
            installerPackage = installer,
            firebaseProjectId = projectId,
            debugToken = debugToken,
            lastError403AtMs = lastError403AtMs,
            lastRefreshOk = lastRefreshOk,
            lastRefreshMessage = lastRefreshMessage,
            lastRefreshAtMs = lastRefreshAtMs
        )
    }

    fun isAppCheck403Error(error: Throwable?): Boolean {
        if (error == null) return false
        return isAppCheck403Message(error.message) || isAppCheck403Message(error.cause?.message)
    }

    fun isAppCheck403Message(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val lower = message.lowercase()
        return "app check" in lower ||
            "appcheck" in lower ||
            "403" in lower ||
            "n'est pas encore autorisé sur ce téléphone" in lower ||
            "n’est pas encore autorisé sur ce téléphone" in lower ||
            "attestation" in lower && "failed" in lower
    }

    /**
     * Executes an AI Logic request; if Firebase App Check returns 403, forces ONE fresh App Check token
     * and automatically retries the request exactly once before surfacing the error.
     */
    suspend fun <T> withAppCheckRetry(tag: String, block: suspend () -> T): T {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheck403Error(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(tag, "App Check 403 detected; forcing token refresh and retrying once.", e)
            val refreshResult = forceRefreshTokenInternal()
            if (refreshResult.isFailure) {
                record403Failure(refreshResult.exceptionOrNull()?.localizedMessage ?: "Échec du rafraîchissement du jeton.")
                throw e
            }
            try {
                val retried = block()
                lastError403AtMs = null
                lastRefreshOk = true
                lastRefreshMessage = "Jeton vérifié après rafraîchissement."
                lastRefreshAtMs = System.currentTimeMillis()
                retried
            } catch (retryCancel: CancellationException) {
                throw retryCancel
            } catch (retryError: Exception) {
                if (isAppCheck403Error(retryError)) {
                    record403Failure("Refus 403 persistant après rafraîchissement du jeton.")
                }
                throw retryError
            }
        }
    }

    suspend fun refreshAppCheckTokenNow(): Result<String> {
        val result = forceRefreshTokenInternal()
        if (result.isSuccess) {
            lastError403AtMs = null
            lastRefreshOk = true
            lastRefreshMessage = "Jeton App Check valide et rafraîchi."
            lastRefreshAtMs = System.currentTimeMillis()
        } else {
            val err = result.exceptionOrNull()
            lastRefreshOk = false
            lastRefreshMessage = err?.localizedMessage?.take(120) ?: "Refus de vérification App Check (403)."
            lastRefreshAtMs = System.currentTimeMillis()
            if (isAppCheck403Error(err)) {
                lastError403AtMs = System.currentTimeMillis()
            }
        }
        return result
    }

    private suspend fun forceRefreshTokenInternal(): Result<String> {
        return try {
            val token = withTimeout(TOKEN_REFRESH_TIMEOUT_MS) {
                suspendCancellableCoroutine<String> { cont ->
                    FirebaseAppCheck.getInstance()
                        .getAppCheckToken(/* forceRefresh = */ true)
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result.token)
                        }
                        .addOnFailureListener { exc ->
                            if (cont.isActive) cont.resumeWithException(exc)
                        }
                }
            }
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Force refresh App Check token failed", e)
            Result.failure(e)
        }
    }

    private fun record403Failure(detail: String) {
        val now = System.currentTimeMillis()
        lastError403AtMs = now
        lastRefreshOk = false
        lastRefreshMessage = detail
        lastRefreshAtMs = now
    }

    /**
     * Test-only helper to verify idempotent resolution behavior cleanly.
     */
    internal fun resetForTesting() {
        synchronized(initLock) {
            initialized = false
            cachedInstallerPackage = null
            cachedFromPlayStore = false
            cachedProjectId = null
            lastError403AtMs = null
            lastRefreshOk = null
            lastRefreshMessage = null
            lastRefreshAtMs = null
        }
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    AppCheckRuntime.configureOnce(context, intent)
}
