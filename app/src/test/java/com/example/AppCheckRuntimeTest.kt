package com.example

import com.example.app.AppCheckProviderMode
import com.example.app.AppCheckRuntime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppCheckRuntimeTest {

    @Test
    fun resolveProviderMode_usesDebugForNonPlayStoreOrDebugBuilds() {
        assertEquals(
            AppCheckProviderMode.DEBUG,
            AppCheckRuntime.resolveProviderMode(isDebugBuild = true, isFromPlayStore = false)
        )
        assertEquals(
            AppCheckProviderMode.DEBUG,
            AppCheckRuntime.resolveProviderMode(isDebugBuild = true, isFromPlayStore = true)
        )
        assertEquals(
            AppCheckProviderMode.DEBUG,
            AppCheckRuntime.resolveProviderMode(isDebugBuild = false, isFromPlayStore = false)
        )
        assertEquals(
            AppCheckProviderMode.PLAY_INTEGRITY,
            AppCheckRuntime.resolveProviderMode(isDebugBuild = false, isFromPlayStore = true)
        )
    }

    @Test
    fun appCheck403Message_matchesUserGuidanceAndNeverSaysRelancez() {
        val msg = AppCheckRuntime.APP_CHECK_403_USER_MESSAGE
        assertFalse(msg.contains("Relancez", ignoreCase = true))
        assertTrue(msg.contains("Hors-ligne"))
        assertTrue(msg.contains("jeton de diagnostic"))
        assertTrue(AppCheckRuntime.isAppCheck403Message(msg))
        assertTrue(AppCheckRuntime.isAppCheck403Message("HTTP 403 Forbidden - App Check token invalid"))
        assertFalse(AppCheckRuntime.isAppCheck403Message("Quota temporaire atteint (429)"))
    }

    @Test
    fun withAppCheckRetry_doesNotRetryNon403Errors() = runTest {
        var calls = 0
        try {
            AppCheckRuntime.withAppCheckRetry("TestTag") {
                calls++
                throw IllegalStateException("Network unavailable")
            }
        } catch (_: IllegalStateException) {
            // Expected
        }
        assertEquals(1, calls)
    }
}
