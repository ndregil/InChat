package com.ndregil.inchat.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Login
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
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
// Compose BOM 2024.10.00 (UI 1.7.x) belum menyediakan LocalClipboard (Compose 1.8+),
// sehingga LocalClipboardManager tetap dipertahankan agar kompatibel dengan versi proyek.
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.PublicDirectoryRoom
import com.ndregil.inchat.data.model.ServerDiscoResult
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.components.DiscoveredRoomCardItem
import com.ndregil.inchat.ui.components.RoomAvatarBadge
import com.ndregil.inchat.ui.components.XmppServiceType
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDirectoryScreen(
    directoryRooms: List<PublicDirectoryRoom>,
    discoveredServices: List<com.ndregil.inchat.data.model.DiscoveredItem>,
    joinedRooms: List<XmppRoom>,
    isLoading: Boolean,
    isServicesLoading: Boolean,
    serverDomain: String,
    onRefresh: (String) -> Unit,
    onDiscoverLocal: () -> Unit,
    onJoinRoom: (PublicDirectoryRoom) -> Unit,
    onSaveRoom: ((PublicDirectoryRoom) -> Unit)? = null,
    onSelectJoinedRoom: (String) -> Unit,
    onOpenCreateRoom: (() -> Unit)? = null,
    serverDiscoResult: ServerDiscoResult = ServerDiscoResult(),
    isDiscoServerLoading: Boolean = false,
    onDiscoServer: (String, String?) -> Unit = { _, _ -> },
    onJoinDiscoveredRoom: ((com.ndregil.inchat.data.model.DiscoveredRoom) -> Unit)? = null,
    avatarRevision: Int = 0,
    getRoomAvatar: ((String) -> ByteArray?)? = null,
    onOpenDrawer: (() -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    // Compose BOM 2024.10.00 belum memiliki LocalClipboard (Compose 1.8+); pertahankan LocalClipboardManager.
    val clipboardManager = LocalClipboardManager.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var discoInput by rememberSaveable(serverDiscoResult.targetJid) {
        mutableStateOf(serverDiscoResult.targetJid)
    }
    var discoFilterQuery by rememberSaveable { mutableStateOf("") }
    var activeDiscoNode by rememberSaveable { mutableStateOf<String?>(null) }
    val discoHistory = remember { mutableStateListOf<Pair<String, String?>>() }
    var showComplianceDialog by remember { mutableStateOf(false) }
    var discoveryMode by rememberSaveable { mutableIntStateOf(0) } // 0: Global Search, 1: Disco Server, 2: Local Services
    var selectedService by remember { mutableStateOf<com.ndregil.inchat.data.model.DiscoveredItem?>(null) }

    var hasRequestedInitialDirectory by rememberSaveable { mutableStateOf(false) }
    var lastDispatchedSearchQuery by rememberSaveable { mutableStateOf(searchQuery) }

    fun dispatchDirectorySearch(query: String) {
        lastDispatchedSearchQuery = query
        onRefresh(query)
    }

    LaunchedEffect(discoveryMode) {
        if (discoveryMode == 0 && !hasRequestedInitialDirectory) {
            hasRequestedInitialDirectory = true
            if (directoryRooms.isEmpty() && !isLoading) {
                dispatchDirectorySearch("")
            }
        }
    }

    LaunchedEffect(searchQuery, discoveryMode) {
        if (discoveryMode != 0) return@LaunchedEffect
        if (searchQuery == lastDispatchedSearchQuery) return@LaunchedEffect
        delay(400L)
        if (searchQuery != lastDispatchedSearchQuery) {
            dispatchDirectorySearch(searchQuery)
        }
    }

    fun triggerDisco(target: String, node: String? = null, pushHistory: Boolean = false) {
        val clean = target.trim()
        if (clean.isBlank()) return
        val currentTarget = serverDiscoResult.targetJid.trim()
        val currentNode = activeDiscoNode
        if (pushHistory && currentTarget.isNotBlank() &&
            (!currentTarget.equals(clean, ignoreCase = true) || currentNode != node)
        ) {
            discoHistory.add(currentTarget to currentNode)
        } else if (!pushHistory) {
            discoHistory.clear()
        }
        discoInput = clean
        discoFilterQuery = ""
        activeDiscoNode = node
        onDiscoServer(clean, node)
    }

    selectedService?.let { service ->
        val serviceType = XmppServiceType.resolve(service)

        AlertDialog(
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

                    if (serviceType.isMuc && onOpenCreateRoom != null) {
                        OutlinedButton(
                            onClick = {
                                selectedService = null
                                onOpenCreateRoom()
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

    if (showComplianceDialog) {
        com.ndregil.inchat.ui.components.ComplianceSuiteDialog(
            serviceName = if (discoveryMode == 0) "search.jabber.network" else serverDomain,
            onDismiss = { showComplianceDialog = false }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CompactTopBar(
                navigationIcon = {
                    if (onOpenDrawer != null) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .size(44.dp)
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
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                strings.discoverTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 19.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (discoveryMode) {
                                    0 -> "search.jabber.network"
                                    1 -> serverDiscoResult.targetJid.ifBlank { strings.xmppServiceDiscoveryTitle }
                                    else -> serverDomain
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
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
                                0 -> dispatchDirectorySearch(searchQuery)
                                1 -> {
                                    val hasResult = serverDiscoResult.targetJid.isNotBlank()
                                    val target = if (hasResult) {
                                        serverDiscoResult.targetJid
                                    } else {
                                        discoInput.trim()
                                    }
                                    val node = if (hasResult) activeDiscoNode else null
                                    if (target.isNotBlank()) {
                                        onDiscoServer(target, node)
                                    }
                                }
                                else -> onDiscoverLocal()
                            }
                        },
                        modifier = Modifier.size(44.dp)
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 10.dp)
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
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Tab(
                    selected = discoveryMode == 0,
                    onClick = {
                        if (discoveryMode != 0) discoHistory.clear()
                        discoveryMode = 0
                    },
                    modifier = Modifier.height(38.dp),
                    text = { Text(strings.globalSearchTab, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                Tab(
                    selected = discoveryMode == 1,
                    onClick = {
                        if (discoveryMode != 1) discoHistory.clear()
                        discoveryMode = 1
                    },
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("tab_discover_server"),
                    text = { Text(strings.discoServerTab, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                Tab(
                    selected = discoveryMode == 2,
                    onClick = {
                        if (discoveryMode != 2) discoHistory.clear()
                        discoveryMode = 2
                        onDiscoverLocal()
                    },
                    modifier = Modifier.height(38.dp),
                    text = { Text(strings.localServicesTab, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }

            val focusManager = LocalFocusManager.current
            val quickKeywords = remember(strings) { listOf(strings.allRooms) + strings.discoverQuickKeywords }

            val uniqueDirectoryRooms = remember(directoryRooms) {
                directoryRooms.distinctBy { it.jid }
            }

            if (discoveryMode == 0) {
                // Material 3 Docked Search Bar (compact height)
                DockedSearchBar(
                    inputField = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = strings.searchRoomDirPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            dispatchDirectorySearch(searchQuery)
                                            focusManager.clearFocus()
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("search_directory_input")
                                )
                            }
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        dispatchDirectorySearch("")
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.clearSearch,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    dispatchDirectorySearch(searchQuery)
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = strings.searchHint,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    },
                    expanded = false,
                    onExpandedChange = {},
                    shape = RoundedCornerShape(22.dp),
                    colors = SearchBarDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {}

                // Quick Topic Filter Chips
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(quickKeywords) { kw ->
                        val isSelected = (kw == strings.allRooms && searchQuery.isBlank()) || (searchQuery.equals(kw, ignoreCase = true))
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val target = if (kw == strings.allRooms) "" else kw
                                searchQuery = target
                                dispatchDirectorySearch(target)
                            },
                            label = { Text(kw, fontSize = 12.sp) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) strings.popularGlobalRooms else "${strings.searchResultsFor} '$searchQuery':",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${uniqueDirectoryRooms.size} ${strings.roomsUnit}",
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (discoveryMode == 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = discoInput,
                        onValueChange = { discoInput = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = strings.discoDomainPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = if (discoInput.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { discoInput = "" },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.clearSearch,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                triggerDisco(discoInput)
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("disco_server_input")
                    )

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            triggerDisco(discoInput)
                        },
                        enabled = discoInput.isNotBlank() && !isDiscoServerLoading,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("btn_disco_server")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.discoBtn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (discoHistory.isNotEmpty()) {
                    val parentTarget = discoHistory.last()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                val backTarget = discoHistory.removeAt(discoHistory.lastIndex)
                                discoInput = backTarget.first
                                discoFilterQuery = ""
                                activeDiscoNode = backTarget.second
                                onDiscoServer(backTarget.first, backTarget.second)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.backTo} ${parentTarget.first}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Router, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.serverServicesTitle} $serverDomain",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.serverServicesSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(
                            onClick = onDiscoverLocal,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = strings.rescanAction, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        }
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
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when (discoveryMode) {
                                0 -> strings.loadingGlobalRooms
                                1 -> "${strings.discoveringServer} ${discoInput.trim().ifBlank { strings.serverFallback }}..."
                                else -> "${strings.scanningLocalServer} $serverDomain..."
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
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isBlank()) strings.noRoomsFound else "${strings.noRoomsFoundFor} '$searchQuery'",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.tryOtherKeywordsDiscover,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    searchQuery = ""
                                    dispatchDirectorySearch("")
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.showPopularRooms)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp, top = 4.dp)
                    ) {
                        items(uniqueDirectoryRooms, key = { it.jid }) { roomItem ->
                            val isAlreadyJoined = joinedRooms.any { it.jid.equals(roomItem.jid, ignoreCase = true) && it.isJoined }
                            val isBookmarked = joinedRooms.any { it.jid.equals(roomItem.jid, ignoreCase = true) && it.isBookmarked }
                            val avatarBytes = remember(roomItem.jid, avatarRevision, getRoomAvatar) {
                                getRoomAvatar?.invoke(roomItem.jid)
                            }
                            DirectoryRoomCard(
                                roomItem = roomItem,
                                isAlreadyJoined = isAlreadyJoined,
                                isBookmarked = isBookmarked,
                                avatarBytes = avatarBytes,
                                onSelectJoinedRoom = onSelectJoinedRoom,
                                onJoinRoom = onJoinRoom,
                                onSaveRoom = onSaveRoom
                            )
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
                    base.distinctBy { it.jid to it.node.orEmpty() }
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
                                        val hasResult = serverDiscoResult.targetJid.isNotBlank()
                                        val target = if (hasResult) serverDiscoResult.targetJid else discoInput.trim()
                                        val node = if (hasResult) activeDiscoNode else null
                                        if (target.isNotBlank()) onDiscoServer(target, node)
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
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = null,
                                    modifier = Modifier.size(52.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.discoEmptyTitle,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.discoEmptyDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    serverDiscoResult.services.isEmpty() && serverDiscoResult.rooms.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "${strings.noItemsOnServer} ${serverDiscoResult.targetJid}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                if (serverDiscoResult.serverIdentity.isNotBlank() || serverDiscoResult.features.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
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
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("disco_server_results_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp, top = 4.dp)
                        ) {
                            item(key = "disco_summary_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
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
                                    val countParts = buildList {
                                        if (serverDiscoResult.services.isNotEmpty()) add("${serverDiscoResult.services.size} ${strings.servicesUnit}")
                                        if (serverDiscoResult.rooms.isNotEmpty()) add("${serverDiscoResult.rooms.size} ${strings.roomsUnit}")
                                    }.joinToString(" • ")
                                    Text(
                                        text = countParts,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            val totalDiscoItems = serverDiscoResult.services.size + serverDiscoResult.rooms.size
                            if (totalDiscoItems > 6 || discoFilterQuery.isNotEmpty()) {
                                item(key = "disco_rooms_filter") {
                                    val filterTotalLabel = buildList {
                                        if (serverDiscoResult.services.isNotEmpty()) add("${serverDiscoResult.services.size} ${strings.servicesUnit}")
                                        if (serverDiscoResult.rooms.isNotEmpty()) add("${serverDiscoResult.rooms.size} ${strings.roomsUnit}")
                                    }.joinToString(", ")
                                    OutlinedTextField(
                                        value = discoFilterQuery,
                                        onValueChange = { discoFilterQuery = it },
                                        singleLine = true,
                                        placeholder = {
                                            Text(
                                                text = "${strings.filterResultsPlaceholder} ($filterTotalLabel)...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = if (discoFilterQuery.isNotEmpty()) {
                                            {
                                                IconButton(
                                                    onClick = { discoFilterQuery = "" },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = strings.resetFilter)
                                                }
                                            }
                                        } else null,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                    )
                                }
                            }

                            if (discoFilterQuery.isNotBlank() && filteredServices.isEmpty() && filteredRooms.isEmpty()) {
                                item(key = "disco_filter_empty") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp),
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Tidak ada hasil untuk '${discoFilterQuery.trim()}'",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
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
                                    key = { "svc_${it.jid}_${it.node.orEmpty()}" }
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
                                    val isAlreadyJoined = joinedRooms.any { it.jid.equals(room.jid, ignoreCase = true) && it.isJoined }
                                    val isBookmarked = joinedRooms.any { it.jid.equals(room.jid, ignoreCase = true) && it.isBookmarked }
                                    val avatarBytes = remember(room.jid, avatarRevision, getRoomAvatar) {
                                        getRoomAvatar?.invoke(room.jid)
                                    }
                                    DiscoveredRoomCardItem(
                                        room = room,
                                        isAlreadyJoined = isAlreadyJoined,
                                        isBookmarked = isBookmarked,
                                        avatarBytes = avatarBytes,
                                        onJoin = {
                                            if (onJoinDiscoveredRoom != null) {
                                                onJoinDiscoveredRoom(room)
                                            } else {
                                                onJoinRoom(room.toPublicDirectoryRoom())
                                            }
                                        },
                                        onOpen = { onSelectJoinedRoom(room.jid) },
                                        onBookmark = onSaveRoom?.let { saveFn ->
                                            { saveFn(room.toPublicDirectoryRoom()) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Local Services (discoveryMode == 2)
                val uniqueDiscoveredServices = remember(discoveredServices) {
                    discoveredServices.distinctBy { it.jid to it.node.orEmpty() }
                }
                if (uniqueDiscoveredServices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = strings.noLocalServicesTitle,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${strings.noLocalServicesDesc} $serverDomain",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onDiscoverLocal,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.scanServerServicesBtn)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp, top = 4.dp)
                    ) {
                        items(uniqueDiscoveredServices, key = { it.jid + "_" + (it.node ?: "") }) { serviceItem ->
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
    isBookmarked: Boolean = false
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val contactFontSizeSp = LocalThemePreferences.current.contactFontSizeSp
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("directory_room_${roomItem.jid}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                    size = 46.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = roomItem.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = contactFontSizeSp.sp,
                        lineHeight = (contactFontSizeSp * 1.3f).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = roomItem.jid,
                        fontSize = (contactFontSizeSp - 2f).coerceAtLeast(12f).sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (roomItem.isPasswordProtected) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.passwordProtectedLabel,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (roomItem.isMembersOnly) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = strings.membersOnlyLabel,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${roomItem.occupantsCount}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = roomItem.description.ifBlank { strings.noDescriptionAvailable },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            val displayCategory = when {
                roomItem.category.isBlank() || roomItem.category.equals("General", ignoreCase = true) -> null
                roomItem.category.equals("Private / Password", ignoreCase = true) -> strings.passwordProtectedLabel
                roomItem.category.equals("Members Only", ignoreCase = true) -> strings.membersOnlyLabel
                else -> roomItem.category
            }
            if (displayCategory != null) {
                Text(
                    text = "${strings.infoPrefix} $displayCategory",
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSaveRoom != null) {
                    // Catatan: pemanggil (onSaveRoom) bertanggung jawab melakukan logika toggle bookmark saat isBookmarked = true.
                    OutlinedButton(
                        onClick = { onSaveRoom(roomItem) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBookmarked) strings.savedBadge else strings.saveRoomBtn, fontSize = 12.sp)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (isAlreadyJoined) {
                    Button(
                        onClick = { onSelectJoinedRoom(roomItem.jid) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.openChatBtn, fontSize = 12.sp)
                    }
                } else {
                    Button(
                        onClick = { onJoinRoom(roomItem) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.joinRoomBtn, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ServiceItemCard(
    item: com.ndregil.inchat.data.model.DiscoveredItem,
    onClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val serviceType = XmppServiceType.resolve(item)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_item_${item.jid}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = serviceType.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { item.jid },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.jid,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.node.isNullOrBlank()) {
                    Text(
                        text = "${strings.nodePrefix} ${item.node}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = serviceType.badgeLabel(strings),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = strings.detailDesc,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
