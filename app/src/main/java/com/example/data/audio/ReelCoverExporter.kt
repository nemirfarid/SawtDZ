package com.example.data.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.AudioClipEntity
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelPhotoPackCatalog
import com.example.data.model.ReelVideoOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.random.Random

data class CarouselSlideContent(
    val index: Int,
    val total: Int,
    val badge: String,
    val headline: String,
    val body: String,
    val footer: String,
    val isCover: Boolean = false,
    val isCta: Boolean = false
)

/**
 * Pure Android SDK high-resolution PNG Thumbnail (9:16) & Carousel (up to 5 slides, 4:5 or 9:16)
 * exporter matching SawtDZ's exact cinema color grading, vignette, subtle film grain, and RTL Cairo type.
 */
object ReelCoverExporter {
    private const val TAG = "ReelCoverExporter"
    const val MIME_PNG = "image/png"

    fun getCoversDir(context: Context): File =
        File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }

    /**
     * Pure-Kotlin helper that turns a clip's hook, script, and CTA into up to 5 balanced carousel slides.
     */
    fun buildCarouselSlides(
        hookHeadline: String,
        badgeLabel: String,
        fullScript: String,
        ctaText: String,
        handleText: String,
        maxSlides: Int = 5
    ): List<CarouselSlideContent> {
        val safeMax = maxSlides.coerceIn(2, 6)
        val cleanHook = hookHeadline.trim().ifBlank { "اكتشف أهم نصيحة اليوم" }
        val cleanBadge = badgeLabel.trim().ifBlank { "صوت ديزاد" }
        val cleanCta = ctaText.trim().ifBlank { "تابعني للمزيد" }
        val cleanHandle = handleText.trim()

        // Split script into readable punchy chunks for middle slides
        val rawSentences = fullScript
            .replace("\r", " ")
            .replace("\n", " . ")
            .split(Regex("[.!؟?؛]+"))
            .map { it.trim() }
            .filter { it.length >= 4 }

        val middleBudget = (safeMax - 2).coerceAtLeast(1)
        val bodyChunks: List<String> = when {
            rawSentences.isEmpty() -> emptyList()
            rawSentences.size <= middleBudget -> rawSentences
            else -> {
                val perSlide = (rawSentences.size + middleBudget - 1) / middleBudget
                rawSentences.chunked(perSlide).take(middleBudget).map { it.joinToString(" • ") }
            }
        }

        val total = 1 + bodyChunks.size + 1
        val out = mutableListOf<CarouselSlideContent>()
        out.add(
            CarouselSlideContent(
                index = 1,
                total = total,
                badge = cleanBadge,
                headline = cleanHook,
                body = "",
                footer = if (cleanHandle.isNotBlank()) "$cleanHandle  •  اسحب ←" else "اسحب للمزيد ←",
                isCover = true
            )
        )
        bodyChunks.forEachIndexed { i, chunk ->
            out.add(
                CarouselSlideContent(
                    index = i + 2,
                    total = total,
                    badge = "${i + 2} / $total",
                    headline = chunk.take(150),
                    body = "",
                    footer = cleanHandle
                )
            )
        }
        out.add(
            CarouselSlideContent(
                index = total,
                total = total,
                badge = "الخطوة الأخيرة",
                headline = cleanCta,
                body = "احفظ المنشور باش ترجع ليه وقت الحاجة",
                footer = cleanHandle,
                isCta = true
            )
        )
        return out
    }

    suspend fun renderThumbnailPng(
        context: Context,
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        headlineOverride: String? = null,
        badgeOverride: String? = null,
        targetWidth: Int = 1080,
        targetHeight: Int = 1920
    ): File = withContext(Dispatchers.IO) {
        val photos = loadBackgroundBitmaps(context, clip, options, maxCount = 1)
        val bg = photos.firstOrNull()
        val slide = CarouselSlideContent(
            index = 1,
            total = 1,
            badge = (badgeOverride ?: options.hookTriggerLabel).trim().ifBlank { "REEL" },
            headline = (headlineOverride ?: options.hookHeadline).trim()
                .ifBlank { clip.darijaArabic.ifBlank { clip.title } }
                .take(90),
            body = "",
            footer = options.handleText.trim(),
            isCover = true
        )
        val bmp = renderSlideBitmap(
            context = context,
            bgBitmap = bg,
            slide = slide,
            options = options,
            width = targetWidth,
            height = targetHeight,
            showSlideCounter = false
        )
        photos.forEach { if (!it.isRecycled) it.recycle() }

        val dir = getCoversDir(context)
        val base = WavAudioUtils.sanitizeFileName(clip.title)
        val outFile = File(dir, "cover_${base}_${clip.id}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
        }
        bmp.recycle()
        outFile
    }

    suspend fun renderCarouselSlidesPng(
        context: Context,
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        usePortrait4x5: Boolean = true,
        headlineOverride: String? = null,
        badgeOverride: String? = null
    ): List<File> = withContext(Dispatchers.IO) {
        val width = 1080
        val height = if (usePortrait4x5) 1350 else 1920
        val slides = buildCarouselSlides(
            hookHeadline = headlineOverride ?: options.hookHeadline.ifBlank { clip.title },
            badgeLabel = badgeOverride ?: options.hookTriggerLabel.ifBlank { "صوت ديزاد" },
            fullScript = clip.darijaArabic.ifBlank { clip.sourceText },
            ctaText = options.followCtaText.ifBlank { "تابعني للمزيد" },
            handleText = options.handleText,
            maxSlides = 5
        )
        val photos = loadBackgroundBitmaps(context, clip, options, maxCount = 5)
        val dir = getCoversDir(context)
        val base = WavAudioUtils.sanitizeFileName(clip.title)
        val outFiles = mutableListOf<File>()

        slides.forEachIndexed { idx, slide ->
            val bg = if (photos.isNotEmpty()) photos[idx % photos.size] else null
            val bmp = renderSlideBitmap(
                context = context,
                bgBitmap = bg,
                slide = slide,
                options = options,
                width = width,
                height = height,
                showSlideCounter = true
            )
            val file = File(dir, "carousel_${base}_${clip.id}_slide${idx + 1}.png")
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 94, fos)
            }
            bmp.recycle()
            outFiles.add(file)
        }
        photos.forEach { if (!it.isRecycled) it.recycle() }
        outFiles
    }

    private fun loadBackgroundBitmaps(
        context: Context,
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        maxCount: Int
    ): List<Bitmap> {
        val uris = options.resolvedBackgroundUris()
        val loaded = mutableListOf<Bitmap>()
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        if (uris.isNotEmpty()) {
            uris.take(maxCount).forEach { uriStr ->
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.let { loaded.add(it) }
                    }
                }
            }
        }
        if (loaded.isEmpty()) {
            val pack = ReelPhotoPack.fromId(options.photoPackId)
            val resIds = if (options.backgroundDrawableResIds.isNotEmpty()) {
                options.backgroundDrawableResIds
            } else {
                ReelPhotoPackCatalog.resolveFor(pack, clip)
            }
            resIds.take(maxCount).forEach { resId ->
                runCatching {
                    BitmapFactory.decodeResource(context.resources, resId, opts)?.let { loaded.add(it) }
                }
            }
        }
        return loaded
    }

    private fun renderSlideBitmap(
        context: Context,
        bgBitmap: Bitmap?,
        slide: CarouselSlideContent,
        options: ReelVideoOptions,
        width: Int,
        height: Int,
        showSlideCounter: Boolean
    ): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Background image (center-crop + Cinema color grade) or theme gradient
        if (bgBitmap != null) {
            val srcW = bgBitmap.width.toFloat()
            val srcH = bgBitmap.height.toFloat()
            val scale = max(width / srcW, height / srcH)
            val drawW = srcW * scale
            val drawH = srcH * scale
            val left = (width - drawW) * 0.5f
            val top = (height - drawH) * 0.5f
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                options.colorGrade.colorMatrixValues()?.let { matrixVals ->
                    colorFilter = ColorMatrixColorFilter(ColorMatrix(matrixVals))
                }
            }
            canvas.drawBitmap(bgBitmap, null, RectF(left, top, left + drawW, top + drawH), imgPaint)
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(options.theme.bgTopArgb, options.theme.bgMidArgb, options.theme.bgBottomArgb),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        // 2. Dark cinematic readability scrim (subtle top, rich middle/bottom)
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(
                    Color.argb(120, 8, 12, 18),
                    Color.argb(if (slide.isCover || slide.isCta) 110 else 155, 8, 12, 18),
                    Color.argb(210, 6, 9, 14)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // 3. Subtle radial cinema vignette
        if (options.vignetteIntensity > 0.02f) {
            val alpha = (options.vignetteIntensity.coerceIn(0f, 0.55f) * 180f).toInt()
            val vigPaint = Paint().apply {
                shader = RadialGradient(
                    width * 0.5f, height * 0.5f, max(width, height) * 0.72f,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vigPaint)
        }

        // 4. Optional subtle organic film grain
        if (options.enableFilmGrain && options.filmGrainIntensity > 0.02f) {
            val rng = Random(213_000 + slide.index * 37)
            val grainPaint = Paint().apply {
                color = Color.argb((options.filmGrainIntensity.coerceIn(0f, 0.4f) * 90f).toInt(), 255, 255, 255)
            }
            repeat(1800) {
                val gx = rng.nextFloat() * width
                val gy = rng.nextFloat() * height
                canvas.drawRect(gx, gy, gx + 2.2f, gy + 2.2f, grainPaint)
            }
        }

        val arabicTypeface = runCatching {
            val base = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.cairo)
            if (base != null) Typeface.create(base, Typeface.BOLD) else null
        }.getOrNull() ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val padX = width * 0.08f
        val contentWidth = (width - padX * 2f).toInt()

        // 5. Top pill badge (accent color from visual theme)
        val badgeText = slide.badge
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = arabicTypeface
            color = Color.WHITE
            textSize = if (showSlideCounter) 34f else 38f
        }
        val bBounds = Rect()
        badgePaint.getTextBounds(badgeText, 0, badgeText.length, bBounds)
        val pillPadH = 38f
        val pillPadV = 18f
        val pillW = bBounds.width() + pillPadH * 2f
        val pillH = bBounds.height() + pillPadV * 2f
        val pillY = if (slide.isCover) height * 0.34f else height * 0.24f
        val pillRect = RectF(
            (width - pillW) * 0.5f,
            pillY,
            (width + pillW) * 0.5f,
            pillY + pillH
        )
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = options.theme.accentArgb
        }
        canvas.drawRoundRect(pillRect, pillH * 0.5f, pillH * 0.5f, pillBgPaint)
        canvas.drawText(
            badgeText,
            (width - bBounds.width()) * 0.5f - bBounds.left,
            pillRect.centerY() + bBounds.height() * 0.5f - bBounds.bottom,
            badgePaint
        )

        // 6. Main headline (centered RTL Arabic with pro drop shadow)
        val headlineSize = when {
            slide.headline.length > 75 -> 58f
            slide.headline.length > 42 -> 72f
            else -> 88f
        }
        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = arabicTypeface
            color = Color.WHITE
            textSize = headlineSize
            setShadowLayer(18f, 0f, 6f, Color.argb(200, 0, 0, 0))
        }
        val layout = StaticLayout.Builder
            .obtain(slide.headline, 0, slide.headline.length, headlinePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(12f, 1.12f)
            .setIncludePad(false)
            .build()

        val headlineTop = pillRect.bottom + 52f
        canvas.save()
        canvas.translate(padX, headlineTop)
        layout.draw(canvas)
        canvas.restore()

        // 7. Accent divider line
        val lineY = headlineTop + layout.height + 40f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = options.theme.secondaryAccentArgb
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(width * 0.36f, lineY, width * 0.64f, lineY, linePaint)

        // 8. Optional body line (for CTA slide)
        if (slide.body.isNotBlank()) {
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = arabicTypeface
                color = Color.argb(235, 240, 244, 250)
                textSize = 40f
                setShadowLayer(10f, 0f, 3f, Color.argb(170, 0, 0, 0))
            }
            val bodyLayout = StaticLayout.Builder
                .obtain(slide.body, 0, slide.body.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(8f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(padX, lineY + 34f)
            bodyLayout.draw(canvas)
            canvas.restore()
        }

        // 9. Footer (@handle + swipe cue)
        if (slide.footer.isNotBlank()) {
            val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = arabicTypeface
                color = Color.argb(220, 255, 255, 255)
                textSize = 32f
                textAlign = Paint.Align.CENTER
                setShadowLayer(8f, 0f, 2f, Color.argb(180, 0, 0, 0))
            }
            canvas.drawText(slide.footer, width * 0.5f, height * 0.90f, footPaint)
        }

        // 10. Carousel progress dots
        if (showSlideCounter && slide.total > 1) {
            val dotRadius = 9f
            val dotGap = 28f
            val totalW = (slide.total - 1) * dotGap
            val startX = width * 0.5f - totalW * 0.5f
            val dotY = height * 0.945f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 1..slide.total) {
                dotPaint.color = if (i == slide.index) options.theme.accentArgb else Color.argb(120, 255, 255, 255)
                canvas.drawCircle(startX + (i - 1) * dotGap, dotY, if (i == slide.index) 12f else dotRadius, dotPaint)
            }
        }

        return out
    }

    suspend fun saveImagesToGallery(
        context: Context,
        files: List<File>,
        albumSubdir: String = "SawtDZ"
    ): ExportResult = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext ExportResult.Error("Aucune image à enregistrer.")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext ExportResult.Error("Sauvegarde galerie disponible à partir d’Android 10.")
        }
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var savedCount = 0
        var lastUri: Uri? = null
        try {
            files.forEach { file ->
                if (!file.exists()) return@forEach
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, MIME_PNG)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$albumSubdir")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return@forEach
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                    resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                    savedCount++
                    lastUri = uri
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }
            if (savedCount == 0) {
                ExportResult.Error("Impossible d’enregistrer les images.")
            } else {
                val msg = if (savedCount == 1) {
                    "Miniature enregistrée dans Photos/$albumSubdir !"
                } else {
                    "$savedCount slides enregistrées dans Photos/$albumSubdir !"
                }
                ExportResult.Success(msg, lastUri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving PNG to MediaStore", e)
            ExportResult.Error("Échec de la sauvegarde dans la galerie.")
        }
    }

    fun shareImages(context: Context, files: List<File>, title: String): ExportResult {
        val valid = files.filter { it.exists() && it.length() > 0L }
        if (valid.isEmpty()) return ExportResult.Error("Aucune image prête à partager.")
        return try {
            val uris = ArrayList<Uri>(valid.map {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
            })
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = MIME_PNG
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = MIME_PNG
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val chooser = Intent.createChooser(intent, "Partager ${if (uris.size == 1) "la miniature" else "le carrousel"} (IG, TikTok)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ExportResult.Success("Partage ouvert (${uris.size} image${if (uris.size > 1) "s" else ""})", uris.first())
        } catch (e: Exception) {
            Log.e(TAG, "Failed sharing PNG images", e)
            ExportResult.Error(e.localizedMessage ?: "Impossible de partager.")
        }
    }
}
