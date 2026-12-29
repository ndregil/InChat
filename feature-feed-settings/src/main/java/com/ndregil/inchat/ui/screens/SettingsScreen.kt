package com.ndregil.inchat.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.network.fcm.FeedNotificationType
import com.ndregil.inchat.data.network.fcm.PushMessagePayload
import com.ndregil.inchat.data.network.fcm.XmppForegroundService
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.os.Build
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.xmppdata.R as XmppDataR
import androidx.compose.ui.res.painterResource
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import com.ndregil.inchat.ui.theme.APP_FONT_OPTIONS
import com.ndregil.inchat.ui.theme.resolveAppFontFamily
import coil.compose.AsyncImage
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.ndregil.inchat.data.network.GoogleAdminAuthHelper
import com.ndregil.inchat.ui.model.GoogleAdminState
import com.ndregil.inchat.ui.model.JelajahAdminEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

enum class SubSettingCategory(val title: String, val subtitle: String, val icon: ImageVector) {
    ACCOUNT("Pengaturan Akun", "Profil avatar, nama pengguna, status & akun XMPP", Icons.Default.AccountCircle),
    INCHAT_ACCOUNT("Akun InChat", "Fitur ini hanya untuk Admin InChat", Icons.Default.AdminPanelSettings),
    DISPLAY("Pengaturan Tampilan", "Mode gelap, tema chat bubble, wallpaper & favorit", Icons.Default.Palette),
    LANGUAGE("Bahasa Aplikasi", "Pilih bahasa tampilan aplikasi (App Language)", Icons.Default.Language),
    TRANSLATION("Penerjemah Pesan", "Terjemahkan otomatis pesan masuk di kontak & room", Icons.Default.Translate),
    FONT("Pengaturan Font", "Ukuran font pesan, aplikasi & kontak", Icons.Default.TextFields),
    CONNECTION("Pengaturan Koneksi", "Server host, port, TLS, status koneksi & protokol XEP", Icons.Default.Router),
    NOTIFICATION("Pengaturan Notifikasi", "Push notification, stabilitas background & anti-kill", Icons.Default.Notifications),
    SECURITY("Enkripsi & Keamanan (OMEMO)", "Enkripsi OMEMO (XEP-0384), sidik jari kunci, verifikasi perangkat & OpenPGP", Icons.Default.Lock),
    BLOCKED_CONTACTS("Kontak Diblokir", "Kelola daftar kontak yang diblokir", Icons.Default.Block),
    UPDATE("Pengaturan Pembaruan", "Periksa pembaruan APK, cek harian & izin instalasi", Icons.Default.SystemUpdate),
    MISC("Pengaturan Lainnya", "Konfigurasi tingkat lanjut, stanza stream debug", Icons.Default.Build),
    ABOUT("Tentang Aplikasi", "Informasi versi, lisensi & pengembang", Icons.Default.Info);

    @Composable
    fun localizedTitle(): String {
        val s = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
        return when (this) {
            ACCOUNT -> s.settingsAccountTitle
            INCHAT_ACCOUNT -> s.inchatAccountTitle
            DISPLAY -> s.settingsDisplayTitle
            LANGUAGE -> s.settingsLanguageTitle
            TRANSLATION -> s.settingsTranslationTitle
            FONT -> s.settingsFontTitle
            CONNECTION -> s.settingsConnectionTitle
            NOTIFICATION -> s.settingsNotificationTitle
            SECURITY -> s.settingsSecurityTitle
            BLOCKED_CONTACTS -> s.blockedContacts
            UPDATE -> s.settingsUpdateTitle
            MISC -> s.settingsMiscTitle
            ABOUT -> s.settingsAboutTitle
        }
    }

    @Composable
    fun localizedSubtitle(): String {
        val s = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
        return when (this) {
            ACCOUNT -> s.settingsAccountSubtitle
            INCHAT_ACCOUNT -> s.inchatAccountSubtitle
            DISPLAY -> s.settingsDisplaySubtitle
            LANGUAGE -> s.settingsLanguageSubtitle
            TRANSLATION -> s.settingsTranslationSubtitle
            FONT -> s.settingsFontSubtitle
            CONNECTION -> s.settingsConnectionSubtitle
            NOTIFICATION -> s.settingsNotificationSubtitle
            SECURITY -> s.settingsSecuritySubtitle
            BLOCKED_CONTACTS -> s.blockedContactsSubtitle
            UPDATE -> s.settingsUpdateSubtitle
            MISC -> s.settingsMiscSubtitle
            ABOUT -> s.settingsAboutSubtitle
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    onConnect: (XmppAccount, String) -> Unit,
    onDisconnect: () -> Unit,
    backupStatus: String?,
    isBackupLoading: Boolean,
    onExportBackup: (Uri?, String) -> Unit,
    onImportBackup: (Uri, String) -> Unit,
    onClearBackupStatus: () -> Unit,
    onUpdateAvatar: (Uri) -> Unit,
    myAvatar: ByteArray?,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToCustomTheme: () -> Unit,
    onSwitchToAccountTab: () -> Unit,
    autoApproveSubscription: Boolean,
    onToggleAutoApproveSubscription: (Boolean) -> Unit,
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences = com.ndregil.inchat.data.model.TranslationPreferences(),
    onUpdateTranslationPreferences: (com.ndregil.inchat.data.model.TranslationPreferences) -> Unit = {},
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences = com.ndregil.inchat.data.model.ThemePreferences(),
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit = {},
    onSignOut: () -> Unit = {},
    onExitApp: () -> Unit = {},
    updateUiState: com.ndregil.inchat.data.network.update.UpdateUiState = com.ndregil.inchat.data.network.update.UpdateUiState(),
    onCheckForUpdates: () -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    buildUnknownAppsSettingsIntent: () -> Intent = { Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES) },
    onUnknownAppsSettingsReturned: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    autoTrustOmemo: Boolean = true,
    ownOmemoFingerprint: String? = null,
    ownOmemoDeviceId: Int? = null,
    onToggleAutoTrustOmemo: (Boolean) -> Unit = {},
    onOpenStanzaDebug: () -> Unit = {},
    googleAdminState: GoogleAdminState = GoogleAdminState(),
    openReportCount: Int = 0,
    bannedUserCount: Int = 0,
    jelajahAdmins: List<JelajahAdminEntry> = emptyList(),
    onGoogleAdminSignedIn: () -> Unit = {},
    onVerifyGoogleAdminSignIn: suspend (String) -> Result<Unit> = { Result.failure(Exception(it)) },
    onGoogleAdminSignOut: () -> Unit = {},
    onAddJelajahAdmin: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(Exception("Unavailable")) },
    onRemoveJelajahAdmin: suspend (String) -> Result<Unit> = { _ -> Result.failure(Exception("Unavailable")) },
    blockedJids: Set<String> = emptySet(),
    rosterContacts: List<com.ndregil.inchat.data.model.RosterContact> = emptyList(),
    onUnblockContact: (String) -> Unit = {},
    savedAccounts: List<XmppAccount> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    onSetAccountEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onReconnectAccount: (String) -> Unit = {},
    onEditAccount: (String) -> Unit = {},
    onCreateStory: (String) -> Unit = {},
    onSetStatus: (String) -> Unit = {},
    onEditProfile: (String) -> Unit = {},
    getAccountAvatar: (String) -> ByteArray? = { null },
    avatarRevision: Int = 0,
    blockedJidsByAccount: Map<String, Set<String>> = emptyMap(),
    onUnblockContactWithAccount: ((String, String) -> Unit)? = null,
    onUnblockContactWithResult: ((String, String?, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = remember(selectedCategoryName) {
        selectedCategoryName?.let { name ->
            runCatching { SubSettingCategory.valueOf(name) }.getOrNull()
        }
    }
    val setSelectedCategory: (SubSettingCategory?) -> Unit = { cat ->
        selectedCategoryName = cat?.name
    }

    // Intercept back button when inside a sub-setting category
    if (selectedCategory != null) {
        BackHandler {
            setSelectedCategory(null)
        }
    }

    AnimatedContent(
        targetState = selectedCategory,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "SettingsSubNavigation"
    ) { category ->
        if (category == null) {
            MainSubSettingsMenu(
                currentAccount = currentAccount,
                connectionStatus = connectionStatus,
                myAvatar = myAvatar,
                onSelectCategory = { setSelectedCategory(it) },
                onUpdateAvatar = onUpdateAvatar,
                onSwitchToAccountTab = onSwitchToAccountTab,
                onSignOut = onSignOut,
                onExitApp = onExitApp,
                onOpenDrawer = onOpenDrawer,
                accountConnectionStatuses = accountConnectionStatuses,
                accountPresences = accountPresences,
                accountStatusMessages = accountStatusMessages,
                modifier = modifier
            )
        } else {
            SubSettingDetailScreen(
                category = category,
                currentAccount = currentAccount,
                connectionStatus = connectionStatus,
                myAvatar = myAvatar,
                isDarkMode = isDarkMode,
                onToggleDarkMode = onToggleDarkMode,
                onNavigateToBookmarks = onNavigateToBookmarks,
                onNavigateToCustomTheme = onNavigateToCustomTheme,
                onSwitchToAccountTab = onSwitchToAccountTab,
                onUpdateAvatar = onUpdateAvatar,
                onConnect = onConnect,
                onDisconnect = onDisconnect,
                backupStatus = backupStatus,
                isBackupLoading = isBackupLoading,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onClearBackupStatus = onClearBackupStatus,
                autoApproveSubscription = autoApproveSubscription,
                onToggleAutoApproveSubscription = onToggleAutoApproveSubscription,
                translationPreferences = translationPreferences,
                onUpdateTranslationPreferences = onUpdateTranslationPreferences,
                themePreferences = themePreferences,
                onUpdateThemePreferences = onUpdateThemePreferences,
                onSignOut = onSignOut,
                onExitApp = onExitApp,
                updateUiState = updateUiState,
                onCheckForUpdates = onCheckForUpdates,
                onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                onOpenUpdateDialog = onOpenUpdateDialog,
                buildUnknownAppsSettingsIntent = buildUnknownAppsSettingsIntent,
                onUnknownAppsSettingsReturned = onUnknownAppsSettingsReturned,
                onBack = { setSelectedCategory(null) },
                modifier = modifier,
                autoTrustOmemo = autoTrustOmemo,
                ownOmemoFingerprint = ownOmemoFingerprint,
                ownOmemoDeviceId = ownOmemoDeviceId,
                onToggleAutoTrustOmemo = onToggleAutoTrustOmemo,
                onOpenStanzaDebug = onOpenStanzaDebug,
                googleAdminState = googleAdminState,
                openReportCount = openReportCount,
                bannedUserCount = bannedUserCount,
                jelajahAdmins = jelajahAdmins,
                onGoogleAdminSignedIn = onGoogleAdminSignedIn,
                onVerifyGoogleAdminSignIn = onVerifyGoogleAdminSignIn,
                onGoogleAdminSignOut = onGoogleAdminSignOut,
                onAddJelajahAdmin = onAddJelajahAdmin,
                onRemoveJelajahAdmin = onRemoveJelajahAdmin,
                blockedJids = blockedJids,
                rosterContacts = rosterContacts,
                onUnblockContact = onUnblockContact,
                savedAccounts = savedAccounts,
                onSwitchAccount = onSwitchAccount,
                onAddAccount = onAddAccount,
                onRemoveAccount = onRemoveAccount,
                accountConnectionStatuses = accountConnectionStatuses,
                accountConnectionErrors = accountConnectionErrors,
                accountPresences = accountPresences,
                accountStatusMessages = accountStatusMessages,
                onSetAccountEnabled = onSetAccountEnabled,
                onReconnectAccount = onReconnectAccount,
                onEditAccount = onEditAccount,
                onCreateStory = onCreateStory,
                onSetStatus = onSetStatus,
                onEditProfile = onEditProfile,
                getAccountAvatar = getAccountAvatar,
                avatarRevision = avatarRevision,
                blockedJidsByAccount = blockedJidsByAccount,
                onUnblockContactWithAccount = onUnblockContactWithAccount,
                onUnblockContactWithResult = onUnblockContactWithResult
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainSubSettingsMenu(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    onSelectCategory: (SubSettingCategory) -> Unit,
    onUpdateAvatar: (Uri) -> Unit,
    onSwitchToAccountTab: () -> Unit,
    onSignOut: () -> Unit = {},
    onExitApp: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val focusedStatus = remember(currentAccount.jid, accountConnectionStatuses, connectionStatus) {
        val key = currentAccount.jid.trim().substringBefore("/").lowercase()
        if (key.isNotBlank()) accountConnectionStatuses[key] ?: connectionStatus else connectionStatus
    }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onUpdateAvatar(it) }
    }

    val isScreenDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clayBackdrop(
                isDark = isScreenDark,
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary,
                tertiary = MaterialTheme.colorScheme.tertiary,
                baseColor = MaterialTheme.colorScheme.background
            ),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CompactTopBar(
                navigationIcon = {
                    if (onOpenDrawer != null) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_open_drawer_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = strings.menuDesc
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(top = 0.dp, bottom = 4.dp)
        ) {
            // Profile & Connection Quick Header
            item {
                AccountConnectionCard(
                    currentAccount = currentAccount,
                    connectionStatus = focusedStatus,
                    myAvatar = myAvatar,
                    onManageAccountClick = { onSelectCategory(SubSettingCategory.ACCOUNT) },
                    onUpdateAvatarClick = {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    accountPresences = accountPresences,
                    accountStatusMessages = accountStatusMessages
                )
            }

            item {
                Text(
                    text = strings.subSettingsSection,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                )
            }

            // Sub Settings List Tiles
            items(SubSettingCategory.entries, key = { it.name }) { category ->
                SubSettingTileCard(
                    category = category,
                    onClick = { onSelectCategory(category) }
                )
            }

            // Session & Application Management
            item {
                Text(
                    text = strings.sessionAndAppSection,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }

            item {
                val isCardDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .claySurface(
                            shape = RoundedCornerShape(20.dp),
                            isDark = isCardDark,
                            tintColor = MaterialTheme.colorScheme.surface,
                            elevation = 7.dp,
                            borderWidth = 1.3.dp,
                            cornerRadius = 20.dp
                        ),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Sign Out Card
                        Surface(
                            onClick = { showSignOutDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                            modifier = Modifier.testTag("setting_action_signout")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = AwayAmber.copy(alpha = 0.15f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = strings.logout,
                                            tint = AwayAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.signOutTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.signOutSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Exit App Card
                        Surface(
                            onClick = { showExitDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = DndRed.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, DndRed.copy(alpha = 0.25f)),
                            modifier = Modifier.testTag("setting_action_exit")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = DndRed.copy(alpha = 0.2f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PowerSettingsNew,
                                            contentDescription = strings.exitAppTitle,
                                            tint = DndRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.exitAppTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DndRed
                                    )
                                    Text(
                                        text = strings.exitAppSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, null, tint = DndRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        SignOutConfirmDialog(
            message = "${strings.signOutSubtitle} (${currentAccount.jid.ifBlank { strings.appName }})",
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    if (showExitDialog) {
        ExitAppConfirmDialog(
            message = strings.exitAppSubtitle,
            onConfirm = {
                showExitDialog = false
                onExitApp()
            },
            onDismiss = { showExitDialog = false }
        )
    }
}

@Composable
fun SubSettingTileCard(
    category: SubSettingCategory,
    onClick: () -> Unit
) {
    val isTileDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .claySurface(
                shape = RoundedCornerShape(18.dp),
                isDark = isTileDark,
                tintColor = MaterialTheme.colorScheme.surface,
                elevation = 5.dp,
                borderWidth = 1.2.dp,
                cornerRadius = 18.dp,
                accentGlow = MaterialTheme.colorScheme.primary
            )
            .clickable { onClick() }
            .testTag("setting_tile_${category.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.localizedTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = category.localizedSubtitle(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubSettingDetailScreen(
    category: SubSettingCategory,
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToCustomTheme: () -> Unit,
    onSwitchToAccountTab: () -> Unit,
    onUpdateAvatar: (Uri) -> Unit,
    onConnect: (XmppAccount, String) -> Unit,
    onDisconnect: () -> Unit,
    backupStatus: String? = null,
    isBackupLoading: Boolean = false,
    onExportBackup: (Uri?, String) -> Unit = { _, _ -> },
    onImportBackup: (Uri, String) -> Unit = { _, _ -> },
    onClearBackupStatus: () -> Unit = {},
    autoApproveSubscription: Boolean,
    onToggleAutoApproveSubscription: (Boolean) -> Unit,
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences = com.ndregil.inchat.data.model.TranslationPreferences(),
    onUpdateTranslationPreferences: (com.ndregil.inchat.data.model.TranslationPreferences) -> Unit = {},
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences = com.ndregil.inchat.data.model.ThemePreferences(),
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit = {},
    onSignOut: () -> Unit = {},
    onExitApp: () -> Unit = {},
    updateUiState: com.ndregil.inchat.data.network.update.UpdateUiState = com.ndregil.inchat.data.network.update.UpdateUiState(),
    onCheckForUpdates: () -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    buildUnknownAppsSettingsIntent: () -> Intent = { Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES) },
    onUnknownAppsSettingsReturned: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    autoTrustOmemo: Boolean = true,
    ownOmemoFingerprint: String? = null,
    ownOmemoDeviceId: Int? = null,
    onToggleAutoTrustOmemo: (Boolean) -> Unit = {},
    onOpenStanzaDebug: () -> Unit = {},
    googleAdminState: GoogleAdminState = GoogleAdminState(),
    openReportCount: Int = 0,
    bannedUserCount: Int = 0,
    jelajahAdmins: List<JelajahAdminEntry> = emptyList(),
    onGoogleAdminSignedIn: () -> Unit = {},
    onVerifyGoogleAdminSignIn: suspend (String) -> Result<Unit> = { Result.failure(Exception(it)) },
    onGoogleAdminSignOut: () -> Unit = {},
    onAddJelajahAdmin: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(Exception("Unavailable")) },
    onRemoveJelajahAdmin: suspend (String) -> Result<Unit> = { _ -> Result.failure(Exception("Unavailable")) },
    blockedJids: Set<String> = emptySet(),
    rosterContacts: List<com.ndregil.inchat.data.model.RosterContact> = emptyList(),
    onUnblockContact: (String) -> Unit = {},
    savedAccounts: List<XmppAccount> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    onSetAccountEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onReconnectAccount: (String) -> Unit = {},
    onEditAccount: (String) -> Unit = {},
    onCreateStory: (String) -> Unit = {},
    onSetStatus: (String) -> Unit = {},
    onEditProfile: (String) -> Unit = {},
    getAccountAvatar: (String) -> ByteArray? = { null },
    avatarRevision: Int = 0,
    blockedJidsByAccount: Map<String, Set<String>> = emptyMap(),
    onUnblockContactWithAccount: ((String, String) -> Unit)? = null,
    onUnblockContactWithResult: ((String, String?, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var fontHasUnsavedChanges by remember { mutableStateOf(false) }
    var showUnsavedFontDialog by rememberSaveable { mutableStateOf(false) }
    val handleBack: () -> Unit = {
        if (category == SubSettingCategory.FONT && fontHasUnsavedChanges) {
            showUnsavedFontDialog = true
        } else {
            onBack()
        }
    }

    if (category == SubSettingCategory.FONT && fontHasUnsavedChanges) {
        BackHandler {
            showUnsavedFontDialog = true
        }
    }

    val isDetailDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clayBackdrop(
                isDark = isDetailDark,
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary,
                tertiary = MaterialTheme.colorScheme.tertiary,
                baseColor = MaterialTheme.colorScheme.background
            ),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CompactTopBar(
                navigationIcon = {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backToSettings,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                title = {
                    Text(
                        text = category.localizedTitle(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (category) {
                SubSettingCategory.ACCOUNT -> AccountSubSettings(
                    currentAccount = currentAccount,
                    connectionStatus = connectionStatus,
                    myAvatar = myAvatar,
                    onUpdateAvatar = onUpdateAvatar,
                    onSwitchToAccountTab = onSwitchToAccountTab,
                    onConnect = onConnect,
                    onDisconnect = onDisconnect,
                    backupStatus = backupStatus,
                    isBackupLoading = isBackupLoading,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onClearBackupStatus = onClearBackupStatus,
                    onSignOut = onSignOut,
                    onExitApp = onExitApp,
                    savedAccounts = savedAccounts,
                    onSwitchAccount = onSwitchAccount,
                    onAddAccount = onAddAccount,
                    onRemoveAccount = onRemoveAccount,
                    accountConnectionStatuses = accountConnectionStatuses,
                    accountConnectionErrors = accountConnectionErrors,
                    accountPresences = accountPresences,
                    accountStatusMessages = accountStatusMessages,
                    onSetAccountEnabled = onSetAccountEnabled,
                    onReconnectAccount = onReconnectAccount,
                    onEditAccount = onEditAccount,
                    onCreateStory = onCreateStory,
                    onSetStatus = onSetStatus,
                    onEditProfile = onEditProfile,
                    getAccountAvatar = getAccountAvatar,
                    avatarRevision = avatarRevision
                )
                SubSettingCategory.INCHAT_ACCOUNT -> InChatAccountSubSettings(
                    currentAccount = currentAccount,
                    connectionStatus = connectionStatus,
                    googleAdminState = googleAdminState,
                    openReportCount = openReportCount,
                    bannedUserCount = bannedUserCount,
                    jelajahAdmins = jelajahAdmins,
                    onGoogleAdminSignedIn = onGoogleAdminSignedIn,
                    onVerifyGoogleAdminSignIn = onVerifyGoogleAdminSignIn,
                    onGoogleAdminSignOut = onGoogleAdminSignOut,
                    onAddJelajahAdmin = onAddJelajahAdmin,
                    onRemoveJelajahAdmin = onRemoveJelajahAdmin
                )
                SubSettingCategory.DISPLAY -> DisplaySubSettings(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onNavigateToBookmarks = onNavigateToBookmarks,
                    onNavigateToCustomTheme = onNavigateToCustomTheme
                )
                SubSettingCategory.LANGUAGE -> LanguageSubSettings(
                    themePreferences = themePreferences,
                    onUpdateThemePreferences = onUpdateThemePreferences
                )
                SubSettingCategory.TRANSLATION -> TranslationSubSettings(
                    translationPreferences = translationPreferences,
                    onUpdateTranslationPreferences = onUpdateTranslationPreferences
                )
                SubSettingCategory.FONT -> FontSettings(
                    themePreferences = themePreferences,
                    onUpdateThemePreferences = onUpdateThemePreferences,
                    onUnsavedChangesChanged = { fontHasUnsavedChanges = it }
                )
                SubSettingCategory.CONNECTION -> ConnectionSubSettings(
                    currentAccount = currentAccount,
                    connectionStatus = connectionStatus,
                    autoApproveSubscription = autoApproveSubscription,
                    onToggleAutoApprove = onToggleAutoApproveSubscription,
                    onConnect = onConnect,
                    onDisconnect = onDisconnect,
                    accountConnectionStatuses = accountConnectionStatuses
                )
                SubSettingCategory.NOTIFICATION -> NotificationSubSettings()
                SubSettingCategory.SECURITY -> SecurityEncryptionSubSettings(
                    autoTrustOmemo = autoTrustOmemo,
                    ownOmemoFingerprint = ownOmemoFingerprint,
                    ownOmemoDeviceId = ownOmemoDeviceId,
                    onToggleAutoTrustOmemo = onToggleAutoTrustOmemo
                )
                SubSettingCategory.BLOCKED_CONTACTS -> BlockedContactsSubSettings(
                    blockedJids = blockedJids,
                    rosterContacts = rosterContacts,
                    onUnblockContact = onUnblockContact,
                    blockedJidsByAccount = blockedJidsByAccount,
                    onUnblockContactWithAccount = onUnblockContactWithAccount,
                    onUnblockContactWithResult = onUnblockContactWithResult
                )
                SubSettingCategory.UPDATE -> UpdateSubSettings(
                    updateUiState = updateUiState,
                    onCheckForUpdates = onCheckForUpdates,
                    onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                    buildUnknownAppsSettingsIntent = buildUnknownAppsSettingsIntent,
                    onUnknownAppsSettingsReturned = onUnknownAppsSettingsReturned
                )
                SubSettingCategory.MISC -> MiscSubSettings(
                    themePreferences = themePreferences,
                    onUpdateThemePreferences = onUpdateThemePreferences,
                    onOpenStanzaDebug = onOpenStanzaDebug
                )
                SubSettingCategory.ABOUT -> AboutSubSettings(
                    updateUiState = updateUiState,
                    onCheckForUpdates = onCheckForUpdates
                )
            }
        }
    }

    if (showUnsavedFontDialog) {
        ClayAlertDialog(
            onDismissRequest = { showUnsavedFontDialog = false },
            title = { Text(strings.unsavedChangesTitle, fontWeight = FontWeight.Bold) },
            text = { Text(strings.unsavedChangesMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsavedFontDialog = false
                        fontHasUnsavedChanges = false
                        onBack()
                    }
                ) {
                    Text(strings.discardChangesBtn, color = DndRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnsavedFontDialog = false }) {
                    Text(strings.keepEditingBtn)
                }
            }
        )
    }
}

@Composable
fun SecurityEncryptionSubSettings(
    autoTrustOmemo: Boolean = true,
    ownOmemoFingerprint: String? = null,
    ownOmemoDeviceId: Int? = null,
    onToggleAutoTrustOmemo: (Boolean) -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val ownFingerprint = ownOmemoFingerprint
    val ownDeviceId = ownOmemoDeviceId

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 6.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = strings.omemoE2eeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.omemoE2eeDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.omemoIdentityCardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = java.lang.String.format(
                            strings.omemoDeviceIdFormat,
                            ownDeviceId?.toString() ?: strings.omemoActiveReadyLabel
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.omemoFingerprintLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val fpText = ownFingerprint?.chunked(8)?.joinToString(" ") ?: strings.omemoFingerprintActiveSession
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fpText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            ),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (!ownFingerprint.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("OMEMO Fingerprint", ownFingerprint)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, strings.omemoFingerprintCopiedToast, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.omemoCopyFingerprintBtn)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.omemoBtbvTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.omemoBtbvDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoTrustOmemo,
                        onCheckedChange = onToggleAutoTrustOmemo
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.omemoCompatibilityTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.omemoCompatibilityDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MiscSubSettings(
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences = com.ndregil.inchat.data.model.ThemePreferences(),
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit = {},
    onOpenStanzaDebug: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = {
                onUpdateThemePreferences(
                    themePreferences.copy(showRoomPresenceMessages = !themePreferences.showRoomPresenceMessages)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("item_message_presence"),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.messagePresenceTitle,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.messagePresenceDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = themePreferences.showRoomPresenceMessages,
                    onCheckedChange = { isChecked ->
                        onUpdateThemePreferences(
                            themePreferences.copy(showRoomPresenceMessages = isChecked)
                        )
                    },
                    modifier = Modifier.testTag("switch_message_presence")
                )
            }
        }

        Surface(
            onClick = onOpenStanzaDebug,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("item_stanza_debug"),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(strings.stanzaDebugTitle, fontWeight = FontWeight.Bold)
                    Text(strings.stanzaDebugSubtitle, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}


// ==========================================
// 1. PENGATURAN AKUN SUB-SETTING
// ==========================================
@Composable
fun AccountSubSettings(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    onUpdateAvatar: (Uri) -> Unit,
    onSwitchToAccountTab: () -> Unit,
    onConnect: (XmppAccount, String) -> Unit,
    onDisconnect: () -> Unit,
    backupStatus: String? = null,
    isBackupLoading: Boolean = false,
    onExportBackup: (Uri?, String) -> Unit = { _, _ -> },
    onImportBackup: (Uri, String) -> Unit = { _, _ -> },
    onClearBackupStatus: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onExitApp: () -> Unit = {},
    savedAccounts: List<XmppAccount> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    onSetAccountEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onReconnectAccount: (String) -> Unit = {},
    onEditAccount: (String) -> Unit = {},
    onCreateStory: (String) -> Unit = {},
    onSetStatus: (String) -> Unit = {},
    onEditProfile: (String) -> Unit = {},
    getAccountAvatar: (String) -> ByteArray? = { null },
    avatarRevision: Int = 0
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val focusedStatus = remember(currentAccount.jid, accountConnectionStatuses, connectionStatus) {
        val key = currentAccount.jid.trim().substringBefore("/").lowercase()
        if (key.isNotBlank()) accountConnectionStatuses[key] ?: connectionStatus else connectionStatus
    }
    val onlineAccountsCount = remember(savedAccounts, accountConnectionStatuses, currentAccount.jid, focusedStatus) {
        savedAccounts.count { acc ->
            val key = acc.jid.trim().substringBefore("/").lowercase()
            val st = accountConnectionStatuses[key]
                ?: if (acc.jid.equals(currentAccount.jid, ignoreCase = true)) focusedStatus else ConnectionStatus.DISCONNECTED
            st == ConnectionStatus.CONNECTED
        }
    }
    var accountToRemoveJid by rememberSaveable { mutableStateOf<String?>(null) }
    val accountToRemove = remember(accountToRemoveJid, savedAccounts) {
        accountToRemoveJid?.let { target ->
            savedAccounts.find { it.jid.equals(target, ignoreCase = true) }
        }
    }
    val accountMenuScope = rememberCoroutineScope()
    var backupPassphrase by rememberSaveable { mutableStateOf("") }
    var showBackupPassphrase by rememberSaveable { mutableStateOf(false) }
    var backupValidationError by rememberSaveable { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let {
            if (backupPassphrase.isBlank()) {
                backupValidationError = strings.backupPassphraseEmptyExportError
            } else {
                backupValidationError = null
                onExportBackup(it, backupPassphrase)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            if (backupPassphrase.isBlank()) {
                backupValidationError = strings.backupPassphraseEmptyImportError
            } else {
                backupValidationError = null
                onImportBackup(it, backupPassphrase)
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onUpdateAvatar(it) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            AccountConnectionCard(
                currentAccount = currentAccount,
                connectionStatus = focusedStatus,
                myAvatar = myAvatar,
                onManageAccountClick = onSwitchToAccountTab,
                onUpdateAvatarClick = {
                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )
        }

        // Saved Accounts (Multi-Account)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp)
                    .testTag("saved_accounts_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.savedAccountsHeader,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (savedAccounts.isNotEmpty()) {
                            Text(
                                text = if (savedAccounts.size > 1) {
                                    java.lang.String.format(strings.accountsOnlineSummaryFormat, onlineAccountsCount, savedAccounts.size)
                                } else {
                                    java.lang.String.format(strings.accountCountFormat, savedAccounts.size)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (onlineAccountsCount > 0 && savedAccounts.size > 1) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = strings.multiAccountSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    savedAccounts.forEach { acc ->
                        val isFocused = acc.jid.equals(currentAccount.jid, ignoreCase = true)
                        val accKey = acc.jid.trim().substringBefore("/").lowercase()
                        key(accKey.ifBlank { acc.jid }) {
                        val accStatus = if (!acc.isActive) {
                            ConnectionStatus.DISCONNECTED
                        } else {
                            accountConnectionStatuses[accKey]
                                ?: if (isFocused) focusedStatus else ConnectionStatus.DISCONNECTED
                        }
                        val accError = accountConnectionErrors[accKey]
                        val accAvatarBytes = remember(acc.jid, myAvatar, avatarRevision, isFocused) {
                            getAccountAvatar(acc.jid) ?: if (isFocused) myAvatar else null
                        }
                        val accBmp = remember(accAvatarBytes) {
                            if (accAvatarBytes != null && accAvatarBytes.isNotEmpty()) {
                                runCatching { BitmapFactory.decodeByteArray(accAvatarBytes, 0, accAvatarBytes.size)?.asImageBitmap() }.getOrNull()
                            } else null
                        }
                        val accPresence = if (accountPresences.containsKey(accKey)) {
                            accountPresences[accKey]
                        } else {
                            null
                        }
                        val accRawStatusMsg = if (accountStatusMessages.containsKey(accKey)) {
                            accountStatusMessages[accKey]
                        } else {
                            acc.statusMessage
                        }
                        val statusDisplay = resolveAccountStatusDisplay(
                            account = acc,
                            connectionStatus = accStatus,
                            connectionError = accError,
                            presence = accPresence,
                            rawStatusMessage = accRawStatusMsg,
                            strings = strings,
                            offlineColor = MaterialTheme.colorScheme.outline
                        )
                        val statusDotColor = statusDisplay.dotColor
                        val accStatusText = statusDisplay.label
                        val accStatusTextColor = statusDisplay.textColor

                        Surface(
                            onClick = { onSwitchAccount(acc.jid) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .testTag("settings_account_item_${acc.jid}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isFocused) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.secondaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (accBmp != null) {
                                            Image(
                                                bitmap = accBmp,
                                                contentDescription = acc.jid,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            val init = acc.nickname.ifBlank {
                                                acc.username.ifBlank { acc.jid.substringBefore("@") }
                                            }
                                            Text(
                                                text = init.take(2).uppercase(java.util.Locale.getDefault()),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isFocused) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.nickname.ifBlank { acc.username.ifBlank { acc.jid } },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = acc.jid,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = accStatusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accStatusTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    var lastToggleMs by remember(accKey) { mutableLongStateOf(0L) }
                                    Switch(
                                        checked = acc.isActive,
                                        onCheckedChange = { enabled ->
                                            val nowMs = android.os.SystemClock.elapsedRealtime()
                                            if (enabled != acc.isActive && nowMs - lastToggleMs > 350L) {
                                                lastToggleMs = nowMs
                                                onSetAccountEnabled(acc.jid, enabled)
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_switch_account_${acc.jid}")
                                    )
                                    var showAccountMenu by remember(acc.jid) { mutableStateOf(false) }
                                    val runAfterAccountMenuDismiss: (() -> Unit) -> Unit = { action ->
                                        showAccountMenu = false
                                        accountMenuScope.launch {
                                            delay(90L)
                                            action()
                                        }
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { showAccountMenu = true },
                                            modifier = Modifier.testTag("settings_account_menu_${acc.jid}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = strings.accountActionsDesc,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showAccountMenu,
                                            onDismissRequest = { showAccountMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(strings.createStoryAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.AddCircleOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    runAfterAccountMenuDismiss { onCreateStory(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("settings_create_story_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.setStatusAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.RadioButtonChecked,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    runAfterAccountMenuDismiss { onSetStatus(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("settings_set_status_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.editProfileVCardAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Badge,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    runAfterAccountMenuDismiss { onEditProfile(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("settings_edit_profile_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.editCredentialsAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                },
                                                onClick = {
                                                    runAfterAccountMenuDismiss { onEditAccount(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("settings_edit_account_${acc.jid}")
                                            )
                                            if (acc.isActive && (accStatus == ConnectionStatus.ERROR || accStatus == ConnectionStatus.DISCONNECTED)) {
                                                DropdownMenuItem(
                                                    text = { Text(strings.reconnectAccountAction) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.Refresh,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    onClick = {
                                                        runAfterAccountMenuDismiss { onReconnectAccount(acc.jid) }
                                                    },
                                                    modifier = Modifier.testTag("settings_reconnect_account_${acc.jid}")
                                                )
                                            }
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = strings.removeAccountAction,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    runAfterAccountMenuDismiss { accountToRemoveJid = acc.jid }
                                                },
                                                modifier = Modifier.testTag("settings_remove_account_${acc.jid}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    OutlinedButton(
                        onClick = onAddAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addAccountBtn, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Encrypted Backup & Restore (AES-256)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.backupHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = {
                            backupPassphrase = it
                            backupValidationError = null
                        },
                        label = { Text(strings.aesKeyLabel, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Key, null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(
                                onClick = { showBackupPassphrase = !showBackupPassphrase },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showBackupPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showBackupPassphrase) strings.hidePasswordDesc else strings.showPasswordDesc,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        visualTransformation = if (showBackupPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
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
                    backupStatus?.takeIf { it.isNotBlank() }?.let { statusText ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onClearBackupStatus,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (backupPassphrase.isBlank()) {
                                    backupValidationError = strings.backupPassphraseEmptyExportError
                                } else {
                                    backupValidationError = null
                                    exportBackupLauncher.launch("inchat_backup_${System.currentTimeMillis()}.enc")
                                }
                            },
                            enabled = !isBackupLoading,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdateAlt, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportBtn, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                if (backupPassphrase.isBlank()) {
                                    backupValidationError = strings.backupPassphraseEmptyImportError
                                } else {
                                    backupValidationError = null
                                    importBackupLauncher.launch("*/*")
                                }
                            },
                            enabled = !isBackupLoading,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Sync, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.importBtn, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }

    accountToRemove?.let { targetAcc ->
        ClayAlertDialog(
            onDismissRequest = { accountToRemoveJid = null },
            icon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(strings.removeAccountConfirmTitle) },
            text = {
                Text(java.lang.String.format(strings.removeAccountConfirmDesc, targetAcc.jid))
            },
            confirmButton = {
                Button(
                    onClick = {
                        val jid = targetAcc.jid
                        accountToRemoveJid = null
                        onRemoveAccount(jid)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.removeAccountAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToRemoveJid = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

// ==========================================
// 2. PENGATURAN TAMPILAN SUB-SETTING
// ==========================================
@Composable
fun DisplaySubSettings(
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToCustomTheme: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.NightsStay else Icons.Default.WbSunny,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.darkModeTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    if (isDarkMode) strings.darkModeOnDesc else strings.darkModeOffDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { onToggleDarkMode() },
                            modifier = Modifier.testTag("switch_dark_mode")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onNavigateToBookmarks() },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.manageBookmarksTitleItem, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(strings.manageBookmarksDescItem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onNavigateToCustomTheme() },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ColorLens, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.customThemeTitleItem, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(strings.customThemeDescItem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. PENGATURAN KONEKSI SUB-SETTING
// ==========================================
@Composable
fun ConnectionSubSettings(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    autoApproveSubscription: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onConnect: (XmppAccount, String) -> Unit,
    onDisconnect: () -> Unit,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val focusedStatus = remember(currentAccount.jid, accountConnectionStatuses, connectionStatus) {
        val key = currentAccount.jid.trim().substringBefore("/").lowercase()
        if (key.isNotBlank()) accountConnectionStatuses[key] ?: connectionStatus else connectionStatus
    }
    var showXepInfoDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.serverTlsConfigHeader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.hostServerLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (currentAccount.host.isNotBlank()) currentAccount.host else currentAccount.domain, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.xmppPortLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${currentAccount.port}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.tlsEncryptionLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (currentAccount.useTls) strings.startTlsDirect else strings.disabledLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (currentAccount.useTls) OnlineGreen else AwayAmber)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.connectionStatusLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = when (focusedStatus) {
                                ConnectionStatus.CONNECTED -> strings.statusConnected
                                ConnectionStatus.CONNECTING -> strings.statusConnecting
                                ConnectionStatus.AUTHENTICATING -> strings.authenticating
                                ConnectionStatus.ERROR -> strings.statusError
                                ConnectionStatus.DISCONNECTED -> strings.statusDisconnected
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (focusedStatus) {
                                ConnectionStatus.CONNECTED -> OnlineGreen
                                ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
                                else -> DndRed
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.autoApproveSubTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(strings.autoApproveSubDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = autoApproveSubscription,
                        onCheckedChange = onToggleAutoApprove,
                        modifier = Modifier.testTag("switch_auto_approve_subscription")
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp)
                    .clickable { showXepInfoDialog = true },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.xepStandardsInfoTitle, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("XEP-0048, XEP-0402, XEP-0166, XEP-0077, XEP-0153, XEP-0084, XEP-0184", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showXepInfoDialog) {
        ClayAlertDialog(
            onDismissRequest = { showXepInfoDialog = false },
            title = { Text(strings.xepSpecsDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.xepItemBookmarks)
                    Text(strings.xepItemReceipts)
                    Text(strings.xepItemJingle)
                    Text(strings.xepItemIbr)
                    Text(strings.xepItemAvatar)
                    Text(strings.xepItemMuc)
                }
            },
            confirmButton = {
                TextButton(onClick = { showXepInfoDialog = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

// ==========================================
// 5. TENTANG APLIKASI (ABOUT) SUB-SETTING
// ==========================================
@Composable
fun AboutSubSettings(
    updateUiState: com.ndregil.inchat.data.network.update.UpdateUiState = com.ndregil.inchat.data.network.update.UpdateUiState(),
    onCheckForUpdates: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val currentVersionName = remember(context) { AppBuildInfo.resolveVersionName(context) }
    val uriHandler = LocalUriHandler.current
    var showGplDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // App Logo (3D Clay tile)
        val isAboutDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Card(
            modifier = Modifier
                .size(80.dp)
                .claySurface(
                    shape = RoundedCornerShape(24.dp),
                    isDark = isAboutDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 10.dp,
                    borderWidth = 1.6.dp,
                    cornerRadius = 24.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                ),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = XmppDataR.drawable.ic_client_inchat),
                    contentDescription = strings.appLogoDesc,
                    modifier = Modifier.size(54.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.appName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = strings.aboutTagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
            Text(
                text = "${strings.versionPrefix} $currentVersionName",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onCheckForUpdates,
            enabled = !updateUiState.isChecking,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_about_check_updates")
        ) {
            if (updateUiState.isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.checkingForUpdatesText)
            } else {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.checkForUpdatesBtn)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Copyright © 2026 Ndregil",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )

        Spacer(modifier = Modifier.height(6.dp))

        TextButton(
            onClick = { showPrivacyDialog = true },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_about_privacy_policy")
        ) {
            Icon(
                imageVector = Icons.Default.PrivacyTip,
                contentDescription = strings.privacyPolicyLabel,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.privacyPolicyLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        TextButton(
            onClick = { showTermsDialog = true },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_about_terms_of_use")
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = strings.termsOfUseLabel,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.termsOfUseLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        TextButton(
            onClick = { showGplDialog = true },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_about_gpl_license")
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = strings.gplLicenseLabel,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.gplLicenseLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (showPrivacyDialog) {
        ClayAlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            modifier = Modifier.testTag("dialog_privacy_policy"),
            icon = {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.privacyPolicyLabel,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = strings.privacyPolicyContent,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.testTag("btn_close_privacy_policy")
                ) {
                    Text(strings.close)
                }
            }
        )
    }

    if (showTermsDialog) {
        ClayAlertDialog(
            onDismissRequest = { showTermsDialog = false },
            modifier = Modifier.testTag("dialog_terms_of_use"),
            icon = {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.termsOfUseLabel,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = strings.termsOfUseContent,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showTermsDialog = false },
                    modifier = Modifier.testTag("btn_close_terms_of_use")
                ) {
                    Text(strings.close)
                }
            }
        )
    }

    if (showGplDialog) {
        ClayAlertDialog(
            onDismissRequest = { showGplDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.gplLicenseLabel,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.gplLicenseDialogDesc,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showGplDialog = false
                        try {
                            uriHandler.openUri("https://www.gnu.org/licenses/gpl-3.0.html")
                        } catch (_: Exception) {}
                    }
                ) {
                    Text(strings.viewFullLicenseBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGplDialog = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

// ==========================================
// COMMON SHARED COMPONENTS
// ==========================================
@Composable
private fun SignOutConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    SessionActionConfirmDialog(
        icon = Icons.AutoMirrored.Filled.Logout,
        iconTint = AwayAmber,
        title = strings.confirmSignOutTitle,
        message = message,
        confirmText = strings.logout,
        confirmContainerColor = AwayAmber,
        confirmContentColor = Color.White,
        cancelText = strings.cancel,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun ExitAppConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    SessionActionConfirmDialog(
        icon = Icons.Default.PowerSettingsNew,
        iconTint = DndRed,
        title = strings.confirmExitTitle,
        message = message,
        confirmText = strings.confirmExitBtn,
        confirmContainerColor = DndRed,
        cancelText = strings.cancel,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun SessionActionConfirmDialog(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    confirmText: String,
    confirmContainerColor: Color,
    confirmContentColor: Color = Color.Unspecified,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ClayAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(32.dp)) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (confirmContentColor != Color.Unspecified) {
                    ButtonDefaults.buttonColors(
                        containerColor = confirmContainerColor,
                        contentColor = confirmContentColor
                    )
                } else {
                    ButtonDefaults.buttonColors(containerColor = confirmContainerColor)
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(cancelText)
            }
        }
    )
}
@Composable
fun AccountConnectionCard(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    onManageAccountClick: () -> Unit,
    onUpdateAvatarClick: () -> Unit = {},
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
    val statusDisplay = resolveAccountStatusDisplay(
        account = currentAccount,
        connectionStatus = connectionStatus,
        connectionError = null,
        presence = if (accountPresences.containsKey(currentKey)) accountPresences[currentKey] else null,
        rawStatusMessage = if (accountStatusMessages.containsKey(currentKey)) accountStatusMessages[currentKey] else currentAccount.statusMessage,
        strings = strings,
        offlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val statusGlow = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> statusDisplay.dotColor
        ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
        ConnectionStatus.ERROR -> DndRed
        ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(
                cornerRadius = 20.dp,
                elevation = 7.dp,
                accentGlow = statusGlow
            )
            .clickable { onManageAccountClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar with edit badge
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onUpdateAvatarClick() }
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clayOrb(
                            shape = CircleShape,
                            ringColor = statusGlow,
                            isDark = isDark,
                            elevation = 4.dp
                        )
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (decodedBitmap != null) {
                        Image(
                            bitmap = decodedBitmap.asImageBitmap(),
                            contentDescription = strings.profilePhotoDesc,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = strings.changePhoto,
                            modifier = Modifier.size(10.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (currentAccount.jid.isNotBlank()) currentAccount.jid else strings.noActiveAccount,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(8.dp),
                        shape = CircleShape,
                        color = statusDisplay.dotColor
                    ) {}
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusDisplay.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (connectionStatus == ConnectionStatus.CONNECTED) statusDisplay.textColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
