package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Preview-only TikTok / Instagram Reels safe-zone guide overlay.
 * Visually marks areas covered by platform headers, right-side action buttons, and bottom captions.
 * Never rendered into exported MP4 files.
 */
@Composable
fun SafeZoneOverlay(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("video_safe_zone_overlay")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dangerFill = Color(0x44FF3B5C)
            val borderStroke = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
            val guideColor = Color(0xDDFFD666)
            val safeColor = Color(0xCC3DDC97)

            val topH = h * 0.11f
            val bottomH = h * 0.22f
            val rightW = w * 0.18f
            val rightTop = h * 0.44f
            val rightBottom = h - bottomH

            // Top UI zone (tabs, live, search)
            drawRect(color = dangerFill, topLeft = Offset.Zero, size = Size(w, topH))
            drawLine(
                color = guideColor,
                start = Offset(0f, topH),
                end = Offset(w, topH),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            // Bottom UI zone (caption, username, music bar)
            drawRect(color = dangerFill, topLeft = Offset(0f, h - bottomH), size = Size(w, bottomH))
            drawLine(
                color = guideColor,
                start = Offset(0f, h - bottomH),
                end = Offset(w, h - bottomH),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            // Right-side action column (avatar, like, comment, save, share, sound disc)
            drawRect(
                color = dangerFill,
                topLeft = Offset(w - rightW, rightTop),
                size = Size(rightW, (rightBottom - rightTop).coerceAtLeast(0f))
            )
            drawRoundRect(
                color = guideColor,
                topLeft = Offset(w - rightW, rightTop),
                size = Size(rightW, (rightBottom - rightTop).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = borderStroke
            )

            // Minimal placeholder icons for TikTok/Reels action rail
            val cx = w - rightW / 2f
            val step = ((rightBottom - rightTop) / 5.4f).coerceAtLeast(18f)
            for (i in 0..4) {
                val cy = rightTop + step * (i + 0.65f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f),
                    radius = (rightW * 0.22f).coerceIn(5.dp.toPx(), 10.dp.toPx()),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Inner safe boundary frame
            drawRoundRect(
                color = safeColor,
                topLeft = Offset(w * 0.04f, topH + 4.dp.toPx()),
                size = Size(w * 0.92f - rightW * 0.85f, h - topH - bottomH - 8.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(
                    width = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            )
        }

        // Top tag
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xCC11161C),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 6.dp)
        ) {
            Text(
                text = "UI TikTok / IG",
                color = Color(0xFFFFD666),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Bottom caption zone hint
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xCC11161C),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 8.dp)
        ) {
            Text(
                text = "Zone légende / son",
                color = Color(0xFFFF9AA8),
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
