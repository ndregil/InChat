package com.ndregil.inchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.model.MucAffiliate
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.RoomServerConfig
import org.jivesoftware.smackx.muc.RoomInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.clayCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomConfigurationDialog(
    roomJid: String,
    initialInfo: RoomInfo?,
    moderationMessages: List<XmppMessage> = emptyList(),
    isLoading: Boolean = false,
    isPersonalOnly: Boolean = false,
    onLoadAffiliations: () -> Unit = {},
    ownersList: List<MucAffiliate> = emptyList(),
    adminsList: List<MucAffiliate> = emptyList(),
    membersList: List<MucAffiliate> = emptyList(),
    outcastsList: List<MucAffiliate> = emptyList(),
    isLoadingAffiliations: Boolean = false,
    onGrantOwnership: (String) -> Unit = {},
    onGrantAdmin: (String) -> Unit = {},
    onGrantMembership: (String) -> Unit = {},
    onBanUser: (String, String?) -> Unit = { _, _ -> },
    onRevokeAffiliation: (String) -> Unit = {},
    myRole: OccupantRole = OccupantRole.NONE,
    myAffiliation: OccupantAffiliation = OccupantAffiliation.NONE,
    initialNotificationMode: Int = 0,
    onDismiss: () -> Unit,
    onUpdateNickname: (String) -> Unit = {},
    onUpdateNicknameWithResult: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    onUpdateTopic: (String) -> Unit = {},
    onUpdateRoomAvatar: (android.net.Uri) -> Unit = {},
    roomAvatar: ByteArray? = null,
    isNicknameOnly: Boolean = false,
    initialServerConfig: RoomServerConfig? = null,
    fallbackRoomName: String = "",
    fallbackSubject: String = "",
    fallbackPassword: String = "",
    fallbackMyNickname: String = "",
    onSaveConfig: (
        roomName: String?,
        description: String?,
        subject: String?,
        isPersistent: Boolean,
        isPublic: Boolean,
        isMembersOnly: Boolean,
        isModerated: Boolean,
        allowSubjectChange: Boolean,
        password: String?,
        notificationMode: Int,
        maxUsers: Int?,
        enableLogging: Boolean,
        allowInvites: Boolean,
        whois: String?
    ) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Settings, 1 = Moderation

    LaunchedEffect(activeTab) {
        if (activeTab == 1) {
            onLoadAffiliations()
        }
    }

    if (isNicknameOnly) {
        ClayAlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = strings.changeNicknameTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = roomJid,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                RoomConfigurationContent(
                    initialInfo = initialInfo,
                    initialServerConfig = initialServerConfig,
                    fallbackRoomName = fallbackRoomName,
                    fallbackSubject = fallbackSubject,
                    fallbackPassword = fallbackPassword,
                    fallbackMyNickname = fallbackMyNickname,
                    initialNotificationMode = initialNotificationMode,
                    isLoading = isLoading,
                    isPersonalOnly = isPersonalOnly,
                    isNicknameOnly = true,
                    myRole = myRole,
                    myAffiliation = myAffiliation,
                    onSaveConfig = onSaveConfig,
                    onUpdateNickname = onUpdateNickname,
                    onUpdateNicknameWithResult = onUpdateNicknameWithResult,
                    onUpdateTopic = onUpdateTopic,
                    onUpdateRoomAvatar = onUpdateRoomAvatar,
                    roomAvatar = roomAvatar,
                    roomJid = roomJid,
                    onNicknameUpdated = onDismiss
                )
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_room_config_dialog")
                ) {
                    Text(strings.close)
                }
            }
        )
    } else {
        val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .clayBackdrop(
                        isDark = isClayDark,
                        primary = MaterialTheme.colorScheme.primary,
                        secondary = MaterialTheme.colorScheme.secondary,
                        tertiary = MaterialTheme.colorScheme.tertiary,
                        baseColor = MaterialTheme.colorScheme.background
                    ),
                color = Color.Transparent
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TopAppBar(
                                navigationIcon = {
                                    IconButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("dismiss_room_config_dialog")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.close
                                        )
                                    }
                                },
                                title = {
                                    val isOwnerHeader = myRole == OccupantRole.OWNER || myAffiliation == OccupantAffiliation.OWNER
                                    Column {
                                        Text(
                                            text = if (isPersonalOnly) strings.changeNicknameNotifTitle else if (activeTab == 0) (if (isOwnerHeader) strings.mucConfigTitle else strings.roomSubjectHeader) else strings.adminModerationTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = roomJid,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 12.dp)
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab == 0) Icons.Default.AdminPanelSettings else Icons.Default.Gavel,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            )

                            if (!isPersonalOnly) {
                                TabRow(
                                    selectedTabIndex = activeTab,
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    Tab(
                                        selected = activeTab == 0,
                                        onClick = { activeTab = 0 },
                                        text = { Text(strings.settingsTabLabel, fontSize = 13.sp) },
                                        icon = { Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    )
                                    Tab(
                                        selected = activeTab == 1,
                                        onClick = { activeTab = 1 },
                                        text = { Text(strings.tabModeration, fontSize = 13.sp) },
                                        icon = { Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    )
                                }
                            } else {
                                HorizontalDivider()
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 16.dp)
                            .padding(top = 12.dp)
                    ) {
                        if (isPersonalOnly || activeTab == 0) {
                            RoomConfigurationContent(
                                initialInfo = initialInfo,
                                initialServerConfig = initialServerConfig,
                                fallbackRoomName = fallbackRoomName,
                                fallbackSubject = fallbackSubject,
                                fallbackPassword = fallbackPassword,
                                fallbackMyNickname = fallbackMyNickname,
                                initialNotificationMode = initialNotificationMode,
                                isLoading = isLoading,
                                isPersonalOnly = isPersonalOnly,
                                isNicknameOnly = false,
                                myRole = myRole,
                                myAffiliation = myAffiliation,
                                onSaveConfig = onSaveConfig,
                                onUpdateNickname = onUpdateNickname,
                                onUpdateNicknameWithResult = onUpdateNicknameWithResult,
                                onUpdateTopic = onUpdateTopic,
                                onUpdateRoomAvatar = onUpdateRoomAvatar,
                                roomAvatar = roomAvatar,
                                roomJid = roomJid
                            )
                        } else {
                            val isOwner = myRole == OccupantRole.OWNER || myAffiliation == OccupantAffiliation.OWNER
                            val hasModerationAccess = isOwner || myRole == OccupantRole.ADMIN || myAffiliation == OccupantAffiliation.ADMIN
                            if (hasModerationAccess) {
                                ModerationTabContent(
                                    owners = ownersList,
                                    admins = adminsList,
                                    members = membersList,
                                    outcasts = outcastsList,
                                    isLoading = isLoadingAffiliations,
                                    isOwner = isOwner,
                                    isOwnerOrAdmin = hasModerationAccess,
                                    onGrantOwnership = onGrantOwnership,
                                    onGrantAdmin = onGrantAdmin,
                                    onGrantMembership = onGrantMembership,
                                    onBanUser = onBanUser,
                                    onRevokeAffiliation = onRevokeAffiliation
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                                        Spacer(Modifier.height(12.dp))
                                        Text(strings.restrictedAccessTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        Text(strings.ownerOnlyFeatureNotice, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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

@Composable
fun RoomConfigurationContent(
    initialInfo: RoomInfo?,
    initialNotificationMode: Int = 0,
    isLoading: Boolean = false,
    isPersonalOnly: Boolean = false,
    myRole: OccupantRole = OccupantRole.NONE,
    myAffiliation: OccupantAffiliation = OccupantAffiliation.NONE,
    onSaveConfig: (
        roomName: String?,
        description: String?,
        subject: String?,
        isPersistent: Boolean,
        isPublic: Boolean,
        isMembersOnly: Boolean,
        isModerated: Boolean,
        allowSubjectChange: Boolean,
        password: String?,
        notificationMode: Int,
        maxUsers: Int?,
        enableLogging: Boolean,
        allowInvites: Boolean,
        whois: String?
    ) -> Unit,
    onUpdateNickname: (String) -> Unit = {},
    onUpdateNicknameWithResult: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    onUpdateTopic: (String) -> Unit = {},
    onUpdateRoomAvatar: (android.net.Uri) -> Unit = {},
    roomAvatar: ByteArray? = null,
    isNicknameOnly: Boolean = false,
    initialServerConfig: RoomServerConfig? = null,
    fallbackRoomName: String = "",
    fallbackSubject: String = "",
    fallbackPassword: String = "",
    fallbackMyNickname: String = "",
    roomJid: String = "",
    onNicknameUpdated: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isOwner = myRole == OccupantRole.OWNER || myAffiliation == OccupantAffiliation.OWNER
    
    var roomName by remember(initialServerConfig, initialInfo, fallbackRoomName) {
        mutableStateOf(
            initialServerConfig?.roomName?.ifBlank { null }
                ?: initialInfo?.name?.ifBlank { null }
                ?: fallbackRoomName
        )
    }
    var description by remember(initialServerConfig, initialInfo) {
        mutableStateOf(
            initialServerConfig?.description
                ?: initialInfo?.description
                ?: ""
        )
    }
    var subject by remember(initialServerConfig, initialInfo, fallbackSubject) {
        mutableStateOf(
            initialServerConfig?.subject?.ifBlank { null }
                ?: initialInfo?.subject?.ifBlank { null }
                ?: fallbackSubject
        )
    }
    var isPersistent by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.isPersistent ?: initialInfo?.isPersistent ?: true)
    }
    var isPublic by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.isPublic ?: true)
    }
    var isMembersOnly by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.isMembersOnly ?: initialInfo?.isMembersOnly ?: false)
    }
    var isModerated by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.isModerated ?: initialInfo?.isModerated ?: false)
    }
    var allowSubjectChange by remember(initialServerConfig, initialInfo) {
        mutableStateOf(
            initialServerConfig?.allowSubjectChange
                ?: initialInfo?.isSubjectModifiable
                ?: true
        )
    }
    
    val canChangeSubject by remember(isOwner, myRole, myAffiliation, allowSubjectChange) {
        derivedStateOf {
            isOwner ||
                myRole == OccupantRole.ADMIN ||
                myAffiliation == OccupantAffiliation.ADMIN ||
                myRole == OccupantRole.MODERATOR ||
                allowSubjectChange
        }
    }

    var password by remember(initialServerConfig, initialInfo, fallbackPassword) {
        mutableStateOf(
            initialServerConfig?.password?.ifBlank { null }
                ?: fallbackPassword
        )
    }
    var showPassword by remember { mutableStateOf(false) }
    var notificationMode by remember(initialNotificationMode) { mutableIntStateOf(initialNotificationMode) }
    var myNickname by androidx.compose.runtime.saveable.rememberSaveable(roomJid) { mutableStateOf("") }
    var lastSubmittedNickname by remember(roomJid) { mutableStateOf<String?>(null) }
    var isSavingNickname by remember(roomJid) { mutableStateOf(false) }
    var nicknameError by remember(roomJid) { mutableStateOf<String?>(null) }
    var nicknameFeedback by remember(roomJid) { mutableStateOf<String?>(null) }
    LaunchedEffect(roomJid, fallbackMyNickname) {
        val pending = lastSubmittedNickname
        if (pending != null && fallbackMyNickname.trim().isNotBlank() && onUpdateNicknameWithResult == null) {
            myNickname = ""
            lastSubmittedNickname = null
            nicknameFeedback = strings.nicknameUpdatedSuccess
            if (isNicknameOnly) {
                onNicknameUpdated()
            }
        }
    }

    val avatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { onUpdateRoomAvatar(it) }
    }

    // New MUC Server configuration fields
    var maxUsers by remember(initialServerConfig, initialInfo) {
        mutableStateOf((initialServerConfig?.maxUsers ?: 0).toString())
    }
    var enableLogging by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.enableLogging ?: true)
    }
    var allowInvites by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.allowInvites ?: true)
    }
    var whois by remember(initialServerConfig, initialInfo) {
        mutableStateOf(initialServerConfig?.whois?.ifBlank { null } ?: "anyone")
    }
    var maxUsersExpanded by remember { mutableStateOf(false) }

    val maxUsersOptions = listOf(
        "0" to strings.unlimitedServerDefault,
        "10" to "${strings.maxParticipantsPrefix} 10 ${strings.participantsUnit}",
        "20" to "${strings.maxParticipantsPrefix} 20 ${strings.participantsUnit}",
        "30" to "${strings.maxParticipantsPrefix} 30 ${strings.participantsUnit}",
        "50" to "${strings.maxParticipantsPrefix} 50 ${strings.participantsUnit}",
        "100" to "${strings.maxParticipantsPrefix} 100 ${strings.participantsUnit}",
        "200" to "${strings.maxParticipantsPrefix} 200 ${strings.participantsUnit}",
        "500" to "${strings.maxParticipantsPrefix} 500 ${strings.participantsUnit}",
        "1000" to "${strings.maxParticipantsPrefix} 1000 ${strings.participantsUnit}"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isLoading && !isNicknameOnly) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        // Section: Personal Identity (Nickname)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clayCard(
                    cornerRadius = 18.dp,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 5.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                ),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.myNicknameInRoomTitle,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = myNickname,
                        onValueChange = {
                            myNickname = it
                            if (nicknameError != null) nicknameError = null
                            if (nicknameFeedback != null) nicknameFeedback = null
                        },
                        enabled = !isSavingNickname,
                        isError = nicknameError != null,
                        label = { Text(strings.changeNicknameTitle) },
                        placeholder = { Text(fallbackMyNickname.ifBlank { strings.newNicknamePlaceholder }) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_nickname_input"),
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) }
                    )

                    Button(
                        enabled = !isSavingNickname,
                        onClick = {
                            val trimmed = myNickname.trim()
                            nicknameError = null
                            nicknameFeedback = null
                            if (trimmed.isBlank()) {
                                nicknameError = strings.bookmarkNickEmptyError
                                return@Button
                            }
                            if (trimmed.contains('/') || trimmed.any { it.isISOControl() }) {
                                nicknameError = strings.nicknameInvalidError
                                return@Button
                            }
                            if (trimmed == fallbackMyNickname.trim()) {
                                nicknameFeedback = strings.nicknameUnchangedNotice
                                return@Button
                            }
                            if (onUpdateNicknameWithResult != null) {
                                isSavingNickname = true
                                onUpdateNicknameWithResult(trimmed) { isSuccess, message ->
                                    isSavingNickname = false
                                    if (isSuccess) {
                                        myNickname = ""
                                        lastSubmittedNickname = null
                                        nicknameFeedback = message
                                        if (isNicknameOnly) {
                                            onNicknameUpdated()
                                        }
                                    } else {
                                        nicknameError = message
                                    }
                                }
                            } else {
                                lastSubmittedNickname = trimmed
                                onUpdateNickname(trimmed)
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(56.dp)
                    ) {
                        if (isSavingNickname) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(strings.changeBtn)
                        }
                    }
                }

                nicknameError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                nicknameFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                
                Text(
                    text = strings.nicknameChangeHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isPersonalOnly && !isNicknameOnly) {
            if (isOwner) {
                // Section: Avatar
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val avatarBitmap = remember(roomAvatar) {
                            roomAvatar?.let {
                                try {
                                    BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
                                } catch (e: Exception) {
                                    null
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = strings.roomAvatarDescLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.roomAvatarTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (roomAvatar != null) strings.customAvatarActive else strings.useRoomCustomAvatar,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { avatarLauncher.launch("image/*") },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.changeAvatarBtn)
                        }
                    }
                }
            }

            // Section 1: Room Identity & Description
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.roomIdentityHeader,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    if (isOwner) {
                        OutlinedTextField(
                            value = roomName,
                            onValueChange = { roomName = it },
                            label = { Text(strings.mucRoomNameLabel) },
                            placeholder = { Text(strings.mucRoomNamePlaceholder) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_name_input"),
                            leadingIcon = { Icon(Icons.Default.Group, contentDescription = null) }
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(strings.roomDescLabel) },
                            placeholder = { Text(strings.roomDescPlaceholder) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_desc_input"),
                            leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) }
                        )
                    } else {
                        Text(text = roomName.ifBlank { strings.noNameFallback }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(text = description.ifBlank { strings.noDescFallback }, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }


            // Section 2: Subject Management (XEP-0045)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Topic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.roomSubjectHeader,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text(strings.roomSubjectLabel) },
                        placeholder = { Text(strings.roomSubjectPlaceholder) },
                        singleLine = true,
                        enabled = canChangeSubject,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_subject_input"),
                        leadingIcon = { Icon(Icons.Default.Campaign, contentDescription = null) }
                    )

                    if (canChangeSubject) {
                        Button(
                            onClick = {
                                if (subject.isNotBlank()) {
                                    onUpdateTopic(subject)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.changeSubjectBtn)
                        }
                    } else {
                        Text(
                            text = strings.topicLockedByOwner,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (isOwner) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.allowMembersChangeSubject, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = if (allowSubjectChange) strings.allowSubjectTrueDesc else strings.allowSubjectFalseDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = allowSubjectChange,
                                onCheckedChange = { allowSubjectChange = it },
                                modifier = Modifier.testTag("switch_allow_subject_change")
                            )
                        }
                    }
                }
            }


            if (isOwner) {
                // Section 3: Server MUC Rules - Batas Jumlah Peserta & Visibilitas
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.serverRulesHeader,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        // Batas Jumlah Peserta (muc#roomconfig_maxusers)
                        Column {
                            Text(strings.maxParticipantsTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(strings.maxParticipantsDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { maxUsersExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    val currentLabel = maxUsersOptions.find { it.first == maxUsers }?.second
                                        ?: if ((maxUsers.toIntOrNull() ?: 0) > 0) {
                                            "${strings.maxParticipantsPrefix} $maxUsers ${strings.participantsUnit}"
                                        } else {
                                            strings.unlimitedServerDefault
                                        }
                                    Text(currentLabel, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = maxUsersExpanded,
                                    onDismissRequest = { maxUsersExpanded = false }
                                ) {
                                    maxUsersOptions.forEach { (valStr, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                maxUsers = valStr
                                                maxUsersExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Visibilitas Real JID (muc#roomconfig_whois)
                        Column {
                            Text(strings.whoCanSeeRealJidTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { whois = "anyone" }
                                    .padding(vertical = 2.dp)
                            ) {
                                RadioButton(selected = whois == "anyone", onClick = { whois = "anyone" })
                                Spacer(Modifier.width(8.dp))
                                Text(strings.whoisAnyone, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { whois = "moderators" }
                                    .padding(vertical = 2.dp)
                            ) {
                                RadioButton(selected = whois == "moderators", onClick = { whois = "moderators" })
                                Spacer(Modifier.width(8.dp))
                                Text(strings.whoisModerators, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Izinkan Undangan (muc#roomconfig_allowinvites)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.allowInvitesTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(strings.allowInvitesDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = allowInvites, onCheckedChange = { allowInvites = it })
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Catat Log Percakapan (muc#roomconfig_enablelogging)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.enableLoggingTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(strings.enableLoggingDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = enableLogging, onCheckedChange = { enableLogging = it })
                        }
                    }
                }

                // Section 4: Privacy, Access & Security Settings
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.privacySecurityHeader,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        // Directory Public Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.publicDirectoryTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = strings.publicDirectoryDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isPublic,
                                onCheckedChange = { isPublic = it },
                                modifier = Modifier.testTag("switch_public_room")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Members Only Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.membersOnlyTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = strings.membersOnlyDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isMembersOnly,
                                onCheckedChange = { isMembersOnly = it },
                                modifier = Modifier.testTag("switch_members_only")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Moderated Room Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.moderatedRoomTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = strings.moderatedRoomDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isModerated,
                                onCheckedChange = { isModerated = it },
                                modifier = Modifier.testTag("switch_moderated_room")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Persistent Room Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.persistentRoomTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = strings.persistentRoomDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isPersistent,
                                onCheckedChange = { isPersistent = it },
                                modifier = Modifier.testTag("switch_persistent_room")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Password Protected Field
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(strings.roomPasswordConfigLabel) },
                            placeholder = { Text(strings.roomPasswordConfigPlaceholder) },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_password_input"),
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = strings.togglePasswordDesc
                                    )
                                }
                            }
                        )
                    }
                }

                // Save Button Action
                Button(
                    onClick = {
                        val parsedMaxUsers = maxUsers.toIntOrNull()
                        onSaveConfig(
                            roomName.ifBlank { null },
                            description.ifBlank { null },
                            subject.ifBlank { null },
                            isPersistent,
                            isPublic,
                            isMembersOnly,
                            isModerated,
                            allowSubjectChange,
                            password.ifBlank { null },
                            notificationMode,
                            parsedMaxUsers,
                            enableLogging,
                            allowInvites,
                            whois
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_room_config_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.savingLabel)
                    } else {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.saveMucConfigBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!isOwner) {
                // Non-Owner Banner
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 18.dp,
                            tintColor = MaterialTheme.colorScheme.errorContainer,
                            elevation = 5.dp,
                            accentGlow = MaterialTheme.colorScheme.error
                        ),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.ownerOnlyFeatureNotice,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = strings.nonOwnerConfigDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        if (!isNicknameOnly) {
            // Section: Notification Preferences (Local - Available to all)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.localRoomNotifHeader,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val modes = listOf(strings.notifModeAllMessages, strings.notifModeMentionOnly, strings.notifModeMuted)
                        modes.forEachIndexed { index, label ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { notificationMode = index }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = notificationMode == index,
                                    onClick = { notificationMode = index }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        if (isPersonalOnly && !isNicknameOnly) {
            Button(
                onClick = {
                    onSaveConfig(
                        null, null, null, true, true, false, false, true, null,
                        notificationMode, null, true, true, null
                    )
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_personal_config_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.savingLabel)
                } else {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.saveSettingsBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (!isNicknameOnly) {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModerationTabContent(
    owners: List<MucAffiliate>,
    admins: List<MucAffiliate>,
    members: List<MucAffiliate>,
    outcasts: List<MucAffiliate>,
    isLoading: Boolean = false,
    isOwner: Boolean = true,
    isOwnerOrAdmin: Boolean = true,
    onGrantOwnership: (String) -> Unit,
    onGrantAdmin: (String) -> Unit,
    onGrantMembership: (String) -> Unit,
    onBanUser: (String, String?) -> Unit,
    onRevokeAffiliation: (String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var jidInput by remember { mutableStateOf("") }
    var banReasonInput by remember { mutableStateOf("") }
    var selectedTypeKey by remember(isOwner) { mutableStateOf("member") }
    var outcastTargetIsServer by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val affiliationOptions = remember(isOwner, strings) {
        buildList {
            if (isOwner) {
                add("owner" to strings.roleOwner)
                add("admin" to strings.roleAdmin)
            }
            add("member" to strings.roleMember)
            add("outcast" to strings.banOutcastChip)
        }
    }
    val isOutcastSelected = selectedTypeKey == "outcast"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isOwnerOrAdmin) {
            // Section: Add Affiliate
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.surface,
                        elevation = 5.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.addAffiliationRoleTitle,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                if (isOutcastSelected) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !outcastTargetIsServer,
                            onClick = {
                                outcastTargetIsServer = false
                                validationError = null
                            },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(strings.banTargetTypeUser, fontSize = 12.sp) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = outcastTargetIsServer,
                            onClick = {
                                outcastTargetIsServer = true
                                validationError = null
                            },
                            leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(strings.banTargetTypeServer, fontSize = 12.sp) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                OutlinedTextField(
                    value = jidInput,
                    onValueChange = {
                        jidInput = it
                        if (validationError != null) validationError = null
                    },
                    label = {
                        Text(
                            if (isOutcastSelected && outcastTargetIsServer) strings.banServerDomainLabel
                            else strings.realBareJidLabel
                        )
                    },
                    placeholder = {
                        Text(
                            if (isOutcastSelected && outcastTargetIsServer) strings.serverDomainPlaceholder
                            else "username@server.com"
                        )
                    },
                    singleLine = true,
                    isError = validationError != null,
                    supportingText = validationError?.let { err -> { Text(err, fontSize = 12.sp) } },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            if (isOutcastSelected && outcastTargetIsServer) Icons.Default.Dns else Icons.Default.AlternateEmail,
                            contentDescription = null
                        )
                    }
                )

                if (isOutcastSelected) {
                    OutlinedTextField(
                        value = banReasonInput,
                        onValueChange = { banReasonInput = it },
                        label = { Text(strings.banReasonOptionalLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        var expanded by remember { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(affiliationOptions.find { it.first == selectedTypeKey }?.second ?: strings.roleMember)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            affiliationOptions.forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        selectedTypeKey = key
                                        validationError = null
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val rawTrim = jidInput.trim()
                            if (isOutcastSelected) {
                                if (outcastTargetIsServer) {
                                    if (!isValidMucServerDomain(rawTrim)) {
                                        validationError = strings.invalidServerDomainError
                                        return@Button
                                    }
                                    val reason = banReasonInput.trim().ifBlank { strings.moderationViaAppReason }
                                    onBanUser(normalizeMucServerDomain(rawTrim), reason)
                                } else {
                                    if (!isValidMucUserBareJid(rawTrim)) {
                                        validationError = strings.invalidUserJidError
                                        return@Button
                                    }
                                    val reason = banReasonInput.trim().ifBlank { strings.moderationViaAppReason }
                                    onBanUser(rawTrim.substringBefore("/"), reason)
                                }
                            } else {
                                if (!isValidMucUserBareJid(rawTrim)) {
                                    validationError = strings.invalidUserJidError
                                    return@Button
                                }
                                val targetUser = rawTrim.substringBefore("/")
                                when (selectedTypeKey) {
                                    "owner" -> onGrantOwnership(targetUser)
                                    "admin" -> onGrantAdmin(targetUser)
                                    "member" -> onGrantMembership(targetUser)
                                }
                            }
                            jidInput = ""
                            banReasonInput = ""
                            validationError = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addAction)
                    }
                }
            }
        }
    } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.errorContainer,
                        elevation = 5.dp,
                        accentGlow = MaterialTheme.colorScheme.error
                    ),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.ownerOnlyFeatureNotice, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        // Section: List Affiliates
        AffiliationListSection(title = strings.ownersPlural, list = owners, canRemove = isOwner, onRemove = onRevokeAffiliation)
        AffiliationListSection(title = strings.adminsPlural, list = admins, canRemove = isOwner, onRemove = onRevokeAffiliation)
        AffiliationListSection(title = strings.membersPlural, list = members, canRemove = isOwnerOrAdmin, onRemove = onRevokeAffiliation)
        AffiliationListSection(title = strings.outcastsBannedPlural, list = outcasts, canRemove = isOwnerOrAdmin, onRemove = onRevokeAffiliation)
        
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun AffiliationListSection(
    title: String,
    list: List<MucAffiliate>,
    canRemove: Boolean = true,
    onRemove: (String) -> Unit
) {
    if (list.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "$title (${list.size})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            list.forEach { affiliate ->
                AffiliateItem(affiliate = affiliate, canRemove = canRemove, onRemove = { onRemove(affiliate.jid) })
            }
        }
    }
}

@Composable
fun AffiliateItem(
    affiliate: MucAffiliate,
    canRemove: Boolean = true,
    onRemove: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isServerDomain = affiliate.jid.isNotBlank() && !affiliate.jid.contains("@")
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(
                cornerRadius = 14.dp,
                elevation = 4.dp,
                accentGlow = if (isServerDomain) MaterialTheme.colorScheme.error else null
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isServerDomain) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isServerDomain) Icons.Default.Dns else Icons.Default.Person,
                    contentDescription = null,
                    tint = if (isServerDomain) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = affiliate.jid,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isServerDomain) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = strings.serverBadgeLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!affiliate.nickname.isNullOrBlank()) {
                    Text(
                        text = "${strings.nickPrefix} ${affiliate.nickname}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (canRemove) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ModerationHistoryContent(messages: List<XmppMessage>) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    if (messages.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.noModerationHistory,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = strings.noModerationHistoryDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            messages.reversed().forEach { msg ->
                ModerationHistoryItem(message = msg)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ModerationHistoryItem(message: XmppMessage) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(cornerRadius = 14.dp, elevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}
