package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.AttachmentSendDialog
import com.ndregil.inchat.ui.components.ClientCapsBadge
import com.ndregil.inchat.ui.components.ClientCapsDialog
import com.ndregil.inchat.ui.components.ClientCapsIcon
import com.ndregil.inchat.ui.components.PendingAttachment
import com.ndregil.inchat.ui.components.groupItemsByAccountJid
import com.ndregil.inchat.ui.components.jidAccordionSections
import com.ndregil.inchat.ui.components.resolvePendingAttachment
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.OfflineGray
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import java.util.Locale
import kotlinx.coroutines.launch

private fun isContactOnlineCategory(presence: UserPresence): Boolean =
    presence != UserPresence.OFFLINE

private fun normalizeContactCompositeKey(accountJid: String, jid: String): String =
    "${accountJid.trim().substringBefore("/").lowercase()}|${jid.trim().substringBefore("/").lowercase()}"

private fun resolveContactPresenceTab(
    explicitTab: String?,
    onlineCount: Int,
    offlineCount: Int,
    isSearching: Boolean
): String {
    val base = explicitTab ?: if (onlineCount > 0 || offlineCount == 0) "ONLINE" else "OFFLINE"
    if (isSearching) {
        if (base != "OFFLINE" && onlineCount == 0 && offlineCount > 0) return "OFFLINE"
        if (base == "OFFLINE" && offlineCount == 0 && onlineCount > 0) return "ONLINE"
    }
    return base
}

private fun parseHexColorOrDefault(hex: String, fallback: Color): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(fallback)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterContactsScreen(
    viewModel: XmppViewModel,
    onStartDirectChat: ((jid: String, name: String) -> Unit)? = null,
    themePrefs: ThemePreferences = ThemePreferences(),
    onOpenDrawer: (() -> Unit)? = null,
    initialSubTab: Int = 1,
    subTabRequestToken: Int = 0,
    modifier: Modifier = Modifier,
    onStartDirectChatWithAccount: ((jid: String, name: String, accountJid: String?) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val pagerState = rememberPagerState(initialPage = initialSubTab.coerceIn(0, 1)) { 2 }
    LaunchedEffect(subTabRequestToken) {
        if (subTabRequestToken > 0) pagerState.animateScrollToPage(initialSubTab.coerceIn(0, 1))
    }
    val selectedSubTab = pagerState.currentPage
    val contacts by viewModel.rosterContacts.collectAsStateWithLifecycle()
    val blockedJids by viewModel.blockedJids.collectAsStateWithLifecycle()
    val blockedJidsByAccount by viewModel.blockedJidsByAccount.collectAsStateWithLifecycle()
    val pendingSubscriptionRequests by viewModel.pendingSubscriptionRequests.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val distinctSavedAccounts = remember(savedAccounts) {
        savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    val isRosterLoading by viewModel.isRosterLoading.collectAsStateWithLifecycle()
    val isAddingContact by viewModel.isAddingContact.collectAsStateWithLifecycle()
    val addContactError by viewModel.addContactError.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val accountConnectionStatuses by viewModel.accountConnectionStatuses.collectAsStateWithLifecycle()
    val avatarRevision by viewModel.avatarRevision.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val isPublishingStory by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val storyPublishError by viewModel.storyPublishError.collectAsStateWithLifecycle()
    val myAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()

    val pendingRequestsList = remember(pendingSubscriptionRequests) {
        pendingSubscriptionRequests.entries
            .flatMap { (acct, jids) -> jids.map { jid -> acct to jid } }
            .sortedBy { "${it.first.lowercase()}|${it.second.lowercase()}" }
    }

    val ownJids = remember(savedAccounts, currentAccount.jid) {
        buildSet {
            val focusedClean = currentAccount.jid.trim().substringBefore("/").lowercase()
            if (focusedClean.isNotBlank()) add(focusedClean)
            savedAccounts.forEach { acc ->
                val clean = acc.jid.trim().substringBefore("/").lowercase()
                if (clean.isNotBlank()) add(clean)
            }
        }
    }

    val context = LocalContext.current

    LaunchedEffect(storyPublishError) {
        val err = storyPublishError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearStoryPublishError()
        }
    }
    var selectedFileTargetJid by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFileTargetAccountJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingContactAttachment by remember { mutableStateOf<PendingAttachment?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetJid = selectedFileTargetJid
        if (uri != null && !targetJid.isNullOrBlank()) {
            pendingContactAttachment = resolvePendingAttachment(
                context = context,
                uri = uri,
                targetJid = targetJid
            )
        } else {
            selectedFileTargetJid = null
            selectedFileTargetAccountJid = null
        }
    }

    var isSearchVisible by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = isSearchVisible && selectedSubTab == 1) {
        isSearchVisible = false
        searchQuery = ""
    }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var contactToRename by remember { mutableStateOf<RosterContact?>(null) }
    var contactToDelete by remember { mutableStateOf<RosterContact?>(null) }
    var contactToBlock by remember { mutableStateOf<RosterContact?>(null) }
    var selectedCapsContactKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCapsContact = remember(selectedCapsContactKey, contacts) {
        selectedCapsContactKey?.let { key ->
            contacts.find { normalizeContactCompositeKey(it.accountJid, it.jid) == key }
        }
    }

    val isContactBlockedForAccount: (RosterContact) -> Boolean = remember(blockedJids, blockedJidsByAccount) {
        { contact ->
            val bare = contact.jid.trim().substringBefore("/").lowercase()
            val acctKey = contact.accountJid.trim().substringBefore("/").lowercase()
            if (acctKey.isNotBlank() && blockedJidsByAccount.containsKey(acctKey)) {
                blockedJidsByAccount[acctKey]?.contains(bare) == true
            } else {
                blockedJids.contains(bare)
            }
        }
    }

    // Filter contacts based on search query and deduplicate per account+bare JID to guarantee unique LazyColumn keys
    val filteredContacts = remember(contacts, searchQuery) {
        contacts.filter { contact ->
            searchQuery.isBlank() ||
                contact.name.contains(searchQuery, ignoreCase = true) ||
                contact.jid.contains(searchQuery, ignoreCase = true) ||
                contact.accountJid.contains(searchQuery, ignoreCase = true) ||
                contact.groups.any { it.contains(searchQuery, ignoreCase = true) }
        }.distinctBy { normalizeContactCompositeKey(it.accountJid, it.jid) }
    }

    var expandedContactAccounts by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var contactPresenceTabByAccount by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    val groupedContacts = remember(filteredContacts, distinctSavedAccounts, currentAccount.jid, searchQuery) {
        groupItemsByAccountJid(
            items = filteredContacts,
            accountJidSelector = { it.accountJid },
            savedAccounts = distinctSavedAccounts,
            fallbackAccountJid = currentAccount.jid,
            includeEmptySavedAccounts = searchQuery.isBlank() && distinctSavedAccounts.size > 1,
            defaultGroupLabel = strings.activeAccountBadge
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                CompactTopBar(
                    navigationIcon = {
                        if (onOpenDrawer != null) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_open_drawer_roster")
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
                        if (isSearchVisible && selectedSubTab == 1) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = strings.searchContacts,
                                                fontSize = 14.sp,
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
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            searchQuery = ""
                                            isSearchVisible = false
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = strings.close,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = when (selectedSubTab) {
                                    0 -> strings.storiesTab
                                    else -> strings.contactsTab
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        when (selectedSubTab) {
                            0 -> {
                                // Stories tab actions
                                if (isPublishingStory) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 12.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            1 -> {
                                IconButton(
                                    onClick = {
                                        viewModel.clearAddContactError()
                                        showAddDialog = true
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("top_add_contact_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = strings.addContact,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isSearchVisible) {
                                            isSearchVisible = false
                                            searchQuery = ""
                                        } else {
                                            isSearchVisible = true
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = strings.searchContacts,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.refreshRoster() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("refresh_roster_button")
                                ) {
                                    if (isRosterLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(19.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = strings.refreshRoster,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
                TabRow(
                    selectedTabIndex = selectedSubTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                        modifier = Modifier.height(48.dp),
                        text = {
                            val unseenCount = remember(stories, ownJids) {
                                stories.filter {
                                    val clean = it.senderJid.trim().substringBefore("/").lowercase()
                                    !it.isMine && !ownJids.contains(clean) && !it.isViewed
                                }.map {
                                    val acctKey = it.accountJid.trim().substringBefore("/").lowercase()
                                    val bareSender = it.senderJid.trim().substringBefore("/").lowercase()
                                    "$acctKey|$bareSender"
                                }.distinct().size
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.storiesTab)
                                if (unseenCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                        modifier = Modifier.height(48.dp),
                        text = { Text(strings.contactsTab) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (selectedSubTab) {
                0 -> {
                    // Stories tab handles creation directly inside content card
                }
                1 -> {
                    FloatingActionButton(
                        onClick = {
                            viewModel.clearAddContactError()
                            showAddDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_contact_fab")
                    ) {
                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = strings.addContact)
                    }
                }
            }
        }
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = false,
            beyondViewportPageCount = 1
        ) { page ->
            when (page) {
                0 -> {
                    // Stories / Status Tab Content (WhatsApp-style)
                    StoriesTabContent(
                        stories = stories,
                        contacts = contacts,
                        myAvatar = myAvatar,
                        myNickname = currentAccount.nickname.ifBlank { currentAccount.jid.substringBefore("@") },
                        myJid = currentAccount.jid,
                        ownJids = ownJids,
                        onPublishStory = { text, mediaUri, bgColor ->
                            viewModel.publishStory(text, mediaUri, bgColor, currentAccount.jid.ifBlank { null })
                        },
                        onDeleteStory = { storyId ->
                            viewModel.deleteStory(storyId)
                        },
                        onMarkViewed = { storyId ->
                            viewModel.markStoryViewed(storyId)
                        },
                        onStartDirectChat = onStartDirectChat,
                        onStartDirectChatWithAccount = onStartDirectChatWithAccount,
                        onOpenTextComposer = { viewModel.openTextStoryComposer(currentAccount.jid.ifBlank { null }) },
                        onOpenMediaComposer = { uri -> viewModel.openMediaStoryComposer(uri, currentAccount.jid.ifBlank { null }) },
                        isPublishing = isPublishingStory,
                        paddingValues = paddingValues
                    )
                }
                1 -> {
                    // Kontak Tab Content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(horizontal = 10.dp)
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))

                        // Contact List (with scrollable pending requests) or Empty State
                        if (filteredContacts.isEmpty() && pendingRequestsList.isEmpty()) {
                            val hasSearch = searchQuery.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (hasSearch) strings.contactNotFound else strings.noContactsYet,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (hasSearch) strings.tryAnotherKeyword else strings.noContactsDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!hasSearch) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = {
                                                viewModel.clearAddContactError()
                                                showAddDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(strings.addContact)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f)
                                    .testTag("roster_contact_list"),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                if (pendingRequestsList.isNotEmpty()) {
                                    item(key = "pending_subscription_requests_section") {
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                                .clayCard(
                                                    cornerRadius = 16.dp,
                                                    tintColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    elevation = 5.dp,
                                                    accentGlow = MaterialTheme.colorScheme.secondary
                                                )
                                                .testTag("pending_subscription_requests_card"),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "${strings.pendingRequestsTitle} (${pendingRequestsList.size})",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                pendingRequestsList.forEach { (acctJid, requesterJid) ->
                                                    val reqAcct = acctJid.ifBlank { null }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = requesterJid,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (distinctSavedAccounts.size > 1 && acctJid.isNotBlank()) {
                                                                Text(
                                                                    text = String.format(strings.viaAccountPrefix, acctJid),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                        OutlinedButton(
                                                            onClick = {
                                                                viewModel.rejectSubscriptionRequest(requesterJid, reqAcct) { res ->
                                                                    val msg = if (res.isSuccess) {
                                                                        strings.subscriptionRejectedToast
                                                                    } else {
                                                                        res.exceptionOrNull()?.localizedMessage ?: strings.rejectRequestBtn
                                                                    }
                                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                                }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = Modifier
                                                                .height(48.dp)
                                                                .testTag("btn_reject_sub_${if (acctJid.isNotBlank()) "${acctJid}_" else ""}$requesterJid")
                                                        ) {
                                                            Text(strings.rejectRequestBtn, fontSize = 12.sp)
                                                        }
                                                        Button(
                                                            onClick = {
                                                                viewModel.acceptSubscriptionRequest(requesterJid, reqAcct) { res ->
                                                                    val msg = if (res.isSuccess) {
                                                                        strings.subscriptionAcceptedToast
                                                                    } else {
                                                                        res.exceptionOrNull()?.localizedMessage ?: strings.acceptRequestBtn
                                                                    }
                                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                                }
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                            modifier = Modifier
                                                                .height(48.dp)
                                                                .testTag("btn_accept_sub_${if (acctJid.isNotBlank()) "${acctJid}_" else ""}$requesterJid")
                                                        ) {
                                                            Text(strings.acceptRequestBtn, fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (filteredContacts.isEmpty()) {
                                    item(key = "empty_contacts_with_pending") {
                                        val hasSearch = searchQuery.isNotBlank()
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(48.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = if (hasSearch) strings.contactNotFound else strings.noContactsYet,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.titleMedium,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = if (hasSearch) strings.tryAnotherKeyword else strings.noContactsDesc,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                } else {
                                    jidAccordionSections(
                                        groups = groupedContacts,
                                        expandedKeys = expandedContactAccounts,
                                        onToggleGroup = { key, expanded ->
                                            expandedContactAccounts = expandedContactAccounts + (key to expanded)
                                        },
                                        sectionTagPrefix = "contacts",
                                        accountConnectionStatuses = accountConnectionStatuses,
                                        getAccountAvatar = { jid -> viewModel.getAccountAvatar(jid) },
                                        avatarRevision = avatarRevision,
                                        subtitleForGroup = { g ->
                                            val onlineCount = g.items.count { isContactOnlineCategory(it.presence) }
                                            if (onlineCount > 0) "$onlineCount ${strings.presenceOnlineBadge.lowercase()}" else null
                                        },
                                        forceExpandMatching = searchQuery.isNotBlank(),
                                        defaultExpanded = distinctSavedAccounts.size <= 1,
                                        emptySectionText = strings.emptyAccountSectionLabel,
                                        itemKey = { _, contact -> normalizeContactCompositeKey(contact.accountJid, contact.jid) },
                                        showGroupHeaderExtra = { it.items.isNotEmpty() },
                                        groupHeaderExtraContent = { g ->
                                            val onlineCount = g.items.count { isContactOnlineCategory(it.presence) }
                                            val offlineCount = g.items.size - onlineCount
                                            val effectiveTab = resolveContactPresenceTab(
                                                explicitTab = contactPresenceTabByAccount[g.accountKey],
                                                onlineCount = onlineCount,
                                                offlineCount = offlineCount,
                                                isSearching = searchQuery.isNotBlank()
                                            )
                                            val isOnlineSelected = effectiveTab != "OFFLINE"
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                border = BorderStroke(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 2.dp, bottom = 4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(3.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(
                                                                if (isOnlineSelected) MaterialTheme.colorScheme.surface
                                                                else Color.Transparent
                                                            )
                                                            .then(
                                                                if (isOnlineSelected) {
                                                                    Modifier.border(
                                                                        1.dp,
                                                                        OnlineGreen.copy(alpha = 0.45f),
                                                                        RoundedCornerShape(9.dp)
                                                                    )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            )
                                                            .clickable {
                                                                contactPresenceTabByAccount =
                                                                    contactPresenceTabByAccount + (g.accountKey to "ONLINE")
                                                            }
                                                            .testTag("contacts_tab_online_${g.accountKey}"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(OnlineGreen)
                                                            )
                                                            Text(
                                                                text = "${strings.presenceOnlineBadge} ($onlineCount)",
                                                                fontSize = 12.5.sp,
                                                                fontWeight = if (isOnlineSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (isOnlineSelected) {
                                                                    MaterialTheme.colorScheme.onSurface
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                },
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(
                                                                if (!isOnlineSelected) MaterialTheme.colorScheme.surface
                                                                else Color.Transparent
                                                            )
                                                            .then(
                                                                if (!isOnlineSelected) {
                                                                    Modifier.border(
                                                                        1.dp,
                                                                        OfflineGray.copy(alpha = 0.45f),
                                                                        RoundedCornerShape(9.dp)
                                                                    )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            )
                                                            .clickable {
                                                                contactPresenceTabByAccount =
                                                                    contactPresenceTabByAccount + (g.accountKey to "OFFLINE")
                                                            }
                                                            .testTag("contacts_tab_offline_${g.accountKey}"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(OfflineGray)
                                                            )
                                                            Text(
                                                                text = "${strings.presenceOffline} ($offlineCount)",
                                                                fontSize = 12.5.sp,
                                                                fontWeight = if (!isOnlineSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (!isOnlineSelected) {
                                                                    MaterialTheme.colorScheme.onSurface
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                },
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        groupItemsSelector = { g ->
                                            val onlineCount = g.items.count { isContactOnlineCategory(it.presence) }
                                            val offlineCount = g.items.size - onlineCount
                                            val effectiveTab = resolveContactPresenceTab(
                                                explicitTab = contactPresenceTabByAccount[g.accountKey],
                                                onlineCount = onlineCount,
                                                offlineCount = offlineCount,
                                                isSearching = searchQuery.isNotBlank()
                                            )
                                            val wantOnline = effectiveTab != "OFFLINE"
                                            g.items.filter { isContactOnlineCategory(it.presence) == wantOnline }
                                        },
                                        groupEmptyTextSelector = { g ->
                                            if (g.items.isEmpty()) strings.emptyAccountSectionLabel
                                            else strings.noContactsMatchFilter
                                        }
                                    ) { contact ->
                                        val isBlocked = isContactBlockedForAccount(contact)
                                        val contactAcct = contact.accountJid.ifBlank { null }
                                        RosterContactListItem(
                                            contact = contact,
                                            isBlocked = isBlocked,
                                            showAccountBadge = false,
                                            onChatClick = {
                                                if (onStartDirectChatWithAccount != null) {
                                                    onStartDirectChatWithAccount(contact.jid, contact.displayName, contactAcct)
                                                } else if (onStartDirectChat != null) {
                                                    val targetAcct = contactAcct ?: currentAccount.jid
                                                    if (targetAcct.isNotBlank() && !targetAcct.equals(currentAccount.jid, ignoreCase = true)) {
                                                        viewModel.focusAccount(targetAcct) {
                                                            onStartDirectChat(contact.jid, contact.displayName)
                                                        }
                                                    } else {
                                                        onStartDirectChat(contact.jid, contact.displayName)
                                                    }
                                                } else {
                                                    viewModel.startDirectChat(contact.jid, contact.displayName, contactAcct)
                                                }
                                            },
                                            onRenameClick = { contactToRename = contact },
                                            onDeleteClick = { contactToDelete = contact },
                                            onToggleBlockClick = {
                                                if (isBlocked) {
                                                    viewModel.unblockContact(contact.jid, contactAcct) { res ->
                                                        val msg = if (res.isSuccess) {
                                                            strings.contactUnblockedToast
                                                        } else {
                                                            val err = res.exceptionOrNull()?.localizedMessage ?: ""
                                                            if (err.isNotBlank()) "${strings.contactUnblockFailedPrefix} $err" else strings.contactUnblockFailedPrefix
                                                        }
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    contactToBlock = contact
                                                }
                                            },
                                            onCapsClick = {
                                                selectedCapsContactKey = normalizeContactCompositeKey(contact.accountJid, contact.jid)
                                            },
                                            onCallClick = { viewModel.initiate1on1Call(contact.jid, contact.displayName, "Audio", contactAcct) },
                                            onVideoCallClick = { viewModel.initiate1on1Call(contact.jid, contact.displayName, "Video", contactAcct) },
                                            onSendFileClick = {
                                                selectedFileTargetJid = contact.jid
                                                selectedFileTargetAccountJid = contactAcct
                                                filePickerLauncher.launch(arrayOf("*/*"))
                                            },
                                            onResendSubscribeClick = { viewModel.resendSubscriptionRequest(contact.jid, contactAcct) },
                                            themePrefs = themePrefs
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

    // Client Caps Inspector Dialog
    selectedCapsContact?.let { contact ->
        val capsAcct = contact.accountJid.ifBlank { null }
        ClientCapsDialog(
            clientCaps = contact.clientCaps,
            userName = "${contact.displayName} (${contact.jid})",
            targetJid = contact.jid,
            onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, false, capsAcct, callback) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, capsAcct, callback) },
            onDismiss = { selectedCapsContactKey = null }
        )
    }

    // Add Contact Dialog
    if (showAddDialog) {
        val myDomain = currentAccount.domain.ifBlank {
            currentAccount.jid.substringAfter("@", "")
        }
        AddContactDialog(
            myDomain = myDomain,
            isLoading = isAddingContact,
            externalError = addContactError,
            onClearExternalError = { viewModel.clearAddContactError() },
            onDismiss = {
                if (!isAddingContact) {
                    viewModel.clearAddContactError()
                    showAddDialog = false
                }
            },
            onConfirm = { jid, name, group ->
                viewModel.addRosterContact(jid, name, group) {
                    showAddDialog = false
                }
            },
            availableAccounts = distinctSavedAccounts,
            selectedAccountJid = currentAccount.jid,
            accountConnectionStatuses = accountConnectionStatuses,
            onConfirmWithAccount = { jid, name, group, acct ->
                viewModel.addRosterContact(jid, name, group, accountJid = acct) {
                    showAddDialog = false
                }
            }
        )
    }

    // Rename Contact Dialog
    contactToRename?.let { contact ->
        RenameContactDialog(
            currentContact = contact,
            onDismiss = { contactToRename = null },
            onConfirm = { newName ->
                viewModel.renameRosterContact(contact.jid, newName, contact.accountJid.ifBlank { null })
                contactToRename = null
            }
        )
    }

    // Delete Confirmation Dialog
    contactToDelete?.let { contact ->
        ClayAlertDialog(
            onDismissRequest = { contactToDelete = null },
            accentGlow = DndRed,
            title = { Text(strings.deleteContactTitle) },
            text = { Text("${strings.deleteContactConfirmLead}\n\n${contact.displayName} (${contact.jid})") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeRosterContact(contact.jid, contact.accountJid.ifBlank { null })
                        contactToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_contact_button")
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { contactToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Block Contact Confirmation Dialog
    contactToBlock?.let { contact ->
        ClayAlertDialog(
            onDismissRequest = { contactToBlock = null },
            accentGlow = DndRed,
            icon = {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = DndRed
                )
            },
            title = { Text(strings.confirmBlockTitle) },
            text = { Text(String.format(strings.confirmBlockMessage, contact.displayName)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.blockContact(contact.jid, contact.accountJid.ifBlank { null }) { res ->
                            val msg = if (res.isSuccess) {
                                strings.contactBlockedToast
                            } else {
                                val err = res.exceptionOrNull()?.localizedMessage ?: ""
                                if (err.isNotBlank()) "${strings.contactBlockFailedPrefix} $err" else strings.contactBlockFailedPrefix
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        contactToBlock = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DndRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_block_contact_button")
                ) {
                    Text(strings.blockContact)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { contactToBlock = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingContactAttachment?.let { pending ->
        AttachmentSendDialog(
            attachment = pending,
            onDismiss = {
                pendingContactAttachment = null
                selectedFileTargetJid = null
                selectedFileTargetAccountJid = null
            },
            onConfirm = { description ->
                val targetJid = pending.targetJid ?: selectedFileTargetJid
                if (!targetJid.isNullOrBlank()) {
                    viewModel.sendFileToContact(
                        targetJid = targetJid,
                        uri = pending.uri,
                        fileName = pending.fileName,
                        fileSize = pending.fileSize,
                        mimeType = pending.mimeType,
                        description = description,
                        accountJid = selectedFileTargetAccountJid
                    )
                }
                pendingContactAttachment = null
                selectedFileTargetJid = null
                selectedFileTargetAccountJid = null
            }
        )
    }
}

@Composable
fun RosterContactListItem(
    contact: RosterContact,
    isBlocked: Boolean = false,
    onChatClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleBlockClick: (() -> Unit)? = null,
    onCapsClick: () -> Unit = {},
    onCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onSendFileClick: () -> Unit,
    onResendSubscribeClick: (() -> Unit)? = null,
    themePrefs: ThemePreferences = LocalThemePreferences.current,
    showAccountBadge: Boolean = false
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current

    val presenceColor = remember(
        contact.presence,
        themePrefs.isCustomThemeEnabled,
        themePrefs.presenceOnlineColorHex,
        themePrefs.presenceChatColorHex,
        themePrefs.presenceAwayColorHex,
        themePrefs.presenceXaColorHex,
        themePrefs.presenceDndColorHex
    ) {
        val defaultPresenceColor = when (contact.presence) {
            UserPresence.ONLINE -> OnlineGreen
            UserPresence.CHAT -> Color(0xFF0D9488)
            UserPresence.AWAY -> AwayAmber
            UserPresence.XA -> Color(0xFFD97706)
            UserPresence.DND -> DndRed
            UserPresence.OFFLINE -> OfflineGray
        }
        if (themePrefs.isCustomThemeEnabled) {
            when (contact.presence) {
                UserPresence.ONLINE -> parseHexColorOrDefault(themePrefs.presenceOnlineColorHex, defaultPresenceColor)
                UserPresence.CHAT -> parseHexColorOrDefault(themePrefs.presenceChatColorHex, defaultPresenceColor)
                UserPresence.AWAY -> parseHexColorOrDefault(themePrefs.presenceAwayColorHex, defaultPresenceColor)
                UserPresence.XA -> parseHexColorOrDefault(themePrefs.presenceXaColorHex, defaultPresenceColor)
                UserPresence.DND -> parseHexColorOrDefault(themePrefs.presenceDndColorHex, defaultPresenceColor)
                UserPresence.OFFLINE -> OfflineGray
            }
        } else {
            defaultPresenceColor
        }
    }

    val contactNameColor = remember(themePrefs.isCustomThemeEnabled, themePrefs.contactColorHex) {
        if (themePrefs.isCustomThemeEnabled) {
            parseHexColorOrDefault(themePrefs.contactColorHex, Color.Unspecified)
        } else {
            Color.Unspecified
        }
    }

    val isContactDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .claySurface(
                shape = RoundedCornerShape(20.dp),
                isDark = isContactDark,
                tintColor = MaterialTheme.colorScheme.surface,
                elevation = 5.dp,
                borderWidth = 1.2.dp,
                cornerRadius = 20.dp
            )
            .clickable { onChatClick() }
            .testTag("contact_item_${if (contact.accountJid.isNotBlank()) "${contact.accountJid}_" else ""}${contact.jid}"),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // User Avatar with Presence Dot (3D Clay Orb)
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clayOrb(
                                shape = CircleShape,
                                ringColor = MaterialTheme.colorScheme.primary,
                                isDark = isContactDark,
                                elevation = 5.dp
                            )
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val contactBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(contact.avatar)
                        if (contactBmp != null) {
                            Image(
                                bitmap = contactBmp,
                                contentDescription = String.format(strings.avatarOfUserFormat, contact.displayName),
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = contact.displayName.take(2).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 16.sp
                            )
                        }
                    }

                    // Presence Colored Dot
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(presenceColor)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Text Details Column
                Column(modifier = Modifier.weight(1f)) {
                    // Line 1: Display Name + Status Category Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = contact.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = themePrefs.contactFontSizeSp.sp,
                                lineHeight = (themePrefs.contactFontSizeSp * 1.3f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = contactNameColor
                            )
                            if (!contact.nickname.isNullOrBlank() && contact.nickname != contact.name) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = strings.shortNickBadge,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isBlocked) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = DndRed.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = strings.blockedStatusLabel,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DndRed,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = presenceColor.copy(alpha = 0.12f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(presenceColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val localizedPresenceLabel = when (contact.presence) {
                                    UserPresence.ONLINE -> strings.presenceOnline
                                    UserPresence.CHAT -> strings.presenceChat
                                    UserPresence.AWAY -> strings.presenceAway
                                    UserPresence.XA -> strings.presenceXa
                                    UserPresence.DND -> strings.presenceDnd
                                    UserPresence.OFFLINE -> strings.presenceOffline
                                }
                                Text(
                                    text = localizedPresenceLabel,
                                    color = presenceColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Line 2: Bare JID + Client Caps Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contact.jid,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = (themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        ClientCapsBadge(
                            clientCaps = contact.clientCaps,
                            onClick = onCapsClick,
                            showFallbackForUnknown = contact.presence != UserPresence.OFFLINE
                        )
                    }

                    if (showAccountBadge && contact.accountJid.isNotBlank()) {
                        Text(
                            text = String.format(strings.viaAccountPrefix, contact.accountJid),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Line 3: Status Message and PEP Chips (Tune, Activity, Mood)
                    if (contact.hasPepEvent || contact.statusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (contact.statusMessage.isNotBlank()) {
                                Text(
                                    text = "\"${contact.statusMessage}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }

                            contact.pepTune?.let { tune ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "🎵 $tune",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            contact.pepActivity?.let { activity ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "💼 $activity",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }

                            contact.pepMood?.let { mood ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "🎯 $mood",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Line End Actions: Chat & More Options Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onChatClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_contact_${if (contact.accountJid.isNotBlank()) "${contact.accountJid}_" else ""}${contact.jid}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.sendMessage,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("contact_options_${if (contact.accountJid.isNotBlank()) "${contact.accountJid}_" else ""}${contact.jid}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.contactOptions,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.sendMessage1on1) },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onChatClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.voiceCallAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Call,
                                        contentDescription = null,
                                        tint = if (contact.presence != UserPresence.OFFLINE) OnlineGreen else MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCallClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.videoCallAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = if (contact.presence != UserPresence.OFFLINE) OnlineGreen else MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onVideoCallClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.sendFileAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSendFileClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.viewClientCaps) },
                                leadingIcon = {
                                    ClientCapsIcon(
                                        platform = contact.clientCaps.platform,
                                        clientCaps = contact.clientCaps,
                                        modifier = Modifier.size(18.dp),
                                        showFallbackForUnknown = true
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCapsClick()
                                }
                            )
                            if (onResendSubscribeClick != null && (contact.subscriptionType == "none" || contact.subscriptionType == "from")) {
                                DropdownMenuItem(
                                    text = { Text(strings.resendSubscription) },
                                    leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onResendSubscribeClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.renameContact) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRenameClick()
                                }
                            )
                            if (onToggleBlockClick != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isBlocked) strings.unblockContact else strings.blockContact,
                                            color = if (isBlocked) OnlineGreen else DndRed
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isBlocked) Icons.Default.CheckCircle else Icons.Default.Block,
                                            contentDescription = null,
                                            tint = if (isBlocked) OnlineGreen else DndRed
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleBlockClick()
                                    },
                                    modifier = Modifier.testTag("menu_toggle_block_${if (contact.accountJid.isNotBlank()) "${contact.accountJid}_" else ""}${contact.jid}")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.deleteContact) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
fun AddContactDialog(
    myDomain: String = "",
    isLoading: Boolean = false,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (jid: String, name: String, group: String?) -> Unit,
    availableAccounts: List<XmppAccount> = emptyList(),
    selectedAccountJid: String = "",
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    onConfirmWithAccount: ((jid: String, name: String, group: String?, accountJid: String?) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val distinctAvailableAccounts = remember(availableAccounts) {
        availableAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    val initialChosenAccountJid = remember(selectedAccountJid, distinctAvailableAccounts) {
        selectedAccountJid.trim().substringBefore("/").lowercase().ifBlank {
            distinctAvailableAccounts.firstOrNull { it.isActive }?.jid?.trim()?.substringBefore("/")?.lowercase()
                ?: distinctAvailableAccounts.firstOrNull()?.jid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
        }
    }
    var chosenAccountJid by rememberSaveable(initialChosenAccountJid) {
        mutableStateOf(initialChosenAccountJid)
    }
    val effectiveDomain = remember(chosenAccountJid, distinctAvailableAccounts, myDomain) {
        distinctAvailableAccounts.find {
            it.jid.trim().substringBefore("/").equals(chosenAccountJid, ignoreCase = true)
        }?.let { it.domain.ifBlank { it.jid.trim().substringBefore("/").substringAfter("@", "") } }
            ?: myDomain
    }
    var jidInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var groupInput by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val displayError = localError ?: externalError

    ClayAlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text(strings.addContactDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.addContactDialogDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (distinctAvailableAccounts.size > 1) {
                    com.ndregil.inchat.ui.components.AccountDropdownSelector(
                        label = strings.selectAccountLabel,
                        accounts = distinctAvailableAccounts,
                        selectedAccountJid = chosenAccountJid,
                        onSelectAccountJid = {
                            chosenAccountJid = it
                            localError = null
                            if (externalError != null) onClearExternalError()
                        },
                        accountConnectionStatuses = accountConnectionStatuses,
                        testTagPrefix = "add_contact_account",
                        enabled = !isLoading
                    )
                }

                OutlinedTextField(
                    value = jidInput,
                    onValueChange = {
                        jidInput = it
                        localError = null
                        if (externalError != null) onClearExternalError()
                    },
                    label = { Text(strings.bareJidLabel) },
                    placeholder = { Text(if (effectiveDomain.isNotBlank()) "user@$effectiveDomain" else "user@xmpp.org") },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = displayError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_jid_input")
                )

                val trimmedJid = jidInput.trim()
                if (effectiveDomain.isNotBlank() && trimmedJid.isNotBlank() && !trimmedJid.contains("@")) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            jidInput = "$trimmedJid@$effectiveDomain"
                            localError = null
                            if (externalError != null) onClearExternalError()
                        },
                        enabled = !isLoading,
                        label = { Text("${strings.completeJidChip}: $trimmedJid@$effectiveDomain", fontSize = 12.sp) }
                    )
                }

                if (displayError != null) {
                    Text(
                        text = displayError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(strings.contactNameOptional) },
                    placeholder = { Text(strings.nicknamePlaceholder) },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_name_input")
                )

                OutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    label = { Text(strings.groupOptional) },
                    placeholder = { Text(strings.groupPlaceholder) },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_group_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = jidInput.trim()
                        .removePrefix("xmpp:")
                        .substringBefore("?")
                        .substringBefore("/")
                        .trim()
                    val atCount = normalized.count { it == '@' }
                    val localPart = normalized.substringBefore("@", "")
                    val domainPart = normalized.substringAfter("@", "")
                    val isValidDomain = domainPart.contains(".") &&
                        !domainPart.startsWith(".") &&
                        !domainPart.endsWith(".") &&
                        !domainPart.contains("..")
                    val hasIllegalChars = normalized.any { it.isWhitespace() || it.isISOControl() }
                    if (normalized.isBlank()) {
                        localError = strings.jidEmptyError
                    } else if (atCount != 1 || localPart.isBlank() || domainPart.isBlank() || !isValidDomain || hasIllegalChars) {
                        localError = strings.jidInvalidError
                    } else {
                        val targetAcct = chosenAccountJid.ifBlank { null }
                        if (onConfirmWithAccount != null) {
                            onConfirmWithAccount(normalized, nameInput.trim(), groupInput.trim().ifBlank { null }, targetAcct)
                        } else {
                            onConfirm(normalized, nameInput.trim(), groupInput.trim().ifBlank { null })
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("submit_add_contact_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.addingContact)
                } else {
                    Text(strings.addContact)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun RenameContactDialog(
    currentContact: RosterContact,
    onDismiss: () -> Unit,
    onConfirm: (newName: String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var newNameInput by rememberSaveable(currentContact.jid, currentContact.accountJid) {
        mutableStateOf(currentContact.name)
    }
    var nameError by rememberSaveable(currentContact.jid, currentContact.accountJid) {
        mutableStateOf<String?>(null)
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.renameContactTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "JID: ${currentContact.jid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = {
                        newNameInput = it
                        if (nameError != null) nameError = null
                    },
                    label = { Text(strings.newDisplayName) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_contact_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = newNameInput.trim()
                    if (trimmed.isBlank()) {
                        nameError = strings.contactNameEmptyError
                    } else {
                        onConfirm(trimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_rename_contact_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun UserPresenceControlCard(
    currentPresence: UserPresence,
    statusMessage: String,
    currentAccount: XmppAccount,
    myAvatar: ByteArray? = null,
    onUpdateAvatarClick: (() -> Unit)? = null,
    onPresenceChange: (UserPresence, String) -> Unit,
    modifier: Modifier = Modifier,
    savedAccounts: List<XmppAccount> = emptyList(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    getAccountAvatar: ((String) -> ByteArray?)? = null,
    onUpdateAvatarForAccount: ((String?) -> Unit)? = null,
    onPresenceChangeForAccount: ((UserPresence, String, String?) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val focusedCleanJid = remember(currentAccount.jid) {
        currentAccount.jid.trim().substringBefore("/").lowercase()
    }
    val distinctSavedAccounts = remember(savedAccounts) {
        savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    var selectedTargetJid by rememberSaveable {
        mutableStateOf<String?>(focusedCleanJid.takeIf { it.isNotBlank() })
    }
    val hasMultiAccount = distinctSavedAccounts.size > 1
    LaunchedEffect(distinctSavedAccounts, focusedCleanJid) {
        if (!hasMultiAccount) {
            selectedTargetJid = null
        } else if (selectedTargetJid != null && distinctSavedAccounts.none {
                it.jid.trim().substringBefore("/").equals(selectedTargetJid, ignoreCase = true)
            }
        ) {
            selectedTargetJid = focusedCleanJid.takeIf { it.isNotBlank() }
        }
    }
    val effectiveTargetJid = if (hasMultiAccount) selectedTargetJid else null
    val targetAccount = remember(effectiveTargetJid, distinctSavedAccounts, currentAccount) {
        effectiveTargetJid?.let { tj ->
            distinctSavedAccounts.find { it.jid.trim().substringBefore("/").equals(tj, ignoreCase = true) }
        } ?: currentAccount
    }
    val displayedPresence = if (effectiveTargetJid != null) {
        accountPresences[effectiveTargetJid] ?: currentPresence
    } else {
        currentPresence
    }
    val displayedStatusMessage = if (effectiveTargetJid != null) {
        accountStatusMessages[effectiveTargetJid] ?: statusMessage
    } else {
        statusMessage
    }
    val displayedAvatar = remember(effectiveTargetJid, myAvatar, getAccountAvatar) {
        if (effectiveTargetJid != null) {
            getAccountAvatar?.invoke(effectiveTargetJid) ?: myAvatar
        } else {
            myAvatar
        }
    }

    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var customMessageInput by rememberSaveable { mutableStateOf(displayedStatusMessage) }
    var lastSyncedStatusMessage by rememberSaveable { mutableStateOf(displayedStatusMessage) }
    var lastSyncedTargetJid by rememberSaveable { mutableStateOf(effectiveTargetJid) }
    var updateFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(displayedStatusMessage, effectiveTargetJid) {
        if (effectiveTargetJid != lastSyncedTargetJid) {
            customMessageInput = displayedStatusMessage
            lastSyncedStatusMessage = displayedStatusMessage
            lastSyncedTargetJid = effectiveTargetJid
            updateFeedback = null
        } else if (displayedStatusMessage != lastSyncedStatusMessage) {
            if (!isExpanded || customMessageInput == lastSyncedStatusMessage) {
                customMessageInput = displayedStatusMessage
            }
            lastSyncedStatusMessage = displayedStatusMessage
        }
    }

    val presenceColor = when (displayedPresence) {
        UserPresence.ONLINE -> OnlineGreen
        UserPresence.CHAT -> Color(0xFF0D9488)
        UserPresence.AWAY -> AwayAmber
        UserPresence.XA -> Color(0xFFD97706)
        UserPresence.DND -> DndRed
        UserPresence.OFFLINE -> OfflineGray
    }

    val presenceTitle = when (displayedPresence) {
        UserPresence.ONLINE -> strings.presenceOnline
        UserPresence.CHAT -> strings.presenceChat
        UserPresence.AWAY -> strings.presenceAway
        UserPresence.XA -> strings.presenceXa
        UserPresence.DND -> strings.presenceDnd
        UserPresence.OFFLINE -> strings.presenceOffline
    }

    val presenceOptions = remember(strings) {
        listOf(
            Triple(UserPresence.ONLINE, strings.presenceOnline, OnlineGreen),
            Triple(UserPresence.CHAT, strings.presenceChat, Color(0xFF0D9488)),
            Triple(UserPresence.AWAY, strings.presenceAway, AwayAmber),
            Triple(UserPresence.XA, strings.presenceXa, Color(0xFFD97706)),
            Triple(UserPresence.DND, strings.presenceDnd, DndRed),
            Triple(UserPresence.OFFLINE, strings.presenceOffline, OfflineGray)
        )
    }

    fun dispatchPresence(presence: UserPresence, msg: String) {
        if (onPresenceChangeForAccount != null) {
            onPresenceChangeForAccount(presence, msg, effectiveTargetJid)
        } else {
            onPresenceChange(presence, msg)
        }
    }

    fun triggerAvatarChange() {
        val avatarTarget = effectiveTargetJid ?: focusedCleanJid.takeIf { it.isNotBlank() }
        if (onUpdateAvatarForAccount != null) {
            onUpdateAvatarForAccount(avatarTarget)
        } else {
            onUpdateAvatarClick?.invoke()
        }
    }

    val isPresenceDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Card(
        modifier = modifier
            .fillMaxWidth()
            .claySurface(
                shape = RoundedCornerShape(22.dp),
                isDark = isPresenceDark,
                tintColor = MaterialTheme.colorScheme.surface,
                elevation = 8.dp,
                borderWidth = 1.4.dp,
                cornerRadius = 22.dp,
                accentGlow = presenceColor,
                isSelected = true
            )
            .testTag("user_presence_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            // Header: Avatar, Name, Presence Badge, Expand Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // User Avatar with Presence dot & Photo Camera Edit Badge
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.clickable { triggerAvatarChange() }
                ) {
                    val avatarImageBitmap = remember(displayedAvatar) {
                        if (displayedAvatar != null && displayedAvatar.isNotEmpty()) {
                            runCatching {
                                BitmapFactory.decodeByteArray(displayedAvatar, 0, displayedAvatar.size)?.asImageBitmap()
                            }.getOrNull()
                        } else null
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarImageBitmap != null) {
                            Image(
                                bitmap = avatarImageBitmap,
                                contentDescription = strings.profilePhotoDesc,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val initialsSource = targetAccount.nickname.ifBlank {
                                targetAccount.username.ifBlank {
                                    targetAccount.jid.substringBefore("@")
                                }
                            }
                            Text(
                                text = initialsSource.take(2).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Camera edit icon badge
                    Surface(
                        modifier = Modifier.size(14.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.surface)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = strings.changePhoto,
                                modifier = Modifier.size(8.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val headerName = if (hasMultiAccount && effectiveTargetJid == null) {
                            strings.allAccountsOption
                        } else {
                            targetAccount.nickname.ifBlank {
                                targetAccount.username.ifBlank { targetAccount.jid.substringBefore("@") }
                            }
                        }
                        Text(
                            text = headerName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = presenceColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = presenceTitle,
                                color = presenceColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Text(
                        text = if (displayedStatusMessage.isNotBlank()) displayedStatusMessage else strings.noStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.testTag("toggle_presence_edit_btn")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = strings.openStatusSettings,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Per-JID target selector when multiple accounts exist
            if (hasMultiAccount) {
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_target_account_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "status_target_label") {
                        Text(
                            text = strings.statusTargetAccountLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                    item(key = "status_target_all") {
                        val isAllSelected = effectiveTargetJid == null
                        FilterChip(
                            selected = isAllSelected,
                            onClick = { selectedTargetJid = null },
                            label = {
                                Text(
                                    text = strings.allAccountsOption,
                                    fontSize = 11.sp,
                                    fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("status_target_all")
                        )
                    }
                    items(
                        items = savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() },
                        key = { it.jid.trim().substringBefore("/").lowercase() }
                    ) { acc ->
                        val cleanJid = acc.jid.trim().substringBefore("/").lowercase()
                        val isSelected = effectiveTargetJid.equals(cleanJid, ignoreCase = true)
                        val connState = accountConnectionStatuses[cleanJid] ?: ConnectionStatus.DISCONNECTED
                        val accPres = accountPresences[cleanJid]
                        val dotColor = when {
                            connState != ConnectionStatus.CONNECTED -> OfflineGray
                            accPres == UserPresence.DND -> DndRed
                            accPres == UserPresence.AWAY || accPres == UserPresence.XA -> AwayAmber
                            else -> OnlineGreen
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTargetJid = cleanJid },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            },
                            label = {
                                Text(
                                    text = cleanJid,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("status_target_$cleanJid")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Presence Option Selector Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("presence_selector_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(presenceOptions, key = { it.first.name }) { (presence, label, color) ->
                    val isSelected = displayedPresence == presence
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            lastSyncedStatusMessage = customMessageInput
                            dispatchPresence(presence, customMessageInput)
                            val targetSuffix = effectiveTargetJid?.let { " (${it.substringBefore("@")})" }.orEmpty()
                            updateFeedback = "${strings.statusBroadcasted}$targetSuffix: $label"
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("presence_select_${presence.name.lowercase(Locale.getDefault())}")
                    )
                }
            }

            // Expandable Custom Status Message Input & Quick Presets
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    OutlinedButton(
                        onClick = { triggerAvatarChange() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val avatarBtnText = if (effectiveTargetJid != null) {
                            "${strings.changeProfilePhotoXmpp} (${effectiveTargetJid.substringBefore("@")})"
                        } else {
                            strings.changeProfilePhotoXmpp
                        }
                        Text(
                            text = avatarBtnText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = strings.personalStatusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = customMessageInput,
                        onValueChange = { customMessageInput = it },
                        placeholder = { Text(strings.writeStatusPlaceholder, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    lastSyncedStatusMessage = customMessageInput
                                    dispatchPresence(displayedPresence, customMessageInput)
                                    val targetSuffix = effectiveTargetJid?.let { " (${it.substringBefore("@")})" }.orEmpty()
                                    updateFeedback = "${strings.statusUpdatedFeedback}$targetSuffix"
                                },
                                modifier = Modifier.testTag("apply_presence_status_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.applyStatus,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_status_message_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Preset Chips
                    Text(
                        text = strings.chooseQuickPreset,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val presets = remember(strings) { strings.statusPresets.distinct() }

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(presets, key = { it }) { preset ->
                            FilterChip(
                                selected = customMessageInput == preset,
                                onClick = {
                                    customMessageInput = preset
                                    lastSyncedStatusMessage = preset
                                    dispatchPresence(displayedPresence, preset)
                                    val targetSuffix = effectiveTargetJid?.let { " (${it.substringBefore("@")})" }.orEmpty()
                                    updateFeedback = "${strings.statusBroadcasted}$targetSuffix: \"$preset\""
                                },
                                label = { Text(preset, fontSize = 10.sp) },
                                modifier = Modifier.testTag("preset_${preset.take(8).trim()}")
                            )
                        }
                    }
                }
            }

            // Brief Feedback Message
            updateFeedback?.let { feedback ->
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = feedback,
                        fontSize = 11.sp,
                        color = OnlineGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

