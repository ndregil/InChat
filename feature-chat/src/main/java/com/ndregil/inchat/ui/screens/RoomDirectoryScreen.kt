package com.ndregil.inchat.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
// Compose BOM 2024.10.00 (UI 1.7.x) belum menyediakan LocalClipboard (Compose 1.8+),
// sehingga LocalClipboardManager tetap dipertahankan agar kompatibel dengan versi proyek.
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.model.PublicDirectoryRoom
import com.ndregil.inchat.data.model.ServerDiscoResult
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.components.DiscoveredRoomCardItem
import com.ndregil.inchat.ui.components.RoomAvatarBadge
import com.ndregil.inchat.ui.components.XmppServiceType
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.OfflineGray
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed class PendingDiscoverAccountAction {
    abstract val roomJid: String
    abstract val roomName: String

    data class SaveDirectoryRoom(val room: PublicDirectoryRoom) : PendingDiscoverAccountAction() {
        override val roomJid: String get() = room.jid
        override val roomName: String get() = room.name
    }

    data class JoinDirectoryRoom(val room: PublicDirectoryRoom) : PendingDiscoverAccountAction() {
        override val roomJid: String get() = room.jid
        override val roomName: String get() = room.name
    }

    data class JoinDiscoveredRoom(val room: DiscoveredRoom) : PendingDiscoverAccountAction() {
        override val roomJid: String get() = room.jid
        override val roomName: String get() = room.name.ifBlank { room.jid }
    }

    data class OpenRoom(
        override val roomJid: String,
        override val roomName: String
    ) : PendingDiscoverAccountAction()
}

private fun normalizeDiscoverBareJid(jid: String): String =
    jid.trim().substringBefore("/").lowercase()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoomDirectoryScreen(
    directoryRooms: List<PublicDirectoryRoom>,
    discoveredServices: List<com.ndregil.inchat.data.model.DiscoveredItem>,
    joinedRooms: List<XmppRoom>,
    isLoading: Boolean,
    isServicesLoading: Boolean,
    serverDomain: String,
    activeSearchQuery: String = "",
    onRefresh: (String) -> Unit,
    onDiscoverLocal: () -> Unit,
    onJoinRoom: (PublicDirectoryRoom) -> Unit,
    onSaveRoom: ((PublicDirectoryRoom) -> Unit)? = null,
    onSelectJoinedRoom: (String) -> Unit,
    onOpenCreateRoom: (() -> Unit)? = null,
    serverDiscoResult: ServerDiscoResult = ServerDiscoResult(),
    isDiscoServerLoading: Boolean = false,
    onDiscoServer: (String, String?) -> Unit = { _, _ -> },
    onJoinDiscoveredRoom: ((DiscoveredRoom) -> Unit)? = null,
    avatarRevision: Int = 0,
    getRoomAvatar: ((String) -> ByteArray?)? = null,
    onOpenDrawer: (() -> Unit)? = null,
    availableAccounts: List<XmppAccount> = emptyList(),
    selectedAccountJid: String = "",
    onSelectAccountJid: ((String) -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    onJoinRoomWithAccount: ((PublicDirectoryRoom, String?) -> Unit)? = null,
    onSaveRoomWithAccount: ((PublicDirectoryRoom, String?) -> Unit)? = null,
    onSelectJoinedRoomWithAccount: ((String, String?) -> Unit)? = null,
    onJoinDiscoveredRoomWithAccount: ((DiscoveredRoom, String?) -> Unit)? = null,
    onDiscoverLocalForAccount: ((String?) -> Unit)? = null,
    onDiscoServerForAccount: ((String, String?, String?) -> Unit)? = null,
    onOpenCreateRoomForAccount: ((String?) -> Unit)? = null,
    getRoomAvatarForAccount: ((String, String?) -> ByteArray?)? = null,
    currentPage: Int = 1,
    hasNextPage: Boolean = false,
    onLoadPage: ((String, Int) -> Unit)? = null,
    onRefreshPage: ((String, Int) -> Unit)? = null,
    directoryError: String? = null,
    localServicesError: String? = null,
    onOpenCreateRoomForService: ((String, String?) -> Unit)? = null,
    onJoinRoomWithOptions: ((PublicDirectoryRoom, String?, Boolean, Boolean) -> Unit)? = null,
    onJoinDiscoveredRoomWithOptions: ((DiscoveredRoom, String?, Boolean, Boolean) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    // Compose BOM 2024.10.00 belum memiliki LocalClipboard (Compose 1.8+); pertahankan LocalClipboardManager.
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val directoryListState = rememberLazyListState()
    val searchFocusRequester = remember { FocusRequester() }
    val discoFocusRequester = remember { FocusRequester() }

    val hasMultiAccount = availableAccounts.size > 1
    var fallbackSelectedAccountJid by rememberSaveable {
        mutableStateOf(
            normalizeDiscoverBareJid(
                selectedAccountJid.ifBlank {
                    availableAccounts.firstOrNull { it.isActive }?.jid
                        ?: availableAccounts.firstOrNull()?.jid.orEmpty()
                }
            )
        )
    }
    val effectiveSelectedAcct = remember(selectedAccountJid, fallbackSelectedAccountJid, availableAccounts) {
        val explicit = normalizeDiscoverBareJid(selectedAccountJid)
        val local = normalizeDiscoverBareJid(fallbackSelectedAccountJid)
        when {
            explicit.isNotBlank() && (availableAccounts.isEmpty() || availableAccounts.any { normalizeDiscoverBareJid(it.jid) == explicit }) -> explicit
            local.isNotBlank() && (availableAccounts.isEmpty() || availableAccounts.any { normalizeDiscoverBareJid(it.jid) == local }) -> local
            else -> normalizeDiscoverBareJid(
                availableAccounts.firstOrNull { it.isActive }?.jid
                    ?: availableAccounts.firstOrNull()?.jid.orEmpty()
            )
        }
    }
    val selectedAccountObj = remember(availableAccounts, effectiveSelectedAcct) {
        availableAccounts.find { normalizeDiscoverBareJid(it.jid) == effectiveSelectedAcct }
    }
    val effectiveServerDomain = remember(selectedAccountObj, serverDomain) {
        selectedAccountObj?.domain?.takeIf { it.isNotBlank() } ?: serverDomain
    }

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf(activeSearchQuery) }
    var searchFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = searchQuery,
                selection = TextRange(searchQuery.length)
            )
        )
    }
    var discoInput by rememberSaveable {
        mutableStateOf(serverDiscoResult.targetJid)
    }
    var lastRequestedDiscoTarget by rememberSaveable {
        mutableStateOf(serverDiscoResult.targetJid)
    }
    var discoFilterQuery by rememberSaveable { mutableStateOf("") }
    var isDiscoFilterOpen by rememberSaveable { mutableStateOf(false) }
    var localServiceFilterQuery by rememberSaveable { mutableStateOf("") }
    var isLocalServiceFilterOpen by rememberSaveable { mutableStateOf(false) }
    var activeDiscoNode by rememberSaveable { mutableStateOf<String?>(serverDiscoResult.node) }
    var discoHistoryRaw by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var discoveryMode by rememberSaveable { mutableIntStateOf(0) } // 0: Global Search, 1: Disco Server, 2: Local Services
    var selectedService by remember { mutableStateOf<com.ndregil.inchat.data.model.DiscoveredItem?>(null) }
    var pendingAccountAction by remember { mutableStateOf<PendingDiscoverAccountAction?>(null) }

    fun encodeHistoryEntry(target: String, node: String?): String =
        "$target\u0000${node.orEmpty()}"

    fun decodeHistoryEntry(raw: String): Pair<String, String?> {
        val parts = raw.split('\u0000', limit = 2)
        return parts[0] to parts.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    LaunchedEffect(serverDiscoResult.targetJid, serverDiscoResult.node) {
        if (serverDiscoResult.targetJid.isNotBlank() && discoInput.isBlank()) {
            discoInput = serverDiscoResult.targetJid
        }
        if (serverDiscoResult.targetJid.isNotBlank() && lastRequestedDiscoTarget.isBlank()) {
            lastRequestedDiscoTarget = serverDiscoResult.targetJid
        }
    }

    var hasRequestedInitialDirectory by rememberSaveable { mutableStateOf(false) }
    var lastDispatchedSearchQuery by rememberSaveable { mutableStateOf(activeSearchQuery) }

    fun setQueryValue(newText: String) {
        searchQuery = newText
        searchFieldValue = TextFieldValue(
            text = newText,
            selection = TextRange(newText.length)
        )
    }

    LaunchedEffect(activeSearchQuery) {
        if (activeSearchQuery.trim() != lastDispatchedSearchQuery.trim()) {
            setQueryValue(activeSearchQuery)
            lastDispatchedSearchQuery = activeSearchQuery
        }
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFieldValue = TextFieldValue(
                text = searchQuery,
                selection = TextRange(searchQuery.length)
            )
            delay(60L)
            runCatching { searchFocusRequester.requestFocus() }
            runCatching { keyboardController?.show() }
        }
    }

    fun dispatchDirectorySearch(query: String, page: Int = 1) {
        val clean = query.trim()
        lastDispatchedSearchQuery = clean
        if (onLoadPage != null) {
            onLoadPage(clean, page)
        } else {
            onRefresh(clean)
        }
    }

    fun dispatchDiscoverLocal(targetAcct: String = effectiveSelectedAcct) {
        val acctArg = targetAcct.ifBlank { null }
        if (onDiscoverLocalForAccount != null) {
            onDiscoverLocalForAccount(acctArg)
        } else {
            onDiscoverLocal()
        }
    }

    fun dispatchDiscoServer(target: String, node: String?, acctOverride: String = effectiveSelectedAcct) {
        val acctArg = acctOverride.ifBlank { null }
        lastRequestedDiscoTarget = target.trim()
        if (onDiscoServerForAccount != null) {
            onDiscoServerForAccount(target, node, acctArg)
        } else {
            onDiscoServer(target, node)
        }
    }

    BackHandler(
        enabled = isSearchOpen || isDiscoFilterOpen || isLocalServiceFilterOpen || discoHistoryRaw.isNotEmpty()
    ) {
        when {
            isSearchOpen -> {
                isSearchOpen = false
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            isDiscoFilterOpen -> {
                isDiscoFilterOpen = false
                discoFilterQuery = ""
            }
            isLocalServiceFilterOpen -> {
                isLocalServiceFilterOpen = false
                localServiceFilterQuery = ""
            }
            discoHistoryRaw.isNotEmpty() -> {
                val mutable = ArrayList(discoHistoryRaw)
                val backRaw = mutable.removeAt(mutable.lastIndex)
                discoHistoryRaw = mutable
                val backTarget = decodeHistoryEntry(backRaw)
                discoInput = backTarget.first
                discoFilterQuery = ""
                isDiscoFilterOpen = false
                activeDiscoNode = backTarget.second
                dispatchDiscoServer(backTarget.first, backTarget.second)
            }
        }
    }

    fun executeSaveForAccount(room: PublicDirectoryRoom, targetAcct: String?) {
        if (onSaveRoomWithAccount != null) {
            onSaveRoomWithAccount(room, targetAcct)
        } else {
            onSaveRoom?.invoke(room)
        }
    }

    fun executeJoinDirectoryForAccount(
        room: PublicDirectoryRoom,
        targetAcct: String?,
        saveToBookmarks: Boolean = false,
        autoJoin: Boolean = false
    ) {
        when {
            onJoinRoomWithOptions != null -> onJoinRoomWithOptions(room, targetAcct, saveToBookmarks, autoJoin)
            onJoinRoomWithAccount != null -> onJoinRoomWithAccount(room, targetAcct)
            else -> onJoinRoom(room)
        }
    }

    fun executeJoinDiscoveredForAccount(
        room: DiscoveredRoom,
        targetAcct: String?,
        saveToBookmarks: Boolean = false,
        autoJoin: Boolean = false
    ) {
        when {
            onJoinDiscoveredRoomWithOptions != null -> onJoinDiscoveredRoomWithOptions(room, targetAcct, saveToBookmarks, autoJoin)
            onJoinDiscoveredRoomWithAccount != null -> onJoinDiscoveredRoomWithAccount(room, targetAcct)
            onJoinDiscoveredRoom != null -> onJoinDiscoveredRoom(room)
            onJoinRoomWithOptions != null -> onJoinRoomWithOptions(room.toPublicDirectoryRoom(), targetAcct, saveToBookmarks, autoJoin)
            onJoinRoomWithAccount != null -> onJoinRoomWithAccount(room.toPublicDirectoryRoom(), targetAcct)
            else -> onJoinRoom(room.toPublicDirectoryRoom())
        }
    }

    fun executeOpenRoomForAccount(roomJid: String, targetAcct: String?) {
        if (onSelectJoinedRoomWithAccount != null) {
            onSelectJoinedRoomWithAccount(roomJid, targetAcct)
        } else {
            onSelectJoinedRoom(roomJid)
        }
    }

    LaunchedEffect(discoveryMode) {
        if (discoveryMode == 0 && !hasRequestedInitialDirectory) {
            hasRequestedInitialDirectory = true
            if (directoryRooms.isEmpty() && !isLoading && searchQuery.isBlank() && activeSearchQuery.isBlank()) {
                dispatchDirectorySearch("", page = 1)
            }
        }
    }

    LaunchedEffect(searchQuery, discoveryMode) {
        if (discoveryMode != 0) return@LaunchedEffect
        val clean = searchQuery.trim()
        if (clean == lastDispatchedSearchQuery.trim()) return@LaunchedEffect
        delay(400L)
        if (searchQuery.trim() != lastDispatchedSearchQuery.trim()) {
            dispatchDirectorySearch(searchQuery.trim(), page = 1)
        }
    }

    fun triggerDisco(target: String, node: String? = null, pushHistory: Boolean = false) {
        val clean = target.trim()
        if (clean.isBlank()) return
        val currentTarget = serverDiscoResult.targetJid.trim()
        val currentNode = serverDiscoResult.node ?: activeDiscoNode
        if (pushHistory && currentTarget.isNotBlank() &&
            (!currentTarget.equals(clean, ignoreCase = true) || currentNode != node)
        ) {
            discoHistoryRaw = ArrayList(discoHistoryRaw + encodeHistoryEntry(currentTarget, currentNode))
        } else if (!pushHistory) {
            discoHistoryRaw = arrayListOf()
        }
        discoInput = clean
        discoFilterQuery = ""
        activeDiscoNode = node
        dispatchDiscoServer(clean, node)
    }

    selectedService?.let { service ->
        val serviceType = XmppServiceType.resolve(service)

        ClayAlertDialog(
            onDismissRequest = { selectedService = null },
            icon = {
                Icon(
                    imageVector = serviceType.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = service.name.ifBlank { service.jid },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = service.jid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = serviceType.title(strings),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = serviceType.description(strings),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!service.node.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${strings.nodePrefix} ${service.node}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val targetJid = service.jid
                            val targetNode = service.node
                            selectedService = null
                            val shouldPushHistory = discoveryMode == 1
                            discoveryMode = 1
                            triggerDisco(targetJid, targetNode, pushHistory = shouldPushHistory)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.discoThisService, fontSize = 13.sp)
                    }

                    if (serviceType.isMuc && (onOpenCreateRoomForService != null || onOpenCreateRoomForAccount != null || onOpenCreateRoom != null)) {
                        OutlinedButton(
                            onClick = {
                                val serviceJid = service.jid
                                val acctArg = effectiveSelectedAcct.ifBlank { null }
                                selectedService = null
                                when {
                                    onOpenCreateRoomForService != null -> onOpenCreateRoomForService(serviceJid, acctArg)
                                    onOpenCreateRoomForAccount != null -> onOpenCreateRoomForAccount(acctArg)
                                    else -> onOpenCreateRoom?.invoke()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.createRoomOnServer, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(service.jid))
                        Toast.makeText(context, "${service.jid}: ${strings.jidCopiedToast}", Toast.LENGTH_SHORT).show()
                        selectedService = null
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.copyServiceJid)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedService = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        )
    }

    pendingAccountAction?.let { action ->
        DiscoverActionAccountPickerDialog(
            action = action,
            availableAccounts = availableAccounts,
            defaultSelectedAccountJid = effectiveSelectedAcct,
            joinedRooms = joinedRooms,
            accountConnectionStatuses = accountConnectionStatuses,
            onDismiss = { pendingAccountAction = null },
            onConfirm = { chosenAccountJid, saveToBookmarks, autoJoin ->
                val targetAcct = chosenAccountJid.ifBlank { null }
                when (action) {
                    is PendingDiscoverAccountAction.SaveDirectoryRoom -> executeSaveForAccount(action.room, targetAcct)
                    is PendingDiscoverAccountAction.JoinDirectoryRoom -> executeJoinDirectoryForAccount(
                        room = action.room,
                        targetAcct = targetAcct,
                        saveToBookmarks = saveToBookmarks,
                        autoJoin = autoJoin
                    )
                    is PendingDiscoverAccountAction.JoinDiscoveredRoom -> executeJoinDiscoveredForAccount(
                        room = action.room,
                        targetAcct = targetAcct,
                        saveToBookmarks = saveToBookmarks,
                        autoJoin = autoJoin
                    )
                    is PendingDiscoverAccountAction.OpenRoom -> executeOpenRoomForAccount(action.roomJid, targetAcct)
                }
                pendingAccountAction = null
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (isSearchOpen) {
                CompactTopBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                isSearchOpen = false
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_close_discover_search")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    title = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable {
                                    runCatching { searchFocusRequester.requestFocus() }
                                    runCatching { keyboardController?.show() }
                                }
                        ) {
                            BasicTextField(
                                value = searchFieldValue,
                                onValueChange = { newVal ->
                                    searchFieldValue = newVal
                                    searchQuery = newVal.text
                                    if (discoveryMode != 0) {
                                        discoveryMode = 0
                                    }
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                        discoveryMode = 0
                                        val clean = searchQuery.trim()
                                        if (clean == lastDispatchedSearchQuery.trim() && onRefreshPage != null) {
                                            onRefreshPage(clean, 1)
                                        } else {
                                            dispatchDirectorySearch(clean, page = 1)
                                        }
                                        coroutineScope.launch { runCatching { directoryListState.scrollToItem(0) } }
                                    }
                                ),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchFieldValue.text.isEmpty()) {
                                            Text(
                                                text = strings.searchRoomDirPlaceholder,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontSize = 13.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(searchFocusRequester)
                                    .testTag("search_directory_input")
                            )
                        }
                    },
                    actions = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    setQueryValue("")
                                    discoveryMode = 0
                                    dispatchDirectorySearch("", page = 1)
                                    coroutineScope.launch { runCatching { directoryListState.scrollToItem(0) } }
                                    runCatching { searchFocusRequester.requestFocus() }
                                    runCatching { keyboardController?.show() }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_clear_discover_search")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.clearSearch,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                discoveryMode = 0
                                val clean = searchQuery.trim()
                                if (clean == lastDispatchedSearchQuery.trim() && onRefreshPage != null) {
                                    onRefreshPage(clean, 1)
                                } else {
                                    dispatchDirectorySearch(clean, page = 1)
                                }
                                coroutineScope.launch { runCatching { directoryListState.scrollToItem(0) } }
                            },
                            enabled = true,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_submit_discover_search")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = strings.searchHint,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
            } else {
                val hasActiveQuery = when (discoveryMode) {
                    0 -> searchQuery.isNotBlank()
                    1 -> discoInput.isNotBlank()
                    else -> localServiceFilterQuery.isNotBlank()
                }
                CompactTopBar(
                    navigationIcon = {
                        if (onOpenDrawer != null) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_open_drawer_directory")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = strings.menuDesc,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    strings.discoverTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when (discoveryMode) {
                                        0 -> if (searchQuery.isNotBlank()) "'$searchQuery'" else "search.jabber.network"
                                        1 -> serverDiscoResult.targetJid.ifBlank { strings.xmppServiceDiscoveryTitle }
                                        else -> effectiveServerDomain
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                when (discoveryMode) {
                                    0 -> isSearchOpen = true
                                    1 -> isDiscoFilterOpen = !isDiscoFilterOpen
                                    else -> isLocalServiceFilterOpen = !isLocalServiceFilterOpen
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_toggle_discover_search")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = strings.searchBtnLabel,
                                tint = if (hasActiveQuery || (discoveryMode == 1 && isDiscoFilterOpen) || (discoveryMode == 2 && isLocalServiceFilterOpen)) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                when (discoveryMode) {
                                    0 -> {
                                        if (onRefreshPage != null) {
                                            onRefreshPage(searchQuery, currentPage)
                                        } else {
                                            dispatchDirectorySearch(searchQuery, page = currentPage)
                                        }
                                    }
                                    1 -> {
                                        val inputTarget = discoInput.trim()
                                        val target = inputTarget.ifBlank { serverDiscoResult.targetJid }
                                        val matchesCurrentResult = serverDiscoResult.targetJid.isNotBlank() &&
                                            target.equals(serverDiscoResult.targetJid, ignoreCase = true)
                                        val node = if (matchesCurrentResult) (serverDiscoResult.node ?: activeDiscoNode) else null
                                        if (target.isNotBlank()) {
                                            if (!matchesCurrentResult) {
                                                discoHistoryRaw = arrayListOf()
                                                activeDiscoNode = null
                                            }
                                            dispatchDiscoServer(target, node)
                                        }
                                    }
                                    else -> dispatchDiscoverLocal()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_refresh_discover")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = strings.refreshAction,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 8.dp)
        ) {
            TabRow(
                selectedTabIndex = discoveryMode,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = {},
                indicator = { tabPositions ->
                    if (discoveryMode in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[discoveryMode]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                Tab(
                    selected = discoveryMode == 0,
                    onClick = {
                        discoveryMode = 0
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = {
                        Text(
                            strings.globalSearchTab,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = discoveryMode == 1,
                    onClick = {
                        discoveryMode = 1
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tab_discover_server"),
                    text = {
                        Text(
                            strings.discoServerTab,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = discoveryMode == 2,
                    onClick = {
                        discoveryMode = 2
                        if (discoveredServices.isEmpty() && localServicesError == null) {
                            dispatchDiscoverLocal()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = {
                        Text(
                            strings.localServicesTab,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (hasMultiAccount) {
                DiscoverAccountSelectorRow(
                    availableAccounts = availableAccounts,
                    selectedAccountJid = effectiveSelectedAcct,
                    accountConnectionStatuses = accountConnectionStatuses,
                    onSelectAccount = { cleanJid ->
                        fallbackSelectedAccountJid = cleanJid
                        onSelectAccountJid?.invoke(cleanJid)
                        if (discoveryMode == 2) {
                            dispatchDiscoverLocal(cleanJid)
                        }
                    }
                )
            }

            val uniqueDirectoryRooms = remember(directoryRooms) {
                directoryRooms.distinctBy { it.jid.lowercase() }.sortedByDescending { it.occupantsCount }
            }

            if (discoveryMode == 0) {
                if (searchQuery.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.searchResultsFor} '$searchQuery'",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    setQueryValue("")
                                    dispatchDirectorySearch("", page = 1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.resetFilter,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!directoryError.isNullOrBlank() && uniqueDirectoryRooms.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = directoryError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            } else if (discoveryMode == 1) {
                // Dedicated Disco Server domain input bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (discoInput.isEmpty()) {
                                    Text(
                                        text = strings.discoDomainPlaceholder,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = discoInput,
                                    onValueChange = { discoInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            focusManager.clearFocus()
                                            triggerDisco(discoInput)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(discoFocusRequester)
                                        .testTag("disco_server_input")
                                )
                            }
                            if (discoInput.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { discoInput = "" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.clearSearch,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            triggerDisco(discoInput)
                        },
                        enabled = discoInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_execute_disco_server")
                    ) {
                        Text(strings.discoBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (discoHistoryRaw.isNotEmpty()) {
                    val parentTarget = decodeHistoryEntry(discoHistoryRaw.last())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val mutable = ArrayList(discoHistoryRaw)
                                    val backRaw = mutable.removeAt(mutable.lastIndex)
                                    discoHistoryRaw = mutable
                                    val backTarget = decodeHistoryEntry(backRaw)
                                    discoInput = backTarget.first
                                    discoFilterQuery = ""
                                    isDiscoFilterOpen = false
                                    activeDiscoNode = backTarget.second
                                    dispatchDiscoServer(backTarget.first, backTarget.second)
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.back,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${strings.backTo} ${parentTarget.first}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Router,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.serverServicesTitle} • $effectiveServerDomain",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val currentLoading = when (discoveryMode) {
                0 -> isLoading
                1 -> isDiscoServerLoading
                else -> isServicesLoading
            }
            if (currentLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when (discoveryMode) {
                                0 -> strings.loadingGlobalRooms
                                1 -> "${strings.discoveringServer} ${lastRequestedDiscoTarget.ifBlank { discoInput.trim() }.ifBlank { strings.serverFallback }}..."
                                else -> "${strings.scanningLocalServer} $effectiveServerDomain..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (discoveryMode == 0) {
                if (uniqueDirectoryRooms.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when {
                                    !directoryError.isNullOrBlank() -> directoryError
                                    searchQuery.isBlank() -> strings.noRoomsFound
                                    else -> "${strings.noRoomsFoundFor} '$searchQuery'"
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.tryOtherKeywordsDiscover,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (!directoryError.isNullOrBlank()) {
                                        if (onRefreshPage != null) onRefreshPage(searchQuery, currentPage)
                                        else dispatchDirectorySearch(searchQuery, page = currentPage)
                                    } else {
                                        setQueryValue("")
                                        dispatchDirectorySearch("", page = 1)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (!directoryError.isNullOrBlank()) strings.retry else strings.showPopularRooms)
                            }
                        }
                    }
                } else {
                    val firstRoomKey = uniqueDirectoryRooms.firstOrNull()?.jid.orEmpty()
                    LaunchedEffect(currentPage, firstRoomKey) {
                        runCatching { directoryListState.scrollToItem(0) }
                            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                    }
                    LazyColumn(
                        state = directoryListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("directory_rooms_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 16.dp, top = 2.dp)
                    ) {
                        items(uniqueDirectoryRooms, key = { it.jid }) { roomItem ->
                            val joinedForRoom = joinedRooms.filter {
                                it.jid.equals(roomItem.jid, ignoreCase = true) && it.isJoined
                            }
                            val bookmarkedForRoom = joinedRooms.filter {
                                it.jid.equals(roomItem.jid, ignoreCase = true) && it.isBookmarked
                            }
                            val isAlreadyJoined = joinedForRoom.any {
                                !hasMultiAccount || effectiveSelectedAcct.isBlank() || it.accountJid.isBlank() ||
                                    normalizeDiscoverBareJid(it.accountJid) == effectiveSelectedAcct
                            }
                            val isBookmarked = bookmarkedForRoom.any {
                                !hasMultiAccount || effectiveSelectedAcct.isBlank() || it.accountJid.isBlank() ||
                                    normalizeDiscoverBareJid(it.accountJid) == effectiveSelectedAcct
                            }
                            val joinedAccountJids = remember(joinedForRoom) {
                                joinedForRoom.mapNotNull { r ->
                                    normalizeDiscoverBareJid(r.accountJid).takeIf { it.isNotBlank() }
                                }.distinct()
                            }
                            val avatarBytes = remember(roomItem.jid, effectiveSelectedAcct, avatarRevision, getRoomAvatarForAccount, getRoomAvatar) {
                                getRoomAvatarForAccount?.invoke(roomItem.jid, effectiveSelectedAcct.ifBlank { null })
                                    ?: getRoomAvatar?.invoke(roomItem.jid)
                            }
                            DirectoryRoomCard(
                                roomItem = roomItem,
                                isAlreadyJoined = isAlreadyJoined,
                                isBookmarked = isBookmarked,
                                joinedAccountJids = if (hasMultiAccount) joinedAccountJids else emptyList(),
                                avatarBytes = avatarBytes,
                                onSelectJoinedRoom = { jid ->
                                    if (hasMultiAccount) {
                                        pendingAccountAction = PendingDiscoverAccountAction.OpenRoom(jid, roomItem.name)
                                    } else {
                                        executeOpenRoomForAccount(jid, effectiveSelectedAcct.ifBlank { null })
                                    }
                                },
                                onJoinRoom = { dirRoom ->
                                    pendingAccountAction = PendingDiscoverAccountAction.JoinDirectoryRoom(dirRoom)
                                },
                                onSaveRoom = if (onSaveRoomWithAccount != null || onSaveRoom != null) {
                                    { dirRoom ->
                                        if (hasMultiAccount) {
                                            pendingAccountAction = PendingDiscoverAccountAction.SaveDirectoryRoom(dirRoom)
                                        } else {
                                            executeSaveForAccount(dirRoom, effectiveSelectedAcct.ifBlank { null })
                                        }
                                    }
                                } else null
                            )
                        }

                        if (currentPage > 1 || hasNextPage) {
                            item(key = "directory_pagination_footer") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (currentPage > 1) {
                                        OutlinedButton(
                                            onClick = {
                                                val prevPage = (currentPage - 1).coerceAtLeast(1)
                                                dispatchDirectorySearch(searchQuery, page = prevPage)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_directory_prev_page")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.prevPageBtn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }

                                    Text(
                                        text = "${strings.pageNumberLabel} $currentPage",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (hasNextPage) {
                                        Button(
                                            onClick = {
                                                dispatchDirectorySearch(searchQuery, page = currentPage + 1)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_directory_next_page")
                                        ) {
                                            Text(strings.nextPageBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (discoveryMode == 1) {
                val filteredServices = remember(serverDiscoResult.services, discoFilterQuery) {
                    val q = discoFilterQuery.trim()
                    val base = if (q.isBlank()) {
                        serverDiscoResult.services
                    } else {
                        serverDiscoResult.services.filter {
                            it.name.contains(q, ignoreCase = true) ||
                                it.jid.contains(q, ignoreCase = true) ||
                                it.node.orEmpty().contains(q, ignoreCase = true)
                        }
                    }
                    base.distinctBy { "${it.jid}\u0000${it.node.orEmpty()}" }
                }
                val filteredRooms = remember(serverDiscoResult.rooms, discoFilterQuery) {
                    val q = discoFilterQuery.trim()
                    val base = if (q.isBlank()) {
                        serverDiscoResult.rooms
                    } else {
                        serverDiscoResult.rooms.filter {
                            it.name.contains(q, ignoreCase = true) ||
                                it.jid.contains(q, ignoreCase = true) ||
                                it.description.contains(q, ignoreCase = true)
                        }
                    }
                    base.distinctBy { it.jid }
                        .sortedByDescending { it.occupantsCount }
                }

                when {
                    !serverDiscoResult.errorMessage.isNullOrBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.discoServerFailed,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = serverDiscoResult.errorMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        val inputTarget = discoInput.trim()
                                        val target = inputTarget.ifBlank { serverDiscoResult.targetJid }
                                        val matchesCurrentResult = serverDiscoResult.targetJid.isNotBlank() &&
                                            target.equals(serverDiscoResult.targetJid, ignoreCase = true)
                                        val node = if (matchesCurrentResult) (serverDiscoResult.node ?: activeDiscoNode) else null
                                        if (target.isNotBlank()) {
                                            if (!matchesCurrentResult) {
                                                discoHistoryRaw = arrayListOf()
                                                activeDiscoNode = null
                                            }
                                            dispatchDiscoServer(target, node)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.retry)
                                }
                            }
                        }
                    }

                    serverDiscoResult.targetJid.isBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = strings.discoEmptyTitle,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.discoEmptyDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        if (discoInput.isNotBlank()) {
                                            triggerDisco(discoInput)
                                        } else {
                                            runCatching { discoFocusRequester.requestFocus() }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_open_disco_search")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.discoBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    serverDiscoResult.services.isEmpty() && serverDiscoResult.rooms.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "${strings.noItemsOnServer} ${serverDiscoResult.targetJid}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                if (serverDiscoResult.serverIdentity.isNotBlank() || serverDiscoResult.features.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${serverDiscoResult.serverIdentity.ifBlank { strings.serverLabel }} • ${serverDiscoResult.features.size} ${strings.featuresDetected}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        val totalDiscoItems = serverDiscoResult.services.size + serverDiscoResult.rooms.size
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("disco_server_results_list"),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(bottom = 16.dp, top = 2.dp)
                        ) {
                            item(key = "disco_summary_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = serverDiscoResult.serverIdentity.ifBlank { serverDiscoResult.targetJid },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val countParts = buildList {
                                            if (serverDiscoResult.services.isNotEmpty()) add("${serverDiscoResult.services.size} ${strings.servicesUnit}")
                                            if (serverDiscoResult.rooms.isNotEmpty()) add("${serverDiscoResult.rooms.size} ${strings.roomsUnit}")
                                        }.joinToString(" • ")
                                        Text(
                                            text = countParts,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (totalDiscoItems > 6 || discoFilterQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { isDiscoFilterOpen = !isDiscoFilterOpen },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FilterList,
                                                    contentDescription = strings.filterResultsPlaceholder,
                                                    tint = if (isDiscoFilterOpen || discoFilterQuery.isNotBlank()) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (isDiscoFilterOpen || discoFilterQuery.isNotEmpty()) {
                                item(key = "disco_rooms_filter") {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (discoFilterQuery.isEmpty()) {
                                                    Text(
                                                        text = "${strings.filterResultsPlaceholder}...",
                                                        fontSize = 12.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                BasicTextField(
                                                    value = discoFilterQuery,
                                                    onValueChange = { discoFilterQuery = it },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 12.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            if (discoFilterQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { discoFilterQuery = "" },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = strings.resetFilter,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (discoFilterQuery.isNotBlank() && filteredServices.isEmpty() && filteredRooms.isEmpty()) {
                                item(key = "disco_filter_empty") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(36.dp),
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "${strings.noRoomsFoundFor} '${discoFilterQuery.trim()}'",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        TextButton(
                                            onClick = { discoFilterQuery = "" },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(strings.resetFilter)
                                        }
                                    }
                                }
                            }

                            if (filteredServices.isNotEmpty()) {
                                items(
                                    filteredServices,
                                    key = { "svc_${it.jid}\u0000${it.node.orEmpty()}" }
                                ) { serviceItem ->
                                    val isMucService = XmppServiceType.resolve(serviceItem).isMuc
                                    ServiceItemCard(
                                        item = serviceItem,
                                        onClick = {
                                            if (isMucService) {
                                                triggerDisco(serviceItem.jid, serviceItem.node, pushHistory = true)
                                            } else {
                                                selectedService = serviceItem
                                            }
                                        }
                                    )
                                }
                            }

                            if (filteredRooms.isNotEmpty()) {
                                items(
                                    filteredRooms,
                                    key = { "room_${it.jid}" }
                                ) { room ->
                                    val joinedForRoom = joinedRooms.filter {
                                        it.jid.equals(room.jid, ignoreCase = true) && it.isJoined
                                    }
                                    val bookmarkedForRoom = joinedRooms.filter {
                                        it.jid.equals(room.jid, ignoreCase = true) && it.isBookmarked
                                    }
                                    val isAlreadyJoined = joinedForRoom.any {
                                        !hasMultiAccount || effectiveSelectedAcct.isBlank() || it.accountJid.isBlank() ||
                                            normalizeDiscoverBareJid(it.accountJid) == effectiveSelectedAcct
                                    }
                                    val isBookmarked = bookmarkedForRoom.any {
                                        !hasMultiAccount || effectiveSelectedAcct.isBlank() || it.accountJid.isBlank() ||
                                            normalizeDiscoverBareJid(it.accountJid) == effectiveSelectedAcct
                                    }
                                    val joinedAccountJids = remember(joinedForRoom) {
                                        joinedForRoom.mapNotNull { r ->
                                            normalizeDiscoverBareJid(r.accountJid).takeIf { it.isNotBlank() }
                                        }.distinct()
                                    }
                                    val avatarBytes = remember(room.jid, effectiveSelectedAcct, avatarRevision, getRoomAvatarForAccount, getRoomAvatar) {
                                        getRoomAvatarForAccount?.invoke(room.jid, effectiveSelectedAcct.ifBlank { null })
                                            ?: getRoomAvatar?.invoke(room.jid)
                                    }
                                    DiscoveredRoomCardItem(
                                        room = room,
                                        isAlreadyJoined = isAlreadyJoined,
                                        isBookmarked = isBookmarked,
                                        joinedAccountJids = if (hasMultiAccount) joinedAccountJids else emptyList(),
                                        avatarBytes = avatarBytes,
                                        onJoin = {
                                            pendingAccountAction = PendingDiscoverAccountAction.JoinDiscoveredRoom(room)
                                        },
                                        onOpen = {
                                            if (hasMultiAccount) {
                                                pendingAccountAction = PendingDiscoverAccountAction.OpenRoom(
                                                    roomJid = room.jid,
                                                    roomName = room.name.ifBlank { room.jid }
                                                )
                                            } else {
                                                executeOpenRoomForAccount(room.jid, effectiveSelectedAcct.ifBlank { null })
                                            }
                                        },
                                        onBookmark = if (onSaveRoomWithAccount != null || onSaveRoom != null) {
                                            {
                                                val asDir = room.toPublicDirectoryRoom()
                                                if (hasMultiAccount) {
                                                    pendingAccountAction = PendingDiscoverAccountAction.SaveDirectoryRoom(asDir)
                                                } else {
                                                    executeSaveForAccount(asDir, effectiveSelectedAcct.ifBlank { null })
                                                }
                                            }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Local Services (discoveryMode == 2)
                val uniqueDiscoveredServices = remember(discoveredServices, localServiceFilterQuery) {
                    val q = localServiceFilterQuery.trim()
                    val distinct = discoveredServices.distinctBy { "${it.jid}\u0000${it.node.orEmpty()}" }
                    if (q.isBlank()) distinct
                    else distinct.filter {
                        it.name.contains(q, ignoreCase = true) ||
                            it.jid.contains(q, ignoreCase = true) ||
                            it.node.orEmpty().contains(q, ignoreCase = true)
                    }
                }
                if (isLocalServiceFilterOpen || localServiceFilterQuery.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (localServiceFilterQuery.isEmpty()) {
                                    Text(
                                        text = "${strings.filterResultsPlaceholder}...",
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = localServiceFilterQuery,
                                    onValueChange = { localServiceFilterQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (localServiceFilterQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { localServiceFilterQuery = "" },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = strings.resetFilter,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (uniqueDiscoveredServices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                                tint = if (!localServicesError.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = when {
                                    localServiceFilterQuery.isNotBlank() -> "${strings.noRoomsFoundFor} '$localServiceFilterQuery'"
                                    !localServicesError.isNullOrBlank() -> strings.discoServerFailed
                                    else -> strings.noLocalServicesTitle
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    !localServicesError.isNullOrBlank() && localServiceFilterQuery.isBlank() -> localServicesError
                                    else -> "${strings.noLocalServicesDesc} $effectiveServerDomain"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (localServiceFilterQuery.isNotBlank()) {
                                        localServiceFilterQuery = ""
                                    } else {
                                        dispatchDiscoverLocal()
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    when {
                                        localServiceFilterQuery.isNotBlank() -> strings.resetFilter
                                        !localServicesError.isNullOrBlank() -> strings.retry
                                        else -> strings.scanServerServicesBtn
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 16.dp, top = 2.dp)
                    ) {
                        items(uniqueDiscoveredServices, key = { "${it.jid}\u0000${it.node.orEmpty()}" }) { serviceItem ->
                            ServiceItemCard(
                                item = serviceItem,
                                onClick = { selectedService = serviceItem }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DirectoryRoomCard(
    roomItem: PublicDirectoryRoom,
    isAlreadyJoined: Boolean,
    onSelectJoinedRoom: (String) -> Unit,
    onJoinRoom: (PublicDirectoryRoom) -> Unit,
    onSaveRoom: ((PublicDirectoryRoom) -> Unit)? = null,
    avatarBytes: ByteArray? = null,
    isBookmarked: Boolean = false,
    joinedAccountJids: List<String> = emptyList()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val contactFontSizeSp = LocalThemePreferences.current.contactFontSizeSp
    val titleSizeSp = (contactFontSizeSp - 1f).coerceIn(13f, 16f)
    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .claySurface(
                shape = RoundedCornerShape(20.dp),
                isDark = isClayDark,
                tintColor = MaterialTheme.colorScheme.surface,
                elevation = 6.dp,
                borderWidth = 1.3.dp,
                cornerRadius = 20.dp,
                accentGlow = if (isAlreadyJoined) OnlineGreen else MaterialTheme.colorScheme.primary,
                isSelected = isAlreadyJoined
            )
            .testTag("directory_room_${roomItem.jid}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoomAvatarBadge(
                    roomJid = roomItem.jid,
                    roomName = roomItem.name,
                    avatarBytes = avatarBytes,
                    avatarUrl = roomItem.avatarUrl,
                    size = 36.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = roomItem.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = titleSizeSp.sp,
                        lineHeight = (titleSizeSp * 1.22f).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = roomItem.jid,
                        fontSize = (titleSizeSp - 2.5f).coerceAtLeast(11f).sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (roomItem.isPasswordProtected) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.passwordProtectedLabel,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (roomItem.isMembersOnly) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = strings.membersOnlyLabel,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${roomItem.occupantsCount}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (roomItem.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = roomItem.description,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val displayCategory = when {
                roomItem.category.isBlank() || roomItem.category.equals("General", ignoreCase = true) -> null
                roomItem.category.equals("Private / Password", ignoreCase = true) -> strings.passwordProtectedLabel
                roomItem.category.equals("Members Only", ignoreCase = true) -> strings.membersOnlyLabel
                else -> roomItem.category
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (displayCategory != null) {
                        Text(
                            text = displayCategory,
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onSaveRoom != null) {
                        IconButton(
                            onClick = { onSaveRoom(roomItem) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_save_room_${roomItem.jid}")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isBookmarked) strings.savedBadge else strings.saveRoomBtn,
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (!isAlreadyJoined && joinedAccountJids.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectJoinedRoom(roomItem.jid) }
                                .testTag("btn_open_chat_other_${roomItem.jid}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "${strings.openChatBtn} (${joinedAccountJids.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (isAlreadyJoined) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectJoinedRoom(roomItem.jid) }
                                .testTag("btn_open_chat_${roomItem.jid}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.openChatBtn, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onJoinRoom(roomItem) }
                                .testTag("btn_join_room_${roomItem.jid}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = strings.joinRoomBtn,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.joinRoomBtn, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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
private fun DiscoverAccountSelectorRow(
    availableAccounts: List<XmppAccount>,
    selectedAccountJid: String,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    onSelectAccount: (String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    val selectedAccount = remember(availableAccounts, selectedAccountJid) {
        availableAccounts.find { normalizeDiscoverBareJid(it.jid) == selectedAccountJid }
            ?: availableAccounts.firstOrNull()
    }
    val selectedCleanJid = normalizeDiscoverBareJid(selectedAccount?.jid.orEmpty())
    val selectedStatus = accountConnectionStatuses[selectedCleanJid] ?: ConnectionStatus.DISCONNECTED
    val selectedDotColor = when {
        selectedAccount == null || !selectedAccount.isActive -> OfflineGray
        selectedStatus == ConnectionStatus.CONNECTED -> OnlineGreen
        selectedStatus == ConnectionStatus.CONNECTING || selectedStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
        selectedStatus == ConnectionStatus.ERROR -> DndRed
        else -> OfflineGray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("discover_account_selector_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = strings.selectAccountLabel,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 6.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .testTag("discover_account_dropdown_trigger"),
                contentAlignment = Alignment.CenterStart
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(selectedDotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selectedCleanJid,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = strings.selectAccountLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                availableAccounts.forEach { acc ->
                    val cleanJid = normalizeDiscoverBareJid(acc.jid)
                    val isSelected = selectedCleanJid.equals(cleanJid, ignoreCase = true)
                    val status = accountConnectionStatuses[cleanJid] ?: ConnectionStatus.DISCONNECTED
                    val dotColor = when {
                        !acc.isActive -> OfflineGray
                        status == ConnectionStatus.CONNECTED -> OnlineGreen
                        status == ConnectionStatus.CONNECTING || status == ConnectionStatus.AUTHENTICATING -> AwayAmber
                        status == ConnectionStatus.ERROR -> DndRed
                        else -> OfflineGray
                    }
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = cleanJid,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelectAccount(cleanJid)
                        },
                        modifier = Modifier.testTag("discover_account_chip_$cleanJid")
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverActionAccountPickerDialog(
    action: PendingDiscoverAccountAction,
    availableAccounts: List<XmppAccount>,
    defaultSelectedAccountJid: String,
    joinedRooms: List<XmppRoom>,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    onDismiss: () -> Unit,
    onConfirm: (chosenAccountJid: String, saveToBookmarks: Boolean, autoJoin: Boolean) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isJoinAction = action is PendingDiscoverAccountAction.JoinDirectoryRoom ||
        action is PendingDiscoverAccountAction.JoinDiscoveredRoom
    val showAccountPicker = availableAccounts.size > 1

    val joinedAccountsSet = remember(joinedRooms, action.roomJid) {
        joinedRooms
            .filter { it.jid.equals(action.roomJid, ignoreCase = true) && it.isJoined }
            .mapNotNull { normalizeDiscoverBareJid(it.accountJid).takeIf { j -> j.isNotBlank() } }
            .toSet()
    }
    val bookmarkedAccountsSet = remember(joinedRooms, action.roomJid) {
        joinedRooms
            .filter { it.jid.equals(action.roomJid, ignoreCase = true) && it.isBookmarked }
            .mapNotNull { normalizeDiscoverBareJid(it.accountJid).takeIf { j -> j.isNotBlank() } }
            .toSet()
    }
    val autoJoinAccountsSet = remember(joinedRooms, action.roomJid) {
        joinedRooms
            .filter { it.jid.equals(action.roomJid, ignoreCase = true) && it.isAutoJoin }
            .mapNotNull { normalizeDiscoverBareJid(it.accountJid).takeIf { j -> j.isNotBlank() } }
            .toSet()
    }

    val initialChoice = remember(action, defaultSelectedAccountJid, availableAccounts, joinedAccountsSet) {
        val defClean = normalizeDiscoverBareJid(defaultSelectedAccountJid)
        when (action) {
            is PendingDiscoverAccountAction.OpenRoom -> {
                if (defClean.isNotBlank() && joinedAccountsSet.contains(defClean)) defClean
                else joinedAccountsSet.firstOrNull()
                    ?: defClean.ifBlank { normalizeDiscoverBareJid(availableAccounts.firstOrNull()?.jid.orEmpty()) }
            }
            else -> {
                defClean.ifBlank {
                    normalizeDiscoverBareJid(
                        availableAccounts.firstOrNull { it.isActive }?.jid
                            ?: availableAccounts.firstOrNull()?.jid.orEmpty()
                    )
                }
            }
        }
    }

    var chosenAccountJid by remember(action, initialChoice) {
        mutableStateOf(initialChoice)
    }

    val chosenNorm = normalizeDiscoverBareJid(chosenAccountJid)
    var saveToBookmarks by remember(action, chosenNorm) {
        mutableStateOf(bookmarkedAccountsSet.contains(chosenNorm))
    }
    var autoJoin by remember(action, chosenNorm) {
        mutableStateOf(autoJoinAccountsSet.contains(chosenNorm))
    }

    val titleIcon = when (action) {
        is PendingDiscoverAccountAction.SaveDirectoryRoom -> Icons.Default.Bookmark
        is PendingDiscoverAccountAction.OpenRoom -> Icons.Default.Check
        is PendingDiscoverAccountAction.JoinDirectoryRoom,
        is PendingDiscoverAccountAction.JoinDiscoveredRoom -> Icons.AutoMirrored.Filled.Login
    }
    val titleText = when (action) {
        is PendingDiscoverAccountAction.SaveDirectoryRoom -> strings.saveRoomBtn
        is PendingDiscoverAccountAction.OpenRoom -> strings.openChatBtn
        is PendingDiscoverAccountAction.JoinDirectoryRoom,
        is PendingDiscoverAccountAction.JoinDiscoveredRoom -> strings.joinRoomBtn
    }
    val confirmText = when (action) {
        is PendingDiscoverAccountAction.SaveDirectoryRoom -> {
            if (bookmarkedAccountsSet.contains(normalizeDiscoverBareJid(chosenAccountJid))) {
                strings.removeBookmark
            } else {
                strings.saveRoomBtn
            }
        }
        is PendingDiscoverAccountAction.OpenRoom -> strings.openChatBtn
        is PendingDiscoverAccountAction.JoinDirectoryRoom,
        is PendingDiscoverAccountAction.JoinDiscoveredRoom -> strings.joinRoomBtn
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = titleIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (showAccountPicker) "$titleText • ${strings.selectAccountLabel}" else titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = action.roomName.ifBlank { action.roomJid },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = action.roomJid,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showAccountPicker) {
                    availableAccounts.forEach { acc ->
                        val cleanJid = normalizeDiscoverBareJid(acc.jid)
                        val isSelected = chosenAccountJid.equals(cleanJid, ignoreCase = true)
                        val status = accountConnectionStatuses[cleanJid] ?: ConnectionStatus.DISCONNECTED
                        val dotColor = when {
                            !acc.isActive -> OfflineGray
                            status == ConnectionStatus.CONNECTED -> OnlineGreen
                            status == ConnectionStatus.CONNECTING || status == ConnectionStatus.AUTHENTICATING -> AwayAmber
                            status == ConnectionStatus.ERROR -> DndRed
                            else -> OfflineGray
                        }
                        val statusText = when {
                            !acc.isActive -> strings.accountDisabledDesc
                            status == ConnectionStatus.CONNECTED -> strings.statusConnected
                            status == ConnectionStatus.CONNECTING || status == ConnectionStatus.AUTHENTICATING -> strings.statusConnecting
                            else -> strings.statusDisconnected
                        }
                        val isAccJoined = joinedAccountsSet.contains(cleanJid)
                        val isAccBookmarked = bookmarkedAccountsSet.contains(cleanJid)
                        val nickLabel = acc.nickname.ifBlank { acc.username.ifBlank { cleanJid.substringBefore("@") } }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { chosenAccountJid = cleanJid }
                                .testTag("discover_picker_account_$cleanJid")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { chosenAccountJid = cleanJid }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cleanJid,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$nickLabel • $statusText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (action is PendingDiscoverAccountAction.SaveDirectoryRoom && isAccBookmarked) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = strings.savedBadge,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else if (action !is PendingDiscoverAccountAction.SaveDirectoryRoom && isAccJoined) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = OnlineGreen.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = strings.alreadyJoinedBadge,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnlineGreen,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isJoinAction) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { saveToBookmarks = !saveToBookmarks }
                            .testTag("discover_join_bookmark_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (saveToBookmarks) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = null,
                                tint = if (saveToBookmarks) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.saveToFavoritesSwitch,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = saveToBookmarks,
                                onCheckedChange = { saveToBookmarks = it },
                                modifier = Modifier.testTag("discover_join_bookmark_switch")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { autoJoin = !autoJoin }
                            .testTag("discover_join_autojoin_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = null,
                                tint = if (autoJoin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.autoJoinOnConnect,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = autoJoin,
                                onCheckedChange = { autoJoin = it },
                                modifier = Modifier.testTag("discover_join_autojoin_switch")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(chosenAccountJid, saveToBookmarks, autoJoin) },
                enabled = chosenAccountJid.isNotBlank() || availableAccounts.isEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("discover_picker_confirm")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("discover_picker_cancel")
            ) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun ServiceItemCard(
    item: com.ndregil.inchat.data.model.DiscoveredItem,
    onClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val serviceType = XmppServiceType.resolve(item)
    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .claySurface(
                shape = RoundedCornerShape(18.dp),
                isDark = isClayDark,
                tintColor = MaterialTheme.colorScheme.surface,
                elevation = 5.dp,
                borderWidth = 1.2.dp,
                cornerRadius = 18.dp,
                accentGlow = MaterialTheme.colorScheme.primary
            )
            .testTag("service_item_${item.jid}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clayOrb(
                        shape = CircleShape,
                        ringColor = MaterialTheme.colorScheme.primary,
                        isDark = isClayDark,
                        elevation = 4.dp
                    )
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = serviceType.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { item.jid },
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.jid,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.node.isNullOrBlank()) {
                    Text(
                        text = "${strings.nodePrefix} ${item.node}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = serviceType.badgeLabel(strings),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = strings.detailDesc,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
