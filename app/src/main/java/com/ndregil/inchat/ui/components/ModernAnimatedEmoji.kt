package com.ndregil.inchat.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Modern 3D glossy animated emoji face drawn on Canvas.
 * Includes specular lighting highlights, blush cheeks, and micro-animations
 * (periodic winks and breathing idle bounce) for an expressive, modern look.
 */
@Composable
fun ModernAnimatedEmojiFace(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "emoji_idle")

    // Cycle every 3.2 seconds: 0..0.80 normal, 0.80..0.93 wink/smile, 0.93..1.0 normal
    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anim_progress"
    )

    // Subtle breathing / idle float scale
    val floatBounce by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_bounce"
    )

    // Wink timing
    val isWinking = animProgress in 0.80f..0.93f
    val winkFraction = if (isWinking) {
        val t = (animProgress - 0.80f) / 0.13f
        (1f - kotlin.math.abs(t - 0.5f) * 2f).coerceIn(0f, 1f)
    } else {
        0f
    }

    val tiltAngle = winkFraction * -6f

    Canvas(
        modifier = modifier
            .graphicsLayer {
                scaleX = floatBounce
                scaleY = floatBounce
                rotationZ = tiltAngle
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = kotlin.math.min(w, h) * 0.46f

        // 1. Face gradient (3D modern sphere effect)
        val faceBrush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF59D), // Top-center highlight
                Color(0xFFFFD54F), // Main face yellow
                Color(0xFFFFB300), // Rich warm yellow
                Color(0xFFFB8C00)  // Deep amber rim
            ),
            center = Offset(cx - radius * 0.25f, cy - radius * 0.30f),
            radius = radius * 1.35f
        )
        drawCircle(
            brush = faceBrush,
            radius = radius,
            center = Offset(cx, cy)
        )

        // 2. Subtle top gloss shine
        val glossBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.05f)
            ),
            startY = cy - radius,
            endY = cy
        )
        drawCircle(
            brush = glossBrush,
            radius = radius * 0.88f,
            center = Offset(cx, cy - radius * 0.12f)
        )

        // 3. Cheeks blush
        val blushColor = Color(0xFFFF5252).copy(alpha = 0.28f + winkFraction * 0.14f)
        drawCircle(
            color = blushColor,
            radius = radius * 0.20f,
            center = Offset(cx - radius * 0.52f, cy + radius * 0.12f)
        )
        drawCircle(
            color = blushColor,
            radius = radius * 0.20f,
            center = Offset(cx + radius * 0.52f, cy + radius * 0.12f)
        )

        // 4. Eyes
        val eyeColor = Color(0xFF2E1C0C) // Warm deep espresso
        val eyeRadiusX = radius * 0.11f
        val eyeRadiusY = radius * 0.14f

        // Left Eye (always open, sparkles)
        val leftEyeCenter = Offset(cx - radius * 0.34f, cy - radius * 0.16f)
        drawOval(
            color = eyeColor,
            topLeft = Offset(leftEyeCenter.x - eyeRadiusX, leftEyeCenter.y - eyeRadiusY),
            size = Size(eyeRadiusX * 2, eyeRadiusY * 2)
        )
        // Left eye specular shine
        drawCircle(
            color = Color.White,
            radius = eyeRadiusX * 0.42f,
            center = Offset(leftEyeCenter.x - eyeRadiusX * 0.25f, leftEyeCenter.y - eyeRadiusY * 0.35f)
        )

        // Right Eye (winks smoothly during winkFraction)
        val rightEyeCenter = Offset(cx + radius * 0.34f, cy - radius * 0.16f)
        if (winkFraction > 0.25f) {
            // Happy winking arch ^
            val winkPath = Path().apply {
                moveTo(rightEyeCenter.x - eyeRadiusX * 1.25f, rightEyeCenter.y + eyeRadiusY * 0.1f)
                quadraticTo(
                    rightEyeCenter.x,
                    rightEyeCenter.y - eyeRadiusY * 1.35f,
                    rightEyeCenter.x + eyeRadiusX * 1.25f,
                    rightEyeCenter.y + eyeRadiusY * 0.1f
                )
            }
            drawPath(
                path = winkPath,
                color = eyeColor,
                style = Stroke(
                    width = radius * 0.085f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        } else {
            // Open right eye
            drawOval(
                color = eyeColor,
                topLeft = Offset(rightEyeCenter.x - eyeRadiusX, rightEyeCenter.y - eyeRadiusY),
                size = Size(eyeRadiusX * 2, eyeRadiusY * 2)
            )
            drawCircle(
                color = Color.White,
                radius = eyeRadiusX * 0.42f,
                center = Offset(rightEyeCenter.x - eyeRadiusX * 0.25f, rightEyeCenter.y - eyeRadiusY * 0.35f)
            )
        }

        // 5. Smile Mouth
        val mouthY = cy + radius * 0.10f
        val mouthWidth = radius * 0.72f
        val mouthHeight = radius * (0.36f + winkFraction * 0.08f)

        val mouthPath = Path().apply {
            moveTo(cx - mouthWidth / 2f, mouthY)
            quadraticTo(
                cx,
                mouthY + mouthHeight * 1.55f,
                cx + mouthWidth / 2f,
                mouthY
            )
            close()
        }
        drawPath(
            path = mouthPath,
            color = eyeColor,
            style = Fill
        )

        // Cute pink tongue
        val tonguePath = Path().apply {
            moveTo(cx - mouthWidth * 0.28f, mouthY + mouthHeight * 0.85f)
            quadraticTo(
                cx,
                mouthY + mouthHeight * 1.55f,
                cx + mouthWidth * 0.28f,
                mouthY + mouthHeight * 0.85f
            )
            quadraticTo(
                cx,
                mouthY + mouthHeight * 0.55f,
                cx - mouthWidth * 0.28f,
                mouthY + mouthHeight * 0.85f
            )
            close()
        }
        drawPath(
            path = tonguePath,
            color = Color(0xFFFF5252),
            style = Fill
        )
    }
}

/**
 * Modern animated emoji button for chat input bars.
 * Features an expressive 3D animated emoji face that springs and morphs
 * smoothly into a keyboard icon when the emoji keyboard is active,
 * maintaining the exact button size and touch targets.
 */
@Composable
fun ModernAnimatedEmojiButton(
    isEmojiActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(44.dp),
    iconSize: Dp = 24.dp,
    testTag: String = "btn_toggle_emoji",
    contentDescription: String = "Emoji"
) {
    val transition = updateTransition(targetState = isEmojiActive, label = "emoji_toggle_transition")

    val rotation by transition.animateFloat(
        transitionSpec = {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "rotation"
    ) { active ->
        if (active) 180f else 0f
    }

    val scale by transition.animateFloat(
        transitionSpec = {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "scale"
    ) { active ->
        if (active) 1.08f else 1.0f
    }

    IconButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center
        ) {
            if (isEmojiActive) {
                // When emoji keyboard is open, display sleek Keyboard icon (counter-rotated so upright)
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer {
                            rotationZ = -180f
                        }
                )
            } else {
                ModernAnimatedEmojiFace(
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
