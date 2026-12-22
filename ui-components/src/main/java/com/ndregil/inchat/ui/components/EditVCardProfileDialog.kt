package com.ndregil.inchat.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.XmppVCardProfile
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun EditVCardProfileDialog(
    accountJid: String,
    isConnected: Boolean,
    initialAvatarBytes: ByteArray? = null,
    onLoadVCard: suspend () -> Result<XmppVCardProfile>,
    onSaveVCard: suspend (XmppVCardProfile, Uri?, Boolean) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var reloadToken by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(isConnected) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    var fullName by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var middleName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var birthday by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var emailHome by remember { mutableStateOf("") }
    var emailWork by remember { mutableStateOf("") }
    var phoneHome by remember { mutableStateOf("") }
    var phoneWork by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var organization by remember { mutableStateOf("") }
    var organizationUnit by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }

    var serverAvatarBytes by remember { mutableStateOf<ByteArray?>(initialAvatarBytes) }
    var selectedAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var removeAvatar by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedAvatarUri = uri
            removeAvatar = false
            saveError = null
        }
    }

    LaunchedEffect(accountJid, isConnected, reloadToken) {
        if (!isConnected) {
            isLoading = false
            loadError = null
            return@LaunchedEffect
        }
        isLoading = true
        loadError = null
        val result = onLoadVCard()
        result.onSuccess { profile ->
            fullName = profile.fullName
            firstName = profile.firstName
            middleName = profile.middleName
            lastName = profile.lastName
            nickname = profile.nickname
            birthday = profile.birthday
            bio = profile.bio
            emailHome = profile.emailHome
            emailWork = profile.emailWork
            phoneHome = profile.phoneHome
            phoneWork = profile.phoneWork
            website = profile.website
            organization = profile.organization
            organizationUnit = profile.organizationUnit
            title = profile.title
            role = profile.role
            city = profile.city
            country = profile.country
            if (profile.avatarBytes != null && profile.avatarBytes!!.isNotEmpty()) {
                serverAvatarBytes = profile.avatarBytes
            }
            isLoading = false
        }.onFailure { err ->
            loadError = err.localizedMessage ?: err.message ?: "Unknown error"
            isLoading = false
        }
    }

    val effectiveAvatarBytes = if (removeAvatar) null else serverAvatarBytes
    val existingAvatarBitmap = rememberAvatarBitmap(effectiveAvatarBytes)
    val hasAnyPhoto = selectedAvatarUri != null || existingAvatarBitmap != null

    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val dismissSafely = {
        if (!isSaving) {
            focusManager.clearFocus()
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        dismissSafely()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissSafely
            )
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(max = 780.dp)
                .claySurface(
                    shape = RoundedCornerShape(24.dp),
                    isDark = isDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 12.dp,
                    borderWidth = 1.5.dp,
                    cornerRadius = 24.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("edit_vcard_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.vcardEditTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = accountJid,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = dismissSafely,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("vcard_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancel
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!isConnected) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.vcardOfflineNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = strings.vcardLoadingStatus,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        loadError?.let { errMsg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = java.lang.String.format(strings.vcardLoadFailedFormat, errMsg),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    TextButton(
                                        onClick = { reloadToken++ },
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .testTag("vcard_retry_button")
                                    ) {
                                        Text(strings.retryAction)
                                    }
                                }
                            }
                        }

                        // Avatar hero section
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clayCard(
                                    cornerRadius = 18.dp,
                                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    elevation = 5.dp,
                                    accentGlow = MaterialTheme.colorScheme.primary
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clickable(enabled = isConnected && !isSaving) {
                                            avatarPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.BottomEnd
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer)
                                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            selectedAvatarUri != null -> {
                                                AsyncImage(
                                                    model = selectedAvatarUri,
                                                    contentDescription = accountJid,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            existingAvatarBitmap != null -> {
                                                Image(
                                                    bitmap = existingAvatarBitmap,
                                                    contentDescription = accountJid,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            else -> {
                                                val fallbackLabel = nickname
                                                    .ifBlank { fullName }
                                                    .ifBlank { accountJid.substringBefore("@") }
                                                Text(
                                                    text = fallbackLabel.take(2).uppercase(Locale.getDefault()),
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.CameraAlt,
                                                contentDescription = strings.changeProfilePhotoXmpp,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            avatarPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = isConnected && !isSaving,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("vcard_pick_avatar_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.changeProfilePhotoXmpp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (hasAnyPhoto) {
                                        TextButton(
                                            onClick = {
                                                selectedAvatarUri = null
                                                removeAvatar = true
                                                saveError = null
                                            },
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("vcard_remove_avatar_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.vcardRemovePhotoAction,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Identity section
                        VCardFormSection(
                            title = strings.vcardSectionIdentity,
                            icon = Icons.Default.Person
                        ) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text(strings.vcardFullNameLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                                    .testTag("vcard_fullname_input")
                            )
                            AdaptivePairRow { useTwoCols ->
                                if (useTwoCols) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = firstName,
                                            onValueChange = { firstName = it },
                                            label = { Text(strings.vcardFirstNameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = lastName,
                                            onValueChange = { lastName = it },
                                            label = { Text(strings.vcardLastNameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = firstName,
                                            onValueChange = { firstName = it },
                                            label = { Text(strings.vcardFirstNameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = lastName,
                                            onValueChange = { lastName = it },
                                            label = { Text(strings.vcardLastNameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = middleName,
                                onValueChange = { middleName = it },
                                label = { Text(strings.vcardMiddleNameLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                            AdaptivePairRow { useTwoCols ->
                                if (useTwoCols) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = nickname,
                                            onValueChange = { nickname = it },
                                            label = { Text(strings.vcardNicknameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                                .testTag("vcard_nickname_input")
                                        )
                                        OutlinedTextField(
                                            value = birthday,
                                            onValueChange = { birthday = it },
                                            label = { Text(strings.vcardBirthdayLabel) },
                                            placeholder = { Text("1995-08-17") },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = nickname,
                                            onValueChange = { nickname = it },
                                            label = { Text(strings.vcardNicknameLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                                .testTag("vcard_nickname_input")
                                        )
                                        OutlinedTextField(
                                            value = birthday,
                                            onValueChange = { birthday = it },
                                            label = { Text(strings.vcardBirthdayLabel) },
                                            placeholder = { Text("1995-08-17") },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                }
                            }
                        }

                        // About section
                        VCardFormSection(
                            title = strings.vcardSectionAbout,
                            icon = Icons.Default.Info
                        ) {
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it },
                                label = { Text(strings.vcardBioLabel) },
                                minLines = 3,
                                maxLines = 6,
                                enabled = isConnected && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                        }

                        // Contact section
                        VCardFormSection(
                            title = strings.vcardSectionContact,
                            icon = Icons.Default.Phone
                        ) {
                            OutlinedTextField(
                                value = emailHome,
                                onValueChange = { emailHome = it },
                                label = { Text(strings.vcardEmailHomeLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                            OutlinedTextField(
                                value = emailWork,
                                onValueChange = { emailWork = it },
                                label = { Text(strings.vcardEmailWorkLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                            AdaptivePairRow { useTwoCols ->
                                if (useTwoCols) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = phoneHome,
                                            onValueChange = { phoneHome = it },
                                            label = { Text(strings.vcardPhoneHomeLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = phoneWork,
                                            onValueChange = { phoneWork = it },
                                            label = { Text(strings.vcardPhoneWorkLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = phoneHome,
                                            onValueChange = { phoneHome = it },
                                            label = { Text(strings.vcardPhoneHomeLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = phoneWork,
                                            onValueChange = { phoneWork = it },
                                            label = { Text(strings.vcardPhoneWorkLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = website,
                                onValueChange = { website = it },
                                label = { Text(strings.vcardWebsiteLabel) },
                                placeholder = { Text("https://") },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                        }

                        // Work & Location section
                        VCardFormSection(
                            title = strings.vcardSectionWorkLocation,
                            icon = Icons.Default.Work
                        ) {
                            OutlinedTextField(
                                value = organization,
                                onValueChange = { organization = it },
                                label = { Text(strings.vcardOrganizationLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                            OutlinedTextField(
                                value = organizationUnit,
                                onValueChange = { organizationUnit = it },
                                label = { Text(strings.vcardOrgUnitLabel) },
                                singleLine = true,
                                enabled = isConnected && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .keepVisibleWithIme(imeBottomPx)
                            )
                            AdaptivePairRow { useTwoCols ->
                                if (useTwoCols) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = title,
                                            onValueChange = { title = it },
                                            label = { Text(strings.vcardTitleLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = role,
                                            onValueChange = { role = it },
                                            label = { Text(strings.vcardRoleLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = title,
                                            onValueChange = { title = it },
                                            label = { Text(strings.vcardTitleLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = role,
                                            onValueChange = { role = it },
                                            label = { Text(strings.vcardRoleLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                }
                            }
                            AdaptivePairRow { useTwoCols ->
                                if (useTwoCols) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = city,
                                            onValueChange = { city = it },
                                            label = { Text(strings.vcardCityLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = country,
                                            onValueChange = { country = it },
                                            label = { Text(strings.vcardCountryLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = city,
                                            onValueChange = { city = it },
                                            label = { Text(strings.vcardCityLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                        OutlinedTextField(
                                            value = country,
                                            onValueChange = { country = it },
                                            label = { Text(strings.vcardCountryLabel) },
                                            singleLine = true,
                                            enabled = isConnected && !isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .keepVisibleWithIme(imeBottomPx)
                                        )
                                    }
                                }
                            }
                        }

                        saveError?.let { errMsg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = java.lang.String.format(strings.vcardSaveFailedFormat, errMsg),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Sticky bottom action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = dismissSafely,
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vcard_cancel_button")
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            if (!isConnected || isSaving || isLoading) return@Button
                            isSaving = true
                            saveError = null
                            val updatedProfile = XmppVCardProfile(
                                jid = accountJid,
                                fullName = fullName.trim(),
                                firstName = firstName.trim(),
                                middleName = middleName.trim(),
                                lastName = lastName.trim(),
                                nickname = nickname.trim(),
                                organization = organization.trim(),
                                organizationUnit = organizationUnit.trim(),
                                title = title.trim(),
                                role = role.trim(),
                                emailHome = emailHome.trim(),
                                emailWork = emailWork.trim(),
                                phoneHome = phoneHome.trim(),
                                phoneWork = phoneWork.trim(),
                                website = website.trim(),
                                bio = bio.trim(),
                                city = city.trim(),
                                country = country.trim(),
                                birthday = birthday.trim(),
                                avatarBytes = if (removeAvatar) null else serverAvatarBytes
                            )
                            scope.launch {
                                val result = onSaveVCard(updatedProfile, selectedAvatarUri, removeAvatar)
                                isSaving = false
                                result.onSuccess {
                                    Toast.makeText(context, strings.vcardSavedSuccess, Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }.onFailure { err ->
                                    saveError = err.localizedMessage ?: err.message ?: "Unknown error"
                                }
                            }
                        },
                        enabled = isConnected && !isLoading && !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vcard_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.vcardSavingLabel)
                        } else {
                            Text(strings.save)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.keepVisibleWithIme(imeBottomPx: Int): Modifier {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused, imeBottomPx) {
        if (isFocused && imeBottomPx > 0) {
            delay(80)
            bringIntoViewRequester.bringIntoView()
        }
    }
    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusChanged { isFocused = it.isFocused }
}

@Composable
private fun VCardFormSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(
                cornerRadius = 16.dp,
                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                elevation = 4.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
private fun AdaptivePairRow(
    content: @Composable (useTwoColumns: Boolean) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        content(maxWidth >= 320.dp)
    }
}
