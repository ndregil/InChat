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

private fun Context.findActivity(): Activity? {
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
                    }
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
                        val accStatus = accountConnectionStatuses[accKey]
                            ?: if (isFocused) focusedStatus else ConnectionStatus.DISCONNECTED
                        val accError = accountConnectionErrors[accKey]
                        val accAvatarBytes = remember(acc.jid, myAvatar, avatarRevision, isFocused) {
                            getAccountAvatar(acc.jid) ?: if (isFocused) myAvatar else null
                        }
                        val accBmp = remember(accAvatarBytes) {
                            if (accAvatarBytes != null && accAvatarBytes.isNotEmpty()) {
                                runCatching { BitmapFactory.decodeByteArray(accAvatarBytes, 0, accAvatarBytes.size)?.asImageBitmap() }.getOrNull()
                            } else null
                        }
                        val statusDotColor = when {
                            !acc.isActive -> MaterialTheme.colorScheme.outline
                            accStatus == ConnectionStatus.CONNECTED -> OnlineGreen
                            accStatus == ConnectionStatus.CONNECTING || accStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
                            accStatus == ConnectionStatus.ERROR -> DndRed
                            else -> MaterialTheme.colorScheme.outline
                        }
                        val accStatusText = when {
                            !acc.isActive -> strings.accountDisabledDesc
                            accStatus == ConnectionStatus.CONNECTED -> strings.statusConnected
                            accStatus == ConnectionStatus.CONNECTING -> strings.statusConnecting
                            accStatus == ConnectionStatus.AUTHENTICATING -> strings.authenticating
                            accStatus == ConnectionStatus.ERROR -> accError?.takeIf { it.isNotBlank() } ?: strings.statusError
                            else -> strings.statusDisconnected
                        }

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
                                        color = if (accStatus == ConnectionStatus.ERROR && acc.isActive) DndRed else statusDotColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = acc.isActive,
                                        onCheckedChange = { enabled -> onSetAccountEnabled(acc.jid, enabled) },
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
// 6. PENGATURAN PEMBARUAN (APP UPDATES)
// ==========================================
@Composable
fun UpdateSubSettings(
    updateUiState: com.ndregil.inchat.data.network.update.UpdateUiState,
    onCheckForUpdates: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    buildUnknownAppsSettingsIntent: () -> Intent,
    onUnknownAppsSettingsReturned: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var canInstallUnknownApps by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallUnknownApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.packageManager.canRequestPackageInstalls()
                } else {
                    true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val unknownAppsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        canInstallUnknownApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
        onUnknownAppsSettingsReturned()
    }

    val lastCheckedText = remember(updateUiState.lastCheckedTimestampMs, strings.neverCheckedText) {
        if (updateUiState.lastCheckedTimestampMs <= 0L) {
            strings.neverCheckedText
        } else {
            java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(updateUiState.lastCheckedTimestampMs))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Version & Manual Update Check Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = strings.settingsUpdateTitle,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.settingsUpdateTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val installedVersion = AppBuildInfo.resolveVersionName(context)
                            Text(
                                text = "${strings.currentVersionLabel}: v${
                                    com.ndregil.inchat.data.network.update.AppVersionComparator.stripLeadingV(installedVersion)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.lastCheckedLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = lastCheckedText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Status Banner
                    val availableRelease = updateUiState.availableRelease
                    when {
                        updateUiState.isChecking -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.checkingForUpdatesText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        availableRelease != null -> {
                            val remoteVer = com.ndregil.inchat.data.network.update.AppVersionComparator
                                .stripLeadingV(availableRelease.tagName)
                            Surface(
                                onClick = onOpenUpdateDialog,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_update_available_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NewReleases,
                                        contentDescription = strings.updateAvailableTitle,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.updateAvailableTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "${strings.latestVersionLabel}: v$remoteVer",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = strings.updateNowBtn,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        updateUiState.errorMessage != null -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${strings.updateFailedPrefix} ${updateUiState.errorMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                        updateUiState.isUpToDate && updateUiState.hasCheckedOnce -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("banner_app_up_to_date")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = OnlineGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.appUpToDateText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onCheckForUpdates,
                        enabled = !updateUiState.isChecking && !updateUiState.isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_check_for_updates")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.checkForUpdatesBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Daily WorkManager Auto-Check Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.autoCheckUpdatesTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.autoCheckUpdatesDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = updateUiState.autoCheckEnabled,
                        onCheckedChange = onToggleAutoCheckUpdates,
                        modifier = Modifier.testTag("switch_auto_check_updates")
                    )
                }
            }
        }

        // Install Unknown Apps Permission Card (Android 8.0+)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        accentGlow = if (canInstallUnknownApps) OnlineGreen else MaterialTheme.colorScheme.tertiary
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = strings.installUnknownAppsTitle,
                            tint = if (canInstallUnknownApps) OnlineGreen else MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.installUnknownAppsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.installUnknownAppsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (canInstallUnknownApps)
                                MaterialTheme.colorScheme.secondaryContainer
                            else
                                MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = if (canInstallUnknownApps) strings.installPermGrantedBadge else strings.installPermRequiredBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = if (canInstallUnknownApps)
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                else
                                    MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        if (!canInstallUnknownApps) {
                            FilledTonalButton(
                                onClick = {
                                    try {
                                        unknownAppsLauncher.launch(buildUnknownAppsSettingsIntent())
                                    } catch (_: Exception) {
                                        try {
                                            context.startActivity(buildUnknownAppsSettingsIntent().apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            })
                                        } catch (_: Exception) {
                                            Toast.makeText(context, strings.openSettingsFailedToast, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_settings_unknown_apps")
                            ) {
                                Text(strings.openInstallSettingsBtn)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 4. PENGATURAN NOTIFIKASI SUB-SETTING
// ==========================================
@Composable
fun NotificationSubSettings() {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    }
    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(powerManager.isIgnoringBatteryOptimizations(context.packageName))
    }

    val isAllMessagesPushEnabled by FcmPushManager.isPushEnabled.collectAsStateWithLifecycle()
    val isMucMentionOnly by FcmPushManager.isMucMentionOnly.collectAsStateWithLifecycle()
    val isFeedNotifEnabled by FcmPushManager.isFeedNotifEnabled.collectAsStateWithLifecycle()
    val isFeedCommentsNotifEnabled by FcmPushManager.isFeedCommentsNotifEnabled.collectAsStateWithLifecycle()
    val isFeedLikesNotifEnabled by FcmPushManager.isFeedLikesNotifEnabled.collectAsStateWithLifecycle()

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    DisposableEffect(lifecycleOwner, powerManager, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isIgnoringBatteryOptimizations =
                    powerManager.isIgnoringBatteryOptimizations(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotificationPermission = ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
    }

    // Notification Sound & Vibration States (persisted via FcmPushManager)
    LaunchedEffect(context) {
        FcmPushManager.ensureInitialized(context)
    }
    val privateSound by FcmPushManager.privateSound.collectAsStateWithLifecycle()
    val mucSound by FcmPushManager.mucSound.collectAsStateWithLifecycle()
    val vibrationEnabled by FcmPushManager.isVibrationEnabled.collectAsStateWithLifecycle()
    var soundPreviewToast by remember { mutableStateOf<String?>(null) }
    var testNotifFeedback by remember { mutableStateOf<String?>(null) }
    var testNotifIsError by remember { mutableStateOf(false) }

    val soundOptions = listOf("Default", "Whistle", "Pop", "Ping", "Chime", "Silent")
    val mucSoundOptions = listOf("Default", "Group Beep", "Chime", "Bubble", "Silent")

    fun localizedSoundName(key: String): String = when (key) {
        "Default" -> strings.soundDefault
        "Whistle" -> strings.soundWhistle
        "Pop" -> strings.soundPop
        "Ping" -> strings.soundPing
        "Chime" -> strings.soundChime
        "Silent" -> strings.soundSilent
        "Group Beep" -> strings.soundGroupBeep
        "Bubble" -> strings.soundBubble
        else -> key
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Master Notification, MUC Mode & Push Service Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        accentGlow = if (isAllMessagesPushEnabled) MaterialTheme.colorScheme.primary else null
                    )
                    .testTag("card_notification_all_messages"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isAllMessagesPushEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (isAllMessagesPushEnabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.notifAllMessagesTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAllMessagesPushEnabled) strings.notifAllMessagesOn else strings.notifAllMessagesOff,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isAllMessagesPushEnabled) OnlineGreen else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isAllMessagesPushEnabled,
                            onCheckedChange = { FcmPushManager.setPushEnabled(context, it) },
                            modifier = Modifier.testTag("switch_all_messages_notification")
                        )
                    }

                    Text(
                        text = strings.notifAllMessagesDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )

                    // Android 13+ Permission Warning if not granted
                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.notifPermMissingTitle,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = strings.notifPermMissingDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_grant_notification_permission"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text(strings.allowAction, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // MUC Mention Only Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.notifMucGroupTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isMucMentionOnly) strings.notifMucMentionOnly else strings.notifMucAllMessages,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isMucMentionOnly,
                            onCheckedChange = { FcmPushManager.setMucNotificationMode(context, it) },
                            modifier = Modifier.testTag("switch_muc_mention_only")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Compact FCM Push Background Delivery Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_fcm_push_settings"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = strings.pushServiceHeader,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isAllMessagesPushEnabled) {
                                            OnlineGreen.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isAllMessagesPushEnabled) strings.notifChannelActiveLabel else strings.notifChannelPausedLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAllMessagesPushEnabled) OnlineGreen else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.fcmPushTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.fcmPushDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isAllMessagesPushEnabled,
                                onCheckedChange = { FcmPushManager.setPushEnabled(context, it) },
                                modifier = Modifier.testTag("switch_fcm_push")
                            )
                        }
                    }
                }
            }
        }

        // 2. Feed Notification Settings Card
        item {
            val isFeedEffectiveActive = isAllMessagesPushEnabled && isFeedNotifEnabled
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        accentGlow = if (isFeedEffectiveActive) MaterialTheme.colorScheme.secondary else null
                    )
                    .testTag("card_feed_notification_settings"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isFeedEffectiveActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DynamicFeed,
                                        contentDescription = null,
                                        tint = if (isFeedEffectiveActive) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.feedNotifSettingsTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isFeedEffectiveActive) strings.feedNotifEnabledStatus else strings.feedNotifDisabledStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isFeedEffectiveActive) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isFeedNotifEnabled,
                            onCheckedChange = { FcmPushManager.setFeedNotifEnabled(context, it) },
                            modifier = Modifier.testTag("switch_feed_notifications")
                        )
                    }

                    Text(
                        text = strings.feedNotifSettingsDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )

                    if (!isAllMessagesPushEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.feedNotifGlobalOffHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isFeedNotifEnabled) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Spacer(modifier = Modifier.height(10.dp))

                            // Feed Comments & Replies Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.feedNotifCommentsTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = strings.feedNotifCommentsDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = isFeedCommentsNotifEnabled,
                                    onCheckedChange = { FcmPushManager.setFeedCommentsNotifEnabled(context, it) },
                                    enabled = isAllMessagesPushEnabled,
                                    modifier = Modifier.testTag("switch_feed_comments_notification")
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )

                            // Feed Post & Comment Likes Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.feedNotifLikesTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = strings.feedNotifLikesDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = isFeedLikesNotifEnabled,
                                    onCheckedChange = { FcmPushManager.setFeedLikesNotifEnabled(context, it) },
                                    enabled = isAllMessagesPushEnabled,
                                    modifier = Modifier.testTag("switch_feed_likes_notification")
                                )
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                FcmPushManager.ensureInitialized(context)
                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    putExtra(Settings.EXTRA_CHANNEL_ID, FcmPushManager.CHANNEL_FEED)
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                        )
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("btn_feed_system_channel"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.feedNotifSystemChannelBtn,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Test Notification Quick Actions Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp)
                    .testTag("card_test_notifications"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NotificationAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.testNotifHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                FcmPushManager.ensureInitialized(context)
                                when {
                                    !isAllMessagesPushEnabled -> {
                                        testNotifFeedback = strings.testNotifPushDisabledToast
                                        testNotifIsError = true
                                    }
                                    !FcmPushManager.canPostNotifications(context) -> {
                                        testNotifFeedback = strings.testNotifPermDeniedToast
                                        testNotifIsError = true
                                    }
                                    else -> {
                                        val testPayload = PushMessagePayload(
                                            roomJid = "general@conference.xmpp.today",
                                            senderNickname = "Budi (MUC)",
                                            body = strings.testNotifMucSampleBody,
                                            isWhisper = false,
                                            isDirect = false,
                                            roomTitle = strings.testNotifMucSampleTitle
                                        )
                                        val posted = FcmPushManager.showSystemNotification(context, testPayload, bypassDedup = true)
                                        testNotifFeedback = if (posted) strings.testNotifMucToast else strings.testNotifFailedToast
                                        testNotifIsError = !posted
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_test_notification_muc"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.testNotifMucBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                FcmPushManager.ensureInitialized(context)
                                when {
                                    !isAllMessagesPushEnabled -> {
                                        testNotifFeedback = strings.testNotifPushDisabledToast
                                        testNotifIsError = true
                                    }
                                    !FcmPushManager.canPostNotifications(context) -> {
                                        testNotifFeedback = strings.testNotifPermDeniedToast
                                        testNotifIsError = true
                                    }
                                    else -> {
                                        val testPayload = PushMessagePayload(
                                            roomJid = "alice@xmpp.today",
                                            senderNickname = "Alice W.",
                                            body = strings.testNotifDirectSampleBody,
                                            isWhisper = false,
                                            isDirect = true,
                                            roomTitle = "Alice Wonderland"
                                        )
                                        val posted = FcmPushManager.showSystemNotification(context, testPayload, bypassDedup = true)
                                        testNotifFeedback = if (posted) strings.testNotifDirectToast else strings.testNotifFailedToast
                                        testNotifIsError = !posted
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_test_notification_direct"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.testNotifDirectBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                FcmPushManager.ensureInitialized(context)
                                when {
                                    !isAllMessagesPushEnabled -> {
                                        testNotifFeedback = strings.testNotifPushDisabledToast
                                        testNotifIsError = true
                                    }
                                    !FcmPushManager.canPostNotifications(context) -> {
                                        testNotifFeedback = strings.testNotifPermDeniedToast
                                        testNotifIsError = true
                                    }
                                    else -> {
                                        val testPayload = PushMessagePayload(
                                            roomJid = "general@conference.xmpp.today",
                                            senderNickname = "Charlie",
                                            body = strings.testNotifWhisperSampleBody,
                                            isWhisper = true,
                                            isDirect = false,
                                            roomTitle = strings.testNotifMucSampleTitle
                                        )
                                        val posted = FcmPushManager.showSystemNotification(context, testPayload, bypassDedup = true)
                                        testNotifFeedback = if (posted) strings.testNotifWhisperToast else strings.testNotifFailedToast
                                        testNotifIsError = !posted
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_test_notification_whisper"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.testNotifWhisperBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                FcmPushManager.ensureInitialized(context)
                                when {
                                    !isAllMessagesPushEnabled -> {
                                        testNotifFeedback = strings.testNotifPushDisabledToast
                                        testNotifIsError = true
                                    }
                                    !FcmPushManager.canPostNotifications(context) -> {
                                        testNotifFeedback = strings.testNotifPermDeniedToast
                                        testNotifIsError = true
                                    }
                                    !FcmPushManager.shouldNotifyFeed(FeedNotificationType.COMMENT) -> {
                                        testNotifFeedback = strings.testNotifFeedBlockedToast
                                        testNotifIsError = true
                                    }
                                    else -> {
                                        val posted = FcmPushManager.showFeedNotification(
                                            context = context,
                                            eventKey = "test_feed_preview",
                                            messageId = "test_feed_${System.currentTimeMillis()}",
                                            senderJid = "test@inchat.app",
                                            senderName = strings.feedMenuTitle,
                                            bodyText = strings.testNotifFeedSampleBody,
                                            openComments = true,
                                            feedType = FeedNotificationType.COMMENT,
                                            bypassDedup = true
                                        )
                                        testNotifFeedback = if (posted) strings.testNotifFeedToast else strings.testNotifFailedToast
                                        testNotifIsError = !posted
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_test_notification_feed"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DynamicFeed,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.testNotifFeedBtn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    testNotifFeedback?.let { feedback ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (testNotifIsError) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (testNotifIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (testNotifIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = feedback,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (testNotifIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Notification Sound & Vibration Settings Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp)
                    .testTag("card_notification_sound_vibration"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.notifSoundVibrationHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = strings.notifSoundVibrationDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                    )

                    // Vibration Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.vibrateOnIncomingTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.vibrateOnIncomingDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = vibrationEnabled,
                            onCheckedChange = { FcmPushManager.setVibrationEnabled(context, it) },
                            modifier = Modifier.testTag("switch_notification_vibration")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Private Message Sound Selector
                    Text(
                        text = strings.privateSoundLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("private_sound_selector")
                    ) {
                        items(soundOptions.size) { idx ->
                            val sound = soundOptions[idx]
                            val soundLabel = localizedSoundName(sound)
                            val isSelected = privateSound == sound
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    FcmPushManager.setPrivateSound(context, sound)
                                    soundPreviewToast = "${strings.privateSoundSetToastPrefix} $soundLabel"
                                },
                                label = { Text(soundLabel, fontSize = 12.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                modifier = Modifier.testTag("private_sound_${sound.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // MUC Message Sound Selector
                    Text(
                        text = strings.mucSoundLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("muc_sound_selector")
                    ) {
                        items(mucSoundOptions.size) { idx ->
                            val sound = mucSoundOptions[idx]
                            val soundLabel = localizedSoundName(sound)
                            val isSelected = mucSound == sound
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    FcmPushManager.setMucSound(context, sound)
                                    soundPreviewToast = "${strings.mucSoundSetToastPrefix} $soundLabel"
                                },
                                label = { Text(soundLabel, fontSize = 12.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                modifier = Modifier.testTag("muc_sound_${sound.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    soundPreviewToast?.let { toast ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = toast,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Battery Optimization & Anti-Kill Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        accentGlow = if (!isIgnoringBatteryOptimizations) MaterialTheme.colorScheme.error else null
                    )
                    .testTag("card_battery_anti_kill"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.batteryAntiKillHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = strings.batteryAntiKillDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                    )

                    // Battery Optimization Status & Action
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isIgnoringBatteryOptimizations) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        },
                        border = if (!isIgnoringBatteryOptimizations) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                        } else {
                            null
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isIgnoringBatteryOptimizations) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (isIgnoringBatteryOptimizations) OnlineGreen else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isIgnoringBatteryOptimizations) strings.batteryOptSafeTitle else strings.batteryOptRestrictedTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIgnoringBatteryOptimizations) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = if (isIgnoringBatteryOptimizations) strings.batteryOptSafeDesc else strings.batteryOptRestrictedDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!isIgnoringBatteryOptimizations) {
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = {
                                        try {
                                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            try {
                                                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                context.startActivity(intent)
                                            } catch (_: Exception) {}
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text(strings.fixAction, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = strings.antiKillManualHeader,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    AntiKillMethodRow(
                        title = strings.foregroundServiceTitle,
                        description = strings.foregroundServiceDesc,
                        onStart = { XmppForegroundService.startService(context) },
                        onStop = { XmppForegroundService.stopService(context) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    AntiKillMethodRow(
                        title = strings.workManagerTitle,
                        description = strings.workManagerDesc,
                        onStart = { com.ndregil.inchat.data.network.fcm.XmppKeepAliveWorker.enqueue(context) },
                        onStop = { com.ndregil.inchat.data.network.fcm.XmppKeepAliveWorker.stop(context) },
                        primaryColor = MaterialTheme.colorScheme.secondaryContainer,
                        onPrimaryColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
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
fun AntiKillMethodRow(
    title: String,
    description: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    primaryColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primaryContainer,
    onPrimaryColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onStart,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).background(primaryColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = strings.startAction, tint = onPrimaryColor, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = strings.stopAction, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AccountConnectionCard(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    onManageAccountClick: () -> Unit,
    onUpdateAvatarClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val statusGlow = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> OnlineGreen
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
                        color = when (connectionStatus) {
                            ConnectionStatus.CONNECTED -> OnlineGreen
                            ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
                            ConnectionStatus.ERROR -> DndRed
                            ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {}
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (connectionStatus) {
                            ConnectionStatus.CONNECTED -> strings.statusConnected
                            ConnectionStatus.CONNECTING -> strings.statusConnecting
                            ConnectionStatus.AUTHENTICATING -> strings.authenticating
                            ConnectionStatus.ERROR -> strings.statusError
                            ConnectionStatus.DISCONNECTED -> strings.statusDisconnected
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

// ==========================================
// 2.5 PENGATURAN PENERJEMAH PESAN SUB-SETTING
// ==========================================
@Composable
fun TranslationSubSettings(
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences,
    onUpdateTranslationPreferences: (com.ndregil.inchat.data.model.TranslationPreferences) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    val supportedLangs = com.ndregil.inchat.data.network.TranslationService.SUPPORTED_LANGUAGES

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
                    // Main Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.autoTranslateTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    if (translationPreferences.isAutoTranslateEnabled) strings.autoTranslateOnDesc else strings.autoTranslateOffDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = translationPreferences.isAutoTranslateEnabled,
                            onCheckedChange = { enabled ->
                                val needIncomingScope = enabled &&
                                    !translationPreferences.translateRooms &&
                                    !translationPreferences.translateContacts
                                onUpdateTranslationPreferences(
                                    translationPreferences.copy(
                                        isAutoTranslateEnabled = enabled,
                                        translateRooms = if (needIncomingScope) true else translationPreferences.translateRooms,
                                        translateContacts = if (needIncomingScope) true else translationPreferences.translateContacts
                                    )
                                )
                            },
                            modifier = Modifier.testTag("switch_auto_translate")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    // Target Language Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showLanguagePicker = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.targetLanguageTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                val currentLangName = com.ndregil.inchat.data.network.TranslationService.getLanguageName(translationPreferences.targetLanguageCode)
                                Text(
                                    "${strings.translateToPrefix} $currentLangName (${translationPreferences.targetLanguageCode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.translationScopeHeader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateRoomsTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateRoomsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateRooms,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateRooms = enabled))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateContactsTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateContactsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateContacts,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateContacts = enabled))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateOutgoingTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateOutgoingDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateOutgoing,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateOutgoing = enabled))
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
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 5.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.translationInfoNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showLanguagePicker) {
        var langQuery by rememberSaveable { mutableStateOf("") }
        val filteredLangs = remember(langQuery, supportedLangs) {
            val q = langQuery.trim()
            if (q.isEmpty()) supportedLangs
            else supportedLangs.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.nativeName.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true)
            }
        }
        val customCodeCandidate = remember(langQuery) {
            val trimmed = langQuery.trim().lowercase()
            if (trimmed.matches(Regex("^[a-z]{2,5}(-[a-z]{2,4})?$")) &&
                supportedLangs.none { it.code.equals(trimmed, ignoreCase = true) }
            ) trimmed else null
        }

        ClayAlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text(strings.pickTargetLanguageTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    OutlinedTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        singleLine = true,
                        placeholder = { Text("${strings.searchAction} (id, en, ar, ja...)", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("translation_lang_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredLangs.size) { idx ->
                            val lang = filteredLangs[idx]
                            val isSelected = lang.code.equals(translationPreferences.targetLanguageCode, ignoreCase = true)
                            Surface(
                                onClick = {
                                    onUpdateTranslationPreferences(translationPreferences.copy(targetLanguageCode = lang.code))
                                    showLanguagePicker = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(lang.displayName, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                                        Text("${lang.nativeName} (${lang.code})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (customCodeCandidate != null) {
                            item {
                                Surface(
                                    onClick = {
                                        onUpdateTranslationPreferences(translationPreferences.copy(targetLanguageCode = customCodeCandidate))
                                        showLanguagePicker = false
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ISO: ${customCodeCandidate.uppercase()}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSettings(
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences,
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit,
    onUnsavedChangesChanged: (Boolean) -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current

    var draftMessageSize by rememberSaveable { mutableFloatStateOf(themePreferences.messageFontSizeSp) }
    var draftAppSize by rememberSaveable { mutableFloatStateOf(themePreferences.appFontSizeSp) }
    var draftContactSize by rememberSaveable { mutableFloatStateOf(themePreferences.contactFontSizeSp) }
    var draftFontFamily by rememberSaveable { mutableStateOf(themePreferences.fontFamily) }
    var justSaved by rememberSaveable { mutableStateOf(false) }

    val hasChanges = draftMessageSize != themePreferences.messageFontSizeSp ||
        draftAppSize != themePreferences.appFontSizeSp ||
        draftContactSize != themePreferences.contactFontSizeSp ||
        draftFontFamily != themePreferences.fontFamily

    LaunchedEffect(hasChanges) {
        onUnsavedChangesChanged(hasChanges)
    }
    DisposableEffect(Unit) {
        onDispose { onUnsavedChangesChanged(false) }
    }

    val previewFamily = remember(draftFontFamily) { resolveAppFontFamily(draftFontFamily) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.settingsFontTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasChanges) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = strings.unsavedBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.fontSettingsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                AnimatedVisibility(visible = justSaved && !hasChanges) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.fontSettingsSavedBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Live Preview Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.livePreviewHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        // Preview Kontak
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "IN",
                                    fontFamily = previewFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column {
                                Text(
                                    text = strings.previewContactName,
                                    fontFamily = previewFamily,
                                    fontSize = draftContactSize.sp,
                                    lineHeight = (draftContactSize * 1.3f).sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.previewAppText,
                                    fontFamily = previewFamily,
                                    fontSize = draftAppSize.sp,
                                    lineHeight = (draftAppSize * 1.3f).sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Preview Bubble Pesan
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.previewMessagePrefix} ${draftMessageSize.toInt()}sp.",
                                fontFamily = previewFamily,
                                fontSize = draftMessageSize.sp,
                                lineHeight = (draftMessageSize * 1.4f).sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Font Family Selection
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.fontFamilyHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            APP_FONT_OPTIONS.forEach { option ->
                                val selected = draftFontFamily == option.key
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        draftFontFamily = option.key
                                        justSaved = false
                                    },
                                    modifier = Modifier.testTag("chip_font_${option.key}"),
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = {
                                        Text(
                                            text = option.label,
                                            fontFamily = option.fontFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Font Size Sliders
            item {
                FontSizeSlider(
                    label = strings.messageFontSizeLabel,
                    description = strings.messageFontSizeDesc,
                    value = draftMessageSize,
                    testTag = "slider_message_font",
                    onValueChange = {
                        draftMessageSize = it
                        justSaved = false
                    }
                )
            }
            item {
                FontSizeSlider(
                    label = strings.appFontSizeLabel,
                    description = strings.appFontSizeDesc,
                    value = draftAppSize,
                    testTag = "slider_app_font",
                    onValueChange = {
                        draftAppSize = it
                        justSaved = false
                    }
                )
            }
            item {
                FontSizeSlider(
                    label = strings.contactFontSizeLabel,
                    description = strings.contactFontSizeDesc,
                    value = draftContactSize,
                    testTag = "slider_contact_font",
                    onValueChange = {
                        draftContactSize = it
                        justSaved = false
                    }
                )
            }
        }

        // Bottom Pinned Save / Reset Bar
        Surface(
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        draftMessageSize = 14f
                        draftAppSize = 14f
                        draftContactSize = 14f
                        draftFontFamily = "default"
                        onUpdateThemePreferences(
                            themePreferences.copy(
                                messageFontSizeSp = 14f,
                                appFontSizeSp = 14f,
                                contactFontSizeSp = 14f,
                                fontFamily = "default"
                            )
                        )
                        justSaved = true
                        Toast.makeText(context, strings.fontResetToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_reset_font")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.resetBtn)
                }

                Button(
                    onClick = {
                        onUpdateThemePreferences(
                            themePreferences.copy(
                                messageFontSizeSp = draftMessageSize,
                                appFontSizeSp = draftAppSize,
                                contactFontSizeSp = draftContactSize,
                                fontFamily = draftFontFamily
                            )
                        )
                        justSaved = true
                        Toast.makeText(context, strings.fontSavedToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_font")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasChanges) strings.save else strings.saveSettingsBtn)
                }
            }
        }
    }
}

@Composable
fun FontSizeSlider(
    label: String,
    description: String = "",
    value: Float,
    testTag: String = "",
    onValueChange: (Float) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${value.toInt()}sp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Slider(
                value = value,
                onValueChange = { raw -> onValueChange(raw.roundToInt().toFloat().coerceIn(10f, 24f)) },
                valueRange = 10f..24f,
                steps = 13,
                modifier = if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10sp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(strings.fontSizeDefaultLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("24sp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LanguageSubSettings(
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences,
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val currentCode = themePreferences.appLanguage

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.selectLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.languageActiveHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.settingsLanguageTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }

        items(com.ndregil.inchat.ui.i18n.SUPPORTED_APP_LANGUAGES.size) { index ->
            val lang = com.ndregil.inchat.ui.i18n.SUPPORTED_APP_LANGUAGES[index]
            val isSelected = currentCode.equals(lang.code, ignoreCase = true)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        elevation = if (isSelected) 7.dp else 4.dp,
                        accentGlow = if (isSelected) MaterialTheme.colorScheme.primary else null,
                        isSelected = isSelected
                    )
                    .clickable {
                        onUpdateThemePreferences(themePreferences.copy(appLanguage = lang.code))
                    }
                    .testTag("language_option_${lang.code}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lang.flagEmoji,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (lang.code == "system") {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = strings.followSystemLanguage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (lang.displayName != lang.nativeName) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = lang.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (lang.code == "system") {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.followSystemLanguageDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = {
                            onUpdateThemePreferences(themePreferences.copy(appLanguage = lang.code))
                        },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun InChatAccountSubSettings(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    googleAdminState: GoogleAdminState,
    openReportCount: Int,
    bannedUserCount: Int,
    jelajahAdmins: List<JelajahAdminEntry> = emptyList(),
    onGoogleAdminSignedIn: () -> Unit,
    onVerifyGoogleAdminSignIn: suspend (String) -> Result<Unit> = { Result.failure(Exception(it)) },
    onGoogleAdminSignOut: () -> Unit,
    onAddJelajahAdmin: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(Exception("Unavailable")) },
    onRemoveJelajahAdmin: suspend (String) -> Result<Unit> = { _ -> Result.failure(Exception("Unavailable")) }
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var newAdminEmail by rememberSaveable { mutableStateOf("") }
    var newAdminName by rememberSaveable { mutableStateOf("") }
    var isSubmittingAdmin by remember { mutableStateOf(false) }
    var manageAdminError by remember { mutableStateOf<String?>(null) }
    var manageAdminSuccess by remember { mutableStateOf<String?>(null) }
    var pendingRemoveAdminId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingRemoveAdmin = remember(pendingRemoveAdminId, jelajahAdmins) {
        pendingRemoveAdminId?.let { id -> jelajahAdmins.find { it.id == id } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.inchatAccountHeaderTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.inchatAccountHeaderDesc,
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!googleAdminState.isSignedIn || !googleAdminState.isAdmin) {
                        if (googleAdminState.isCheckingAdminRole && !isSigningIn) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = strings.inchatAccountVerifyingAdmin,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val act = activity
                                if (act == null) {
                                    signInError = strings.inchatAccountErrNoActivity
                                    return@Button
                                }
                                isSigningIn = true
                                signInError = null
                                coroutineScope.launch {
                                    GoogleAdminAuthHelper.signInWithGoogle(
                                        activity = act,
                                        onSuccess = {
                                            coroutineScope.launch {
                                                val verifyRes = onVerifyGoogleAdminSignIn(strings.inchatAccountNotAdminWarning)
                                                isSigningIn = false
                                                if (verifyRes.isSuccess) {
                                                    Toast.makeText(
                                                        context,
                                                        strings.inchatAccountSignInSuccessToast,
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    signInError = verifyRes.exceptionOrNull()?.message
                                                        ?: strings.inchatAccountNotAdminWarning
                                                }
                                            }
                                        },
                                        onCancelled = {
                                            isSigningIn = false
                                            signInError = strings.inchatAccountSignInCancelled
                                        },
                                        onError = { err ->
                                            isSigningIn = false
                                            signInError = err
                                        }
                                    )
                                }
                            },
                            enabled = !isSigningIn && !googleAdminState.isCheckingAdminRole,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_google_admin_signin"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(strings.inchatAccountSigningIn)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountSignInBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!googleAdminState.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = googleAdminState.photoUrl,
                                    contentDescription = googleAdminState.displayName ?: strings.inchatAccountPhotoCd,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = (googleAdminState.displayName ?: googleAdminState.email ?: "A")
                                                .take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = googleAdminState.displayName?.takeIf { it.isNotBlank() } ?: strings.inchatAccountGoogleUserFallback,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = googleAdminState.email ?: "-",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = OnlineGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("badge_admin_verified")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = OnlineGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (googleAdminState.isOwner) {
                                            strings.inchatAccountOwnerVerified
                                        } else {
                                            strings.inchatAccountAdminVerified
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = OnlineGreen
                                    )
                                }
                                Text(
                                    text = String.format(
                                        strings.inchatAccountAdminStatsFormat,
                                        openReportCount,
                                        bannedUserCount
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                signInError = null
                                onGoogleAdminSignOut()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_google_admin_signout"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DndRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DndRed)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.inchatAccountSignOutBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (!signInError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_google_admin_error")
                        ) {
                            Text(
                                text = signInError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (googleAdminState.isOwner) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            accentGlow = MaterialTheme.colorScheme.primary
                        )
                        .testTag("card_manage_admins")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SupervisorAccount,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.inchatAccountManageAdminsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = jelajahAdmins.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = strings.inchatAccountManageAdminsDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = newAdminEmail,
                            onValueChange = {
                                newAdminEmail = it
                                manageAdminError = null
                                manageAdminSuccess = null
                            },
                            label = { Text(strings.inchatAccountAdminEmailLabel) },
                            placeholder = { Text(strings.inchatAccountAdminEmailPlaceholder) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = !isSubmittingAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_admin_email")
                        )

                        OutlinedTextField(
                            value = newAdminName,
                            onValueChange = {
                                newAdminName = it
                                manageAdminError = null
                            },
                            label = { Text(strings.inchatAccountAdminNameLabel) },
                            placeholder = { Text(strings.inchatAccountAdminNamePlaceholder) },
                            singleLine = true,
                            enabled = !isSubmittingAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_admin_name")
                        )

                        if (!manageAdminError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = manageAdminError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (!manageAdminSuccess.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OnlineGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = manageAdminSuccess ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnlineGreen,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val targetEmail = newAdminEmail.trim().lowercase()
                                val targetName = newAdminName.trim()
                                isSubmittingAdmin = true
                                manageAdminError = null
                                manageAdminSuccess = null
                                coroutineScope.launch {
                                    val res = onAddJelajahAdmin(targetEmail, targetName)
                                    isSubmittingAdmin = false
                                    if (res.isSuccess) {
                                        newAdminEmail = ""
                                        newAdminName = ""
                                        manageAdminSuccess = String.format(
                                            strings.inchatAccountAddAdminSuccessFormat,
                                            targetEmail
                                        )
                                    } else {
                                        manageAdminError = res.exceptionOrNull()?.message
                                            ?: strings.inchatAccountAddAdminFailedDefault
                                    }
                                }
                            },
                            enabled = !isSubmittingAdmin && newAdminEmail.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_admin"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSubmittingAdmin) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountAddingAdmin)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountAddAdminBtn, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Text(
                            text = strings.inchatAccountAdminListTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (jelajahAdmins.isEmpty()) {
                            Text(
                                text = strings.inchatAccountAdminListEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                jelajahAdmins.forEach { adminEntry ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_row_${adminEntry.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(36.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = (adminEntry.displayName.ifBlank { adminEntry.email })
                                                            .take(1)
                                                            .uppercase(),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = adminEntry.displayName.ifBlank { adminEntry.email },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = adminEntry.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingRemoveAdminId = adminEntry.id },
                                                enabled = !isSubmittingAdmin,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("btn_remove_admin_${adminEntry.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = strings.inchatAccountRemoveAdminCd,
                                                    tint = DndRed,
                                                    modifier = Modifier.size(20.dp)
                                                )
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

    }

    val targetRemove = pendingRemoveAdmin
    if (targetRemove != null) {
        ClayAlertDialog(
            onDismissRequest = { if (!isSubmittingAdmin) pendingRemoveAdminId = null },
            title = { Text(strings.inchatAccountRemoveAdminConfirmTitle) },
            text = {
                Text(
                    String.format(
                        strings.inchatAccountRemoveAdminConfirmFormat,
                        targetRemove.displayName.ifBlank { targetRemove.email },
                        targetRemove.email
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val removing = targetRemove
                        pendingRemoveAdminId = null
                        isSubmittingAdmin = true
                        manageAdminError = null
                        manageAdminSuccess = null
                        coroutineScope.launch {
                            val res = onRemoveJelajahAdmin(removing.id)
                            isSubmittingAdmin = false
                            if (res.isSuccess) {
                                manageAdminSuccess = String.format(
                                    strings.inchatAccountRemoveAdminSuccessFormat,
                                    removing.email
                                )
                            } else {
                                manageAdminError = res.exceptionOrNull()?.message
                                    ?: strings.inchatAccountRemoveAdminFailedDefault
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_remove_admin")
                ) {
                    Text(strings.delete, color = DndRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemoveAdminId = null },
                    modifier = Modifier.testTag("btn_cancel_remove_admin")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun BlockedContactsSubSettings(
    blockedJids: Set<String>,
    rosterContacts: List<com.ndregil.inchat.data.model.RosterContact>,
    onUnblockContact: (String) -> Unit,
    blockedJidsByAccount: Map<String, Set<String>> = emptyMap(),
    onUnblockContactWithAccount: ((String, String) -> Unit)? = null,
    onUnblockContactWithResult: ((String, String?, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var unblockingKeys by remember { mutableStateOf(emptySet<String>()) }
    val blockedEntries = remember(blockedJids, blockedJidsByAccount) {
        if (blockedJidsByAccount.isNotEmpty()) {
            blockedJidsByAccount.entries
                .flatMap { (acct, jids) -> jids.map { acct to it } }
                .distinctBy { (acct, jid) -> "${acct.lowercase()}|${jid.lowercase()}" }
                .sortedWith(compareBy({ it.second }, { it.first }))
        } else {
            blockedJids.sorted().map { "" to it }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = DndRed.copy(alpha = 0.10f),
                        elevation = 6.dp,
                        accentGlow = DndRed
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = DndRed.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = DndRed,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.blockedContacts} (${blockedEntries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.blockedContactsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (blockedEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = OnlineGreen.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.blockedContactsEmpty,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(blockedEntries, key = { (acct, jid) -> "${acct.lowercase()}|${jid.lowercase()}" }) { (acctJid, blockedJid) ->
                val matchedContact = remember(rosterContacts, blockedJid, acctJid) {
                    rosterContacts.find {
                        it.jid.trim().substringBefore("/").equals(blockedJid, ignoreCase = true) &&
                            (acctJid.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(acctJid, ignoreCase = true))
                    } ?: rosterContacts.find {
                        it.jid.trim().substringBefore("/").equals(blockedJid, ignoreCase = true)
                    }
                }
                val displayName = matchedContact?.displayName?.takeIf { it.isNotBlank() }
                    ?: blockedJid.substringBefore("@").ifBlank { blockedJid }
                val avatarBmp = remember(matchedContact?.avatar) {
                    matchedContact?.avatar?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                    }
                }

                val itemKey = "${acctJid.lowercase()}|${blockedJid.lowercase()}"
                val safeTagSuffix = if (acctJid.isNotBlank()) "${acctJid}_$blockedJid" else blockedJid
                val isUnblocking = itemKey in unblockingKeys

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp)
                        .testTag("blocked_contact_item_$safeTagSuffix"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBmp != null) {
                                Image(
                                    bitmap = avatarBmp,
                                    contentDescription = displayName,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = displayName.take(2).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 15.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = blockedJid,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (acctJid.isNotBlank()) {
                                Text(
                                    text = java.lang.String.format(strings.viaAccountPrefix, acctJid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            enabled = !isUnblocking,
                            onClick = {
                                if (onUnblockContactWithResult != null) {
                                    unblockingKeys = unblockingKeys + itemKey
                                    onUnblockContactWithResult(blockedJid, acctJid.ifBlank { null }) { result ->
                                        unblockingKeys = unblockingKeys - itemKey
                                        if (result.isSuccess) {
                                            Toast.makeText(context, strings.contactUnblockedToast, Toast.LENGTH_SHORT).show()
                                        } else {
                                            val err = result.exceptionOrNull()?.localizedMessage
                                                ?: result.exceptionOrNull()?.message
                                                ?: ""
                                            val msg = if (err.isNotBlank()) "${strings.contactUnblockFailedPrefix} $err" else strings.contactUnblockFailedPrefix
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else if (acctJid.isNotBlank() && onUnblockContactWithAccount != null) {
                                    onUnblockContactWithAccount(blockedJid, acctJid)
                                } else {
                                    onUnblockContact(blockedJid)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = OnlineGreen
                            ),
                            border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_unblock_$safeTagSuffix")
                        ) {
                            if (isUnblocking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = OnlineGreen
                                )
                            } else {
                                Text(
                                    text = strings.unblockContact,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
