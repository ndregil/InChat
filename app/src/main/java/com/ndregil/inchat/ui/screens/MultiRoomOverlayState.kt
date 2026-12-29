package com.ndregil.inchat.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.components.PendingAttachment
import kotlinx.coroutines.Job
import org.jivesoftware.smackx.muc.RoomInfo
import org.jivesoftware.smackx.vcardtemp.packet.VCard

/**
 * Groups transient overlay/dialog UI state for [MultiRoomMainScreen] into a single
 * holder object to minimize Compose lambda capture count and Dalvik register pressure.
 */
@Stable
internal class MultiRoomOverlayState(
    initialTopic: String = ""
) {
    var selectedCapsOccupant by mutableStateOf<RoomOccupant?>(null)
    var isConfigNicknameOnly by mutableStateOf(false)
    var roomConfigInfo by mutableStateOf<RoomInfo?>(null)
    var roomLongPressMenuKey by mutableStateOf<String?>(null)
    var changeNickTargetRoom by mutableStateOf<XmppRoom?>(null)
    var showTopicDetailDialog by mutableStateOf(false)
    var showAddAccountDialog by mutableStateOf(false)
    var editTopicText by mutableStateOf(initialTopic)
    var showOmemoSecurityDialog by mutableStateOf(false)
    var omemoSecurityTargetJid by mutableStateOf<String?>(null)
    var omemoSecurityTargetAccountJid by mutableStateOf<String?>(null)
    var selectedOccupantForMenu by mutableStateOf<RoomOccupant?>(null)
    var returnToOccupantMenu by mutableStateOf<RoomOccupant?>(null)
    var returnToRosterAfterAdmin by mutableStateOf(false)
    var returnToDrawerFromEditAccount by mutableStateOf(false)
    var navIndexBeforeDrawerEditAccount by mutableStateOf(0)
    var selectedProfileOccupant by mutableStateOf<Pair<RoomOccupant, VCard?>?>(null)
    var isLoadingProfile by mutableStateOf(false)
    var pendingAttachment by mutableStateOf<PendingAttachment?>(null)
    var editVCardAccountJid by mutableStateOf<String?>(null)
    var setStatusAccountJid by mutableStateOf<String?>(null)
    var createStoryAccountJid by mutableStateOf<String?>(null)
    var drawerViewingStoryTarget by mutableStateOf<Triple<String, Boolean, String>?>(null)
    var pendingDrawerStoryActionJob by mutableStateOf<Job?>(null)
}
