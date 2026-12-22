package com.ndregil.inchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.StanzaDirection
import com.ndregil.inchat.data.model.StanzaLog
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.claySurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StanzaConsoleSheet(
    logs: List<StanzaLog>,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onSendRawStanza: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedFilter by remember { mutableStateOf("ALL") }
    var customStanzaInput by remember { mutableStateOf("<presence><show>chat</show><status>Online</status></presence>") }
    val clipboardManager = LocalClipboardManager.current

    val filteredLogs = remember(logs, selectedFilter) {
        if (selectedFilter == "ALL") logs
        else logs.filter { it.stanzaType.equals(selectedFilter, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A0F1D),
        modifier = Modifier.fillMaxHeight(0.95f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF475569))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("stanza_console_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.stanzaConsoleTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFF1F5F9),
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.close,
                        tint = Color(0xFF94A3B8)
                    )
                }
            }

            Text(
                text = strings.stanzaConsoleSubtitle,
                fontSize = 12.sp,
                color = Color(0xFF94A3B8),
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL", "MESSAGE", "PRESENCE", "IQ", "STREAM").forEach { filter ->
                    val label = if (filter == "ALL") strings.filterAll else filter
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 8.dp))

            // Logs list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (filteredLogs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.noStanzasForFilter,
                                color = Color(0xFF64748B),
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(filteredLogs.distinctBy { it.id }, key = { it.id }) { log ->
                        StanzaLogCard(
                            log = log,
                            onCopy = {
                                clipboardManager.setText(AnnotatedString(log.rawXml))
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 8.dp))

            // Injector tool
            Text(
                text = strings.injectStanzaLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE2E8F0)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customStanzaInput,
                    onValueChange = { customStanzaInput = it },
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color(0xFFF1F5F9)
                    ),
                    maxLines = 3,
                    placeholder = { Text(strings.injectStanzaPlaceholder, fontSize = 11.sp, color = Color(0xFF64748B)) }
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (customStanzaInput.isNotBlank()) {
                            onSendRawStanza(customStanzaInput.trim())
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0284C7))
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = strings.sendXmlDesc,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StanzaLogCard(
    log: StanzaLog,
    onCopy: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isOut = log.direction == StanzaDirection.OUTGOING
    val dirColor = if (isOut) Color(0xFF38BDF8) else Color(0xFF34D399)
    val dirIcon = if (isOut) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward
    val dirText = if (isOut) strings.stanzaSentTag else strings.stanzaRcvdTag

    val formattedXml = remember(log.rawXml) {
        formatXml(log.rawXml)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .claySurface(
                shape = RoundedCornerShape(14.dp),
                isDark = true,
                tintColor = Color(0xFF131D33),
                elevation = 5.dp,
                borderWidth = 1.1.dp,
                cornerRadius = 14.dp,
                accentGlow = dirColor
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = dirIcon,
                        contentDescription = null,
                        tint = dirColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = dirText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = dirColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = log.stanzaType,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF8FAFC)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatLogTime(log.timestamp),
                        fontSize = 9.sp,
                        color = Color(0xFF64748B)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = strings.copyStanzaDesc,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onCopy)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = formattedXml,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color(0xFFE2E8F0),
                lineHeight = 15.sp
            )
        }
    }
}

private fun formatXml(xml: String): String {
    try {
        val trimmed = xml.trim()
        if (!trimmed.startsWith("<")) return trimmed
        
        val sb = StringBuilder()
        var indent = 0
        val tokens = trimmed.replace("><", ">\n<").split("\n")
        for (token in tokens) {
            val line = token.trim()
            if (line.isEmpty()) continue
            
            if (line.startsWith("</")) {
                indent = (indent - 2).coerceAtLeast(0)
            }
            
            sb.append(" ".repeat(indent))
            sb.append(line)
            sb.append("\n")
            
            if (line.startsWith("<") && !line.startsWith("</") && !line.endsWith("/>") && !line.contains("</")) {
                if (!line.startsWith("<?") && !line.startsWith("<!--")) {
                    indent += 2
                }
            }
        }
        return sb.toString().trim()
    } catch (e: Exception) {
        return xml
    }
}

private fun formatLogTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
