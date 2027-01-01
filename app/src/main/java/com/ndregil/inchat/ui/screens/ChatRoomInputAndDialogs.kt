package com.ndregil.inchat.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.R
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.network.OmemoEncryptionManager
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.ClientCapsIcon
import com.ndregil.inchat.ui.components.getClientPlatformColor
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.semi3dGlassSurface
import com.ndregil.inchat.util.VoiceRecorderManager
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun OmemoSecurityDialog(
    targetJid: String,
    targetName: String,
    isGroupChat: Boolean,
    isOmemoEnabled: Boolean,
    onToggleOmemo: (Boolean) -> Unit,
    ownDeviceId: Int?,
    ownFingerprint: String?,
    autoTrust: Boolean,
    onToggleAutoTrust: (Boolean) -> Unit,
    onGetFingerprints: suspend (String) -> Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var deviceFingerprints by remember { mutableStateOf<Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String>?>(null) }
    var isLoadingDevices by remember { mutableStateOf(false) }
    var localOmemoEnabled by remember(isOmemoEnabled) { mutableStateOf(isOmemoEnabled) }

    LaunchedEffect(targetJid) {
        if (targetJid.isNotBlank()) {
            isLoadingDevices = true
            try {
                deviceFingerprints = onGetFingerprints(targetJid)
            } catch (_: Exception) {
                deviceFingerprints = emptyMap()
            } finally {
                isLoadingDevices = false
            }
        }
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.omemo_title_xep),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isGroupChat) {
                            stringResource(R.string.omemo_dialog_room_prefix, targetName)
                        } else {
                            stringResource(R.string.omemo_dialog_contact_prefix, targetName)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Switch Status Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 16.dp,
                            tintColor = if (localOmemoEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            elevation = 5.dp,
                            accentGlow = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else null,
                            isSelected = localOmemoEnabled
                        ),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (localOmemoEnabled) {
                                    stringResource(R.string.omemo_switch_active)
                                } else {
                                    stringResource(R.string.omemo_switch_inactive)
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (localOmemoEnabled) {
                                    stringResource(R.string.omemo_switch_active_desc)
                                } else {
                                    stringResource(R.string.omemo_switch_inactive_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = localOmemoEnabled,
                            onCheckedChange = { newState ->
                                localOmemoEnabled = newState
                                onToggleOmemo(newState)
                            },
                            modifier = Modifier.testTag("switch_omemo_encryption")
                        )
                    }
                }

                // Own Identity Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.omemo_own_fingerprint_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.omemo_device_id_status,
                                ownDeviceId?.toString() ?: stringResource(R.string.omemo_active_ready)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val ownFpText = ownFingerprint?.chunked(8)?.joinToString(" ")
                            ?: stringResource(R.string.omemo_fp_installed_active_session)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = ownFpText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        if (!ownFingerprint.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText(
                                        context.getString(R.string.omemo_own_fingerprint_title),
                                        ownFingerprint
                                    )
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, context.getString(R.string.omemo_fp_copied_toast), Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.omemo_copy_own_fp), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Contact/Room Devices Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.omemo_peer_devices_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (isLoadingDevices) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.omemo_checking_server_keys), style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            val devices = deviceFingerprints ?: emptyMap()
                            if (devices.isEmpty()) {
                                Text(
                                    text = if (localOmemoEnabled) {
                                        stringResource(R.string.omemo_peer_empty_enabled)
                                    } else {
                                        stringResource(R.string.omemo_peer_empty_disabled)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (localOmemoEnabled) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    devices.forEach { (device, fp) ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = stringResource(R.string.omemo_trust_device_id, device.deviceId),
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    text = fp.chunked(8).joinToString(" "),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // OpenPGP & Info Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.omemo_compat_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.omemo_compat_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Auto-trust (BTBV) Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.omemo_btbv_title),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.omemo_btbv_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoTrust, onCheckedChange = onToggleAutoTrust)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(com.ndregil.inchat.ui.i18n.LocalAppStrings.current.close)
            }
        }
    )
}

@Composable
fun RoomOccupantsCapsBarHost(
    viewModel: XmppViewModel,
    onOccupantClick: (RoomOccupant) -> Unit,
    onOpenRosterClick: () -> Unit,
    onOpenRoomListClick: () -> Unit = {}
) {
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (!isImeVisible) {
        val occupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
        RoomOccupantsCapsBar(
            occupants = occupants,
            onOccupantClick = onOccupantClick,
            onOpenRosterClick = onOpenRosterClick,
            onOpenRoomListClick = onOpenRoomListClick
        )
    }
}

@Composable
fun RoomOccupantsCapsBar(
    occupants: List<RoomOccupant>,
    onOccupantClick: (RoomOccupant) -> Unit,
    onOpenRosterClick: () -> Unit,
    onOpenRoomListClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val uniqueOccupants = remember(occupants) {
        occupants.distinctBy { it.nickname.lowercase() }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(uniqueOccupants, key = { it.nickname.lowercase() }) { occupant ->
                    val presenceColor = when (occupant.presence) {
                        UserPresence.ONLINE -> OnlineGreen
                        UserPresence.CHAT -> Color(0xFF0D9488)
                        UserPresence.AWAY -> AwayAmber
                        UserPresence.XA -> Color(0xFFD97706)
                        UserPresence.DND -> DndRed
                        UserPresence.OFFLINE -> OfflineGray
                    }
                    val platformColor = getClientPlatformColor(occupant.clientCaps.platform)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.8.dp,
                            platformColor.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOccupantClick(occupant) }
                            .testTag("quick_occupant_${occupant.nickname}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 1.dp, bottom = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Avatar with presence
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val avatarRequest = com.ndregil.inchat.ui.components.rememberAvatarImageRequest(occupant.avatarKey)
                                    if (avatarRequest != null) {
                                        coil.compose.AsyncImage(
                                            model = avatarRequest,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(presenceColor)
                                )
                            }

                            val chipFontSizeSp = (LocalThemePreferences.current.contactFontSizeSp - 2f).coerceAtLeast(10f)
                            Text(
                                text = occupant.nickname,
                                fontSize = chipFontSizeSp.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )

                            // Client icon (registered client logo or Computer/Mobile/Devices fallback)
                            ClientCapsIcon(
                                platform = occupant.clientCaps.platform,
                                clientCaps = occupant.clientCaps,
                                modifier = Modifier.size(13.dp),
                                tint = platformColor,
                                showFallbackForUnknown = true
                            )
                        }
                    }
                }
            }

            // Roster Button with Member Count Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenRosterClick)
                    .testTag("btn_open_roster_caps_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = strings.openOccupantRosterDesc,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${occupants.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Room list icon button (keeps quick access to room list without the room name slider)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onOpenRoomListClick)
                    .testTag("btn_quick_add_room"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = strings.currentRoomListDesc,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ChatInputBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onShareLocation: (Double, Double, String, String) -> Unit,
    onAttachPhoto: ((Uri, String, Long) -> Unit)? = null,
    onAttachMedia: ((Uri, String, Long, String?) -> Unit)? = null,
    onAttachClick: (() -> Unit)? = null,
    onCallClick: (String) -> Unit,
    whisperTarget: RoomOccupant?,
    senderNickname: String = "",
    replyingToMessage: XmppMessage? = null,
    inputFocusTrigger: Int = 0,
    focusResetKey: Any? = null,
    onCancelReply: () -> Unit = {},
    onSendVoice: ((java.io.File, Int) -> Unit)? = null,
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences = com.ndregil.inchat.data.model.TranslationPreferences(),
    onUpdateTranslationPreferences: ((com.ndregil.inchat.data.model.TranslationPreferences) -> Unit)? = null,
    isUploadingFile: Boolean = false,
    isOmemoEnabled: Boolean = false,
    isOmemoSupportedByContact: Boolean? = null,
    onToggleOmemo: (() -> Unit)? = null,
    onOpenOmemoDetails: (() -> Unit)? = null,
    pendingInputCursor: Pair<Long, Int>? = null,
    onSelectionChange: ((Int, Int) -> Unit)? = null,
    editingMessage: XmppMessage? = null,
    onCancelEdit: () -> Unit = {},
    typingUsers: List<String> = emptyList()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showEmojiKeyboard by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showTranslationMenu by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var currentAmpRatio by remember { mutableFloatStateOf(0f) }

    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var allowInputFocus by remember { mutableStateOf(false) }
    var pendingTapFocus by remember { mutableStateOf(false) }

    BackHandler(enabled = showEmojiKeyboard) {
        showEmojiKeyboard = false
    }

    LaunchedEffect(focusResetKey) {
        allowInputFocus = false
        pendingTapFocus = false
        showEmojiKeyboard = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    LaunchedEffect(pendingTapFocus) {
        if (pendingTapFocus) {
            allowInputFocus = true
            androidx.compose.runtime.withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            runCatching { keyboardController?.show() }
            pendingTapFocus = false
        }
    }

    LaunchedEffect(replyingToMessage) {
        if (replyingToMessage != null) {
            showEmojiKeyboard = false
        }
    }

    LaunchedEffect(inputFocusTrigger) {
        if (inputFocusTrigger > 0) {
            showEmojiKeyboard = false
        }
    }

    var tfvState by remember {
        mutableStateOf(
            TextFieldValue(
                text = inputText,
                selection = TextRange(inputText.length)
            )
        )
    }
    var lastAppliedCursorSeq by remember { mutableStateOf(pendingInputCursor?.first ?: -1L) }

    LaunchedEffect(focusResetKey) {
        onSelectionChange?.invoke(tfvState.selection.start, tfvState.selection.end)
    }

    LaunchedEffect(inputText, pendingInputCursor) {
        val pending = pendingInputCursor
        if (pending != null && pending.first != lastAppliedCursorSeq) {
            lastAppliedCursorSeq = pending.first
            val targetCursor = pending.second.coerceIn(0, inputText.length)
            tfvState = TextFieldValue(
                text = inputText,
                selection = TextRange(targetCursor)
            )
        } else if (inputText != tfvState.text) {
            tfvState = TextFieldValue(
                text = inputText,
                selection = TextRange(inputText.length)
            )
        }
    }

    val context = LocalContext.current
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVideoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingVideoFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraMode by rememberSaveable { mutableStateOf("PHOTO") }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            val uri = pendingCameraUri
            if (uri != null) {
                val file = pendingCameraFilePath?.let { java.io.File(it) }
                val fileName = file?.name ?: "camera_photo_${System.currentTimeMillis()}.jpg"
                val fileSize = file?.length() ?: 0L
                if (onAttachMedia != null) {
                    onAttachMedia.invoke(uri, fileName, fileSize, "image/jpeg")
                } else {
                    onAttachPhoto?.invoke(uri, fileName, fileSize)
                }
                Toast.makeText(context, strings.photoCapturedToast, Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingCameraFilePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (_: Exception) {
                }
            }
        }
        pendingCameraUri = null
        pendingCameraFilePath = null
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val file = pendingVideoFilePath?.let { java.io.File(it) }
        val uri = pendingVideoUri
        if (success && uri != null && file != null && file.exists() && file.length() > 0L) {
            val fileName = file.name
            val fileSize = file.length()
            if (onAttachMedia != null) {
                onAttachMedia.invoke(uri, fileName, fileSize, "video/mp4")
            } else {
                onAttachPhoto?.invoke(uri, fileName, fileSize)
            }
            Toast.makeText(context, context.getString(R.string.video_recorded_toast), Toast.LENGTH_SHORT).show()
        } else {
            pendingVideoFilePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (_: Exception) {
                }
            }
        }
        pendingVideoUri = null
        pendingVideoFilePath = null
    }

    val videoGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (onAttachMedia != null) {
                onAttachMedia.invoke(uri, "", 0L, null)
            } else {
                onAttachPhoto?.invoke(uri, "", 0L)
            }
        }
    }

    val sendPickedContact: (com.ndregil.inchat.ui.components.ContactAttachmentData?) -> Unit = { contact ->
        if (contact != null) {
            onSendMessage(com.ndregil.inchat.ui.components.ContactAttachmentHelper.formatContactMessage(contact))
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.contact_read_failed_toast),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { contactUri: Uri? ->
        contactUri?.let { uri ->
            val extracted = com.ndregil.inchat.ui.components.ContactAttachmentHelper.extractContactFromUri(context, uri)
            sendPickedContact(extracted)
        }
    }

    val fallbackPhonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val phoneUri = result.data?.data
            if (phoneUri != null) {
                val extracted = com.ndregil.inchat.ui.components.ContactAttachmentHelper.extractContactFromPhoneUri(context, phoneUri)
                sendPickedContact(extracted)
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            pickContactLauncher.launch(null)
        } else {
            try {
                fallbackPhonePickerLauncher.launch(
                    android.content.Intent(
                        android.content.Intent.ACTION_PICK,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    )
                )
            } catch (_: Exception) {
                pickContactLauncher.launch(null)
            }
        }
    }

    val launchCameraCapture: () -> Unit = {
        try {
            val photoFile = java.io.File(context.cacheDir, "camera_photo_${System.currentTimeMillis()}.jpg")
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            pendingCameraFilePath = photoFile.absolutePath
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCameraUri = null
            pendingCameraFilePath = null
            Toast.makeText(context, "${strings.photoSaveFailedPrefix} ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val launchVideoCameraCapture: () -> Unit = {
        try {
            val videoFile = java.io.File(context.cacheDir, "camera_video_${System.currentTimeMillis()}.mp4")
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            pendingVideoUri = uri
            pendingVideoFilePath = videoFile.absolutePath
            captureVideoLauncher.launch(uri)
        } catch (e: Exception) {
            pendingVideoUri = null
            pendingVideoFilePath = null
            Toast.makeText(context, "${context.getString(R.string.video_save_failed_prefix)} ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            if (pendingCameraMode == "VIDEO") {
                launchVideoCameraCapture()
            } else {
                launchCameraCapture()
            }
        } else {
            Toast.makeText(context, strings.cameraPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Recording timer & amplitude polling
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                kotlinx.coroutines.delay(100)
                recordingSeconds = VoiceRecorderManager.getElapsedSeconds()
                currentAmpRatio = VoiceRecorderManager.getAmplitudeRatio()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                VoiceRecorderManager.cancelRecording()
            }
        }
    }

    // Permission launcher for Voice Recording
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val result = VoiceRecorderManager.startRecording(context)
            if (result.isSuccess) {
                isRecording = true
                showEmojiKeyboard = false
            } else {
                Toast.makeText(context, "${strings.audioRecordFailedPrefix} ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, strings.micPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column {
            if (isUploadingFile) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .testTag("file_upload_progress")
                )
            }
            // XEP-0085 Typing Indicator Bar
            AnimatedVisibility(visible = typingUsers.isNotEmpty()) {
                val typingText = when (typingUsers.size) {
                    1 -> String.format(strings.typingSingleFormat, typingUsers[0])
                    2 -> String.format(strings.typingTwoFormat, typingUsers[0], typingUsers[1])
                    else -> String.format(strings.typingMultipleFormat, typingUsers.size)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                        .testTag("typing_indicator_bar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = typingText,
                        fontSize = 11.sp,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // XEP-0308 Editing Preview Header
            if (editingMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editing_message_banner"),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = strings.editingMessageLabel,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = strings.editingMessageLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = editingMessage.body,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onCancelEdit,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("btn_cancel_edit_msg")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancelEditDesc,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            // Reply Preview Header
            if (replyingToMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = strings.replyingDesc,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${strings.replyingTo} ${replyingToMessage.senderNickname.replace("@System", "").trim()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(
                                            replyingToMessage.messageType,
                                            replyingToMessage.body
                                        )
                                    ) {
                                        stringResource(R.string.omemo_decrypt_failed_placeholder)
                                    } else {
                                        replyingToMessage.body
                                            .replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "")
                                            .replace(Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+"""), "")
                                            .trimStart()
                                            .ifBlank { replyingToMessage.body }
                                    },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancelReply,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Outgoing Translation Active Badge Bar
            AnimatedVisibility(visible = translationPreferences.translateOutgoing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val outgoingLangCode = translationPreferences.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: translationPreferences.targetLanguageCode
                    val activeLangName = com.ndregil.inchat.data.network.TranslationService.getLanguageName(outgoingLangCode)
                    Surface(
                        onClick = { showTranslationMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.translateOutgoingLabel}: $activeLangName (${outgoingLangCode.uppercase()})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onUpdateTranslationPreferences?.invoke(translationPreferences.copy(translateOutgoing = false))
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.disableLabel,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // OMEMO Encryption Status Badge Bar (hanya tampil gembok tertutup jika kontak benar-benar punya perangkat OMEMO)
            AnimatedVisibility(visible = isOmemoEnabled) {
                val isSupported = isOmemoSupportedByContact == true
                val isUnsupported = isOmemoSupportedByContact == false
                val warningColor = Color(0xFFF59E0B)
                val badgeBg = when {
                    isUnsupported -> warningColor.copy(alpha = 0.16f)
                    isSupported -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                }
                val badgeBorder = when {
                    isUnsupported -> warningColor.copy(alpha = 0.75f)
                    isSupported -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
                val iconTint = when {
                    isUnsupported -> warningColor
                    isSupported -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = { onOpenOmemoDetails?.invoke() },
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg,
                        border = BorderStroke(0.8.dp, badgeBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSupported) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isUnsupported -> stringResource(R.string.omemo_badge_unsupported)
                                    isSupported -> stringResource(R.string.omemo_badge_active)
                                    else -> stringResource(R.string.omemo_badge_checking)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnsupported) Color(0xFFB45309) else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isUnsupported) Icons.Default.Warning else Icons.Default.Info,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onToggleOmemo?.invoke() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.disableLabel,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Main Input Row or Recording Active Row
            if (isRecording) {
                VoiceRecordingActiveBar(
                    recordingSeconds = recordingSeconds,
                    amplitudeRatio = currentAmpRatio,
                    onCancel = {
                        VoiceRecorderManager.cancelRecording()
                        isRecording = false
                    },
                    onSend = {
                        val (file, duration) = VoiceRecorderManager.stopRecording()
                        isRecording = false
                        if (file != null && file.exists() && file.length() > 0) {
                            onSendVoice?.invoke(file, duration)
                        } else {
                            Toast.makeText(context, strings.voiceRecordingTooShort, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val capsuleInteractionSource = remember { MutableInteractionSource() }
                    val focusInputField = {
                        showEmojiKeyboard = false
                        allowInputFocus = true
                        pendingTapFocus = true
                    }
                    // Optimized Form Box Capsule (Semi-3D Frosted Glass Pill)
                    val isInputDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .animateContentSize()
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                isDark = isInputDark,
                                tintColor = MaterialTheme.colorScheme.surfaceVariant,
                                elevation = 6.dp,
                                borderWidth = 1.dp,
                                surfaceAlpha = if (isInputDark) 0.68f else 0.84f,
                                accentGlow = if (whisperTarget != null) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary,
                                isSelected = whisperTarget != null
                            )
                            .clickable(
                                interactionSource = capsuleInteractionSource,
                                indication = null
                            ) {
                                focusInputField()
                            },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Animated Emoji / Keyboard toggle button
                            com.ndregil.inchat.ui.components.AnimatedEmojiKeyboardToggleButton(
                                showEmojiKeyboard = showEmojiKeyboard,
                                onToggle = {
                                    if (!showEmojiKeyboard) {
                                        allowInputFocus = false
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                        showEmojiKeyboard = true
                                    } else {
                                        focusInputField()
                                    }
                                },
                                emojiContentDescription = stringResource(R.string.cd_emoji),
                                keyboardContentDescription = stringResource(R.string.cd_keyboard),
                                modifier = Modifier.testTag("btn_toggle_emoji"),
                                iconSize = 22.dp
                            )

                            // 2. Text Input
                            val inputFontSizeSp = LocalThemePreferences.current.messageFontSizeSp
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial
                                            )
                                            showEmojiKeyboard = false
                                            allowInputFocus = true
                                        }
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = when {
                                            whisperTarget != null -> "${strings.whisperTargetTo} @${whisperTarget.nickname}..."
                                            senderNickname.isNotBlank() -> String.format(strings.sendFromNicknameFormat, senderNickname)
                                            else -> strings.writeMessagePlaceholder
                                        },
                                        fontSize = inputFontSizeSp.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (whisperTarget != null) {
                                            if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                                                Color(0xFFC084FC)
                                            } else {
                                                Color(0xFF7C3AED)
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        }
                                    )
                                }

                                BasicTextField(
                                    value = tfvState,
                                    onValueChange = { newVal ->
                                        tfvState = newVal
                                        onSelectionChange?.invoke(newVal.selection.start, newVal.selection.end)
                                        if (newVal.text != inputText) {
                                            onInputChange(newVal.text)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusProperties { canFocus = allowInputFocus }
                                        .focusRequester(focusRequester)
                                        .testTag("chat_input_field"),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = inputFontSizeSp.sp,
                                        lineHeight = (inputFontSizeSp * 1.35f).sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    minLines = 1,
                                    maxLines = 6
                                )
                            }

                            // 3. Compact Action Row
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    // Tombol Terjemahan Outgoing
                                    IconButton(
                                        onClick = { showTranslationMenu = true },
                                        modifier = Modifier
                                            .size(width = 30.dp, height = 44.dp)
                                            .testTag("btn_translate_input")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Translate,
                                            contentDescription = strings.translationLanguageOptionsDesc,
                                            tint = if (translationPreferences.translateOutgoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    if (inputText.isBlank()) {
                                        // Lampiran (ditampilkan saat input kosong; saat mengetik hanya tombol translate)
                                        Box {
                                            IconButton(
                                                onClick = { showAttachMenu = true },
                                                modifier = Modifier
                                                    .size(width = 30.dp, height = 44.dp)
                                                    .testTag("btn_attach")
                                            ) {
                                                Icon(
                                                    Icons.Default.AttachFile,
                                                    contentDescription = stringResource(R.string.cd_attach_file_or_photo),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = showAttachMenu,
                                                onDismissRequest = { showAttachMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.menu_pick_file_or_image)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_file"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        onAttachClick?.invoke()
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.choose_video_gallery)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_video_gallery"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        videoGalleryPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.takePhotoCamera) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_camera"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        pendingCameraMode = "PHOTO"
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.CAMERA
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
                                                            launchCameraCapture()
                                                        } else {
                                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.record_video_camera)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_video_camera"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        pendingCameraMode = "VIDEO"
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.CAMERA
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
                                                            launchVideoCameraCapture()
                                                        } else {
                                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                        }
                                                    }
                                                )
                                                 DropdownMenuItem(
                                                    text = { Text(strings.sendContact) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_contact"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.READ_CONTACTS
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
                                                            pickContactLauncher.launch(null)
                                                        } else {
                                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.sendLocationTitle) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFEF4444))
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_location"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        showEmojiKeyboard = false
                                                        showLocationDialog = true
                                                    }
                                                )
                                            }
                                        }

                                        // Tombol Suara (Mic)
                                        IconButton(
                                            onClick = {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            },
                                            modifier = Modifier
                                                .size(width = 30.dp, height = 44.dp)
                                                .testTag("btn_voice")
                                        ) {
                                            Icon(
                                                Icons.Default.Mic,
                                                contentDescription = stringResource(R.string.cd_record_voice),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dropdown Menu Pilihan Bahasa Terjemahan
                    DropdownMenu(
                        expanded = showTranslationMenu,
                        onDismissRequest = { showTranslationMenu = false },
                        modifier = Modifier
                            .width(260.dp)
                            .heightIn(max = 380.dp)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = strings.translateOutgoingTitleShort,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Switch(
                                        checked = translationPreferences.translateOutgoing,
                                        onCheckedChange = { isChecked: Boolean ->
                                            onUpdateTranslationPreferences?.invoke(
                                                translationPreferences.copy(
                                                    translateOutgoing = isChecked
                                                )
                                            )
                                        },
                                        modifier = Modifier.scale(0.85f)
                                    )
                                }
                            },
                            onClick = { }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = strings.chooseOutgoingTranslationLang,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )

                        val outgoingLangCode = translationPreferences.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: translationPreferences.targetLanguageCode
                        com.ndregil.inchat.data.network.TranslationService.SUPPORTED_LANGUAGES.forEach { lang ->
                            val isSelected = lang.code.equals(outgoingLangCode, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${lang.displayName} (${lang.nativeName})",
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                leadingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    onUpdateTranslationPreferences?.invoke(
                                        translationPreferences.copy(
                                            translateOutgoing = true,
                                            outgoingLanguageCode = lang.code
                                        )
                                    )
                                    showTranslationMenu = false
                                }
                            )
                        }
                    }

                    if (inputText.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        // Floating Send Button
                        Box(
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    val textToSend = tfvState.text
                                    if (textToSend.isNotBlank()) {
                                        tfvState = TextFieldValue("")
                                        onSelectionChange?.invoke(0, 0)
                                        onInputChange("")
                                        onSendMessage(textToSend)
                                        showEmojiKeyboard = false
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("btn_send_message"),
                                shape = CircleShape,
                                containerColor = if (whisperTarget != null) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primary,
                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.send,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showEmojiKeyboard) {
                com.ndregil.inchat.ui.components.EmojiKeyboard(
                    onEmojiSelected = { emoji ->
                        val text = tfvState.text
                        val selStart = tfvState.selection.min.coerceIn(0, text.length)
                        val selEnd = tfvState.selection.max.coerceIn(0, text.length)
                        val newText = text.substring(0, selStart) + emoji + text.substring(selEnd)
                        val newCursor = selStart + emoji.length
                        tfvState = TextFieldValue(
                            text = newText,
                            selection = TextRange(newCursor)
                        )
                        onSelectionChange?.invoke(newCursor, newCursor)
                        onInputChange(newText)
                    }
                )
            }

            if (showLocationDialog) {
                com.ndregil.inchat.ui.components.InteractiveMapPickerDialog(
                    onDismiss = { showLocationDialog = false },
                    onShareLocation = { lat, lng, label, desc ->
                        onShareLocation(lat, lng, label, desc)
                    }
                )
            }
        }
    }
}

@Composable
private fun VoiceRecordingActiveBar(
    recordingSeconds: Int,
    amplitudeRatio: Float,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_rec")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cancel / Delete Trash Button (48.dp touch target, 38.dp visual circle)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .testTag("btn_cancel_voice"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = strings.cancelRecordingDesc,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Recording Visualizer Capsule
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Pulsing Red Dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = alphaAnim))
                    )

                    // Timer Text
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", recordingSeconds / 60, recordingSeconds % 60),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Audio Equalizer Visualizer Bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val baseBars = listOf(0.4f, 0.7f, 0.5f, 0.9f, 0.6f, 0.8f, 0.4f, 0.7f)
                    baseBars.forEach { base ->
                        val dynamicWeight = (base * 0.4f + amplitudeRatio * 0.6f).coerceIn(0.2f, 1f)
                        val barHeight = (18 * dynamicWeight).dp
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        // Send Voice Button (48.dp touch target, 38.dp visual circle)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onSend)
                .testTag("btn_send_voice"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = strings.sendVoiceMessageDesc,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun resolveProfileLookupTargets(
    occupantJid: String,
    occupantFullJid: String,
    roomJid: String,
    nickname: String,
    isMe: Boolean,
    ownAccountJid: String = ""
): List<String> {
    val roomBare = roomJid.trim().substringBefore("/").lowercase()
    val targets = LinkedHashSet<String>()

    fun addIfValid(candidate: String) {
        val clean = candidate.trim()
        if (clean.isNotBlank() && clean.contains("@")) {
            targets.add(clean)
        }
    }

    if (isMe) {
        val ownBare = ownAccountJid.trim().substringBefore("/")
        if (ownBare.contains("@")) {
            addIfValid(ownBare)
        }
    }

    val cleanOccJid = occupantJid.trim()
    val occBare = cleanOccJid.substringBefore("/").lowercase()
    if (cleanOccJid.contains("@") && occBare != roomBare) {
        addIfValid(cleanOccJid.substringBefore("/"))
        if (cleanOccJid.contains("/")) addIfValid(cleanOccJid)
    }

    addIfValid(occupantFullJid)
    if (roomBare.contains("@") && nickname.isNotBlank()) {
        addIfValid("$roomBare/${nickname.trim()}")
    }
    return targets.toList()
}

internal suspend fun loadOccupantProfileForDialog(
    viewModel: XmppViewModel,
    occupant: RoomOccupant,
    room: com.ndregil.inchat.data.model.XmppRoom?,
    ownAccountJid: String
): org.jivesoftware.smackx.vcardtemp.packet.VCard? {
    val roomAcct = room?.accountJid?.ifBlank { null }
    val lookupRoomJid = room?.takeIf { it.isGroupChat }?.jid ?: ""
    val targets = resolveProfileLookupTargets(
        occupantJid = occupant.jid,
        occupantFullJid = occupant.fullJid,
        roomJid = lookupRoomJid,
        nickname = occupant.nickname,
        isMe = occupant.isMe,
        ownAccountJid = roomAcct ?: ownAccountJid
    )
    if (targets.isEmpty()) return null
    var profile: org.jivesoftware.smackx.vcardtemp.packet.VCard? = null
    var fetchedAvatar: ByteArray? = null
    for (t in targets) {
        if (profile == null) profile = viewModel.repository.loadVCard(t, roomAcct)
        if (fetchedAvatar == null) {
            fetchedAvatar = viewModel.repository.getAvatarForAccount(roomAcct, t)
        }
        if (profile != null && (profile.avatar != null || fetchedAvatar != null)) break
    }
    if (profile != null && fetchedAvatar != null && profile.avatar == null) {
        profile.avatar = fetchedAvatar
    }
    return profile
}

@Composable
fun OccupantActionDialog(
    occupant: RoomOccupant,
    roomJid: String,
    onDismiss: () -> Unit,
    onMention: () -> Unit,
    onWhisper: () -> Unit,
    onQueryVersion: () -> Unit,
    onViewProfile: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarRequest = com.ndregil.inchat.ui.components.rememberAvatarImageRequest(occupant.avatarKey)
                    if (avatarRequest != null) {
                        coil.compose.AsyncImage(
                            model = avatarRequest,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = occupant.nickname, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(text = occupant.jid.ifBlank { strings.roomMemberFallback }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), modifier = Modifier.padding(bottom = 4.dp))

                DropdownMenuItem(
                    text = { Text("${strings.mentionPrefix} (@${occupant.nickname})") },
                    leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onMention(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.sendPrivateWhisperMenu) },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onWhisper(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.checkClientVersionMenu) },
                    leadingIcon = { Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onQueryVersion(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.memberProfileInfoMenu) },
                    leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.testTag("btn_occupant_view_profile"),
                    onClick = { onViewProfile(); onDismiss() }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
internal fun ChatAutoScrollEffect(
    listState: androidx.compose.foundation.lazy.LazyListState,
    conversationKey: String,
    messages: List<XmppMessage>,
    bottomAnchorIndex: Int,
    isActivelyViewed: Boolean = false,
    unreadCount: Int = 0,
    onMarkRead: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var hasPerformedInitialScroll by remember(conversationKey) { mutableStateOf(false) }
    var previousLastMsgId by remember(conversationKey) { mutableStateOf<String?>(null) }
    var wasPinnedToBottom by remember(conversationKey) { mutableStateOf(true) }

    val isCurrentlyAtOrNearBottom by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0) true
            else if (!listState.canScrollForward) true
            else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                lastVisible != null && lastVisible.index >= (totalItems - 2)
            }
        }
    }

    // Track whether user stays pinned to the bottom only after scroll/drag gestures settle
    LaunchedEffect(listState, conversationKey) {
        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling && hasPerformedInitialScroll) {
                    wasPinnedToBottom = isCurrentlyAtOrNearBottom
                }
            }
    }

    val lastMsg = messages.lastOrNull()
    val lastMsgId = lastMsg?.id
    val isLastMsgMine = lastMsg?.isMine == true

    LaunchedEffect(isActivelyViewed, conversationKey, isCurrentlyAtOrNearBottom, lastMsgId, unreadCount) {
        if (isActivelyViewed && isCurrentlyAtOrNearBottom && (unreadCount > 0 || lastMsgId != null)) {
            onMarkRead?.invoke()
        }
    }

    // Scroll on initial conversation load and on genuinely new tail messages
    LaunchedEffect(conversationKey, lastMsgId, messages.size) {
        if (messages.isEmpty()) return@LaunchedEffect

        if (!hasPerformedInitialScroll) {
            androidx.compose.runtime.withFrameNanos { }
            try {
                val safeInitialIdx = bottomAnchorIndex.coerceAtMost(
                    (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                )
                listState.scrollToItem(safeInitialIdx)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                val safeIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                runCatching {
                    if (safeIdx > 0) listState.scrollToItem(safeIdx)
                }
            }
            previousLastMsgId = lastMsgId
            hasPerformedInitialScroll = true
            wasPinnedToBottom = true
            return@LaunchedEffect
        }

        val tailChanged = lastMsgId != null && lastMsgId != previousLastMsgId
        if (tailChanged) {
            val shouldAutoScroll = isLastMsgMine || wasPinnedToBottom || isCurrentlyAtOrNearBottom
            previousLastMsgId = lastMsgId
            if (shouldAutoScroll) {
                androidx.compose.runtime.withFrameNanos { }
                val targetIdx = bottomAnchorIndex.coerceAtMost(
                    (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                )
                try {
                    listState.animateScrollToItem(targetIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    runCatching { listState.scrollToItem(fallbackIdx) }
                }
                wasPinnedToBottom = true
            }
        }
    }

    // Keep pinned to bottom when soft keyboard opens or bottom item height expands (e.g. image previews)
    val lastVisibleItemSize by remember(listState) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.size ?: 0
        }
    }
    LaunchedEffect(imeBottomPx, lastVisibleItemSize) {
        if (hasPerformedInitialScroll && messages.isNotEmpty() && wasPinnedToBottom && !listState.isScrollInProgress) {
            if (listState.canScrollForward) {
                try {
                    val safeIdx = bottomAnchorIndex.coerceAtMost(
                        (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    )
                    listState.scrollToItem(safeIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {}
            }
        }
    }
}

@Composable
fun ScrollNavigationButtons(
    listState: androidx.compose.foundation.lazy.LazyListState,
    totalMessagesCount: Int,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember(listState) { mutableStateOf(false) }
    var isManualScrollSession by remember(listState) { mutableStateOf(false) }
    var showScrollButtons by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.DragInteraction.Start -> {
                    isDragging = true
                    isManualScrollSession = true
                    showScrollButtons = true
                }
                is androidx.compose.foundation.interaction.DragInteraction.Stop,
                is androidx.compose.foundation.interaction.DragInteraction.Cancel -> {
                    isDragging = false
                }
            }
        }
    }

    LaunchedEffect(listState, isDragging, isManualScrollSession) {
        if (!isManualScrollSession) {
            showScrollButtons = false
            return@LaunchedEffect
        }
        if (isDragging) {
            showScrollButtons = true
            return@LaunchedEffect
        }
        // Keep visible while manual fling momentum finishes
        if (listState.isScrollInProgress) {
            androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
                .collect { scrolling ->
                    if (!scrolling) {
                        kotlinx.coroutines.delay(1800L)
                        showScrollButtons = false
                        isManualScrollSession = false
                    }
                }
        } else {
            kotlinx.coroutines.delay(1800L)
            showScrollButtons = false
            isManualScrollSession = false
        }
    }

    val showScrollToBottom by remember(listState, totalMessagesCount, showScrollButtons) {
        derivedStateOf {
            showScrollButtons && totalMessagesCount > 0 && listState.canScrollForward
        }
    }
    val showScrollToTop by remember(listState, totalMessagesCount, showScrollButtons) {
        derivedStateOf {
            showScrollButtons && totalMessagesCount > 0 && listState.canScrollBackward
        }
    }

    AnimatedVisibility(
        visible = showScrollToTop || showScrollToBottom,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showScrollToTop) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            isManualScrollSession = false
                            showScrollButtons = false
                            coroutineScope.launch {
                                try {
                                    listState.animateScrollToItem(0)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    runCatching { listState.scrollToItem(0) }
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_scroll_top")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = strings.scrollToTopDesc,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (showScrollToBottom) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingActionButton(
                        onClick = {
                            isManualScrollSession = false
                            showScrollButtons = false
                            coroutineScope.launch {
                                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                try {
                                    listState.animateScrollToItem(lastIndex)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    runCatching { listState.scrollToItem(fallbackIdx) }
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("btn_scroll_bottom")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = strings.scrollToBottomDesc,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}
