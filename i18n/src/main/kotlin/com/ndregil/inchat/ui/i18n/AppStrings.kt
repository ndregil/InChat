package com.ndregil.inchat.ui.i18n

interface AppStrings {
    val languageCode: String

    // App & Navigation
    val appName: String
    val tabRooms: String
    val tabChat: String
    val tabContacts: String
    val tabDiscover: String
    val tabSettings: String

    // Welcome Screen
    val welcomeTagline: String
    val loginToAccount: String
    val registerNewAccount: String
    val welcomeTitle: String

    // Room screen
    val roomTitle: String
    val roomSubtitle: String
    val allRooms: String
    val favoriteRooms: String
    val noMessagesRoom: String
    val firstMessageHint: String
    val loadOlderMessages: String
    val loadingOlderMessages: String
    val leftRoomNotice: String
    val rejoinRoomHint: String
    val join: String
    val searchHint: String

    // Direct Chat screen
    val directChatTitle: String
    val directChatSubtitle: String
    val newChat: String
    val searchChatOrContact: String
    val allChats: String
    val noDirectChats: String
    val noMatchingChats: String
    val noDirectChatsDesc: String
    val noMatchingChatsDesc: String
    val chooseContact: String

    // Contacts & Stories & Bookmarks
    val storiesTab: String
    val contactsTab: String
    val groupsTab: String
    val addContact: String
    val searchContacts: String
    val refreshRoster: String
    val syncBookmarks: String
    val joinOrCreateRoom: String
    val contactNotFound: String
    val noContactsYet: String
    val tryAnotherKeyword: String
    val noContactsDesc: String
    val deleteContactTitle: String
    val deleteContactConfirmLead: String
    val sendMessage: String
    val contactOptions: String
    val sendMessage1on1: String
    val voiceCallAction: String
    val videoCallAction: String
    val sendFileAction: String
    val viewClientCaps: String
    val resendSubscription: String
    val renameContact: String
    val deleteContact: String
    val addContactDialogTitle: String
    val addContactDialogDesc: String
    val bareJidLabel: String
    val contactNameOptional: String
    val nicknamePlaceholder: String
    val groupOptional: String
    val groupPlaceholder: String
    val completeJidChip: String
    val jidEmptyError: String
    val jidInvalidError: String
    val addingContact: String
    val renameContactTitle: String
    val newDisplayName: String
    val noStatusMessage: String
    val openStatusSettings: String
    val statusBroadcasted: String
    val changeProfilePhotoXmpp: String
    val personalStatusLabel: String
    val writeStatusPlaceholder: String
    val statusUpdatedFeedback: String
    val applyStatus: String
    val chooseQuickPreset: String
    val statusPresets: List<String>
    val pickRoomColorTitle: String
    val pickRoomColorDesc: String
    val removeBookmarkTitle: String
    val removeBookmarkConfirm: String
    val searchFavorites: String
    val clearSearch: String
    val noBookmarksYet: String
    val notFound: String
    val noBookmarksDesc: String
    val noMatchingRoomDesc: String
    val removeBookmark: String
    val autoJoinActive: String
    val autoJoinInactive: String
    val roomColor: String

    // Stories
    val myStatus: String
    val tapToAddStatus: String
    val recentUpdates: String
    val viewedUpdates: String
    val addStatusDesc: String
    val writeStatusAction: String
    val sendPhotoStatusAction: String
    val takePhotoCamera: String
    val chooseFromGallery: String
    val noStoriesYet: String
    val noStoriesDesc: String
    val createFirstStory: String
    val changeColor: String
    val typeStatusPlaceholder: String
    val sendStatus: String
    val addCaptionPlaceholder: String
    val deleteStatus: String
    val viewedByLabel: String
    val viewersUnit: String
    val replyStatusTo: String
    val justNow: String
    val minutesAgoSuffix: String
    val hoursAgoSuffix: String

    // Client Caps Dialog
    val clientInfoTitle: String
    val checkingClientVersion: String
    val clientVersionFailed: String
    val softwareNameLabel: String
    val softwareVersionLabel: String
    val operatingSystemLabel: String
    val unknownLabel: String

    // Discover
    val discoverTitle: String
    val copyServiceJid: String
    val refreshAction: String
    val rescanAction: String
    val globalSearchTab: String
    val discoServerTab: String
    val localServicesTab: String
    val searchRoomDirPlaceholder: String
    val popularGlobalRooms: String
    val searchResultsFor: String
    val roomsUnit: String
    val servicesUnit: String
    val discoDomainPlaceholder: String
    val discoBtn: String
    val backTo: String
    val serverServicesTitle: String
    val serverServicesSubtitle: String
    val loadingGlobalRooms: String
    val discoveringServer: String
    val scanningLocalServer: String
    val noRoomsFound: String
    val noRoomsFoundFor: String
    val tryOtherKeywordsDiscover: String
    val showPopularRooms: String
    val discoServerFailed: String
    val discoEmptyTitle: String
    val discoEmptyDesc: String
    val noItemsOnServer: String
    val featuresDetected: String
    val filterResultsPlaceholder: String
    val resetFilter: String
    val noLocalServicesTitle: String
    val noLocalServicesDesc: String
    val scanServerServicesBtn: String
    val serviceTypeMuc: String
    val serviceTypeUpload: String
    val serviceTypeProxy: String
    val serviceTypePubsub: String
    val serviceTypeSearch: String
    val serviceTypeOther: String
    val serviceDescMuc: String
    val serviceDescUpload: String
    val serviceDescProxy: String
    val serviceDescPubsub: String
    val serviceDescSearch: String
    val serviceDescOther: String
    val serviceBadgeMuc: String
    val serviceBadgeUpload: String
    val serviceBadgeProxy: String
    val serviceBadgePubsub: String
    val serviceBadgeSearch: String
    val serviceBadgeOther: String
    val xmppServiceDiscoveryTitle: String
    val nodePrefix: String
    val serverFallback: String
    val serverLabel: String
    val discoverQuickKeywords: List<String>
    val discoThisService: String
    val createRoomOnServer: String
    val jidCopiedToast: String
    val passwordProtectedLabel: String
    val membersOnlyLabel: String
    val noDescriptionAvailable: String
    val infoPrefix: String
    val savedBadge: String
    val saveRoomBtn: String
    val openChatBtn: String
    val joinRoomBtn: String
    val detailDesc: String
    val searchMucPlaceholder: String
    val clearSearchBtn: String
    val publicFilter: String
    val protectedFilter: String
    val scanningMucRooms: String
    val mucRoomNotFound: String
    val noMucRoomsFound: String
    val noMucRoomsMatch: String
    val mucEmptyHint: String
    val reloadRoomList: String
    val participantsDesc: String
    val persistentLabel: String
    val componentPrefix: String
    val saveBtnShort: String
    val nextPageBtn: String
    val prevPageBtn: String
    val pageNumberLabel: String
    val searchBtnLabel: String

    // Account & Connection & Registration
    val accountAndServerConfigTitle: String
    val profilePhotoDesc: String
    val changePhoto: String
    val authenticating: String
    val readyToConnect: String
    val tabWelcome: String
    val accountCredentials: String
    val switchToNewAccount: String
    val jabberIdLabel: String
    val advancedConfig: String
    val tlsActive: String
    val noTls: String
    val openAdvancedConfig: String
    val closeAdvancedConfig: String
    val hostLabel: String
    val portLabel: String
    val autoLabel: String
    val tlsEncryptionTitle: String
    val tlsEncryptionDesc: String
    val switchAccountBtn: String
    val xmppNewAccountReg: String
    val regServerChoice: String
    val regServerPlaceholder: String
    val customServerManual: String
    val customServerManualLong: String
    val manualLabel: String
    val customServerSettings: String
    val xmppDomainLabel: String
    val domainPlaceholder: String
    val didYouMean: String
    val newUsernameLabel: String
    val newUsernamePlaceholder: String
    val confirmPasswordLabel: String
    val nicknameOptionalLabel: String
    val emailOptionalLabel: String
    val hideAdvancedConn: String
    val showAdvancedConn: String
    val manualHostSrvLabel: String
    val autoDnsSrvPlaceholder: String
    val mandatoryTlsTitle: String
    val mandatoryTlsDesc: String
    val errUsernameEmpty: String
    val errPasswordMin4: String
    val errPasswordMismatch: String
    val errDomainEmpty: String
    val errDomainInvalid: String
    val errEmailInvalid: String
    val registeringToServer: String
    val registerAndSignIn: String
    val registrationSuccessTitle: String
    val autoConnectingServer: String
    val webRegistrationTitle: String
    val webRegistrationDefaultInstr: String
    val openRegisterPage: String
    val copyUrl: String
    val registrationFailed: String
    val retryWithoutTls: String
    val tryLabel: String
    val pushServiceHeader: String
    val fcmPushTitle: String
    val fcmPushDesc: String
    val backupHeader: String
    val aesKeyLabel: String
    val exportBtn: String
    val importBtn: String
    val captchaFreeBadge: String
    val captchaNativeBadge: String
    val verifyRegistrationTitle: String
    val completeRegFormTitle: String
    val serverRequestsExtraData: String
    val captchaImageDesc: String
    val captchaAnswerLabel: String
    val captchaAnswerPlaceholder: String
    val openWebRegPage: String
    val accountDetailInfo: String
    val nicknameLabel: String
    val serverDomainLabel: String
    val serverConfigBtn: String
    val disconnectBtn: String
    val connectBtn: String
    val sessionActionsHeader: String
    val signOutConfirmDesc: String
    val exitAppConfirmDesc: String
    val noActiveAccount: String

    // Input & Messaging
    val writeMessagePlaceholder: String
    val send: String
    val cancelReply: String
    val replyingTo: String
    val location: String
    val voiceMessage: String
    val voiceRecordingTooShort: String
    val attachment: String
    val photo: String
    val sendContact: String
    val translateOutgoingLabel: String
    val disableLabel: String

    // Whisper & Air Bubble
    val whisper: String
    val whisperBubble: String
    val whisperPrivateActive: String
    val whisperTargetTo: String
    val whisperAirBubble: String
    val whisperCardTitle: String
    val whisperHint: String
    val whisperOnlyTwoOfYou: String
    val minimizeBubble: String
    val endWhisper: String
    val whisperBadgeIncoming: String
    val whisperBadgeOutgoing: String

    // Calls (Audio & Video)
    val callVoice: String
    val callVideo: String
    val calling: String
    val incomingCall: String
    val callConnecting: String
    val callConnected: String
    val callEnded: String
    val callTimeout: String
    val callRejected: String
    val mute: String
    val unmute: String
    val speaker: String
    val switchCamera: String
    val acceptCall: String
    val rejectCall: String
    val endCall: String
    val permissionMicRequired: String
    val permissionCamRequired: String
    val grantPermission: String
    val cameraOff: String
    val remoteCameraOff: String
    val cameraUnavailable: String

    // Settings Categories & Main Menu
    val settingsTitle: String
    val subSettingsSection: String
    val sessionAndAppSection: String
    val backToSettings: String
    val signOutTitle: String
    val signOutSubtitle: String
    val exitAppTitle: String
    val exitAppSubtitle: String
    val confirmSignOutTitle: String
    val confirmExitTitle: String
    val confirmExitBtn: String
    val stanzaDebugTitle: String
    val stanzaDebugSubtitle: String
    val settingsAccountTitle: String
    val settingsAccountSubtitle: String
    val settingsDisplayTitle: String
    val settingsDisplaySubtitle: String
    val settingsLanguageTitle: String
    val settingsLanguageSubtitle: String
    val settingsTranslationTitle: String
    val settingsTranslationSubtitle: String
    val settingsFontTitle: String
    val settingsFontSubtitle: String
    val settingsConnectionTitle: String
    val settingsConnectionSubtitle: String
    val settingsNotificationTitle: String
    val settingsNotificationSubtitle: String
    val settingsMiscTitle: String
    val settingsMiscSubtitle: String
    val settingsAboutTitle: String
    val settingsAboutSubtitle: String

    // Language Screen
    val selectLanguage: String
    val languageActiveHint: String
    val followSystemLanguage: String
    val followSystemLanguageDesc: String

    // Status & Presence
    val statusConnected: String
    val statusConnecting: String
    val statusDisconnected: String
    val statusError: String
    val presenceOnline: String
    val presenceChat: String
    val presenceAway: String
    val presenceXa: String
    val presenceDnd: String
    val presenceOffline: String

    // Common
    val cancel: String
    val save: String
    val close: String
    val delete: String
    val edit: String
    val back: String
    val confirm: String
    val retry: String
    val logout: String
    val login: String
    val register: String
    val username: String
    val password: String

    // Bookmarks & Room Colors
    val manageBookmarksTitle: String
    val noSavedBookmarks: String
    val autoJoinOnConnect: String
    val customRoomThemeColor: String
    val colorViolet: String
    val colorPurple: String
    val colorEmerald: String
    val colorOrange: String
    val colorPink: String
    val colorOceanBlue: String
    val colorRed: String
    val colorYellow: String

    // Custom Theme & Wallpaper Screen
    val customThemeTitle: String
    val enableCustomThemeSection: String
    val useCustomColorsTitle: String
    val useCustomColorsDesc: String
    val colorSettingsHeader: String
    val colorAccentLabel: String
    val colorAccentDesc: String
    val colorNicknameLabel: String
    val colorNicknameDesc: String
    val colorContactLabel: String
    val colorContactDesc: String
    val colorPresenceOnlineLabel: String
    val colorPresenceOnlineDesc: String
    val colorPresenceChatLabel: String
    val colorPresenceChatDesc: String
    val colorPresenceAwayLabel: String
    val colorPresenceAwayDesc: String
    val colorPresenceXaLabel: String
    val colorPresenceXaDesc: String
    val colorPresenceDndLabel: String
    val colorPresenceDndDesc: String
    val colorIncomingBubbleLabel: String
    val colorIncomingBubbleDesc: String
    val colorOutgoingBubbleLabel: String
    val colorOutgoingBubbleDesc: String
    val colorIncomingTextLabel: String
    val colorIncomingTextDesc: String
    val colorOutgoingTextLabel: String
    val colorOutgoingTextDesc: String
    val wallpaperBgHeader: String
    val customWallpaperDesc: String
    val noCustomWallpaperYet: String
    val chooseImageBtn: String
    val wallpaperOpacityLabel: String
    val pickColorDialogTitle: String
    val pickColorDialogSubtitle: String

    // Stanza Console
    val stanzaConsoleTitle: String
    val stanzaConsoleSubtitle: String
    val filterAll: String
    val noStanzasForFilter: String
    val injectStanzaLabel: String
    val injectStanzaPlaceholder: String
    val sendXmlDesc: String
    val stanzaSentTag: String
    val stanzaRcvdTag: String
    val copyStanzaDesc: String

    // Compliance Suite
    val complianceSuiteTitle: String
    val complianceReferenceSuffix: String
    val complianceIntroPrefix: String
    val complianceIntroSuffix: String
    val compRfc6120Title: String
    val compRfc6120Desc: String
    val compRfc6120Status: String
    val compRfc7590Title: String
    val compRfc7590Desc: String
    val compRfc7590Status: String
    val compXep0030Title: String
    val compXep0030Desc: String
    val compXep0030Status: String
    val compXep0045Title: String
    val compXep0045Desc: String
    val compXep0045Status: String
    val compXep0048Title: String
    val compXep0048Desc: String
    val compXep0048Status: String
    val compXep0055Title: String
    val compXep0055Desc: String
    val compXep0055Status: String
    val compXep0166Title: String
    val compXep0166Desc: String
    val compXep0166Status: String

    // Sub-Settings: Display, Connection, About, Notification, Translation, Font
    val darkModeTitle: String
    val darkModeOnDesc: String
    val darkModeOffDesc: String
    val manageBookmarksTitleItem: String
    val manageBookmarksDescItem: String
    val customThemeTitleItem: String
    val customThemeDescItem: String
    val serverTlsConfigHeader: String
    val hostServerLabel: String
    val xmppPortLabel: String
    val tlsEncryptionLabel: String
    val startTlsDirect: String
    val disabledLabel: String
    val connectionStatusLabel: String
    val autoApproveSubTitle: String
    val autoApproveSubDesc: String
    val xepStandardsInfoTitle: String
    val xepSpecsDialogTitle: String
    val xepItemBookmarks: String
    val xepItemReceipts: String
    val xepItemJingle: String
    val xepItemIbr: String
    val xepItemAvatar: String
    val xepItemMuc: String
    val appLogoDesc: String
    val aboutTagline: String
    val versionPrefix: String
    val notifAllMessagesTitle: String
    val notifAllMessagesOn: String
    val notifAllMessagesOff: String
    val notifAllMessagesDesc: String
    val notifMucGroupTitle: String
    val notifMucMentionOnly: String
    val notifMucAllMessages: String
    val notifPermMissingTitle: String
    val notifPermMissingDesc: String
    val allowAction: String
    val testNotifHeader: String
    val testNotifMucBtn: String
    val testNotifDirectBtn: String
    val testNotifWhisperBtn: String
    val testNotifMucSampleBody: String
    val testNotifMucSampleTitle: String
    val testNotifDirectSampleBody: String
    val testNotifWhisperSampleBody: String
    val testNotifMucToast: String
    val testNotifDirectToast: String
    val testNotifWhisperToast: String
    val notifSoundVibrationHeader: String
    val notifSoundVibrationDesc: String
    val vibrateOnIncomingTitle: String
    val vibrateOnIncomingDesc: String
    val privateSoundLabel: String
    val mucSoundLabel: String
    val privateSoundSetToastPrefix: String
    val mucSoundSetToastPrefix: String
    val soundDefault: String
    val soundWhistle: String
    val soundPop: String
    val soundPing: String
    val soundChime: String
    val soundSilent: String
    val soundGroupBeep: String
    val soundBubble: String
    val batteryAntiKillHeader: String
    val batteryAntiKillDesc: String
    val batteryOptSafeTitle: String
    val batteryOptRestrictedTitle: String
    val batteryOptSafeDesc: String
    val batteryOptRestrictedDesc: String
    val fixAction: String
    val antiKillManualHeader: String
    val foregroundServiceTitle: String
    val foregroundServiceDesc: String
    val workManagerTitle: String
    val workManagerDesc: String
    val startAction: String
    val stopAction: String
    val batteryOptPopupTitle: String
    val batteryOptPopupMessage: String
    val batteryOptPopupAllowBtn: String
    val batteryOptPopupLaterBtn: String
    val autoTranslateTitle: String
    val autoTranslateOnDesc: String
    val autoTranslateOffDesc: String
    val targetLanguageTitle: String
    val translateToPrefix: String
    val translationScopeHeader: String
    val translateRoomsTitle: String
    val translateRoomsDesc: String
    val translateContactsTitle: String
    val translateContactsDesc: String
    val translateOutgoingTitle: String
    val translateOutgoingDesc: String
    val translationInfoNote: String
    val pickTargetLanguageTitle: String
    val unsavedBadge: String
    val fontSettingsSubtitle: String
    val fontSettingsSavedBanner: String
    val livePreviewHeader: String
    val previewContactName: String
    val previewAppText: String
    val previewMessagePrefix: String
    val fontFamilyHeader: String
    val messageFontSizeLabel: String
    val messageFontSizeDesc: String
    val appFontSizeLabel: String
    val appFontSizeDesc: String
    val contactFontSizeLabel: String
    val contactFontSizeDesc: String
    val fontResetToast: String
    val fontSavedToast: String
    val resetBtn: String
    val saveSettingsBtn: String
    val fontSizeDefaultLabel: String

    // Room Dialogs, Topic, Theme, Card, Emoji, Media, Map
    val createRoomDialogTitle: String
    val joinMucDialogTitle: String
    val createRoomTab: String
    val joinRoomTab: String
    val roomNameFieldLabel: String
    val roomJidMucLabel: String
    val roomTopicOptionalLabel: String
    val chatRoomJidLabel: String
    val chatRoomJidPlaceholder: String
    val recommendedPublicMuc: String
    val yourRoomNicknameLabel: String
    val roomPasswordOptionalLabel: String
    val saveToFavoritesSwitch: String
    val createAndJoinBtn: String
    val emptyRoomTopic: String
    val editTopicDesc: String
    val removeFavoriteDesc: String
    val addFavoriteDesc: String
    val roomJidPrefix: String
    val roomTopicTip: String
    val editRoomTopicTitle: String
    val editRoomTopicBroadcastDesc: String
    val newTopicLabel: String
    val roomThemeSettingsTitle: String
    val mucRoomAvatarHeader: String
    val roomAvatarDesc: String
    val mucRoomFallbackName: String
    val uploadRoomAvatarHint: String
    val changePhotoBtn: String
    val messageBubbleColorHeader: String
    val backgroundWallpaperHeader: String
    val themeDregilViolet: String
    val themePurple: String
    val themeEmerald: String
    val themeOrange: String
    val themePinkRose: String
    val themeOceanBlue: String
    val wpStandard: String
    val wpDregilPattern: String
    val wpAuroraCyber: String
    val wpNightSky: String
    val wpObsidianAmber: String
    val wpDoodleGrid: String
    val favoriteDesc: String
    val membersDesc: String
    val privateMessageDesc: String
    val defaultMucTopic: String
    val emojiCatSmileys: String
    val emojiCatPeople: String
    val emojiCatAnimals: String
    val emojiCatFood: String
    val emojiCatActivities: String
    val emojiCatObjects: String
    val imagePreviewDesc: String
    val defaultFileLabel: String
    val downloadDesc: String
    val pauseVoiceDesc: String
    val playVoiceDesc: String
    val voiceLabelShort: String
    val closeWhisperBubbleDesc: String
    val minimizeToAirBubbleDesc: String
    val sendWhisperDesc: String
    val locationServiceUnavailable: String
    val enableGpsPrompt: String
    val gpsFoundToast: String
    val acquiringGpsToast: String
    val locationPermissionRequired: String
    val gpsReadFailedPrefix: String
    val locationPermissionDeniedHint: String
    val selectedLocationFallback: String
    val coordinatesPrefix: String
    val placeNotFoundToast: String
    val addressSearchFailedToast: String
    val sendLocationTitle: String
    val searchStreetOrCityPlaceholder: String
    val clearInputDesc: String
    val searchAction: String
    val mapNeedReloadText: String
    val reloadMapBtn: String
    val myLocationGpsDesc: String
    val sendSelectedLocationBtn: String
    val sendCurrentGpsBtn: String
    val currentGpsLocationLabel: String
    val locationModeAutoGps: String
    val locationModeManual: String
    val locationDescriptionLabel: String
    val locationDescriptionPlaceholder: String
    val manualCoordinatesBtn: String
    val latitudeLabel: String
    val longitudeLabel: String
    val applyCoordinatesBtn: String
    val invalidCoordinatesError: String
    val gpsLockReadyLabel: String
    val gpsNeedPermissionHint: String
    val tapOrDragMapHint: String
    val refreshGpsBtn: String

    // Room Roster, Admin Panel, Config Dialog
    val roomOccupantsPrefix: String
    val adminPanelDesc: String
    val presenceOnlineBadge: String
    val presenceAwayBadge: String
    val presenceDndBadge: String
    val totalLabel: String
    val searchNickOrStatusPlaceholder: String
    val filterAllCountPrefix: String
    val filterAdminOwner: String
    val filterParticipant: String
    val filterVisitor: String
    val youBadgeParens: String
    val roleOwner: String
    val roleAdmin: String
    val mentionPrefix: String
    val whisperToPrefix: String
    val moderationOptionsDesc: String
    val kickUserTitlePrefix: String
    val kickReasonLabel: String
    val kickDefaultReason: String
    val kickAction: String
    val banOutcastTitlePrefix: String
    val banReasonLabel: String
    val banDefaultReason: String
    val banUserBtn: String
    val roleLabel: String
    val affiliationLabel: String
    val realJidLabel: String
    val anonymousResourceJid: String
    val realJidCopiedToast: String
    val copyJidDesc: String
    val ownerOnlyFeatureNotice: String
    val moderationActionsHeader: String
    val roleModerator: String
    val roleMember: String
    val grantVoiceChip: String
    val revokeVoiceChip: String
    val banOutcastChip: String
    val adminPanelTitlePrefix: String
    val tabConfig: String
    val tabParticipants: String
    val tabAffiliationsList: String
    val tabModeration: String
    val banAction: String
    val reasonOptionalLabel: String
    val adminActionDefaultReason: String
    val ownerListTitle: String
    val adminListTitle: String
    val memberListTitle: String
    val outcastListTitle: String
    val addManualRealJidTitle: String
    val addManualRealJidDesc: String
    val userBareJidLabel: String
    val chooseServerAffiliation: String
    val addedByAdminReason: String
    val sendToServerBtn: String
    val refreshAffiliationsDesc: String
    val addManualBtn: String
    val noAffiliationListYetPrefix: String
    val makeOwnerBtn: String
    val makeAdminBtn: String
    val makeMemberBtn: String
    val resetNoneBtn: String
    val unbanBtn: String
    val nickPrefix: String
    val banTargetTypeUser: String
    val banTargetTypeServer: String
    val banOutcastDialogTitle: String
    val banOutcastDialogDesc: String
    val banServerDomainLabel: String
    val serverDomainPlaceholder: String
    val jidOrServerDomainLabel: String
    val banServerOrJidHint: String
    val invalidUserJidError: String
    val invalidServerDomainError: String
    val invalidJidOrServerError: String
    val serverBadgeLabel: String
    val banReasonOptionalLabel: String
    val banAffiliationSuccessPrefix: String
    val banAffiliationFailedPrefix: String
    val unbanAffiliationSuccessPrefix: String
    val affiliationUpdateFailedPrefix: String
    val changeNicknameTitle: String
    val changeNicknameNotifTitle: String
    val mucConfigTitle: String
    val adminModerationTitle: String
    val settingsTabLabel: String
    val restrictedAccessTitle: String
    val myNicknameInRoomTitle: String
    val newNicknamePlaceholder: String
    val changeBtn: String
    val nicknameChangeHint: String
    val roomAvatarTitle: String
    val roomAvatarDescLabel: String
    val customAvatarActive: String
    val useRoomCustomAvatar: String
    val changeAvatarBtn: String
    val roomIdentityHeader: String
    val mucRoomNameLabel: String
    val mucRoomNamePlaceholder: String
    val roomDescLabel: String
    val roomDescPlaceholder: String
    val noNameFallback: String
    val noDescFallback: String
    val roomSubjectHeader: String
    val roomSubjectLabel: String
    val roomSubjectPlaceholder: String
    val changeSubjectBtn: String
    val topicLockedByOwner: String
    val allowMembersChangeSubject: String
    val allowSubjectTrueDesc: String
    val allowSubjectFalseDesc: String
    val serverRulesHeader: String
    val maxParticipantsTitle: String
    val maxParticipantsDesc: String
    val unlimitedServerDefault: String
    val maxParticipantsPrefix: String
    val participantsUnit: String
    val whoCanSeeRealJidTitle: String
    val whoisAnyone: String
    val whoisModerators: String
    val allowInvitesTitle: String
    val allowInvitesDesc: String
    val enableLoggingTitle: String
    val enableLoggingDesc: String
    val privacySecurityHeader: String
    val publicDirectoryTitle: String
    val publicDirectoryDesc: String
    val membersOnlyTitle: String
    val membersOnlyDesc: String
    val moderatedRoomTitle: String
    val moderatedRoomDesc: String
    val persistentRoomTitle: String
    val persistentRoomDesc: String
    val roomPasswordConfigLabel: String
    val roomPasswordConfigPlaceholder: String
    val togglePasswordDesc: String
    val savingLabel: String
    val saveMucConfigBtn: String
    val nonOwnerConfigDesc: String
    val localRoomNotifHeader: String
    val notifModeAllMessages: String
    val notifModeMentionOnly: String
    val notifModeMuted: String
    val saveNicknameBtn: String
    val addAffiliationRoleTitle: String
    val realBareJidLabel: String
    val addAction: String
    val moderationViaAppReason: String
    val ownersPlural: String
    val adminsPlural: String
    val membersPlural: String
    val outcastsBannedPlural: String
    val noModerationHistory: String
    val noModerationHistoryDesc: String

    // Message Bubble & Main Room Screen
    val whisperBubbleToPrefix: String
    val whisperBubbleFromPrefix: String
    val replyMessageAction: String
    val quoteMessageAction: String
    val translateMessageAction: String
    val quoteOwnMessageDesc: String
    val replyingToAtPrefix: String
    val translatedToPrefix: String
    val showTranslationLabel: String
    val viewOriginalLabel: String
    val statusSending: String
    val statusSent: String
    val statusDelivered: String
    val statusRead: String
    val statusFailed: String
    val youLabel: String
    val userFallbackLabel: String
    val sendPrivateWhisperMenu: String
    val checkClientVersionMenu: String
    val memberProfileInfoMenu: String
    val cannotOpenUrlToast: String
    val answerCallBtn: String
    val currentLocationTitle: String
    val chooseMapAppTitle: String
    val cannotOpenMapAppToast: String
    val openInMapsBtn: String
    val vcardPhotoDesc: String
    val jidXmppAddressLabel: String
    val closePhotoBtn: String
    val closeSearchDesc: String
    val toggleThemeDesc: String
    val searchRoomDesc: String
    val removeFromFavorites: String
    val saveToFavoritesXep: String
    val menuDesc: String
    val viewTopicRoomInfoMenu: String
    val createOrJoinNewRoomMenu: String
    val removeFromSavedRoomsMenu: String
    val saveRoomToFavoritesMenu: String
    val chatColorsAndWallpaperMenu: String
    val configAndManageRoomMenu: String
    val leaveThisRoomMenu: String
    val joinThisRoomMenu: String
    val clearChatHistoryMenu: String
    val deleteRoomBookmarkMenu: String
    val noRoomsYetTitle: String
    val noRoomsYetDesc: String
    val backToDirectChatListDesc: String
    val directChatDefaultSub: String
    val audioCallDesc: String
    val videoCallDesc: String
    val chatMenuDesc: String
    val addToFavoritesMenu: String
    val closeConversationMenu: String
    val noDirectMessagesWithPrefix: String
    val thisContactFallback: String
    val sendFirstDirectMessageHint: String
    val loadingProfileTitle: String
    val fetchingVcardDesc: String
    val profilePhotoOfPrefix: String
    val presenceStatusLabel: String
    val roomRoleLabel: String
    val organizationLabel: String
    val emailLabel: String
    val mucOccupantLabel: String
    val roomTopicHeaderPrefix: String
    val noRoomTopicSetNotice: String
    val roomJidShortPrefix: String
    val topicBroadcastPrefix: String
    val openOccupantRosterDesc: String
    val filterSavedRoomsDesc: String
    val loadingRoomListHint: String
    val savedDesc: String
    val currentRoomListDesc: String
    val photoCapturedToast: String
    val photoSaveFailedPrefix: String
    val cameraPermissionRequiredToast: String
    val audioRecordFailedPrefix: String
    val micPermissionRequiredToast: String
    val gpsSharedToast: String
    val locationPermDeniedStdToast: String
    val replyingDesc: String
    val translationLanguageOptionsDesc: String
    val translateOutgoingTitleShort: String
    val chooseOutgoingTranslationLang: String
    val cancelRecordingDesc: String
    val sendVoiceMessageDesc: String
    val roomMemberFallback: String
    val viewMemberProfileMenu: String
    val scrollToTopDesc: String
    val scrollToBottomDesc: String

    // Room System & Presence Notifications
    val sysJoinedRoom: String
    val sysLeftRoom: String
    val sysKicked: String
    val sysBanned: String
    val sysVoiceGranted: String
    val sysVoiceRevoked: String
    val sysMembershipGranted: String
    val sysMembershipRevoked: String
    val sysModeratorGranted: String
    val sysModeratorRevoked: String
    val sysOwnershipGranted: String
    val sysOwnershipRevoked: String
    val sysAdminGranted: String
    val sysAdminRevoked: String
    val sysNicknameChanged: String
    val sysPresenceOffline: String
    val sysPresenceMode: String
    val personFallback: String
    val reasonPrefix: String
    val adminFallback: String
    val sysJustJoined: String

    // App Updates
    val settingsUpdateTitle: String
    val settingsUpdateSubtitle: String
    val updateAvailableTitle: String
    val updateNowBtn: String
    val updateLaterBtn: String
    val checkForUpdatesBtn: String
    val checkingForUpdatesText: String
    val appUpToDateText: String
    val updateFailedPrefix: String
    val currentVersionLabel: String
    val latestVersionLabel: String
    val releaseNotesLabel: String
    val noReleaseNotesText: String
    val autoCheckUpdatesTitle: String
    val autoCheckUpdatesDesc: String
    val lastCheckedLabel: String
    val neverCheckedText: String
    val downloadingApkText: String
    val installUnknownAppsTitle: String
    val installUnknownAppsDesc: String
    val openInstallSettingsBtn: String
    val installPermGrantedBadge: String
    val installPermRequiredBadge: String
    val gplLicenseLabel: String
    val gplLicenseDialogDesc: String
    val viewFullLicenseBtn: String
    val messagePresenceTitle: String
    val messagePresenceDesc: String

    val feedMenuTitle: String get() = "Feed"
    val feedTabBeranda: String get() = "Beranda"
    val feedTabJelajah: String get() = "Jelajah"
    val feedTabTemukan: String get() = "Temukan"
    val createPostAction: String get() = "Buat Postingan"
    val writePostPlaceholder: String get() = "Tulis postingan baru..."
    val publishPostBtn: String get() = "Kirim"
    val noFeedPostsYet: String get() = "Belum ada postingan."
    val followAction: String get() = "Ikuti"
    val unfollowAction: String get() = "Mengikuti"
    val commentAction: String get() = "Komentar"
    val shareAction: String get() = "Bagikan"
    val writeCommentPlaceholder: String get() = "Tulis komentar..."
    val sendCommentBtn: String get() = "Kirim"
    val noCommentsYet: String get() = "Belum ada komentar."
    val likeAction: String get() = "Suka"

    val feedDiscoveringText: String get() = "Memeriksa layanan pencarian XEP-0055..."
    val feedUnsupportedServerText: String get() = "Server yang anda gunakan tidak mendukung fitur ini"
    val feedRedetectBtn: String get() = "Coba Deteksi Ulang"
    val feedUsersNotFoundText: String get() = "Pengguna tidak ditemukan"
    val feedSearchUsersTitle: String get() = "Temukan Pengguna XMPP (XEP-0055)"
    val feedQuickHomePlaceholder: String get() = "Bagikan Story atau postingan ke Beranda..."
    val feedQuickExplorePlaceholder: String get() = "Bagikan postingan di Jelajah..."
    val feedEmptyHomeDesc: String get() = "Belum ada update Stories atau postingan dari kontak Anda. Buat Story pertama Anda di atas!"
    val feedEmptyExploreDesc: String get() = "Belum ada postingan di Jelajah. Jadilah yang pertama berbagi!"
    val feedCreateHomeTitle: String get() = "Buat Story / Postingan"
    val feedCreateExploreTitle: String get() = "Buat Postingan Jelajah"
    val feedCreateHomeSubtitle: String get() = "Tampil di Feed Beranda & Stories kontak"
    val feedCreateExploreSubtitle: String get() = "Tampil di tab Jelajah untuk semua pengguna"
    val feedStoryBgColorLabel: String get() = "Warna Latar Story"
    val feedCrosspostExploreText: String get() = "Terbitkan juga ke tab Jelajah"
    val feedCrosspostHomeText: String get() = "Juga bagikan sebagai Story (Beranda)"
    val feedSearchXmppTitle: String get() = "Cari Pengguna XMPP"
    val feedSearchQueryPlaceholder: String get() = "Nama, username, email, atau JID..."
    val feedAddContactBtn: String get() = "Tambah"
    val feedContactBadge: String get() = "Kontak"
    val feedChatBtn: String get() = "Chat"
    val feedExploreTopicLabel: String get() = "Jelajah"
    val feedExploreNoTopicText: String get() = ""
    val feedAttachmentLabel: String get() = "Lampiran"
    val feedRemoveAttachmentDesc: String get() = "Hapus lampiran"
    val feedStoryBadgeLabel: String get() = "Story"
    val feedSearchResultsTitle: String get() = "Hasil Pencarian"
    val feedSendMessageBtn: String get() = "Kirim Pesan"
    val feedReplyBtn: String get() = "Balas"
    val feedReplyingToPrefix: String get() = "Membalas"
    val feedReplyToPlaceholderPrefix: String get() = "Balas"

    // InChat Account Settings (Admin & Moderation)
    val inchatAccountTitle: String get() = "Akun InChat"
    val inchatAccountSubtitle: String get() = "Fitur ini hanya untuk Admin InChat"
    val inchatAccountHeaderTitle: String get() = "Akun InChat"
    val inchatAccountHeaderDesc: String get() = "Fitur ini hanya untuk Admin InChat"
    val inchatAccountGoogleSectionTitle: String get() = "Masuk Google"
    val inchatAccountNotSignedInDesc: String get() = "Fitur ini hanya untuk Admin InChat"
    val inchatAccountErrNoActivity: String get() = "Activity tidak tersedia untuk Google Sign-In."
    val inchatAccountSignInSuccessToast: String get() = "Berhasil masuk dengan akun Google."
    val inchatAccountSigningIn: String get() = "Menghubungkan ke Google…"
    val inchatAccountSignInBtn: String get() = "Masuk dengan Google"
    val inchatAccountSignInCancelled: String get() = "Login dibatalkan. Silakan coba lagi."
    val inchatAccountPhotoCd: String get() = "Foto Profil Google"
    val inchatAccountGoogleUserFallback: String get() = "Pengguna Google"
    val inchatAccountVerifyingAdmin: String get() = "Memverifikasi peran Admin InChat…"
    val inchatAccountAdminVerified: String get() = "Admin InChat Terverifikasi"
    val inchatAccountAdminStatsFormat: String get() = "Tombol moderasi di menu Jelajah sudah aktif. Laporan terbuka: %1\$d • Pengguna diblokir: %2\$d"
    val inchatAccountNotAdminWarning: String get() = "Ditolak: Akun Google ini tidak terdaftar sebagai Admin InChat."
    val inchatAccountSignOutBtn: String get() = "Keluar dari Akun Google"
    val inchatAccountXmppIdentityTitle: String get() = "Identitas XMPP Aktif"
    val inchatAccountXmppJidFormat: String get() = "JID: %1\$s"
    val inchatAccountXmppNotConnected: String get() = "Belum terhubung"
    val inchatAccountXmppStatusFormat: String get() = "Status koneksi XMPP: %1\$s"
    val inchatAccountOwnerVerified: String get() = "Owner Utama • Kelola Admin Aktif"
    val inchatAccountManageAdminsTitle: String get() = "Kelola Admin"
    val inchatAccountManageAdminsDesc: String get() = "Khusus Owner: tambahkan akun Gmail terverifikasi sebagai Admin moderator Jelajah. Admin tambahan dapat memoderasi konten, tetapi tidak bisa menambah atau menghapus admin lain."
    val inchatAccountAdminEmailLabel: String get() = "Email Gmail Admin"
    val inchatAccountAdminEmailPlaceholder: String get() = "contoh: moderator@gmail.com"
    val inchatAccountAdminNameLabel: String get() = "Nama / Label Admin (opsional)"
    val inchatAccountAdminNamePlaceholder: String get() = "contoh: Moderator 1"
    val inchatAccountAddAdminBtn: String get() = "Tambah Admin"
    val inchatAccountAddingAdmin: String get() = "Menambahkan Admin…"
    val inchatAccountAdminListTitle: String get() = "Daftar Admin Terdaftar"
    val inchatAccountAdminListEmpty: String get() = "Belum ada admin tambahan terdaftar."
    val inchatAccountRemoveAdminCd: String get() = "Hapus Admin"
    val inchatAccountRemoveAdminConfirmTitle: String get() = "Hapus Akses Admin?"
    val inchatAccountRemoveAdminConfirmFormat: String get() = "Cabut akses moderasi Jelajah untuk %1\$s (%2\$s)?"
    val inchatAccountAddAdminSuccessFormat: String get() = "Admin %1\$s berhasil ditambahkan."
    val inchatAccountRemoveAdminSuccessFormat: String get() = "Akses admin %1\$s dihapus."

    val roomModerationMenu: String get() = "Room Moderation"
    val roomConfigurationMenu: String get() = "Room Configuration"
    val ownerOnlyNotice: String get() = "Owner only action."
    val managingRoomTitle: String get() = "Manage Room"
    val bookmarkTitle: String get() = "Bookmark"
    val editBookmarkTitle: String get() = "Edit Bookmark"
    val editRoomNameLabel: String get() = "Nama Room"
    val editNicknameLabel: String get() = "Nickname di Room"
    val joinAndOpenRoom: String get() = "Buka Ruang Obrolan"
    val changeRoomColor: String get() = "Ubah Warna"
    val editRoomNameMenu: String get() = "Ganti Nama"
    val editNickMenu: String get() = "Ganti Nick"
    val editRoomNameDialogTitle: String get() = "Ganti Nama Room"
    val editNicknameDialogTitle: String get() = "Ganti Nickname"
    val searchBookmarksPlaceholder: String get() = "Search bookmarks..."
    val noBookmarksMatchSearch: String get() = "No bookmarks match your search."
    val addBookmarkMenu: String get() = "Add Bookmark"
    val joinRoomMenu: String get() = "Join Room"
    val addBookmarkDialogTitle: String get() = "Add Bookmark"
    val bookmarkRoomJidLabel: String get() = "Room JID"
    val bookmarkRoomJidPlaceholder: String get() = "room@conference.server.com"
    val bookmarkMoreOptionsDesc: String get() = "More options"
    val turnOnAutoJoin: String get() = "Turn on Auto-Join"
    val turnOffAutoJoin: String get() = "Turn off Auto-Join"
    val privacyPolicyLabel: String get() = "Privacy Policy"
    val privacyPolicyContent: String get() = ""
    val termsOfUseLabel: String get() = "Terms of Use"
    val termsOfUseContent: String get() = ""
    val feedCommentNotifBody: String get() = "Commented on your post: %s"
    val feedCommentLikeNotif: String get() = "Liked your comment in feed."
    val feedPostLikeNotif: String get() = "Liked your feed post."
    val blockContact: String get() = "Block Contact"
    val unblockContact: String get() = "Unblock Contact"
    val blockedContacts: String get() = "Blocked Contacts"
    val blockedContactsEmpty: String get() = "No blocked contacts."
    val contactBlockedToast: String get() = "Contact blocked."
    val contactUnblockedToast: String get() = "Contact unblocked."
    val confirmBlockTitle: String get() = "Block Contact?"
    val confirmBlockMessage: String get() = "You will no longer receive messages or calls from %1\$s."
    val blockedStatusLabel: String get() = "Blocked"
    val blockedContactsSubtitle: String get() = "Manage blocked contacts list"
    val feedNotifSettingsTitle: String get() = "Feed Notifications"
    val feedNotifSettingsDesc: String get() = "Manage alerts for comments, replies, and likes in Feed."
    val feedNotifEnabledStatus: String get() = "Feed Notifications Enabled"
    val feedNotifDisabledStatus: String get() = "Feed Notifications Disabled"
    val feedNotifCommentsTitle: String get() = "Comments & Replies"
    val feedNotifCommentsDesc: String get() = "Notify when someone comments or replies on your Feed"
    val feedNotifLikesTitle: String get() = "Post & Comment Likes"
    val feedNotifLikesDesc: String get() = "Notify when someone likes your post or comment"
    val feedNotifSystemChannelBtn: String get() = "System Channel Settings (Feed)"
    val feedNotifGlobalOffHint: String get() = "Enable main notifications above to receive Feed alerts."
    val testNotifFeedBtn: String get() = "Test Feed"
    val testNotifFeedSampleBody: String get() = "Commented on your post: Nice update!"
    val testNotifFeedToast: String get() = "Test Feed notification sent!"
    val testNotifFeedBlockedToast: String get() = "Feed notifications are currently turned off."
    val notifChannelActiveLabel: String get() = "Active"
    val notifChannelPausedLabel: String get() = "Off"

    // Multi-Account
    val savedAccountsHeader: String get() = "Saved Accounts"
    val addAccountBtn: String get() = "Add Account"
    val activeAccountBadge: String get() = "Active"
    val switchToAccountAction: String get() = "Switch Account"
    val switchingAccountStatus: String get() = "Switching to %1\$s..."
    val removeAccountAction: String get() = "Remove Account"
    val removeAccountConfirmTitle: String get() = "Remove Account from Device?"
    val removeAccountConfirmDesc: String get() = "Account %1\$s and its local chat history, contacts, and settings will be removed from this device."
    val noSavedPasswordHint: String get() = "Password not saved — enter manually to connect"
    val manageAccountsLabel: String get() = "Manage Accounts"
    val accountsButtonLabel: String get() = "Accounts"
    val accountCountFormat: String get() = "%1\$d saved accounts"
    val addNewAccountTitle: String get() = "Add New Account"
    val addNewAccountDesc: String get() = "Sign in or register another XMPP account without removing existing ones."
    val accountRemovedToast: String get() = "Account %1\$s removed."
    val multiAccountSubtitle: String get() = "Connect & manage multiple XMPP accounts simultaneously"
    val accountsOnlineSummaryFormat: String get() = "%1\$d/%2\$d accounts online"
    val viaAccountPrefix: String get() = "via %1\$s"
    val selectAccountLabel: String get() = "Use Account"
    val accountEnabledDesc: String get() = "Simultaneous connection enabled"
    val accountDisabledDesc: String get() = "Account paused (offline)"
    val reconnectAccountAction: String get() = "Reconnect"
    val editAccountAction: String get() = "Edit"
    val createStoryAction: String get() = "Create Story"
    val createStoryDialogTitle: String get() = "Create Story"
    val createTextStoryOption: String get() = "Text Story"
    val createTextStoryDesc: String get() = "Write a story with background color"
    val createPhotoStoryOption: String get() = "Photo Story"
    val createPhotoStoryDesc: String get() = "Pick an image from gallery"
    val createVideoStoryOption: String get() = "Video Story"
    val createVideoStoryDesc: String get() = "Pick a video from gallery"
    val createCameraPhotoOption: String get() = "Take Photo"
    val createCameraPhotoDesc: String get() = "Capture a photo directly with camera"
    val createCameraVideoOption: String get() = "Record Video"
    val createCameraVideoDesc: String get() = "Record a video directly with camera"
    val setStatusAction: String get() = "Set Status"
    val setStatusDialogTitle: String get() = "Set Status"
    val setStatusModeLabel: String get() = "Availability"
    val setStatusMessageLabel: String get() = "Status message"
    val setStatusMessagePlaceholder: String get() = "What are you up to?"
    val setStatusClearAction: String get() = "Clear"
    val setStatusSavedSuccess: String get() = "Status updated."
    val setStatusOfflineNotice: String get() = "Account is offline. Your status message will be applied when reconnected."
    val autoStatusTitle: String get() = "Auto Status (Idle)"
    val autoStatusOffSummary: String get() = "Automatically change status when idle"
    val autoStatusSummaryFormat: String get() = "Away %1\$dm → XA %2\$dm → DND %3\$dm"
    val autoStatusMinutesFormat: String get() = "%1\$d min"
    val autoStatusHelperDesc: String get() = "Changes status sequentially while idle and restores your previous status when you return."
    val autoStatusDecreaseDesc: String get() = "Decrease minutes"
    val autoStatusIncreaseDesc: String get() = "Increase minutes"
    val editProfileVCardAction: String get() = "Edit Profile (vCard)"
    val editCredentialsAction: String get() = "Edit Account / Server"
    val accountActionsDesc: String get() = "Account actions"
    val vcardEditTitle: String get() = "Edit Profile (vCard)"
    val vcardSectionIdentity: String get() = "Identity"
    val vcardSectionAbout: String get() = "About"
    val vcardSectionContact: String get() = "Contact"
    val vcardSectionWorkLocation: String get() = "Work & Location"
    val vcardFullNameLabel: String get() = "Full Name (FN)"
    val vcardFirstNameLabel: String get() = "First Name"
    val vcardMiddleNameLabel: String get() = "Middle Name"
    val vcardLastNameLabel: String get() = "Last Name"
    val vcardNicknameLabel: String get() = "Nickname"
    val vcardBirthdayLabel: String get() = "Birthday (YYYY-MM-DD)"
    val vcardBioLabel: String get() = "Bio / Description"
    val vcardEmailHomeLabel: String get() = "Personal Email"
    val vcardEmailWorkLabel: String get() = "Work Email"
    val vcardPhoneHomeLabel: String get() = "Personal Phone"
    val vcardPhoneWorkLabel: String get() = "Work Phone"
    val vcardWebsiteLabel: String get() = "Website (URL)"
    val vcardOrganizationLabel: String get() = "Organization"
    val vcardOrgUnitLabel: String get() = "Department / Unit"
    val vcardTitleLabel: String get() = "Job Title"
    val vcardRoleLabel: String get() = "Role"
    val vcardCityLabel: String get() = "City"
    val vcardCountryLabel: String get() = "Country"
    val vcardRemovePhotoAction: String get() = "Remove photo"
    val vcardOfflineNotice: String get() = "Connect this account first to load and save vCard profile changes."
    val vcardLoadingStatus: String get() = "Loading vCard from server..."
    val vcardLoadFailedFormat: String get() = "Failed to load vCard: %1\$s"
    val vcardSavedSuccess: String get() = "vCard profile saved to server."
    val vcardSaveFailedFormat: String get() = "Failed to save vCard: %1\$s"
    val vcardSavingLabel: String get() = "Saving..."
    val retryAction: String get() = "Retry"
    val emptyAccountSectionLabel: String get() = "No items for this account"
    val expandSectionDesc: String get() = "Expand account section"
    val collapseSectionDesc: String get() = "Collapse account section"
    val postAsAccountPrefix: String get() = "Post as:"
    val statusTargetAccountLabel: String get() = "Apply to:"
    val allAccountsOption: String get() = "All Accounts"
    val postAuthorAccountLabel: String get() = "Author account:"
    val sendFromNicknameFormat: String get() = "Send from %1\$s"
    val alreadyJoinedBadge: String get() = "Joined"

    // Encryption & OMEMO Settings
    val settingsSecurityTitle: String get() = "Encryption & Security (OMEMO)"
    val settingsSecuritySubtitle: String get() = "OMEMO (XEP-0384) encryption, device fingerprints, verification & OpenPGP"
    val omemoE2eeTitle: String get() = "OMEMO End-to-End Encryption"
    val omemoE2eeDesc: String get() = "XEP-0384: Modern encryption protocol based on Signal Double Ratchet for 1-on-1 direct chats."
    val omemoIdentityCardTitle: String get() = "Your Device Identity & Fingerprint"
    val omemoDeviceIdFormat: String get() = "Device ID: %1\$s"
    val omemoActiveReadyLabel: String get() = "Active & Ready"
    val omemoFingerprintLabel: String get() = "Key Fingerprint:"
    val omemoFingerprintActiveSession: String get() = "Fingerprint active in current session"
    val omemoFingerprintCopiedToast: String get() = "OMEMO fingerprint copied to clipboard."
    val omemoCopyFingerprintBtn: String get() = "Copy Key Fingerprint"
    val omemoBtbvTitle: String get() = "Automatically Trust New Devices (BTBV)"
    val omemoBtbvDesc: String get() = "Blind Trust Before Verification: Automatically trusts new device keys from contacts so messaging is not interrupted."
    val omemoCompatibilityTitle: String get() = "OMEMO & OpenPGP Compatibility"
    val omemoCompatibilityDesc: String get() = "• OMEMO (XEP-0384): Uses the Signal Protocol algorithm with Perfect Forward Secrecy (PFS), compatible with XMPP clients such as Conversations, Dino, Gajim, Monocles, and Siskin IM.\n• OpenPGP (XEP-0027 / XEP-0373): OpenPGP encrypted messages from desktop clients are also automatically detected in chat history.\n• How to Use: In a direct (1-on-1) chat, tap the Lock icon in the top bar or next to the input field to enable/disable encryption."
    val bookmarkNameEmptyError: String get() = "Room name cannot be empty."
    val bookmarkNickEmptyError: String get() = "Nickname cannot be empty."
    val bookmarkSaveFailedPrefix: String get() = "Failed to save bookmark:"
    val bookmarkAutoJoinBadge: String get() = "Auto-join"
    val bookmarkNickPrefix: String get() = "Nick: %1\$s"
    val bookmarkDefaultNick: String get() = "Default"
    val bookmarkNickExamplePlaceholder: String get() = "e.g. User"
    val bookmarkSyncMenu: String get() = "Sync from Server"
    val bookmarkRoomConfigMenu: String get() = "Room Settings"
    val bookmarkEditPasswordMenu: String get() = "Edit Password"
    val bookmarkEditPasswordDialogTitle: String get() = "Edit Bookmark Password"
    val bookmarkPasswordClearHint: String get() = "Leave empty to remove saved password"
    val bookmarkDeleteConfirmTitle: String get() = "Remove Bookmark?"
    val bookmarkDeleteConfirmMessage: String get() = "Remove \"%1\$s\" from your bookmarks?"
    val bookmarkDeletedToast: String get() = "Bookmark removed"
    val bookmarkDeleteFailedPrefix: String get() = "Failed to remove bookmark:"
    val bookmarkAutoJoinFailedPrefix: String get() = "Failed to update auto-join:"
    val nicknameInvalidError: String get() = "Nickname cannot contain '/' or control characters."
    val nicknameConflictError: String get() = "Nickname is already in use in this room."
    val nicknameNotAuthenticatedError: String get() = "Not authenticated to the server yet."
    val nicknameUnchangedNotice: String get() = "Nickname is already set to this value."
    val nicknameUpdatedSuccess: String get() = "Nickname updated"
    val nicknameSavedOfflineNotice: String get() = "Nickname saved locally and will apply when reconnected."
    val pendingRequestsTitle: String get() = "Pending Friend Requests"
    val acceptRequestBtn: String get() = "Accept"
    val rejectRequestBtn: String get() = "Decline"
    val noContactsMatchFilter: String get() = "No contacts match this filter."
    val contactNameEmptyError: String get() = "Display name cannot be empty."
    val contactBlockFailedPrefix: String get() = "Failed to block contact:"
    val contactUnblockFailedPrefix: String get() = "Failed to unblock contact:"
    val subscriptionAcceptedToast: String get() = "Friend request accepted."
    val subscriptionRejectedToast: String get() = "Friend request declined."
    val backupPassphraseEmptyExportError: String get() = "AES-256 passphrase cannot be empty before exporting backup."
    val backupPassphraseEmptyImportError: String get() = "AES-256 passphrase cannot be empty before importing backup."
    val inchatAccountAddAdminFailedDefault: String get() = "Failed to add admin."
    val inchatAccountRemoveAdminFailedDefault: String get() = "Failed to remove admin."
    val testNotifPushDisabledToast: String get() = "Main notifications are turned off. Enable them first to test."
    val testNotifPermDeniedToast: String get() = "Notification permission is not granted. Please allow notifications first."
    val testNotifFailedToast: String get() = "Could not display test notification."
    val openSettingsFailedToast: String get() = "Unable to open system settings on this device."
    val unsavedChangesTitle: String get() = "Unsaved Changes"
    val unsavedChangesMessage: String get() = "You have unsaved font changes. Discard them and go back?"
    val discardChangesBtn: String get() = "Discard"
    val keepEditingBtn: String get() = "Keep Editing"
    val showPasswordDesc: String get() = "Show passphrase"
    val hidePasswordDesc: String get() = "Hide passphrase"
    val whisperSourcesCountFormat: String get() = "%1\$d sources"
    val whisperMoreSourcesFormat: String get() = "+%1\$d more"
    val whisperEndAllSources: String get() = "End All"
    val whisperCloseSourceDesc: String get() = "Close this private chat"
    val whisperSourceRoomPrefix: String get() = "Room"
    val whisperSourceAccountPrefix: String get() = "Account"

    // Explore moderation, attachment, account setup, admin panel, story, theme, map, call labels
    val jelajahModerationTitle: String get() = "Explore Moderation"
    val jelajahAccountBannedTitle: String get() = "Your Account Is Banned from Explore"
    val jelajahReasonFormat: String get() = "Reason: %1\$s"
    val jelajahDefaultBanReason: String get() = "Violating Explore community guidelines"
    val jelajahDeletePostConfirmTitle: String get() = "Delete Explore Post?"
    val jelajahDeletePostConfirmMsg: String get() = "This post will be permanently deleted from Explore for all users."
    val jelajahDeleteCommentConfirmTitle: String get() = "Delete Comment?"
    val jelajahDeleteCommentConfirmMsg: String get() = "This comment will be permanently deleted from the Explore post."
    val jelajahModeratePostDesc: String get() = "Moderate Post"
    val jelajahAdminDeletePostMenu: String get() = "Delete Post (Admin)"
    val jelajahUnbanAuthorMenu: String get() = "Unban Author"
    val jelajahBanAuthorMenu: String get() = "Ban Author"
    val jelajahReportPostTitle: String get() = "Report Post"
    val jelajahReportCommentTitle: String get() = "Report Comment"
    val jelajahBannedCommentNotice: String get() = "Your account is currently banned from commenting in Explore."
    val jelajahReportAction: String get() = "Report"
    val jelajahModAdminLabelFormat: String get() = "Admin: %1\$s"
    val jelajahModReportsTabFormat: String get() = "Reports (%1\$d open)"
    val jelajahModBannedTabFormat: String get() = "Banned (%1\$d)"
    val jelajahModNoReportsTitle: String get() = "No incoming reports yet"
    val jelajahModNoReportsDesc: String get() = "User reports on Explore posts or comments will appear here."
    val jelajahModStatusOpen: String get() = "OPEN"
    val jelajahModStatusResolved: String get() = "RESOLVED"
    val jelajahModStatusDismissed: String get() = "DISMISSED"
    val jelajahModTypeComment: String get() = "Comment"
    val jelajahModTypePost: String get() = "Post"
    val jelajahModReportedUserFormat: String get() = "Reported: %1\$s (%2\$s)"
    val jelajahModReporterFormat: String get() = "Reporter: %1\$s"
    val jelajahModDeleteCommentBtn: String get() = "Delete Comment"
    val jelajahModDeletePostBtn: String get() = "Delete Post"
    val jelajahModBanAuthorBtn: String get() = "Ban Author"
    val jelajahModDismissBtn: String get() = "Dismiss"
    val jelajahModDeleteLogBtn: String get() = "Delete Log"
    val jelajahModBanJidCardTitle: String get() = "Ban JID Directly"
    val jelajahModJidLabel: String get() = "XMPP JID (e.g. user@domain.com)"
    val jelajahModBanReasonLabel: String get() = "Ban reason"
    val jelajahModBanJidBtn: String get() = "Ban JID"
    val jelajahModNoBannedUsers: String get() = "No users are currently banned from Explore."
    val jelajahModBannedAtFormat: String get() = "Banned: %1\$s"
    val jelajahModBanDialogTitle: String get() = "Ban User in Explore"
    val jelajahModBanDialogDescFormat: String get() = "User (%1\$s) will no longer be able to create posts, comment, or send reports in Explore."
    val jelajahModPresetSpamPromo: String get() = "Spam / Promotion"
    val jelajahModPresetHateSpeech: String get() = "Hate Speech"
    val jelajahModPresetInappropriate: String get() = "Inappropriate Content"
    val jelajahModPresetHarassment: String get() = "Harassment"
    val jelajahModPresetSpamAds: String get() = "Spam or Ads"
    val jelajahModPresetPhishing: String get() = "Scam / Phishing"
    val jelajahModReportDialogDescFormat: String get() = "Report content from %1\$s to Explore moderators."
    val jelajahModReportReasonMinLabel: String get() = "Report reason (min. 3 characters)"
    val jelajahModSendReportBtn: String get() = "Submit Report"
    val attachmentDescOptionalLabel: String get() = "Message description (optional)"
    val attachmentDescPlaceholder: String get() = "Write a description or caption for this file..."
    val addAccountJidHintLabel: String get() = "Jabber ID (JID) e.g. user@server.com"
    val hideAdvancedSettingsBtn: String get() = "Hide Advanced Settings"
    val showAdvancedSettingsBtn: String get() = "Show Advanced Settings (Custom Host/Port)"
    val customHostOptionalLabel: String get() = "Custom Host (Optional)"
    val useTlsCheckboxLabel: String get() = "Use TLS"
    val invalidJidExampleError: String get() = "Please enter a valid Jabber ID (e.g. user@chat.org)"
    val addAndConnectBtn: String get() = "Add & Connect"
    val noTlsConfirmTitle: String get() = "Register Without Encryption (TLS)?"
    val noTlsConfirmMessage: String get() = "Security warning: Registering without TLS sends your username, password, and account details in plain text without encryption, which risks interception on the network. Continue only if you fully trust this server and network."
    val invalidPortRangeError: String get() = "Port must be a number between 1 and 65535"
    val discoParticipantsRefreshDesc: String get() = "Refresh disco participants"
    val discoParticipantsLoading: String get() = "Fetching participant list from disco#info..."
    val discoItemsUnavailableDesc: String get() = "disco#items participant list is unavailable. Join the room to view online participants."
    val discoItemsCountHiddenFormat: String get() = "Room has %1\$d participants (disco#info), but the server did not return names via disco#items."
    val discoNoActiveParticipantsDesc: String get() = "No active participants returned by the server (join the room to view online participants)."
    val discoExtraParticipantsFormat: String get() = "Detected from disco#items (%1\$d)"
    val roleOutcast: String get() = "Outcast"
    val storyPhotoDesc: String get() = "Status photo"
    val storyNoViewersYet: String get() = "No one has viewed this status yet."
    val myAvatarDesc: String get() = "My Avatar"
    val statusPreviewDesc: String get() = "Status Preview"
    val drawerAppTagline: String get() = "is a full-featured XMPP client for Android"
    val themePreviewGreetingOther: String get() = "Hello!"
    val themePreviewGreetingMine: String get() = "Awesome!"
    val mapZoomInDesc: String get() = "Zoom in"
    val mapZoomOutDesc: String get() = "Zoom out"
    val colorPickerLabel: String get() = "Color Picker"
    val verifiedXep0092Desc: String get() = "Verified XEP-0092"
    val omemoEncryptedDesc: String get() = "OMEMO Encrypted"
    val avatarOfUserFormat: String get() = "Avatar of %1\$s"
    val avatarOfRoomFormat: String get() = "Room avatar %1\$s"
    val shortNickBadge: String get() = "Nick"
    val callVideoLabel: String get() = "Video"

    // App update, service discovery, repository, and ViewModel feedback messages
    val updateNotifText: String get() = "Update available. Tap to review release notes and install."
    val updateChannelName: String get() = "App Updates"
    val updateChannelDesc: String get() = "Notifications when a new version of InChat is available"
    val updateApkNotFoundFormat: String get() = "APK not found in release %1\$s"
    val updateRateLimitFormat: String get() = "GitHub request limit reached (HTTP %1\$d). Please try again later."
    val updateCheckHttpFailedFormat: String get() = "Failed to check for updates (HTTP %1\$d)"
    val updateCheckFailedDefault: String get() = "Failed to check for updates"
    val updateDownloadUrlMissing: String get() = "APK download URL not found in latest release assets."
    val updateUrlRejectedError: String get() = "Update URL rejected: only HTTPS downloads from official release hosts are allowed."
    val updateVersionInvalidError: String get() = "Invalid update version identifier."
    val updateInsecureRedirectError: String get() = "Insecure update redirect blocked."
    val updateChecksumFailedError: String get() = "APK checksum verification failed."
    val updateSignatureFailedError: String get() = "APK signature verification failed."
    val updateDownloadFailedDefault: String get() = "Failed to download update APK"
    val updateInstallerOpenFailedDefault: String get() = "Failed to open APK installer"
    val discoEnterDomainError: String get() = "Enter an XMPP server domain (e.g. jabber.ru)"
    val discoNotConnectedError: String get() = "Not connected to an XMPP server yet. Please sign in first."
    val discoTimeoutFormat: String get() = "Connection to %1\$s timed out. The server may be slow or unresponsive."
    val discoServerRejectedFallback: String get() = "Server declined or does not support disco#items"
    val discoFailedFormat: String get() = "Failed to disco %1\$s: %2\$s"
    val unknownErrorDefault: String get() = "An error occurred"
    val repoPingFailedDisconnect: String get() = "Connection lost (Ping probe failed)"
    val repoAccountNotConnectedError: String get() = "Account is not connected to the XMPP server yet."
    val repoBookmarkSyncFailedDefault: String get() = "Failed to sync bookmarks from server."
    val repoBookmarkFetchFailedDefault: String get() = "Failed to retrieve bookmark list from server."
    val repoOpenPgpEncryptedPlaceholder: String get() = "🔒 [OpenPGP Encrypted Message]"
    val repoVoiceMessageBracket: String get() = "[Voice Message]"
    val repoInvalidRoomJidFormatError: String get() = "Invalid room JID format."
    val repoNotAuthenticatedError: String get() = "Not connected and authenticated to the XMPP server yet."
    val repoJoinRoomFailedFormat: String get() = "Failed to join room %1\$s"
    val repoOnlyMucBookmarkError: String get() = "Only MUC group rooms can be saved to bookmarks."
    val repoBookmarkSaveFailedDefault: String get() = "Failed to save bookmark to server."
    val repoSavedRoomTopic: String get() = "Saved Room"
    val repoRoomSavedToFavorites: String get() = "Room saved to favorites"
    val repoInvalidRoomJidError: String get() = "Invalid room JID."
    val repoBookmarkDeleteFailedDefault: String get() = "Failed to remove bookmark from server."
    val repoAutoJoinUpdateFailedDefault: String get() = "Failed to update auto-join on server."
    val repoEmptyMessageError: String get() = "Message cannot be empty."
    val repoMucRoomDefaultTopic: String get() = "MUC Room"
    val repoDirectChatDefaultTopic: String get() = "Direct Chat (1-on-1)"
    val repoOmemoDisconnectedPlaintextError: String get() = "XMPP connection lost. OMEMO message was not sent in plain text."
    val repoOmemoFailedPrefix: String get() = "⚠️ OMEMO Failed:"
    val repoOmemoNetworkErrorDefault: String get() = "network error"
    val repoOmemoStanzaSendFailedFormat: String get() = "Failed to send OMEMO stanza: %1\$s"
    val repoMessageSendFailedFormat: String get() = "Failed to send message to %1\$s"
    val repoWhisperSendFailedFormat: String get() = "Failed to send whisper to @%1\$s"
    val repoRoomNotConnectedError: String get() = "Not connected to the XMPP room."
    val repoWhisperAttachmentSendFailed: String get() = "Failed to send whisper attachment."
    val repoWhisperAttachmentUploadFailed: String get() = "Failed to upload whisper attachment."
    val repoVoiceBodyFormat: String get() = "🎤 Voice Message (%1\$ds)"
    val repoWhisperVoicePreviewFormat: String get() = "[Whisper to @%1\$s] [Voice Message]"
    val repoWhisperVoiceSendFailed: String get() = "Failed to send whisper voice message."
    val repoWhisperVoiceUploadFailed: String get() = "Failed to upload whisper voice message."
    val repoEmptyTargetJidError: String get() = "Target JID is empty."
    val repoFileBracketPrefix: String get() = "[File]"
    val repoFileNotConnectedToast: String get() = "Failed to send file: not connected to the XMPP server."
    val repoFileNotAuthenticatedToast: String get() = "Failed to send file: XMPP session is not authenticated yet."
    val repoFileOmemoNotSentFormat: String get() = "File not sent (OMEMO): %1\$s"
    val repoFileOmemoSendFailedFormat: String get() = "Failed to send OMEMO file: %1\$s"
    val repoFileSendFailedDefault: String get() = "Failed to send file."
    val repoFileSendRoomFailedDefault: String get() = "Failed to send to room"
    val repoFileUploadedRoomSendFailedFormat: String get() = "File uploaded, but failed to send to room: %1\$s"
    val repoFileSendContactFailedFormat: String get() = "Failed to send file to contact: %1\$s"
    val repoFileUploadedNotJoinedFormat: String get() = "File uploaded, but you have not joined room %1\$s yet."
    val repoFileUploadFailedFormat: String get() = "Failed to upload file: %1\$s"
    val repoVoiceOmemoDisconnectedError: String get() = "XMPP connection lost. OMEMO voice message was not sent."
    val repoVoiceOmemoNotSentFormat: String get() = "Voice message not sent (OMEMO): %1\$s"
    val repoVoiceUploadHttpError: String get() = "Failed to upload voice message to XEP-0363 server."
    val repoVoiceOmemoSendFailedFormat: String get() = "Failed to send OMEMO voice message: %1\$s"
    val repoVoiceSendFailedDefault: String get() = "Failed to send voice message"
    val repoEmptyContactJidError: String get() = "Contact JID is empty."
    val repoMediaProcessVideoFailed: String get() = "Failed to process video from camera or gallery."
    val repoMediaProcessImageFailed: String get() = "Failed to process image from camera or gallery."
    val repoFeedLoadUnavailable: String get() = "Unable to load Explore feed right now."
    val repoFeedEmptyPostError: String get() = "Post content or media attachment cannot be empty."
    val repoFeedBannedErrorFormat: String get() = "Your account is currently banned from Explore (%1\$s)."
    val repoFeedMediaUploadFailed: String get() = "Failed to upload Explore post media."
    val repoFeedCloudUnavailable: String get() = "Explore cloud service is unavailable."
    val repoFeedCommentAttachmentFailed: String get() = "Failed to upload comment attachment."
    val repoFeedCommentSendFailed: String get() = "Failed to send comment."
    val repoFeedCommentNetworkFailed: String get() = "Failed to send comment to Explore. Please check your connection."
    val repoFeedCommentXmppUploadFailed: String get() = "Failed to upload comment attachment to XMPP server."
    val repoModInvalidBanJid: String get() = "Invalid user JID to ban."
    val repoModRequireGoogleAdmin: String get() = "Please sign in with an Admin Google account first."
    val repoModVerifiedAdminBanOnly: String get() = "Only verified Explore Admins can ban users."
    val repoModInvalidJid: String get() = "Invalid user JID."
    val repoModVerifiedAdminUnbanOnly: String get() = "Only verified Explore Admins can unban users."
    val repoModVerifiedAdminReportUpdateOnly: String get() = "Only verified Explore Admins can update reports."
    val repoModInvalidReportStatus: String get() = "Invalid report status."
    val repoModVerifiedAdminReportDeleteOnly: String get() = "Only verified Explore Admins can delete reports."
    val repoModOwnerAddAdminOnly: String get() = "Only a verified Owner account can add admins."
    val repoModOwnerRemoveAdminOnly: String get() = "Only a verified Owner account can remove admins."
    val repoModInvalidAdminId: String get() = "Invalid admin ID."
    val repoModCannotRemoveOwner: String get() = "The Owner account cannot be removed."
    val repoIqSearchDetectFailed: String get() = "Failed to detect jabber:iq:search service."
    val vmTranslateFailedToast: String get() = "Unable to translate this message. Please check your internet connection."
    val vmMessageSendFailedFormat: String get() = "Failed to send message: %1\$s"
    val vmFileSendFailedFormat: String get() = "Failed to send file: %1\$s"
    val vmVoiceSendFailedFormat: String get() = "Failed to send voice message: %1\$s"
    val vmBookmarksSyncedToast: String get() = "Favorites synced from server."
    val vmSyncFailedFormat: String get() = "Sync failed: %1\$s"
    val vmDiscoItemsRestrictedError: String get() = "Server does not allow retrieving participant list (disco#items)."
    val vmDiscoParticipantsFailed: String get() = "Failed to retrieve room participant disco#info."
    val vmRoomConfigUpdatedToast: String get() = "Room configuration updated!"
    val vmRoomConfigUpdateFailedFormat: String get() = "Failed to update room: %1\$s"
    val vmRoomRightsCheckFailed: String get() = "Unable to check room permissions right now."
    val vmRoomAdminOpenFailedFormat: String get() = "Failed to open room management: %1\$s"
    val vmOmemoMessageNotSentFormat: String get() = "Message not sent (OMEMO): %1\$s"
    val vmLocationOmemoNotSentFormat: String get() = "Location not sent (OMEMO): %1\$s"
    val vmCallStartFailedDefault: String get() = "Failed to start call."
    val vmEmptyRoomJidError: String get() = "Room JID is empty."
    val vmJoinFailedFormat: String get() = "Failed to join: %1\$s"
    val vmBackupExportFailedFormat: String get() = "Export failed: %1\$s"
    val vmBackupRestoreFailedDefault: String get() = "Failed to restore backup"
    val vmIbrRejectedDefault: String get() = "In-Band Registration was declined by the server. Please try another server."
    val vmRegisterFailedDefault: String get() = "Failed to register new JID account on server"
    val vmGalleryImageReadFailed: String get() = "Failed to read image from gallery."
    val vmProfilePhotoUpdatedToast: String get() = "Profile photo updated!"
    val vmProfilePhotoUpdateFailedFormat: String get() = "Failed to update profile photo: %1\$s"
    val vmRoomAvatarUpdatedFormat: String get() = "Avatar for room %1\$s updated!"
    val vmRoomAvatarUpdateFailedFormat: String get() = "Failed to update room avatar: %1\$s"
    val vmConnectFailedFormat: String get() = "Failed to connect (%1\$s): %2\$s"
    val vmContactAddedFormat: String get() = "Contact %1\$s added."
    val vmContactAddFailedDefault: String get() = "Failed to add contact."
    val vmFriendRequestSendFailedDefault: String get() = "Failed to send friend request."
    val vmContactRemoveFailedDefault: String get() = "Failed to delete contact."
    val vmContactRenameFailedDefault: String get() = "Failed to rename contact."
    val vmFriendRequestAcceptFailedDefault: String get() = "Failed to accept friend request."
    val vmFriendRequestRejectFailedDefault: String get() = "Failed to decline friend request."
    val vmNicknameChangeFailedDefault: String get() = "Failed to change nickname"
    val vmBookmarkPasswordSaveFailedDefault: String get() = "Failed to save bookmark password"
    val vmOwnerAddedFormat: String get() = "Owner added: %1\$s"
    val vmOwnerRevokedFormat: String get() = "Owner revoked: %1\$s"
    val vmAffiliationResetFormat: String get() = "Affiliation reset: %1\$s"
    val vmMemberAddedFormat: String get() = "Member added: %1\$s"
    val vmMemberRevokedFormat: String get() = "Member revoked: %1\$s"
    val vmAdminAddedFormat: String get() = "Admin added: %1\$s"
    val vmAdminRevokedFormat: String get() = "Admin revoked: %1\$s"
    val vmStoryShareFailedDefault: String get() = "Failed to share story"
    val vmFeedPostDeleteFailedDefault: String get() = "Failed to delete Explore post."
    val vmFeedCommentDeleteFailedDefault: String get() = "Failed to delete comment."
    val vmFeedBanUserFailedDefault: String get() = "Failed to ban user."
    val vmFeedUnbanUserFailedDefault: String get() = "Failed to unban user."
    val vmFeedReportSentToast: String get() = "Report sent to Explore moderators."
    val vmFeedReportSendFailedDefault: String get() = "Failed to send report."
    val vmFeedReportUpdateFailedDefault: String get() = "Failed to update report status."
    val vmFeedReportDeleteFailedDefault: String get() = "Failed to delete report."
    val vmFeedPostPublishFailedDefault: String get() = "Failed to publish post to Explore"
    val attachmentSendImageTitle: String get() = "Send Image"
    val attachmentSendFileTitle: String get() = "Send File"
    val attachmentSizeOnUpload: String get() = "Size calculated on upload"
    val passwordEmptyError: String get() = "Password cannot be empty"
    val repoAuthPasswordRequiredError: String get() = "Authentication failed: A password is required for this account."
    val repoBookmarksSyncTopic: String get() = "Bookmarks Sync"
    val repoWhisperBracketPrefix: String get() = "[Whisper]"
    val repoDefaultAttachmentLabel: String get() = "Attachment"
    val repoAutoJoinSuccessFormat: String get() = "Auto-joined rooms: %1\$s"
    val repoWhisperMessagePreviewFormat: String get() = "[Whisper to @%1\$s] %2\$s"
    val repoWhisperFilePreviewFormat: String get() = "[Whisper to @%1\$s] [File] %2\$s"
    val repoVoiceOmemoPreviewFormat: String get() = "⚠️ OMEMO Failed: [Voice Message]"
    val repoFileOmemoPreviewFormat: String get() = "⚠️ OMEMO Failed: %1\$s %2\$s"
    val repoVoiceUploadFailedDefault: String get() = "Failed to upload voice message"
    val repoActiveCallExistsError: String get() = "A call is already in progress."
    val repoStartingCallChatFormat: String get() = "Starting %1\$s call to @%2\$s..."
    val repoFeedConnectAccountPrompt: String get() = "Please connect your XMPP account before posting to Explore."
    val repoFeedBanDefaultReasonShort: String get() = "Rule violation"
    val repoFeedMediaConnectRequired: String get() = "You must be connected to an XMPP server to upload Explore media."
    val repoFeedCommentConnectRequired: String get() = "Please connect your XMPP account before posting a comment."
    val repoFeedCommentMediaConnectRequired: String get() = "You must be connected to an XMPP server to send a comment attachment."
    val repoModReportConnectRequired: String get() = "Please connect your XMPP account before sending a report."
    val repoModOwnerFullAccessAlready: String get() = "Owner email already has permanent full access."
    val repoIqSearchConnectRequired: String get() = "Please connect your XMPP account first to use user search."
    val repoIqSearchFailedDefault: String get() = "jabber:iq:search failed."
    val vmSavingMucConfig: String get() = "Saving MUC room configuration..."
    val vmVoiceOmemoNotSentFormat: String get() = "Voice message not sent (OMEMO): %1\$s"
    val vmNoMucServiceHint: String get() = "\n\nTip: If this is a friend's JID, use 'Start Direct Chat' from the Contacts tab."
    val vmGoogleAdminSignedOutToast: String get() = "Signed out of Google Admin account."
    val vmFeedPostDeletedToast: String get() = "Explore post deleted."
    val vmFeedUserBannedToastFormat: String get() = "User %1\$s has been banned from Explore."
    val vmFeedUserUnbannedToastFormat: String get() = "User %1\$s has been unbanned."
    val meSenderLabel: String get() = "Me"

    // XEP-0308 Last Message Correction
    val editedLabel: String get() = "edited"
    val editMessageAction: String get() = "Edit Message"
    val editingMessageLabel: String get() = "Editing message"
    val cancelEditDesc: String get() = "Cancel edit"

    // XEP-0085 Chat State Notifications
    val typingSingleFormat: String get() = "%1\$s is typing..."
    val typingTwoFormat: String get() = "%1\$s and %2\$s are typing..."
    val typingMultipleFormat: String get() = "%1\$d people are typing..."

    // XEP-0249 Direct MUC Invitations
    val inviteToRoomMenu: String get() = "Invite to Room"
    val inviteToRoomDialogTitle: String get() = "Invite to Room (XEP-0249)"
    val inviteJidOrContactLabel: String get() = "Recipient XMPP JID"
    val inviteReasonOptionalLabel: String get() = "Invitation reason (optional)"
    val sendInviteBtn: String get() = "Send Invite"
    val inviteSentToast: String get() = "Room invitation sent."
    val incomingMucInviteTitle: String get() = "Room Invitation"
    val incomingMucInviteBodyFormat: String get() = "%1\$s invited you to join %2\$s"
    val acceptInviteBtn: String get() = "Join"
    val declineInviteBtn: String get() = "Decline"

    // XEP-0234 / XEP-0261 Jingle File Transfer & IBB
    val sendViaJingleP2pOption: String get() = "Send directly P2P (Jingle IBB)"
    val sendViaJingleP2pHint: String get() = "Uses XEP-0234/0261 In-Band Bytestreams directly to peer"
    val incomingFileTransferTitle: String get() = "Incoming File (Jingle P2P)"
    val incomingFileTransferBodyFormat: String get() = "%1\$s wants to send %2\$s (%3\$s)"
    val fileTransferAcceptBtn: String get() = "Accept"
    val fileTransferDeclineBtn: String get() = "Decline"
    val fileTransferProgressFormat: String get() = "Transferring %1\$s (%2\$d%%)"

    // Compliance Suite entries for the 10 new XEPs
    val compXep0049Title: String get() = "Private XML Storage"
    val compXep0049Desc: String get() = "Stores per-account preferences privately on server via jabber:iq:private."
    val compXep0049Status: String get() = "Active"
    val compXep0085Title: String get() = "Chat State Notifications"
    val compXep0085Desc: String get() = "Real-time composing, paused, and active typing indicators in 1-on-1 & MUC."
    val compXep0085Status: String get() = "Active"
    val compXep0223Title: String get() = "Persistent Private PEP"
    val compXep0223Desc: String get() = "Configures PubSub nodes with whitelist access and persistent items."
    val compXep0223Status: String get() = "Active"
    val compXep0234Title: String get() = "Jingle File Transfer & IBB"
    val compXep0234Desc: String get() = "Direct P2P file transfer with SHA-256 verification over Jingle IBB."
    val compXep0234Status: String get() = "Active"
    val compXep0245Title: String get() = "The /me Command"
    val compXep0245Desc: String get() = "Formats third-person action messages starting with /me in chat feeds."
    val compXep0245Status: String get() = "Active"
    val compXep0249Title: String get() = "Direct MUC Invitations"
    val compXep0249Desc: String get() = "Sends and receives direct jabber:x:conference room invitations."
    val compXep0249Status: String get() = "Active"
    val compXep0308Title: String get() = "Last Message Correction"
    val compXep0308Desc: String get() = "Edits your most recent message in place across 1-on-1, OMEMO, and MUC."
    val compXep0308Status: String get() = "Active"
    val compXep0398Title: String get() = "User Avatar PEP-vCard"
    val compXep0398Desc: String get() = "Detects urn:xmpp:pep-vcard-conversion:0 to avoid redundant avatar writes."
    val compXep0398Status: String get() = "Active"
    val compXep0410Title: String get() = "MUC Self-Ping"
    val compXep0410Desc: String get() = "Verifies live room occupancy via muc#self-ping and auto-rejoins if dropped."
    val compXep0410Status: String get() = "Active"

    // Audio/Video Call Detailed Statuses, Errors & Foreground Service Notifications
    val callStatusIncoming: String get() = "Incoming call..."
    val callStatusPreparingMedia: String get() = "Preparing media & calling..."
    val callStatusCallingDevice: String get() = "Calling contact's device..."
    val callStatusContactOfflineCalling: String get() = "Contact appears offline, calling..."
    val callStatusWaitingDeviceFormat: String get() = "Waiting for device response (%1\$s)..."
    val callStatusConnectingIce: String get() = "Connecting media (ICE)..."
    val callStatusMediaInterrupted: String get() = "Media connection interrupted..."
    val callStatusAnsweredElsewhere: String get() = "Answered on another device"
    val callStatusCancelled: String get() = "Call cancelled"
    val callStatusXmppDisconnected: String get() = "XMPP connection lost"
    val callStatusWebRtcInitFailed: String get() = "Failed to initialize WebRTC"
    val callStatusWebRtcStartFailed: String get() = "Failed to start WebRTC"
    val callStatusPrepareFailed: String get() = "Failed to prepare call"
    val callStatusConnectFailed: String get() = "Failed to connect call"
    val callStatusSdpOfferFailed: String get() = "Failed to create SDP offer"
    val callStatusSdpToJingleFailed: String get() = "Failed to convert SDP to Jingle"
    val callStatusMediaNegotiationFailed: String get() = "Media negotiation failed"
    val callStatusSdpNegotiationFailed: String get() = "SDP negotiation failed"
    val callStatusJingleAnswerFailed: String get() = "Failed to build Jingle answer"
    val callStatusNoWebRtcTransport: String get() = "Peer did not send WebRTC transport"
    val callStatusPeerNoWebRtc: String get() = "Peer does not support WebRTC"
    val callStatusMediaFailedNat: String get() = "Media connection failed (NAT/Firewall)"
    val callStatusMediaFailedTimeout: String get() = "Media connection failed (ICE timeout)"
    val callErrRecipientUnavailable: String get() = "Peer is offline or unreachable (%1\$s)"
    val callErrUnsupported: String get() = "Peer does not support calls yet (%1\$s)"
    val callErrNotFound: String get() = "Call target not found (%1\$s)"
    val callErrBlocked: String get() = "Call blocked or rejected by server (%1\$s)"
    val callErrBusy: String get() = "Peer is busy"
    val callErrNotAcceptable: String get() = "Call format rejected by peer (%1\$s)"
    val callErrGenericWithDetail: String get() = "Peer does not support or declined the call (%1\$s)"
    val callErrGeneric: String get() = "Peer does not support or declined the call"
    val callErrMicInit: String get() = "Microphone initialization failed"
    val callErrMicStart: String get() = "Failed to start microphone"
    val callErrMicInput: String get() = "Microphone input error"
    val callErrSpeakerInit: String get() = "Speaker initialization failed"
    val callErrAudioOutputStart: String get() = "Failed to start audio output"
    val callErrAudioOutput: String get() = "Audio output error"
    val callErrCamUnavailableAudioMode: String get() = "Device camera unavailable (audio mode)"
    val callErrCamOpenFailedAudioMode: String get() = "Failed to open camera (audio mode)"
    val callActiveChannelName: String get() = "Active Calls"
    val callActiveVideoNotif: String get() = "Video call active"
    val callActiveVoiceNotif: String get() = "Voice call active"
    val incomingVideoCallNotif: String get() = "Incoming video call…"
    val incomingVoiceCallNotif: String get() = "Incoming voice call…"
}

fun getAppStrings(languageCode: String): AppStrings {
    val effectiveCode = if (languageCode.isBlank() || languageCode.equals("system", ignoreCase = true)) {
        java.util.Locale.getDefault().language
    } else {
        languageCode
    }
    return when (effectiveCode.lowercase().take(2)) {
        "en" -> EnglishStrings
        "ar" -> ArabicStrings
        "ru" -> RussianStrings
        "es" -> SpanishStrings
        "fr" -> FrenchStrings
        "de" -> GermanStrings
        "ja" -> JapaneseStrings
        "zh" -> ChineseStrings
        "id", "in" -> IndonesianStrings
        else -> EnglishStrings
    }
}
