package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.ui.util.appDrawableId
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.RegistrationState
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OnlineGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountConnectionScreen(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    registrationState: RegistrationState = RegistrationState.Idle,
    backupStatus: String? = null,
    isBackupLoading: Boolean = false,
    onConnect: (XmppAccount, String) -> Unit,
    onDisconnect: () -> Unit,
    onRegisterAccount: (
        username: String,
        password: String,
        domain: String,
        host: String,
        port: Int,
        nickname: String,
        email: String,
        useTls: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onResetRegistrationState: () -> Unit = {},
    onSolveCaptcha: (com.ndregil.inchat.data.network.CaptchaChallengeData, String, Map<String, String>) -> Unit = { _, _, _ -> },
    onExportBackup: (targetUri: android.net.Uri?, passphrase: String) -> Unit = { _, _ -> },
    onImportBackup: (sourceUri: android.net.Uri, passphrase: String) -> Unit = { _, _ -> },
    onClearBackupStatus: () -> Unit = {},
    onUpdateAvatar: (android.net.Uri) -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    myAvatar: ByteArray? = null,
    lastErrorMessage: String? = null,
    initialTab: Int = -1,
    savedAccounts: List<XmppAccount> = emptyList(),
    modifier: Modifier = Modifier,
    onSaveProfile: ((XmppAccount) -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val focusedKey = remember(currentAccount.jid) {
        currentAccount.jid.trim().substringBefore("/").lowercase()
    }
    val focusedStatus = remember(focusedKey, accountConnectionStatuses, connectionStatus) {
        if (focusedKey.isNotBlank()) accountConnectionStatuses[focusedKey] ?: connectionStatus else connectionStatus
    }
    val focusedErrorMessage = remember(focusedKey, accountConnectionErrors, lastErrorMessage) {
        if (focusedKey.isNotBlank()) accountConnectionErrors[focusedKey] ?: lastErrorMessage else lastErrorMessage
    }
    var activeTabMode by remember(initialTab) {
        mutableIntStateOf(if (initialTab == 2) 2 else 1)
    }

    var jidInput by remember(currentAccount) { mutableStateOf(currentAccount.jid) }
    var passwordInput by remember { mutableStateOf("") }
    var nicknameInput by remember(currentAccount) { mutableStateOf(currentAccount.nickname) }
    var hostInput by remember(currentAccount) { mutableStateOf(currentAccount.host) }
    var portInput by remember(currentAccount) { mutableStateOf(currentAccount.port.toString()) }
    var useTls by remember(currentAccount) { mutableStateOf(currentAccount.useTls) }
    var statusMsgInput by remember(currentAccount) { mutableStateOf(currentAccount.statusMessage) }
    var showLoginAdvancedOptions by remember(currentAccount) {
        mutableStateOf(currentAccount.host.isNotBlank() || currentAccount.port != 5222 || !currentAccount.useTls)
    }
    var loginValidationError by remember { mutableStateOf<String?>(null) }

    var regUsername by remember { mutableStateOf("") }
    var regDomain by remember { mutableStateOf("jabber.de") }
    var isCustomServerMode by remember { mutableStateOf(false) }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var regNickname by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regHost by remember { mutableStateOf("") }
    var regPort by remember { mutableStateOf("5222") }
    var regUseTls by remember { mutableStateOf(true) }
    var showRegAdvancedOptions by remember { mutableStateOf(false) }
    var regValidationError by remember { mutableStateOf<String?>(null) }
    var showNoTlsConfirmDialog by remember { mutableStateOf(false) }

    var backupPassphrase by remember { mutableStateOf("") }
    var backupValidationError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let { onExportBackup(it, backupPassphrase) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { onImportBackup(it, backupPassphrase) }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { onUpdateAvatar(it) }
    }

    if (showNoTlsConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNoTlsConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.NoEncryption,
                    contentDescription = null,
                    tint = DndRed
                )
            },
            title = {
                Text(
                    text = "Daftar Tanpa Enkripsi (TLS)?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Peringatan keamanan: Pendaftaran tanpa TLS akan mengirim username, password, dan data akun Anda dalam bentuk teks biasa tanpa enkripsi sehingga berisiko disadap di jaringan. Lanjutkan hanya jika Anda benar-benar mempercayai server dan jaringan ini."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNoTlsConfirmDialog = false
                        val parsedPort = regPort.trim().toIntOrNull()
                        if (parsedPort == null || parsedPort !in 1..65535) {
                            regValidationError = "Port harus berupa angka antara 1 sampai 65535"
                            return@Button
                        }
                        regValidationError = null
                        regUseTls = false
                        showRegAdvancedOptions = true
                        onRegisterAccount(
                            regUsername.trim(),
                            regPassword,
                            com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(regDomain),
                            regHost.trim(),
                            parsedPort,
                            regNickname.trim().ifBlank { regUsername.trim() },
                            regEmail.trim(),
                            false
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DndRed)
                ) {
                    Text("Lanjutkan Tanpa TLS")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoTlsConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Unified Account & Status Card when connected, or compact Status Card when disconnected
            if (focusedStatus == ConnectionStatus.CONNECTED) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = OnlineGreen.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { avatarPicker.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            val decodedBitmap = remember(myAvatar) {
                                if (myAvatar != null && myAvatar.isNotEmpty()) {
                                    try {
                                        BitmapFactory.decodeByteArray(myAvatar, 0, myAvatar.size)
                                    } catch (e: Exception) {
                                        null
                                    }
                                } else null
                            }
                            if (decodedBitmap != null) {
                                Image(
                                    bitmap = decodedBitmap.asImageBitmap(),
                                    contentDescription = strings.profilePhotoDesc,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = strings.profilePhotoDesc,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(16.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = strings.changePhoto,
                                    tint = Color.White,
                                    modifier = Modifier.padding(2.5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentAccount.nickname.ifBlank { currentAccount.username },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = OnlineGreen.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = OnlineGreen,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = strings.statusConnected,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnlineGreen
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentAccount.jid,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "• ${strings.changePhoto}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { avatarPicker.launch("image/*") }
                                )
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when (focusedStatus) {
                            ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber.copy(alpha = 0.08f)
                            ConnectionStatus.ERROR -> DndRed.copy(alpha = 0.08f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        when (focusedStatus) {
                            ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber.copy(alpha = 0.4f)
                            ConnectionStatus.ERROR -> DndRed.copy(alpha = 0.4f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    when (focusedStatus) {
                                        ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber.copy(alpha = 0.2f)
                                        ConnectionStatus.ERROR -> DndRed.copy(alpha = 0.2f)
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when (focusedStatus) {
                                ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = AwayAmber,
                                    strokeWidth = 2.5.dp
                                )
                                ConnectionStatus.ERROR -> Icon(Icons.Default.Error, null, tint = DndRed, modifier = Modifier.size(20.dp))
                                else -> Icon(
                                    Icons.Default.SyncDisabled,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (focusedStatus) {
                                    ConnectionStatus.CONNECTING -> strings.statusConnecting
                                    ConnectionStatus.AUTHENTICATING -> strings.authenticating
                                    ConnectionStatus.ERROR -> strings.statusError
                                    else -> strings.statusDisconnected
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (focusedStatus == ConnectionStatus.ERROR) DndRed else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (focusedStatus == ConnectionStatus.ERROR && !focusedErrorMessage.isNullOrBlank()) {
                                    focusedErrorMessage
                                } else {
                                    strings.readyToConnect
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 12.sp,
                                color = if (focusedStatus == ConnectionStatus.ERROR) DndRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Compact single-line Tabs with Icons
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
            ) {
                val selectedTabIndex = if (activeTabMode == 2) 1 else 0
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = Color.Transparent,
                    indicator = { tabPositions ->
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    divider = {}
                ) {
                    Tab(
                        selected = activeTabMode != 2,
                        onClick = { activeTabMode = 1; onResetRegistrationState() },
                        modifier = Modifier.height(34.dp).testTag("tab_account_login"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.Login, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = strings.login,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (activeTabMode != 2) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    )
                    Tab(
                        selected = activeTabMode == 2,
                        onClick = { activeTabMode = 2; onResetRegistrationState() },
                        modifier = Modifier.height(34.dp).testTag("tab_account_register"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = strings.register,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (activeTabMode == 2) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    )
                }
            }

            if (activeTabMode != 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsCategoryHeader(strings.accountCredentials, Icons.Default.Security)
                    if (jidInput.isNotBlank() || hostInput.isNotBlank() || focusedStatus == ConnectionStatus.CONNECTED) {
                        TextButton(
                            onClick = {
                                jidInput = ""
                                passwordInput = ""
                                nicknameInput = ""
                                hostInput = ""
                                portInput = "5222"
                                statusMsgInput = ""
                                useTls = true
                                loginValidationError = null
                                onSwitchAccount()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.SwitchAccount, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.switchToNewAccount, fontSize = 12.sp)
                        }
                    }
                }

                if (savedAccounts.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = strings.savedAccountsHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            savedAccounts.forEach { acc ->
                                val isSelected = acc.jid.equals(jidInput, ignoreCase = true)
                                val chipKey = acc.jid.trim().substringBefore("/").lowercase()
                                val chipStatus = accountConnectionStatuses[chipKey]
                                    ?: if (acc.jid.equals(currentAccount.jid, ignoreCase = true)) focusedStatus else ConnectionStatus.DISCONNECTED
                                val dotColor = when {
                                    !acc.isActive -> MaterialTheme.colorScheme.outline
                                    chipStatus == ConnectionStatus.CONNECTED -> OnlineGreen
                                    chipStatus == ConnectionStatus.CONNECTING || chipStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
                                    chipStatus == ConnectionStatus.ERROR -> DndRed
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        jidInput = acc.jid
                                        nicknameInput = acc.nickname
                                        hostInput = acc.host
                                        portInput = acc.port.toString()
                                        useTls = acc.useTls
                                        loginValidationError = null
                                    },
                                    label = {
                                        Text(
                                            text = acc.nickname.ifBlank { acc.username.ifBlank { acc.jid } },
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                val compactFieldStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = jidInput,
                            onValueChange = { jidInput = it; loginValidationError = null },
                            label = { Text(strings.jabberIdLabel, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                            textStyle = compactFieldStyle,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("input_login_jid"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it; loginValidationError = null },
                            label = { Text(strings.password, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                            textStyle = compactFieldStyle,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().testTag("input_login_password"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                // Collapsible Advanced Configuration
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLoginAdvancedOptions = !showLoginAdvancedOptions }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.Lan,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = strings.advancedConfig,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!showLoginAdvancedOptions) {
                                        Text(
                                            text = "${hostInput.ifBlank { strings.autoLabel }} • ${strings.portLabel} ${portInput.ifBlank { "5222" }} • ${if (useTls) strings.tlsActive else strings.noTls}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = if (showLoginAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showLoginAdvancedOptions) strings.closeAdvancedConfig else strings.openAdvancedConfig,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (showLoginAdvancedOptions) {
                            Column(
                                Modifier.padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = hostInput,
                                        onValueChange = { hostInput = it; loginValidationError = null },
                                        label = { Text(strings.hostLabel, fontSize = 12.sp) },
                                        placeholder = { Text(strings.autoLabel, fontSize = 12.5.sp) },
                                        leadingIcon = { Icon(Icons.Default.Dns, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                                        textStyle = compactFieldStyle,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.None,
                                            autoCorrectEnabled = false
                                        ),
                                        modifier = Modifier.weight(2f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = portInput,
                                        onValueChange = { portInput = it; loginValidationError = null },
                                        label = { Text(strings.portLabel, fontSize = 12.sp) },
                                        textStyle = compactFieldStyle,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(strings.tlsEncryptionTitle, style = MaterialTheme.typography.labelLarge, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                strings.tlsEncryptionDesc,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = useTls,
                                            onCheckedChange = { useTls = it },
                                            modifier = Modifier.scale(0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                loginValidationError?.let { err ->
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                val normalizedInputJid = remember(jidInput) {
                    com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeJid(jidInput.trim()).lowercase()
                }
                val inputAccountStatus = remember(normalizedInputJid, accountConnectionStatuses, currentAccount.jid, focusedStatus) {
                    if (normalizedInputJid.isBlank()) ConnectionStatus.DISCONNECTED
                    else accountConnectionStatuses[normalizedInputJid]
                        ?: if (normalizedInputJid.equals(currentAccount.jid.trim(), ignoreCase = true)) focusedStatus else ConnectionStatus.DISCONNECTED
                }
                val isEditingConnectedAccount = normalizedInputJid.isNotBlank() &&
                    normalizedInputJid.equals(currentAccount.jid.trim(), ignoreCase = true) &&
                    inputAccountStatus == ConnectionStatus.CONNECTED
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (jidInput.isNotBlank() || focusedStatus == ConnectionStatus.CONNECTED) {
                        OutlinedButton(
                            onClick = {
                                jidInput = ""
                                passwordInput = ""
                                nicknameInput = ""
                                hostInput = ""
                                portInput = "5222"
                                statusMsgInput = ""
                                useTls = true
                                loginValidationError = null
                                onSwitchAccount()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("btn_switch_account"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.SwitchAccount, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.switchAccountBtn, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = {
                            val rawJid = jidInput.trim()
                            val cleanJid = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeJid(rawJid)
                            val atIndex = cleanJid.indexOf('@')
                            if (atIndex <= 0 || cleanJid.substring(atIndex + 1).isBlank()) {
                                loginValidationError = "JID harus berformat user@domain"
                                return@Button
                            }
                            val port = portInput.trim().toIntOrNull()
                            if (port == null || port !in 1..65535) {
                                loginValidationError = "Port harus berupa angka antara 1 sampai 65535"
                                return@Button
                            }
                            val user = cleanJid.substringBefore("@").trim()
                            val rawDom = cleanJid.substringAfter("@")
                            val cleanDom = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(rawDom)
                            val cleanHost = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeHost(hostInput.trim())
                            val accountPayload = XmppAccount(
                                jid = cleanJid,
                                username = user,
                                domain = cleanDom,
                                nickname = nicknameInput.trim().ifBlank { user },
                                host = cleanHost,
                                port = port,
                                useTls = useTls,
                                statusMessage = statusMsgInput.trim(),
                                isActive = true
                            )

                            if (isEditingConnectedAccount && passwordInput.isBlank()) {
                                val connectionChanged = !cleanJid.equals(currentAccount.jid, ignoreCase = true) ||
                                    !cleanHost.equals(currentAccount.host, ignoreCase = true) ||
                                    port != currentAccount.port ||
                                    useTls != currentAccount.useTls
                                if (onSaveProfile != null && !connectionChanged) {
                                    loginValidationError = null
                                    onSaveProfile(accountPayload)
                                } else {
                                    loginValidationError = if (connectionChanged) {
                                        "Masukkan password untuk menyambung ulang dengan pengaturan koneksi baru"
                                    } else {
                                        "Masukkan password untuk menyimpan perubahan"
                                    }
                                }
                                return@Button
                            }

                            if (!isEditingConnectedAccount && passwordInput.isBlank()) {
                                val savedAcc = savedAccounts.find { it.jid.equals(cleanJid, ignoreCase = true) }
                                if (savedAcc == null || !savedAcc.hasSavedPassword) {
                                    loginValidationError = "Password tidak boleh kosong untuk masuk ke akun"
                                    return@Button
                                }
                            }

                            loginValidationError = null
                            onConnect(accountPayload, passwordInput)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("btn_login_connect"),
                        enabled = inputAccountStatus != ConnectionStatus.CONNECTING && inputAccountStatus != ConnectionStatus.AUTHENTICATING,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isEditingConnectedAccount) strings.save else strings.login,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (activeTabMode == 2) {
                // Direct In-App XMPP Account Registration (XEP-0077)
                SettingsCategoryHeader(strings.xmppNewAccountReg, Icons.Default.PersonAdd)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        var isServerDropdownExpanded by remember { mutableStateOf(false) }

                        val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

                        ExposedDropdownMenuBox(
                            expanded = isServerDropdownExpanded,
                            onExpandedChange = { expanded ->
                                keyboardController?.hide()
                                isServerDropdownExpanded = expanded
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (isCustomServerMode) strings.customServerManual else regDomain,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(strings.regServerChoice) },
                                placeholder = { Text(strings.regServerPlaceholder) },
                                leadingIcon = { Icon(Icons.Default.Dns, null, tint = MaterialTheme.colorScheme.primary) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isServerDropdownExpanded) },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            ExposedDropdownMenu(
                                expanded = isServerDropdownExpanded,
                                onDismissRequest = { isServerDropdownExpanded = false },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Custom Server Option at top
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    strings.customServerManualLong,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(strings.manualLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    onClick = {
                                        isCustomServerMode = true
                                        regValidationError = null
                                        isServerDropdownExpanded = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )

                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                PROVIDERS_A_INBAND.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(item.domain, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                Spacer(Modifier.width(24.dp))
                                                Text(
                                                    text = if (item.requiresCaptcha) strings.captchaNativeBadge else strings.captchaFreeBadge,
                                                    fontSize = 12.sp,
                                                    color = if (item.requiresCaptcha) MaterialTheme.colorScheme.onSurfaceVariant else OnlineGreen
                                                )
                                            }
                                        },
                                        onClick = {
                                            keyboardController?.hide()
                                            isCustomServerMode = false
                                            regDomain = item.domain
                                            regHost = ""
                                            regValidationError = null
                                            isServerDropdownExpanded = false
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                    )
                                }
                            }
                        }

                        // If Custom Server mode is selected, show custom domain input and domain suggestion chip
                        if (isCustomServerMode) {
                            val suggestedDomain = remember(regDomain) {
                                com.ndregil.inchat.data.network.XmppConnectionManager.suggestDomainCorrection(regDomain)
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        strings.customServerSettings,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = regDomain,
                                        onValueChange = {
                                            regDomain = it
                                            regValidationError = null
                                        },
                                        label = { Text(strings.xmppDomainLabel) },
                                        placeholder = { Text(strings.domainPlaceholder) },
                                        leadingIcon = { Icon(Icons.Default.Dns, null, tint = MaterialTheme.colorScheme.primary) },
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.None,
                                            autoCorrectEnabled = false
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    if (suggestedDomain != null && !suggestedDomain.equals(regDomain.trim(), ignoreCase = true)) {
                                        AssistChip(
                                            onClick = { regDomain = suggestedDomain },
                                            label = { Text("${strings.didYouMean} $suggestedDomain?") },
                                            leadingIcon = {
                                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = regUsername,
                            onValueChange = { regUsername = it; regValidationError = null },
                            label = { Text(strings.newUsernameLabel) },
                            placeholder = { Text(strings.newUsernamePlaceholder) },
                            leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) },
                            trailingIcon = {
                                Text(
                                    if (regDomain.isNotBlank()) "@${regDomain.trim()}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = regPassword,
                            onValueChange = { regPassword = it; regValidationError = null },
                            label = { Text(strings.password) },
                            leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary) },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = regConfirmPassword,
                            onValueChange = { regConfirmPassword = it; regValidationError = null },
                            label = { Text(strings.confirmPasswordLabel) },
                            leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary) },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = regNickname,
                            onValueChange = { regNickname = it },
                            label = { Text(strings.nicknameOptionalLabel) },
                            leadingIcon = { Icon(Icons.Default.Badge, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = regEmail,
                            onValueChange = { regEmail = it; regValidationError = null },
                            label = { Text(strings.emailOptionalLabel) },
                            leadingIcon = { Icon(Icons.Default.Email, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_email_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        TextButton(
                            onClick = { showRegAdvancedOptions = !showRegAdvancedOptions },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("btn_reg_advanced_toggle")
                        ) {
                            Icon(
                                imageVector = if (showRegAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (showRegAdvancedOptions) strings.hideAdvancedConn else strings.showAdvancedConn,
                                fontSize = 12.sp
                            )
                        }

                        if (showRegAdvancedOptions || isCustomServerMode) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = regHost,
                                            onValueChange = { regHost = it; regValidationError = null },
                                            label = { Text(strings.manualHostSrvLabel) },
                                            placeholder = { Text(strings.autoDnsSrvPlaceholder) },
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.None,
                                                autoCorrectEnabled = false
                                            ),
                                            modifier = Modifier.weight(2f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        OutlinedTextField(
                                            value = regPort,
                                            onValueChange = { regPort = it; regValidationError = null },
                                            label = { Text(strings.portLabel) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(strings.mandatoryTlsTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                strings.mandatoryTlsDesc,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = regUseTls,
                                            onCheckedChange = { regUseTls = it },
                                            modifier = Modifier.testTag("switch_reg_tls")
                                        )
                                    }
                                }
                            }
                        }

                        regValidationError?.let { err ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (regUsername.isBlank()) {
                                    regValidationError = strings.errUsernameEmpty
                                    return@Button
                                }
                                if (regPassword.length < 4) {
                                    regValidationError = strings.errPasswordMin4
                                    return@Button
                                }
                                if (regPassword != regConfirmPassword) {
                                    regValidationError = strings.errPasswordMismatch
                                    return@Button
                                }
                                if (regDomain.isBlank()) {
                                    regValidationError = strings.errDomainEmpty
                                    return@Button
                                }
                                val sanitizedDom = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(regDomain)
                                if (!Regex("""^[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$""").matches(sanitizedDom)) {
                                    regValidationError = strings.errDomainInvalid
                                    return@Button
                                }
                                if (regEmail.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(regEmail.trim()).matches()) {
                                    regValidationError = strings.errEmailInvalid
                                    return@Button
                                }
                                val parsedRegPort = regPort.trim().toIntOrNull()
                                if (parsedRegPort == null || parsedRegPort !in 1..65535) {
                                    regValidationError = "Port harus berupa angka antara 1 sampai 65535"
                                    return@Button
                                }

                                regValidationError = null
                                onRegisterAccount(
                                    regUsername.trim(),
                                    regPassword,
                                    sanitizedDom,
                                    regHost.trim(),
                                    parsedRegPort,
                                    regNickname.trim().ifBlank { regUsername.trim() },
                                    regEmail.trim(),
                                    regUseTls
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            enabled = registrationState !is RegistrationState.Registering,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (registrationState is RegistrationState.Registering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(strings.registeringToServer, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.PersonAdd, null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.registerAndSignIn, fontWeight = FontWeight.Bold)
                            }
                        }

                        when (registrationState) {
                            is RegistrationState.Success -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = OnlineGreen.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = OnlineGreen)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                strings.registrationSuccessTitle,
                                                fontWeight = FontWeight.Bold,
                                                color = OnlineGreen
                                            )
                                            Text(
                                                "JID: ${registrationState.jid}\n${strings.autoConnectingServer}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            is RegistrationState.WebRegistrationRequired -> {
                                val uriHandler = LocalUriHandler.current
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("web_registration_card"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${strings.webRegistrationTitle} (${registrationState.domain})",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = registrationState.instructions?.takeIf { it.isNotBlank() }
                                                ?: strings.webRegistrationDefaultInstr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = registrationState.url,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    try {
                                                        uriHandler.openUri(registrationState.url)
                                                    } catch (_: Exception) {}
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.testTag("btn_open_web_register")
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(strings.openRegisterPage, fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(registrationState.url))
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.copyUrl, fontSize = 12.sp)
                                            }
                                            TextButton(
                                                onClick = onResetRegistrationState,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text(strings.close, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            is RegistrationState.Error -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = DndRed.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, DndRed.copy(alpha = 0.4f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Error, null, tint = DndRed)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                strings.registrationFailed,
                                                fontWeight = FontWeight.Bold,
                                                color = DndRed
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = registrationState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (registrationState.isTlsError && regUseTls) {
                                                OutlinedButton(
                                                    onClick = { showNoTlsConfirmDialog = true },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.testTag("btn_retry_without_tls")
                                                ) {
                                                    Icon(Icons.Default.NoEncryption, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.retryWithoutTls, fontSize = 11.sp)
                                                }
                                            }
                                            if (!regDomain.equals("xmpp.jp", ignoreCase = true)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        regDomain = "xmpp.jp"
                                                        regHost = ""
                                                        onResetRegistrationState()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Icon(Icons.Default.FlashOn, null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("${strings.tryLabel} xmpp.jp", fontSize = 11.sp)
                                                }
                                            }

                                            TextButton(
                                                onClick = onResetRegistrationState,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(strings.retry, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Backup
            SettingsCategoryHeader(strings.backupHeader, Icons.Default.Backup)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupValidationError = null },
                        label = { Text(strings.aesKeyLabel, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Key, null, modifier = Modifier.size(18.dp)) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    backupValidationError?.let { err ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (backupPassphrase.isBlank()) {
                                    backupValidationError = "Passphrase AES-256 tidak boleh kosong sebelum ekspor cadangan"
                                } else {
                                    backupValidationError = null
                                    exportLauncher.launch("inchat_backup_${System.currentTimeMillis()}.enc")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            enabled = !isBackupLoading,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdateAlt, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportBtn, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                if (backupPassphrase.isBlank()) {
                                    backupValidationError = "Passphrase AES-256 tidak boleh kosong sebelum impor cadangan"
                                } else {
                                    backupValidationError = null
                                    importLauncher.launch("*/*")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            enabled = !isBackupLoading,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Sync, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.importBtn, fontSize = 12.5.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Native CAPTCHA Challenge Screen (XEP-0158 / XEP-0231 Bits of Binary)
        if (registrationState is RegistrationState.CaptchaChallengeRequired) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
            ) {
                RegistrationCaptchaScreen(
                    challenge = registrationState.challenge,
                    onSolveCaptcha = { answer, extraFields ->
                        onSolveCaptcha(registrationState.challenge, answer, extraFields)
                    },
                    onCancel = onResetRegistrationState
                )
            }
        }
    }
}

@Composable
fun WelcomeSplashScreen(onGoToLogin: () -> Unit, onGoToRegister: () -> Unit) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier.size(72.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                val splashLogoRes = appDrawableId("splash_logo")
                if (splashLogoRes != 0) {
                    Image(
                        painterResource(splashLogoRes),
                        "Logo",
                        Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit
                    )
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(strings.welcomeTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(strings.welcomeTagline, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
            Button(
                onClick = onGoToLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Login, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.loginToAccount)
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onGoToRegister,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Language, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.registerNewAccount)
            }
        }
    }
}

data class XmppCategoryAProvider(
    val domain: String,
    val requiresCaptcha: Boolean
)

val PROVIDERS_A_INBAND = listOf(
    // Bebas Captcha (11 Servers)
    XmppCategoryAProvider("jabber.de", false),
    XmppCategoryAProvider("jabber.fr", false),
    XmppCategoryAProvider("yax.im", false),
    XmppCategoryAProvider("carnetnoir.fr", false),
    XmppCategoryAProvider("chat.between-us.online", false),
    XmppCategoryAProvider("jabber-germany.de", false),
    XmppCategoryAProvider("jabber.foo", false),
    XmppCategoryAProvider("jabber.vg", false),
    XmppCategoryAProvider("jabber.world", false),
    XmppCategoryAProvider("lain.rocks", false),
    XmppCategoryAProvider("xmpp.party", false),

    // Captcha Native (18 Servers)
    XmppCategoryAProvider("xmpp.jp", true),
    XmppCategoryAProvider("conversations.im", true),
    XmppCategoryAProvider("07f.de", true),
    XmppCategoryAProvider("chapril.org", true),
    XmppCategoryAProvider("chalec.org", true),
    XmppCategoryAProvider("chatterboxtown.us", true),
    XmppCategoryAProvider("hookipa.net", true),
    XmppCategoryAProvider("jabbxi.de", true),
    XmppCategoryAProvider("jabjab.de", true),
    XmppCategoryAProvider("magicbroccoli.de", true),
    XmppCategoryAProvider("nixnet.services", true),
    XmppCategoryAProvider("og.im", true),
    XmppCategoryAProvider("openim.nl", true),
    XmppCategoryAProvider("priv.vc", true),
    XmppCategoryAProvider("projectsegfau.lt", true),
    XmppCategoryAProvider("rows.im", true),
    XmppCategoryAProvider("step.im", true),
    XmppCategoryAProvider("yourdata.forsale", true)
)
