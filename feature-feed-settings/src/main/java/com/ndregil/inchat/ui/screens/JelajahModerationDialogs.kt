package com.ndregil.inchat.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ndregil.inchat.ui.model.JelajahBannedUser
import com.ndregil.inchat.ui.model.JelajahReport
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface
import androidx.compose.ui.graphics.luminance
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JelajahModerationPanelDialog(
    adminEmail: String?,
    reports: List<JelajahReport>,
    bannedUsers: List<JelajahBannedUser>,
    onDeleteReportedPost: (String) -> Unit,
    onDeleteReportedComment: (String, String) -> Unit,
    onUpdateReportStatus: (String, String) -> Unit,
    onDeleteReport: (String) -> Unit,
    onRequestBanUser: (jid: String, defaultReason: String) -> Unit,
    onUnbanUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedModTab by rememberSaveable { mutableIntStateOf(0) }
    var manualBanJid by remember { mutableStateOf("") }
    var manualBanReason by remember { mutableStateOf("") }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val openCount = remember(reports) { reports.count { it.status == "OPEN" } }
    val bannedSet = remember(bannedUsers) { bannedUsers.map { it.jid.lowercase() }.toSet() }

    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .clayBackdrop(
                    isDark = isClayDark,
                    primary = MaterialTheme.colorScheme.primary,
                    secondary = MaterialTheme.colorScheme.secondary,
                    tertiary = MaterialTheme.colorScheme.tertiary,
                    baseColor = MaterialTheme.colorScheme.background
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            topBar = {
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier.claySurface(
                        shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                        isDark = isClayDark,
                        tintColor = MaterialTheme.colorScheme.surface,
                        elevation = 6.dp,
                        borderWidth = 1.2.dp,
                        cornerRadius = 20.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_close_moderation_panel")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutup")
                            }
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Moderasi Jelajah",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!adminEmail.isNullOrBlank()) {
                                    Text(
                                        text = "Admin: $adminEmail",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        TabRow(selectedTabIndex = selectedModTab) {
                            Tab(
                                selected = selectedModTab == 0,
                                onClick = { selectedModTab = 0 },
                                modifier = Modifier.testTag("tab_mod_reports"),
                                text = {
                                    Text(
                                        text = "Laporan ($openCount terbuka)",
                                        fontWeight = if (selectedModTab == 0) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            Tab(
                                selected = selectedModTab == 1,
                                onClick = { selectedModTab = 1 },
                                modifier = Modifier.testTag("tab_mod_banned"),
                                text = {
                                    Text(
                                        text = "Diblokir (${bannedUsers.size})",
                                        fontWeight = if (selectedModTab == 1) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedModTab == 0) {
                    if (reports.isEmpty()) {
                        item(key = "empty_reports") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = OnlineGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Belum ada laporan masuk",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Laporan pengguna terhadap postingan atau komentar Jelajah akan tampil di sini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(reports.distinctBy { it.id }, key = { it.id }) { report ->
                            val isAlreadyBanned = bannedSet.contains(report.postAuthorJid.lowercase())
                            val statusColor = when (report.status) {
                                "OPEN" -> DndRed
                                "RESOLVED" -> OnlineGreen
                                else -> AwayAmber
                            }
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clayCard(
                                        cornerRadius = 18.dp,
                                        tintColor = MaterialTheme.colorScheme.surface,
                                        elevation = 5.dp,
                                        accentGlow = statusColor
                                    )
                                    .testTag("mod_report_card_${report.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = statusColor.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = report.status,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            ) {
                                                Text(
                                                    text = if (report.commentId != null) "Komentar" else "Postingan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        if (report.createdAtMs > 0L) {
                                            Text(
                                                text = sdf.format(Date(report.createdAtMs)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Terlapor: ${report.postAuthorName} (${report.postAuthorJid})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Pelapor: ${report.reporterJid}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Alasan: ${report.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DndRed
                                    )
                                    if (report.postSnippet.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = report.postSnippet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val repCommentId = report.commentId
                                                if (!repCommentId.isNullOrBlank()) {
                                                    onDeleteReportedComment(report.postId, repCommentId)
                                                } else {
                                                    onDeleteReportedPost(report.postId)
                                                }
                                                onUpdateReportStatus(report.id, "RESOLVED")
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = DndRed),
                                            modifier = Modifier.heightIn(min = 40.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (report.commentId != null) "Hapus Komentar" else "Hapus Postingan")
                                        }

                                        if (!isAlreadyBanned) {
                                            OutlinedButton(
                                                onClick = { onRequestBanUser(report.postAuthorJid, report.reason) },
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Blokir Penulis")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onUnbanUser(report.postAuthorJid) },
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Buka Blokir")
                                            }
                                        }

                                        if (report.status == "OPEN") {
                                            TextButton(
                                                onClick = { onUpdateReportStatus(report.id, "DISMISSED") },
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Text("Abaikan")
                                            }
                                        }

                                        TextButton(
                                            onClick = { onDeleteReport(report.id) },
                                            modifier = Modifier.heightIn(min = 40.dp)
                                        ) {
                                            Text("Hapus Log", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "manual_ban_card") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clayCard(
                                    cornerRadius = 18.dp,
                                    tintColor = MaterialTheme.colorScheme.surface,
                                    elevation = 5.dp,
                                    accentGlow = DndRed
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Blokir JID Secara Langsung",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = manualBanJid,
                                    onValueChange = { manualBanJid = it },
                                    label = { Text("JID XMPP (mis. user@domain.com)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = manualBanReason,
                                    onValueChange = { if (it.length <= 500) manualBanReason = it },
                                    label = { Text("Alasan pemblokiran") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        val jid = manualBanJid.trim()
                                        if (jid.length >= 3) {
                                            onRequestBanUser(jid, manualBanReason.trim())
                                            manualBanJid = ""
                                            manualBanReason = ""
                                        }
                                    },
                                    enabled = manualBanJid.trim().length >= 3,
                                    colors = ButtonDefaults.buttonColors(containerColor = DndRed),
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Blokir JID")
                                }
                            }
                        }
                    }

                    if (bannedUsers.isEmpty()) {
                        item(key = "empty_banned") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Belum ada pengguna yang diblokir dari Jelajah.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(bannedUsers.distinctBy { it.jid }, key = { it.jid }) { banned ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clayCard(
                                        cornerRadius = 18.dp,
                                        tintColor = MaterialTheme.colorScheme.surface,
                                        elevation = 5.dp,
                                        accentGlow = DndRed
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Block,
                                        contentDescription = null,
                                        tint = DndRed
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = banned.jid,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Alasan: ${banned.reason.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (banned.bannedAtMs > 0L) {
                                            Text(
                                                text = "Diblokir: ${sdf.format(Date(banned.bannedAtMs))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onUnbanUser(banned.jid) },
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("btn_unban_${banned.jid}")
                                    ) {
                                        Text("Buka Blokir")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JelajahBanUserDialog(
    targetJid: String,
    initialReason: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember(targetJid, initialReason) {
        mutableStateOf(initialReason.ifBlank { "Melanggar aturan komunitas Jelajah" })
    }
    val presets = listOf(
        "Spam / Promosi",
        "Ujaran Kebencian",
        "Konten Tidak Pantas",
        "Pelecehan"
    )

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        accentGlow = DndRed,
        icon = { Icon(Icons.Default.Block, contentDescription = null, tint = DndRed) },
        title = { Text("Blokir Pengguna di Jelajah", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pengguna ($targetJid) tidak akan bisa membuat postingan, berkomentar, atau mengirim laporan di Jelajah.",
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = { reason = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 500) reason = it },
                    label = { Text("Alasan pemblokiran") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = DndRed),
                modifier = Modifier.testTag("btn_confirm_ban_user")
            ) {
                Text("Blokir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JelajahReportDialog(
    targetAuthorName: String,
    isComment: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val presets = listOf(
        "Spam atau Iklan",
        "Ujaran Kebencian",
        "Konten Tidak Pantas",
        "Penipuan / Phishing"
    )

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        accentGlow = MaterialTheme.colorScheme.error,
        icon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = {
            Text(
                text = if (isComment) "Laporkan Komentar" else "Laporkan Postingan",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Laporkan konten dari $targetAuthorName ke moderator Jelajah.",
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = { reason = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 500) reason = it },
                    label = { Text("Alasan laporan (min. 3 karakter)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_report_reason")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.trim().length >= 3,
                modifier = Modifier.testTag("btn_confirm_report_content")
            ) {
                Text("Kirim Laporan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun JelajahAdminDeleteConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ClayAlertDialog(
        onDismissRequest = onDismiss,
        accentGlow = DndRed,
        icon = { Icon(Icons.Default.ReportProblem, contentDescription = null, tint = DndRed) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = DndRed),
                modifier = Modifier.testTag("btn_confirm_admin_delete")
            ) {
                Text("Hapus")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
