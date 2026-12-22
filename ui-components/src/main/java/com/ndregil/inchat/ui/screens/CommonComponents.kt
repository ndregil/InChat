package com.ndregil.inchat.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
public fun CompactTopBar(
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shadowElevation: Dp = 4.dp,
    navigationIcon: @Composable () -> Unit = {},
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val clayTop = if (isDark) {
        androidx.compose.ui.graphics.lerp(containerColor, Color.White, 0.08f)
    } else {
        androidx.compose.ui.graphics.lerp(containerColor, Color.White, 0.65f)
    }
    val clayBottom = if (isDark) {
        androidx.compose.ui.graphics.lerp(containerColor, Color.Black, 0.25f)
    } else {
        androidx.compose.ui.graphics.lerp(containerColor, Color(0xFFD6E0EE), 0.35f)
    }
    val topHighlight = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.90f)
    val bottomEdge = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF94A3B8).copy(alpha = 0.28f)
    val resolvedElevation = if (shadowElevation > 0.dp) shadowElevation else 6.dp

    Surface(
        color = containerColor,
        shadowElevation = resolvedElevation,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(colors = listOf(clayTop, containerColor, clayBottom))
                )
                .drawBehind {
                    drawLine(
                        color = topHighlight,
                        start = Offset(0f, 0.5.dp.toPx()),
                        end = Offset(size.width, 0.5.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = bottomEdge,
                        start = Offset(0f, size.height - 0.8.dp.toPx()),
                        end = Offset(size.width, size.height - 0.8.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .height(height)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navigationIcon()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    title()
                }
                actions()
            }
        }
    }
}

@Composable
fun SettingsCategoryHeader(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
