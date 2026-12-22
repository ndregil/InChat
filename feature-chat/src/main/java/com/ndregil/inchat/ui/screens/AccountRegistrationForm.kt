package com.ndregil.inchat.ui.screens

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NoEncryption
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.network.XmppConnectionManager
import com.ndregil.inchat.ui.RegistrationState
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard

/**
 * Shared XEP-0077 In-Band Account Registration form used by both Settings
 * (AccountConnectionScreen) and Add Account (AddOrRegisterAccountDialog)
 * so registration validation, server selection, TLS handling, CAPTCHA, and
 * web registration fallback behave identically in both places.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountRegistrationForm(
    registrationState: RegistrationState,
    onRegisterAccount: (
        username: String,
        password: String,
        domain: String,
        host: String,
        port: Int,
        nickname: String,
        email: String,
        useTls: Boolean
    ) -> Unit,
    onResetRegistrationState: () -> Unit,
    modifier: Modifier = Modifier,
    useModalServerPicker: Boolean = false,
    wrapInCard: Boolean = true,
    onCancelDialog: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var regUsername by rememberSaveable { mutableStateOf("") }
    var regDomain by rememberSaveable { mutableStateOf("") }
    var isCustomServerMode by rememberSaveable { mutableStateOf(true) }
    var regPassword by rememberSaveable { mutableStateOf("") }
    var regConfirmPassword by rememberSaveable { mutableStateOf("") }
    var regPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var regNickname by rememberSaveable { mutableStateOf("") }
    var regEmail by rememberSaveable { mutableStateOf("") }
    var regHost by rememberSaveable { mutableStateOf("") }
    var regPort by rememberSaveable { mutableStateOf("5222") }
    var regUseTls by rememberSaveable { mutableStateOf(true) }
    var showRegAdvancedOptions by rememberSaveable { mutableStateOf(false) }
    var regValidationError by rememberSaveable { mutableStateOf<String?>(null) }
    var showNoTlsConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var isServerPickerOpen by remember { mutableStateOf(false) }

    if (showNoTlsConfirmDialog) {
        ClayAlertDialog(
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
                            XmppConnectionManager.sanitizeDomain(regDomain),
                            regHost.trim(),
                            parsedPort,
                            regNickname.trim().ifBlank { regUsername.trim() },
                            regEmail.trim(),
                            false
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DndRed)
                ) {
                    Text(strings.retryWithoutTls)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoTlsConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (useModalServerPicker && isServerPickerOpen) {
        ClayAlertDialog(
            onDismissRequest = { isServerPickerOpen = false },
            title = {
                Text(
                    text = strings.regServerChoice,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item(key = "custom_server") {
                        Surface(
                            onClick = {
                                keyboardController?.hide()
                                if (!isCustomServerMode) {
                                    regDomain = ""
                                }
                                isCustomServerMode = true
                                regValidationError = null
                                isServerPickerOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCustomServerMode) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isCustomServerMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_server_option_custom")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = strings.customServerManualLong,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(strings.manualLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    item(key = "divider") {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }

                    items(PROVIDERS_A_INBAND.distinctBy { it.domain }, key = { it.domain }) { item ->
                        val isSelected = !isCustomServerMode && regDomain.equals(item.domain, ignoreCase = true)
                        Surface(
                            onClick = {
                                keyboardController?.hide()
                                isCustomServerMode = false
                                regDomain = item.domain
                                regHost = ""
                                regValidationError = null
                                isServerPickerOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = if (isSelected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_server_option_${item.domain}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = item.domain,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (item.requiresCaptcha) strings.captchaNativeBadge else strings.captchaFreeBadge,
                                    fontSize = 11.sp,
                                    color = if (item.requiresCaptcha) MaterialTheme.colorScheme.onSurfaceVariant else OnlineGreen
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { isServerPickerOpen = false }) {
                    Text(strings.close)
                }
            }
        )
    }

    val formBody: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (useModalServerPicker) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (isCustomServerMode) strings.customServerManual else regDomain,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.regServerChoice) },
                        placeholder = { Text(strings.regServerPlaceholder) },
                        leadingIcon = { Icon(Icons.Default.Dns, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            Icon(
                                imageVector = if (isServerPickerOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_server_selector_field"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable {
                                keyboardController?.hide()
                                isServerPickerOpen = true
                            }
                            .testTag("reg_server_selector_click")
                    )
                }
            } else {
                ExposedDropdownMenuBox(
                    expanded = isServerPickerOpen,
                    onExpandedChange = { expanded ->
                        keyboardController?.hide()
                        isServerPickerOpen = expanded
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
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isServerPickerOpen) },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("reg_server_selector_field"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    ExposedDropdownMenu(
                        expanded = isServerPickerOpen,
                        onDismissRequest = { isServerPickerOpen = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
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
                                if (!isCustomServerMode) {
                                    regDomain = ""
                                }
                                isCustomServerMode = true
                                regValidationError = null
                                isServerPickerOpen = false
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
                                    isServerPickerOpen = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                            )
                        }
                    }
                }
            }

            if (isCustomServerMode) {
                val suggestedDomain = remember(regDomain) {
                    XmppConnectionManager.suggestDomainCorrection(regDomain)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reg_custom_domain_input"),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_username_input"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = regPassword,
                onValueChange = { regPassword = it; regValidationError = null },
                label = { Text(strings.password) },
                leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary) },
                visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                        Icon(
                            imageVector = if (regPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_password_input"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = regConfirmPassword,
                onValueChange = { regConfirmPassword = it; regValidationError = null },
                label = { Text(strings.confirmPasswordLabel) },
                leadingIcon = { Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary) },
                visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reg_confirm_password_input"),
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
                    val sanitizedDom = XmppConnectionManager.sanitizeDomain(regDomain)
                    if (!Regex("""^[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$""").matches(sanitizedDom)) {
                        regValidationError = strings.errDomainInvalid
                        return@Button
                    }
                    if (regEmail.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(regEmail.trim()).matches()) {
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
                    .height(46.dp)
                    .testTag("btn_register_submit"),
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
                                            isCustomServerMode = false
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

            if (onCancelDialog != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancelDialog) {
                        Text(if (registrationState is RegistrationState.Success) strings.close else strings.cancel)
                    }
                }
            }
        }
    }

    if (wrapInCard) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clayCard(
                    cornerRadius = 18.dp,
                    elevation = 6.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                ),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
        ) {
            Box(modifier = Modifier.padding(10.dp)) {
                formBody()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            formBody()
        }
    }
}
