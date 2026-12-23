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

// Signature Glossy Glass 3D Navy-Cyan + Purple stops
private val GlossCyanBright = Color(0xFF38BDF8)
private val GlossPurpleMid = Color(0xFF8B5CF6)
private val GlossVioletDeep = Color(0xFF6D28D9)
private val GlossNavyBaseDark = Color(0xFF0F172A)
private val GlossIndigoDeepDark = Color(0xFF0C1024)
private val GlossIceLight = Color(0xFFF4F8FE)
private val GlossLavenderLight = Color(0xFFECE9FA)

/**
 * Glossy Glass 3D Navy-Cyan + Purple atmospheric backdrop:
 * Smooth deep navy/slate base tinted gently with cyan and purple light orbs
 * so cards, pills, and bubbles lift cleanly off the background without pink glare.
 */
fun Modifier.clayBackdrop(
    isDark: Boolean,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    baseColor: Color
): Modifier = drawWithContent {
    val topBase = if (isDark) {
        lerp(baseColor, Color(0xFF151F3B), 0.55f)
    } else {
        lerp(baseColor, GlossIceLight, 0.70f)
    }
    val midBase = if (isDark) {
        lerp(baseColor, GlossNavyBaseDark, 0.65f)
    } else {
        lerp(baseColor, Color(0xFFF4F3FC), 0.60f)
    }
    val bottomBase = if (isDark) {
        lerp(baseColor, GlossIndigoDeepDark, 0.75f)
    } else {
        lerp(baseColor, GlossLavenderLight, 0.68f)
    }

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(topBase, midBase, bottomBase),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    )

    val cyanOrb = lerp(primary, GlossCyanBright, 0.45f)
    val purpleOrb = lerp(secondary, GlossPurpleMid, 0.50f)
    val violetOrb = lerp(tertiary, GlossVioletDeep, 0.55f)

    // Clean top-left cyan ambient orb
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                cyanOrb.copy(alpha = if (isDark) 0.24f else 0.18f),
                cyanOrb.copy(alpha = if (isDark) 0.08f else 0.05f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.12f, size.height * 0.08f),
            radius = size.maxDimension * 0.58f
        ),
        radius = size.maxDimension * 0.58f,
        center = Offset(size.width * 0.12f, size.height * 0.08f)
    )
    // Rich bottom-right purple ambient orb
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                violetOrb.copy(alpha = if (isDark) 0.30f else 0.20f),
                violetOrb.copy(alpha = if (isDark) 0.10f else 0.06f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.88f, size.height * 0.86f),
            radius = size.maxDimension * 0.62f
        ),
        radius = size.maxDimension * 0.62f,
        center = Offset(size.width * 0.88f, size.height * 0.86f)
    )
    // Subtle mid-right violet bridge glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                purpleOrb.copy(alpha = if (isDark) 0.18f else 0.14f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.84f, size.height * 0.26f),
            radius = size.maxDimension * 0.46f
        ),
        radius = size.maxDimension * 0.46f,
        center = Offset(size.width * 0.84f, size.height * 0.26f)
    )

    drawContent()
}

/**
 * Clean Glossy Glass 3D surface modifier (Navy/Cyan + Purple, no harsh inner line):
 * - Smooth directional drop shadow tinted deep indigo/slate
 * - Polished translucent diagonal glass body gradient (subtle slate/cyan to purple depth)
 * - Soft-edged outer rim border matching cyan/purple accents
 * - Smooth glossy top reflection sheen + defined lower-edge depth lip
 */
@Composable
fun Modifier.claySurface(
    shape: Shape,
    isDark: Boolean,
    tintColor: Color,
    elevation: Dp = 8.dp,
    borderWidth: Dp = 1.1.dp,
    cornerRadius: Dp = 20.dp,
    surfaceAlpha: Float = 1f,
    accentGlow: Color? = null,
    isSelected: Boolean = false
): Modifier {
    val accentTop = accentGlow ?: GlossCyanBright
    val violetTint = GlossVioletDeep

    val bodyTop = remember(tintColor, accentTop, isDark, isSelected, surfaceAlpha) {
        val mixed = if (isDark) {
            lerp(lerp(tintColor, Color(0xFF1F2B47), 0.35f), accentTop, if (isSelected) 0.18f else 0.08f)
        } else {
            lerp(Color.White, accentTop, if (isSelected) 0.09f else 0.03f)
        }
        mixed.copy(alpha = ((if (isDark) 0.92f else 0.95f) * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val bodyMid = remember(tintColor, isDark, isSelected, surfaceAlpha) {
        val mixed = if (isDark) {
            lerp(tintColor, Color(0xFF1B1F3A), 0.35f)
        } else {
            lerp(Color.White, tintColor, if (isSelected) 0.35f else 0.22f)
        }
        mixed.copy(alpha = ((if (isDark) 0.90f else 0.93f) * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val bodyBottom = remember(tintColor, violetTint, isDark, isSelected, surfaceAlpha) {
        val mixed = if (isDark) {
            lerp(lerp(tintColor, Color(0xFF0E1226), 0.50f), violetTint, if (isSelected) 0.22f else 0.12f)
        } else {
            lerp(Color(0xFFF6F4FD), violetTint, if (isSelected) 0.12f else 0.06f)
        }
        mixed.copy(alpha = ((if (isDark) 0.95f else 0.96f) * surfaceAlpha).coerceIn(0.45f, 1f))
    }
    val glassBrush = remember(bodyTop, bodyMid, bodyBottom) {
        Brush.linearGradient(
            colors = listOf(bodyTop, bodyMid, bodyBottom),
            start = Offset(0f, 0f),
            end = Offset(440f, 520f)
        )
    }

    val outerHighlight = if (isDark) {
        Color.White.copy(alpha = if (isSelected) 0.32f else 0.18f)
    } else {
        Color.White.copy(alpha = 0.94f)
    }
    val outerMid = lerp(accentTop, GlossPurpleMid, 0.55f).copy(
        alpha = if (isSelected) 0.56f else if (isDark) 0.26f else 0.24f
    )
    val outerShade = if (isDark) {
        Color.Black.copy(alpha = 0.58f)
    } else {
        lerp(violetTint, Color(0xFF475569), 0.45f).copy(alpha = 0.20f)
    }
    val rimBrush = remember(outerHighlight, outerMid, outerShade) {
        Brush.linearGradient(
            colors = listOf(outerHighlight, outerMid, outerShade),
            start = Offset.Zero,
            end = Offset(420f, 480f)
        )
    }

    val ambientShadow = if (isDark) {
        Color(0xFF050814).copy(alpha = 0.72f)
    } else {
        Color(0xFF4C1D95).copy(alpha = if (isSelected) 0.22f else 0.12f)
    }
    val spotShadow = if (isSelected) {
        lerp(accentTop, GlossPurpleMid, 0.50f).copy(alpha = if (isDark) 0.52f else 0.30f)
    } else if (isDark) {
        Color(0xFF040612).copy(alpha = 0.82f)
    } else {
        Color(0xFF334155).copy(alpha = 0.22f)
    }

    val topGlossAlpha = if (isDark) 0.16f else 0.68f
    val bottomLipAlpha = if (isDark) 0.44f else 0.12f

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = ambientShadow,
            spotColor = spotShadow
        )
        .clip(shape)
        .background(glassBrush)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val inset = 1.dp.toPx()
            val innerW = (size.width - inset * 2f).coerceAtLeast(0f)
            val innerH = (size.height - inset * 2f).coerceAtLeast(0f)
            val effectiveRadius = (cornerRadius.toPx() - inset).coerceAtLeast(3.dp.toPx())
            val cr = CornerRadius(effectiveRadius, effectiveRadius)

            // Smooth glossy top glass sheen (no inner stroke line)
            val glossH = (size.height * 0.34f).coerceIn(7.dp.toPx(), 22.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topGlossAlpha),
                        Color.White.copy(alpha = topGlossAlpha * 0.24f),
                        Color.Transparent
                    ),
                    startY = inset,
                    endY = inset + glossH
                ),
                topLeft = Offset(inset, inset),
                size = Size(innerW, glossH.coerceAtMost(innerH)),
                cornerRadius = cr
            )

            // Sculpted lower-edge depth lip for smooth 3D glass thickness
            val lipH = (size.height * 0.14f).coerceIn(3.5.dp.toPx(), 10.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF0A0620).copy(alpha = bottomLipAlpha)
                    ),
                    startY = (size.height - lipH - inset).coerceAtLeast(0f),
                    endY = size.height
                ),
                topLeft = Offset(inset, (size.height - lipH - inset * 0.35f).coerceAtLeast(0f)),
                size = Size(innerW, lipH.coerceAtMost(innerH)),
                cornerRadius = cr
            )
        }
}

/**
 * Clean Glossy Glass 3D card modifier for cards across menus and dialogs.
 */
@Composable
fun Modifier.clayCard(
    cornerRadius: Dp = 18.dp,
    tintColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 7.dp,
    borderWidth: Dp = 1.1.dp,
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
 * Glossy Glass 3D chat bubble modifier preserving exact hue and readability
 * with smooth sheen, subtle purple-tinted depth shadow, and no harsh inner lines.
 */
@Composable
fun Modifier.clayBubble(
    shape: Shape,
    baseColor: Color,
    isDark: Boolean,
    isMine: Boolean,
    elevation: Dp = 7.dp,
    cornerRadius: Dp = 18.dp
): Modifier {
    val isLightFill = baseColor.luminance() > 0.5f
    val topColor = remember(baseColor, isDark, isLightFill, isMine) {
        lerp(baseColor, Color.White, if (isLightFill) 0.34f else if (isDark) 0.18f else 0.16f)
    }
    val bottomColor = remember(baseColor, isDark, isMine) {
        val shadeTarget = if (isMine) lerp(GlossVioletDeep, Color.Black, 0.38f) else Color(0xFF0D0F24)
        lerp(baseColor, shadeTarget, if (isDark) 0.34f else 0.14f)
    }
    val bodyBrush = remember(topColor, baseColor, bottomColor, isMine) {
        Brush.linearGradient(
            colors = listOf(topColor, baseColor, bottomColor),
            start = Offset.Zero,
            end = Offset(400f, 380f)
        )
    }
    val rimBrush = remember(baseColor, isDark, isLightFill, isMine) {
        val topRim = Color.White.copy(alpha = if (isDark) 0.34f else 0.88f)
        val midRim = (if (isMine) GlossPurpleMid else lerp(baseColor, GlossPurpleMid, 0.25f)).copy(alpha = if (isDark) 0.28f else 0.32f)
        val bottomRim = lerp(baseColor, Color(0xFF0C0A1E), 0.42f).copy(alpha = if (isDark) 0.52f else 0.22f)
        Brush.linearGradient(colors = listOf(topRim, midRim, bottomRim))
    }
    val spotShadow = if (isDark) {
        Color(0xFF040612).copy(alpha = 0.72f)
    } else {
        lerp(baseColor, GlossVioletDeep, 0.38f).copy(alpha = 0.26f)
    }
    val ambientShadow = if (isDark) {
        Color(0xFF040612).copy(alpha = 0.52f)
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
        .border(width = 1.dp, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val inset = 1.dp.toPx()
            val innerW = (size.width - inset * 2f).coerceAtLeast(0f)
            val innerH = (size.height - inset * 2f).coerceAtLeast(0f)
            val effectiveCr = (cornerRadius.toPx() - inset).coerceIn(5.dp.toPx(), size.minDimension * 0.45f)
            val bubbleCr = CornerRadius(effectiveCr, effectiveCr)

            // Smooth glossy top glass sheen
            val sheenH = (size.height * 0.32f).coerceIn(5.dp.toPx(), 16.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.16f else if (isLightFill) 0.50f else 0.24f),
                        Color.Transparent
                    ),
                    startY = inset,
                    endY = inset + sheenH
                ),
                topLeft = Offset(inset, inset),
                size = Size(innerW, sheenH.coerceAtMost(innerH)),
                cornerRadius = bubbleCr
            )
            // Subtle bottom depth bevel
            val lipH = (size.height * 0.14f).coerceIn(3.dp.toPx(), 8.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF0A0620).copy(alpha = if (isDark) 0.32f else 0.10f)
                    ),
                    startY = (size.height - lipH - inset).coerceAtLeast(0f),
                    endY = size.height
                ),
                topLeft = Offset(inset, (size.height - lipH - inset * 0.3f).coerceAtLeast(0f)),
                size = Size(innerW, lipH.coerceAtMost(innerH)),
                cornerRadius = bubbleCr
            )
        }
}

/**
 * Glossy 3D Glass orb frame for avatars and circular buttons (cyan + purple rim).
 */
@Composable
fun Modifier.clayOrb(
    shape: Shape,
    ringColor: Color,
    isDark: Boolean,
    elevation: Dp = 7.dp
): Modifier {
    val blendedViolet = lerp(ringColor, GlossPurpleMid, 0.42f)
    val rimBrush = remember(ringColor, blendedViolet, isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.78f else 0.96f),
                ringColor.copy(alpha = 0.92f),
                blendedViolet.copy(alpha = 0.92f),
                lerp(GlossVioletDeep, Color.Black, 0.36f).copy(alpha = 0.88f)
            )
        )
    }
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = blendedViolet.copy(alpha = if (isDark) 0.40f else 0.22f),
            spotColor = ringColor.copy(alpha = if (isDark) 0.56f else 0.34f)
        )
        .clip(shape)
        .border(width = 2.dp, brush = rimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            drawArc(
                color = Color.White.copy(alpha = if (isDark) 0.32f else 0.56f),
                startAngle = 198f,
                sweepAngle = 132f,
                useCenter = false,
                topLeft = Offset(1.8.dp.toPx(), 1.8.dp.toPx()),
                size = Size(
                    (size.width - 3.6.dp.toPx()).coerceAtLeast(0f),
                    (size.height - 3.6.dp.toPx()).coerceAtLeast(0f)
                ),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
}

// Keep existing Semi-3D helper entrypoints routed to the unified Glossy Glass 3D system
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
    borderWidth: Dp = 1.1.dp,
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
    elevation: Dp = 7.dp,
    cornerRadius: Dp = 18.dp
): Modifier = clayBubble(shape, baseColor, isDark, isMine, elevation, cornerRadius)

@Composable
fun Modifier.semi3dGlassOrb(
    shape: Shape,
    ringColor: Color,
    isDark: Boolean,
    elevation: Dp = 7.dp
): Modifier = clayOrb(shape, ringColor, isDark, elevation)

/**
 * Clean Glossy Glass 3D drop-in replacement for Material 3 AlertDialog.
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
    tonalElevation: Dp = 14.dp,
    cornerRadius: Dp = 28.dp,
    accentGlow: Color? = GlossPurpleMid,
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
                    borderWidth = 1.2.dp,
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

