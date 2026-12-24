package com.example.data.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.AudioClipEntity
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.SubtitleSegment
import java.io.File
import java.util.Locale

/**
 * Exports voice-locked subtitles as standard UTF-8 `.srt` and clean plain-text `.txt` scripts.
 * Zero network calls, zero broad storage permissions (uses internal cache + FileProvider share sheet).
 */
object ReelSubtitleExporter {
    const val MIME_SRT = "application/x-subrip"
    const val MIME_TXT = "text/plain"

    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun buildSrtContent(segments: List<SubtitleSegment>): String {
        if (segments.isEmpty()) return ""
        return buildString {
            segments.forEachIndexed { idx, seg ->
                appendLine(idx + 1)
                appendLine("${formatSrtTimestamp(seg.startMs)} --> ${formatSrtTimestamp(seg.endMs)}")
                appendLine(seg.text.trim())
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    fun buildSrtFromClip(
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        maxWordsPerChunk: Int = 6
    ): String {
        val voiceMs = clip.durationMs.coerceAtLeast(1_000L)
        val script = options.subtitleText.ifBlank { clip.darijaArabic.ifBlank { clip.sourceText } }
        val segments = ReelSubtitleEngine.buildSegments(script, voiceMs, maxWordsPerChunk)
        return buildSrtContent(segments)
    }

    fun buildPlainTextScript(clip: AudioClipEntity, options: ReelVideoOptions): String {
        val arabic = options.subtitleText.ifBlank { clip.darijaArabic }.trim()
        val secondary = options.secondaryText.ifBlank { clip.darijaArabizi }.trim()
        val hook = options.hookHeadline.trim()
        return buildString {
            if (hook.isNotBlank()) {
                appendLine(hook)
                appendLine()
            }
            if (arabic.isNotBlank()) {
                appendLine(arabic)
            }
            if (secondary.isNotBlank()) {
                appendLine()
                appendLine(secondary)
            }
        }.trim() + "\n"
    }

    fun exportAndShareSrt(context: Context, clip: AudioClipEntity, options: ReelVideoOptions): ExportResult {
        val srt = buildSrtFromClip(clip, options)
        if (srt.isBlank()) {
            return ExportResult.Error("Aucun texte disponible pour générer les sous-titres SRT.")
        }
        val safeTitle = sanitizeFileName(clip.title)
        val outFile = File(context.cacheDir, "exports/${safeTitle}.srt").apply {
            parentFile?.mkdirs()
            writeText(srt, Charsets.UTF_8)
        }
        return shareFile(context, outFile, MIME_SRT, "Exporter les sous-titres SRT")
    }

    fun exportAndSharePlainText(context: Context, clip: AudioClipEntity, options: ReelVideoOptions): ExportResult {
        val text = buildPlainTextScript(clip, options)
        if (text.isBlank()) {
            return ExportResult.Error("Aucun script texte disponible à exporter.")
        }
        val safeTitle = sanitizeFileName(clip.title)
        val outFile = File(context.cacheDir, "exports/${safeTitle}.txt").apply {
            parentFile?.mkdirs()
            writeText(text, Charsets.UTF_8)
        }
        return shareFile(context, outFile, MIME_TXT, "Exporter le texte du script")
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String): ExportResult {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            ExportResult.Success(file.name)
        }.getOrElse { e ->
            ExportResult.Error(e.localizedMessage ?: "Impossible de partager le fichier.")
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_')
        return cleaned.ifBlank { "sawtdz_script" }.take(36)
    }
}
