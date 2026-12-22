package com.ndregil.inchat.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Soft matte-pastel atmospheric backdrop tailored for 3D Clay (Claymorphism).
 * Gives puffed clay cards, pills, and bubbles a plush surface to lift off of
 * in both Dark Mode and Light Mode.
 */
fun Modifier.clayBackdrop(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    baseColor: Color
): Modifier = drawWithContent {
    val pillowBase = if (isDark) {
        lerp(baseColor, Color(0xFF1A2038), 0.35f)
    } else {
        lerp(baseColor, Color(0xFFEDF2FA), 0.55f)
    }
    drawRect(color = pillowBase)

    val glowAlphaTop = if (isDark) 0.16f else 0.18f
    val glowAlphaBottom = if (isDark) 0.14f else 0.15f
    val glowAlphaSide = if (isDark) 0.10f else 0.12f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = glowAlphaTop), Color.Transparent),
            center = Offset(size.width * 0.14f, size.height * 0.08f),
            radius = size.maxDimension * 0.62f
        ),
        radius = size.maxDimension * 0.62f,
        center = Offset(size.width * 0.14f, size.height * 0.08f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tertiary.copy(alpha = glowAlphaBottom), Color.Transparent),
            center = Offset(size.width * 0.88f, size.height * 0.86f),
            radius = size.maxDimension * 0.64f
        ),
        radius = size.maxDimension * 0.64f,
        center = Offset(size.width * 0.88f, size.height * 0.86f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = glowAlphaSide), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.28f),
            radius = size.maxDimension * 0.48f
        ),
        radius = size.maxDimension * 0.48f,
        center = Offset(size.width * 0.85f, size.height * 0.28f)
    )

    drawContent()
}

/**
 * Tactile 3D Claymorphism surface modifier:
 * - Soft pillowy outer drop shadow tinted with accent/surface tone
 * - Opaque/satin creamy vertical-diagonal body gradient (never flat gray)
 * - Sculpted inner top-left bright highlight bevel + bottom-right shade lip
 * - Crisp rounded outer rim for a puffy moulded-clay silhouette
 */
@Composable
fun Modifier.claySurface(
    shape: Shape,
    isDark: Boolean,
    tintColor: Color,
    elevation: Dp = 8.dp,
    borderWidth: Dp = 1.4.dp,
    cornerRadius: Dp = 20.dp,
    surfaceAlpha: Float = 1f,
    accentGlow: Color? = null,
    isSelected: Boolean = false
): Modifier {
    val bodyTop = remember(tintColor, isDark, isSelected, surfaceAlpha) {
        val mixed = if (isDark) {
            lerp(tintColor, Color.White, if (isSelected) 0.16f else 0.10f)
        } else {
            lerp(tintColor, Color.White, if (isSelected) 0.62f else 0.72f)
        }
        mixed.copy(alpha = ((if (isDark) 0.96f else 0.97f) * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val bodyMid = remember(tintColor, isDark, isSelected, surfaceAlpha) {
        val mixed = if (isDark) {
            lerp(tintColor, Color(0xFF1E2540), 0.18f)
        } else {
            lerp(tintColor, Color.White, if (isSelected) 0.30f else 0.42f)
        }
        mixed.copy(alpha = ((if (isDark) 0.95f else 0.96f) * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val bodyBottom = remember(tintColor, isDark, accentGlow, surfaceAlpha) {
        val shadeTarget = if (isDark) Color(0xFF0A0D1C) else (accentGlow?.let { lerp(it, Color(0xFF94A3B8), 0.65f) } ?: Color(0xFFCBD5E1))
        lerp(tintColor, shadeTarget, if (isDark) 0.34f else 0.16f).copy(alpha = (0.98f * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val clayBrush = remember(bodyTop, bodyMid, bodyBottom) {
        Brush.linearGradient(
            colors = listOf(bodyTop, bodyMid, bodyBottom),
            start = Offset(0f, 0f),
            end = Offset(420f, 520f)
        )
    }

    val outerHighlight = if (isDark) Color.White.copy(alpha = if (isSelected) 0.28f else 0.18f) else Color.White.copy(alpha = 0.96f)
    val outerMid = (accentGlow ?: if (isDark) Color(0xFF64748B) else Color(0xFFCBD5E1)).copy(
        alpha = if (isSelected) 0.62f else if (isDark) 0.18f else 0.34f
    )
    val outerShade = if (isDark) Color.Black.copy(alpha = 0.55f) else lerp(tintColor, Color(0xFF64748B), 0.45f).copy(alpha = 0.26f)
    val rimBrush = remember(outerHighlight, outerMid, outerShade) {
        Brush.linearGradient(colors = listOf(outerHighlight, outerMid, outerShade))
    }

    val ambientShadow = if (isDark) {
        Color.Black.copy(alpha = 0.62f)
    } else {
        (accentGlow ?: Color(0xFF475569)).copy(alpha = if (isSelected) 0.28f else 0.16f)
    }
    val spotShadow = if (accentGlow != null && isSelected) {
        accentGlow.copy(alpha = if (isDark) 0.52f else 0.34f)
    } else if (isDark) {
        Color.Black.copy(alpha = 0.72f)
    } else {
        Color(0xFF334155).copy(alpha = 0.22f)
    }

    val topBevelAlpha = if (isDark) 0.14f else 0.68f
    val bottomLipAlpha = if (isDark) 0.36f else 0.14f

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = ambientShadow,
            spotColor = spotShadow
        )
        .clip(shape)
        .background(clayBrush)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val inset = 2.dp.toPx()
            val effectiveRadius = (cornerRadius.toPx() - inset).coerceAtLeast(4.dp.toPx())
            val cr = CornerRadius(effectiveRadius, effectiveRadius)
            val bevelH = (size.height * 0.42f).coerceIn(8.dp.toPx(), 26.dp.toPx())
            // Sculpted thick inner top-left highlight puff
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topBevelAlpha),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = bevelH
                ),
                topLeft = Offset(inset, inset),
                size = Size(
                    (size.width - inset * 2f).coerceAtLeast(0f),
                    bevelH.coerceAtMost((size.height - inset * 2f).coerceAtLeast(0f))
                ),
                cornerRadius = cr
            )
            // Soft inner bottom shade lip giving puffy moulded thickness
            val lipH = (size.height * 0.22f).coerceIn(6.dp.toPx(), 16.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = bottomLipAlpha)
                    ),
                    startY = (size.height - lipH).coerceAtLeast(0f),
                    endY = size.height
                ),
                topLeft = Offset(inset, (size.height - lipH - inset * 0.5f).coerceAtLeast(0f)),
                size = Size((size.width - inset * 2f).coerceAtLeast(0f), lipH),
                cornerRadius = cr
            )
        }
}

/**
 * Concise 3D Clay card modifier for standard rounded cards across menus and dialogs.
 */
@Composable
fun Modifier.clayCard(
    cornerRadius: Dp = 18.dp,
    tintColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 5.dp,
    borderWidth: Dp = 1.2.dp,
    accentGlow: Color? = null,
    isSelected: Boolean = false
): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return claySurface(
        shape = RoundedCornerShape(cornerRadius),
        isDark = isDark,
        tintColor = tintColor,
        elevation = elevation,
        borderWidth = borderWidth,
        cornerRadius = cornerRadius,
        accentGlow = accentGlow,
        isSelected = isSelected
    )
}

/**
 * Tactile 3D Clay chat bubble modifier that preserves the user's exact hue and contrast.
 */
@Composable
fun Modifier.clayBubble(
    shape: Shape,
    baseColor: Color,
    isDark: Boolean,
    isMine: Boolean,
    elevation: Dp = 6.dp,
    cornerRadius: Dp = 18.dp
): Modifier {
    val isLightFill = baseColor.luminance() > 0.5f
    val topColor = remember(baseColor, isDark, isLightFill) {
        lerp(baseColor, Color.White, if (isLightFill) 0.34f else 0.16f)
    }
    val bottomColor = remember(baseColor, isDark, isLightFill) {
        lerp(baseColor, Color.Black, if (isDark) 0.26f else 0.12f)
    }
    val bodyBrush = remember(topColor, baseColor, bottomColor, isMine) {
        Brush.linearGradient(
            colors = listOf(topColor, baseColor, bottomColor),
            start = Offset.Zero,
            end = Offset(380f, 360f)
        )
    }
    val rimBrush = remember(baseColor, isDark, isLightFill) {
        val topRim = Color.White.copy(alpha = if (isDark) 0.32f else 0.90f)
        val midRim = lerp(baseColor, Color.White, 0.28f).copy(alpha = if (isDark) 0.22f else 0.48f)
        val bottomRim = lerp(baseColor, Color.Black, 0.32f).copy(alpha = if (isDark) 0.42f else 0.24f)
        Brush.linearGradient(colors = listOf(topRim, midRim, bottomRim))
    }
    val spotShadow = if (isDark) {
        Color.Black.copy(alpha = 0.65f)
    } else {
        lerp(baseColor, Color(0xFF1E293B), 0.42f).copy(alpha = 0.28f)
    }
    val ambientShadow = if (isDark) {
        Color.Black.copy(alpha = 0.48f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.14f)
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = ambientShadow,
            spotColor = spotShadow
        )
        .clip(shape)
        .background(bodyBrush)
        .border(width = 1.2.dp, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val inset = 1.5.dp.toPx()
            val effectiveCr = (cornerRadius.toPx() - inset).coerceIn(6.dp.toPx(), size.minDimension * 0.45f)
            val bubbleCr = CornerRadius(effectiveCr, effectiveCr)
            val sheenH = (size.height * 0.34f).coerceIn(6.dp.toPx(), 18.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.14f else if (isLightFill) 0.48f else 0.24f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = sheenH
                ),
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2f).coerceAtLeast(0f), sheenH),
                cornerRadius = bubbleCr
            )
            val lipH = (size.height * 0.20f).coerceIn(4.dp.toPx(), 12.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)
                    ),
                    startY = (size.height - lipH).coerceAtLeast(0f),
                    endY = size.height
                ),
                topLeft = Offset(inset, (size.height - lipH - inset * 0.4f).coerceAtLeast(0f)),
                size = Size((size.width - inset * 2f).coerceAtLeast(0f), lipH),
                cornerRadius = bubbleCr
            )
        }
}

/**
 * Glossy puffed 3D Clay orb frame for avatars and circular buttons.
 */
@Composable
fun Modifier.clayOrb(
    shape: Shape,
    ringColor: Color,
    isDark: Boolean,
    elevation: Dp = 6.dp
): Modifier {
    val rimBrush = remember(ringColor, isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.72f else 0.96f),
                ringColor.copy(alpha = 0.92f),
                lerp(ringColor, Color.Black, 0.34f).copy(alpha = 0.85f)
            )
        )
    }
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = ringColor.copy(alpha = if (isDark) 0.38f else 0.22f),
            spotColor = ringColor.copy(alpha = if (isDark) 0.56f else 0.36f)
        )
        .clip(shape)
        .border(width = 2.dp, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            drawArc(
                color = Color.White.copy(alpha = if (isDark) 0.28f else 0.52f),
                startAngle = 195f,
                sweepAngle = 145f,
                useCenter = false,
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size(
                    (size.width - 4.dp.toPx()).coerceAtLeast(0f),
                    (size.height - 4.dp.toPx()).coerceAtLeast(0f)
                ),
                style = Stroke(width = 2.dp.toPx())
            )
        }
}

// Keep existing Semi-3D helper entrypoints routed to the unified Clay system
fun Modifier.semi3dGlassBackdrop(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    baseColor: Color
): Modifier = clayBackdrop(isDark, primary, secondary, tertiary, baseColor)

@Composable
fun Modifier.semi3dGlassSurface(
    shape: Shape,
    isDark: Boolean,
    tintColor: Color,
    elevation: Dp = 8.dp,
    borderWidth: Dp = 1.4.dp,
    cornerRadius: Dp = 20.dp,
    surfaceAlpha: Float = 1f,
    accentGlow: Color? = null,
    isSelected: Boolean = false
): Modifier = claySurface(
    shape = shape,
    isDark = isDark,
    tintColor = tintColor,
    elevation = elevation,
    borderWidth = borderWidth,
    cornerRadius = cornerRadius,
    surfaceAlpha = surfaceAlpha,
    accentGlow = accentGlow,
    isSelected = isSelected
)

@Composable
fun Modifier.semi3dGlassBubble(
    shape: Shape,
    baseColor: Color,
    isDark: Boolean,
    isMine: Boolean,
    elevation: Dp = 6.dp,
    cornerRadius: Dp = 18.dp
): Modifier = clayBubble(shape, baseColor, isDark, isMine, elevation, cornerRadius)

@Composable
fun Modifier.semi3dGlassOrb(
    shape: Shape,
    ringColor: Color,
    isDark: Boolean,
    elevation: Dp = 6.dp
): Modifier = clayOrb(shape, ringColor, isDark, elevation)

/**
 * Tactile 3D Claymorphism drop-in replacement for Material 3 AlertDialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClayAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconContentColor: Color = MaterialTheme.colorScheme.secondary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tonalElevation: Dp = 12.dp,
    cornerRadius: Dp = 28.dp,
    accentGlow: Color? = MaterialTheme.colorScheme.primary,
    properties: DialogProperties = DialogProperties()
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp, max = 560.dp)
                .claySurface(
                    shape = shape,
                    isDark = isDark,
                    tintColor = containerColor,
                    elevation = tonalElevation,
                    borderWidth = 1.5.dp,
                    cornerRadius = cornerRadius,
                    accentGlow = accentGlow
                ),
            shape = shape,
            color = Color.Transparent,
            contentColor = textContentColor
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 16.dp)
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    Box(
                        modifier = Modifier
                            .align(if (icon != null) Alignment.CenterHorizontally else Alignment.Start)
                            .padding(bottom = 16.dp)
                    ) {
                        CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                title()
                            }
                        }
                    }
                }
                if (text != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(bottom = 24.dp)
                    ) {
                        CompositionLocalProvider(LocalContentColor provides textContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                text()
                            }
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

