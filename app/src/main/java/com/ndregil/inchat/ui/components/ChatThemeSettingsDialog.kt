package com.ndregil.inchat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ThemeOption(
    val id: String,
    val name: String,
    val mainColor: Color,
    val bgPreview: Color
)

data class WallpaperOption(
    val id: String,
    val name: String,
    val previewGradient: List<Color>
)

val BUBBLE_THEMES = listOf(
    ThemeOption("dregil-theme", "Violet", Color(0xFF6366F1), Color(0xFF1E1B4B)),
    ThemeOption("purple", "Purple", Color(0xFF9333EA), Color(0xFF3B0764)),
    ThemeOption("green", "Emerald", Color(0xFF10B981), Color(0xFF064E3B)),
    ThemeOption("orange", "Orange", Color(0xFFF97316), Color(0xFF7C2D12)),
    ThemeOption("pink", "Pink Rose", Color(0xFFEC4899), Color(0xFF831843)),
    ThemeOption("blue", "Ocean Blue", Color(0xFF0284C7), Color(0xFF0C4A6E))
)

val WALLPAPER_STYLES = listOf(
    WallpaperOption("default", "Standard", listOf(Color(0xFF0F172A), Color(0xFF0F172A))),
    WallpaperOption("dregil_pattern", "Dregil Pattern", listOf(Color(0xFF1E1B4B), Color(0xFF311B92))),
    WallpaperOption("gradient", "Aurora Cyber", listOf(Color(0xFF18181B), Color(0xFF4338CA), Color(0xFF06B6D4))),
    WallpaperOption("dark_stars", "Night Sky", listOf(Color(0xFF030712), Color(0xFF1E1035))),
    WallpaperOption("warm_wood", "Obsidian Amber", listOf(Color(0xFF1C1917), Color(0xFF451A03))),
    WallpaperOption("doodle", "Doodle Grid", listOf(Color(0xFF111827), Color(0xFF1F2937)))
)

@Composable
fun WallpaperBackground(
    wallpaperStyle: String,
    customWallpaperUri: String? = null,
    opacity: Float = 0.5f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (customWallpaperUri != null) {
            coil.compose.AsyncImage(
                model = customWallpaperUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = opacity
            )
        } else {
            when (wallpaperStyle.lowercase()) {
                "dregil_pattern" -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF0F0D23), Color(0xFF181335), Color(0xFF0F0D23))
                            )
                        )
                        val step = 80.dp.toPx()
                        for (x in 0..size.width.toInt() step step.toInt()) {
                            drawLine(
                                color = Color(0x1A818CF8),
                                start = Offset(x.toFloat(), 0f),
                                end = Offset(x.toFloat(), size.height),
                                strokeWidth = 1f
                            )
                        }
                        for (y in 0..size.height.toInt() step step.toInt()) {
                            drawLine(
                                color = Color(0x1A818CF8),
                                start = Offset(0f, y.toFloat()),
                                end = Offset(size.width, y.toFloat()),
                                strokeWidth = 1f
                            )
                        }
                    }
                }
                "gradient" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF4338CA), Color(0xFF0F172A), Color(0xFF020617)),
                                    radius = 1200f
                                )
                            )
                    )
                }
                "dark_stars" -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF030712), Color(0xFF111827), Color(0xFF030712))
                            )
                        )
                        val points = listOf(
                            Offset(100f, 150f), Offset(400f, 250f), Offset(700f, 180f),
                            Offset(200f, 500f), Offset(650f, 620f), Offset(850f, 400f),
                            Offset(300f, 900f), Offset(550f, 1100f), Offset(150f, 1300f)
                        )
                        points.forEach { pt ->
                            drawCircle(color = Color(0x80F8FAFC), radius = 2.5f, center = pt)
                            drawCircle(color = Color(0x20F8FAFC), radius = 6f, center = pt)
                        }
                    }
                }
                "warm_wood" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFF1C1917), Color(0xFF292524), Color(0xFF451A03))
                                )
                            )
                    )
                }
                "doodle" -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(color = Color(0xFF0F172A))
                        val step = 120.dp.toPx()
                        for (x in 0..size.width.toInt() step step.toInt()) {
                            for (y in 0..size.height.toInt() step step.toInt()) {
                                drawCircle(
                                    color = Color(0x0E94A3B8),
                                    radius = 24.dp.toPx(),
                                    center = Offset(x.toFloat() + 30f, y.toFloat() + 30f)
                                )
                            }
                        }
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatThemeSettingsDialog(
    currentTheme: String,
    currentWallpaper: String,
    onSave: (theme: String, wallpaper: String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var selectedTheme by remember { mutableStateOf(currentTheme) }
    var selectedWallpaper by remember { mutableStateOf(currentWallpaper) }
    var showColorPicker by remember { mutableStateOf(false) }

    val customSelectedColor = remember(selectedTheme) { parseBubbleHexColor(selectedTheme) }
    val isCustomColorSelected = customSelectedColor != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.ColorLens,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.roomThemeSettingsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Chat Bubble Color Theme
                Text(
                    text = strings.messageBubbleColorHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BUBBLE_THEMES.chunked(2).forEach { rowThemes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowThemes.forEach { theme ->
                                val isSelected = selectedTheme.equals(theme.id, ignoreCase = true)
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { selectedTheme = theme.id }
                                        .testTag("theme_option_${theme.id}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(theme.mainColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        val themeLabel = when (theme.id) {
                                            "dregil-theme" -> strings.themeDregilViolet
                                            "purple" -> strings.themePurple
                                            "green" -> strings.themeEmerald
                                            "orange" -> strings.themeOrange
                                            "pink" -> strings.themePinkRose
                                            "blue" -> strings.themeOceanBlue
                                            else -> theme.name
                                        }
                                        Text(
                                            text = themeLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Custom Color Picker card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .border(
                                width = if (isCustomColorSelected) 2.dp else 1.dp,
                                color = if (isCustomColorSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showColorPicker = true }
                            .testTag("theme_option_color_picker"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (customSelectedColor != null) {
                                val checkTint = if (customSelectedColor.luminance() > 0.55f) Color.Black else Color.White
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(customSelectedColor)
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = checkTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(
                                            brush = Brush.sweepGradient(
                                                colors = listOf(
                                                    Color(0xFFEF4444),
                                                    Color(0xFFF59E0B),
                                                    Color(0xFF10B981),
                                                    Color(0xFF3B82F6),
                                                    Color(0xFF8B5CF6),
                                                    Color(0xFFEC4899),
                                                    Color(0xFFEF4444)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Color Picker",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isCustomColorSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCustomColorSelected) {
                                Text(
                                    text = selectedTheme.trim().uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Section 2: Chat Wallpaper Selection
                Text(
                    text = strings.backgroundWallpaperHeader,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(WALLPAPER_STYLES) { wp ->
                        val isSelected = selectedWallpaper.equals(wp.id, ignoreCase = true)
                        Card(
                            modifier = Modifier
                                .size(width = 90.dp, height = 110.dp)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedWallpaper = wp.id }
                                .testTag("wallpaper_option_${wp.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            brush = Brush.verticalGradient(colors = wp.previewGradient)
                                        )
                                )

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .padding(6.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .align(Alignment.TopEnd),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter),
                                    color = Color.Black.copy(alpha = 0.7f)
                                ) {
                                    val wpLabel = when (wp.id) {
                                        "default" -> strings.wpStandard
                                        "dregil_pattern" -> strings.wpDregilPattern
                                        "gradient" -> strings.wpAuroraCyber
                                        "dark_stars" -> strings.wpNightSky
                                        "warm_wood" -> strings.wpObsidianAmber
                                        "doodle" -> strings.wpDoodleGrid
                                        else -> wp.name
                                    }
                                    Text(
                                        text = wpLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedTheme, selectedWallpaper) },
                modifier = Modifier.testTag("btn_save_chat_theme")
            ) {
                Text(strings.save, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )

    if (showColorPicker) {
        val initialColor = customSelectedColor
            ?: BUBBLE_THEMES.firstOrNull { it.id.equals(selectedTheme, ignoreCase = true) }?.mainColor
            ?: Color(0xFF6366F1)
        BubbleColorPickerDialog(
            initialColor = initialColor,
            onDismiss = { showColorPicker = false },
            onColorSelected = { hexColor ->
                selectedTheme = hexColor
                showColorPicker = false
            }
        )
    }
}

private fun parseBubbleHexColor(hex: String): Color? {
    val trimmed = hex.trim()
    if (!trimmed.startsWith("#")) return null
    return runCatching {
        Color(android.graphics.Color.parseColor(trimmed))
    }.getOrNull()
}

private fun colorToHex6(color: Color): String {
    val rgb = color.toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

@Composable
private fun BubbleColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val currentColor = remember(hue, saturation, value) { Color.hsv(hue, saturation, value) }
    var hexText by remember { mutableStateOf(colorToHex6(initialColor)) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val previewPalette = remember(currentColor, isDark) {
        getBubblePalette(colorToHex6(currentColor), isDark)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.pickColorDialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 2D Saturation-Value Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(12.dp)
                        )
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                saturation = (offset.x / w).coerceIn(0f, 1f)
                                value = 1f - (offset.y / h).coerceIn(0f, 1f)
                                hexText = colorToHex6(Color.hsv(hue, saturation, value))
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                saturation = (change.position.x / w).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / h).coerceIn(0f, 1f)
                                hexText = colorToHex6(Color.hsv(hue, saturation, value))
                            }
                        }
                        .testTag("color_picker_sv_box")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pureHue = Color.hsv(hue, 1f, 1f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.White, pureHue)
                            )
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black)
                            )
                        )
                        val cx = saturation * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.5f),
                            radius = 10.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 8.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Hue Rainbow Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(14.dp)
                        )
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                hue = ((offset.x / w).coerceIn(0f, 1f)) * 360f
                                hexText = colorToHex6(Color.hsv(hue, saturation, value))
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                hue = ((change.position.x / w).coerceIn(0f, 1f)) * 360f
                                hexText = colorToHex6(Color.hsv(hue, saturation, value))
                            }
                        }
                        .testTag("color_picker_hue_bar")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val rainbowColors = listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(colors = rainbowColors),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        val hx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        val hy = size.height / 2f
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 11.dp.toPx(),
                            center = Offset(hx, hy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 9.dp.toPx(),
                            center = Offset(hx, hy),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Selected Swatch + Hex Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(currentColor)
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                CircleShape
                            )
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            val normalized = if (input.startsWith("#")) input else "#$input"
                            if (normalized.length <= 7) {
                                hexText = normalized.uppercase()
                                if (normalized.length == 7) {
                                    parseBubbleHexColor(normalized)?.let { parsed ->
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(parsed.toArgb(), hsv)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        label = { Text("HEX") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("color_picker_hex_input")
                    )
                }

                // Live Bubble Preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp),
                        color = previewPalette.otherBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Halo!",
                            color = previewPalette.otherText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp, 12.dp, 4.dp, 12.dp),
                        color = previewPalette.mineBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Keren!",
                            color = previewPalette.mineText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onColorSelected(colorToHex6(currentColor)) },
                modifier = Modifier.testTag("btn_apply_picked_color")
            ) {
                Text(strings.save, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
