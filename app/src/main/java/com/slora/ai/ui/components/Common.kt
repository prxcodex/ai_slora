package com.slora.ai.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

@Composable
fun TypingDots(color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val alpha = 0.3f + 0.7f * ((sin((phase + i * 0.2f) * 2 * Math.PI.toFloat()) + 1f) / 2f)
            Box(Modifier.size(7.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
            if (i < 2) Spacer(Modifier.width(5.dp))
        }
    }
}

/** Brand gradient built from the chosen accent. */
fun sloraBrush(accent: Color): Brush = Brush.linearGradient(listOf(accent, Color(0xFF7C5CFF)))

/**
 * Avatar presets are drawn with vector shapes, so they need no image assets.
 * Index 0-1 are adult male styles, 2-3 adult female styles.
 */
@Composable
fun AvatarView(index: Int, customUri: String?, size: Dp, accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, customUri) {
        value = if (customUri == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                context.contentResolver.openInputStream(customUri.toUri())?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val shown = bitmap
    if (shown != null) {
        Image(
            bitmap = shown,
            contentDescription = "Assistant avatar",
            modifier = modifier.size(size).clip(CircleShape),
        )
    } else {
        Canvas(modifier.size(size).clip(CircleShape)) { drawPreset(index.coerceIn(0, 3), accent) }
    }
}

private fun DrawScope.drawPreset(index: Int, accent: Color) {
    val w = size.width
    val h = size.height
    drawRect(brush = Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.45f))))
    val skin = if (index % 2 == 0) Color(0xFFF2C9A5) else Color(0xFFB9825A)
    val hair = when (index) {
        0 -> Color(0xFF2B2118)
        1 -> Color(0xFF55402C)
        2 -> Color(0xFF1E1A24)
        else -> Color(0xFF6B3B2A)
    }
    val shirt = Color(0xFFF4F6FA).copy(alpha = 0.92f)
    drawOval(color = shirt, topLeft = Offset(w * 0.12f, h * 0.66f), size = Size(w * 0.76f, h * 0.6f))
    if (index >= 2) {
        // longer hair behind the face
        drawOval(color = hair, topLeft = Offset(w * 0.22f, h * 0.17f), size = Size(w * 0.56f, h * 0.56f))
    }
    drawCircle(color = skin, radius = w * 0.2f, center = Offset(w * 0.5f, h * 0.44f))
    if (index < 2) {
        // short hair cap, slightly different per preset
        drawArc(
            color = hair,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.29f, h * 0.2f),
            size = Size(w * 0.42f, h * 0.36f),
        )
    } else {
        drawArc(
            color = hair,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.28f, h * 0.2f),
            size = Size(w * 0.44f, h * 0.38f),
        )
    }
}
