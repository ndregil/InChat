package com.ndregil.inchat.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.xmppdata.R as XmppDataR
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.i18n.SUPPORTED_APP_LANGUAGES
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.claySurface

@Composable
fun WelcomeScreen(
    onLoginClick: () -> Unit,
    onRegisterClick: () -> Unit,
    themePreferences: ThemePreferences = ThemePreferences(),
    onUpdateThemePreferences: (ThemePreferences) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val currentVersionName = remember(context) { AppBuildInfo.resolveVersionName(context) }
    var showLangMenu by remember { mutableStateOf(false) }
    val currentLang = remember(themePreferences.appLanguage) {
        SUPPORTED_APP_LANGUAGES.find { it.code.equals(themePreferences.appLanguage, ignoreCase = true) }
            ?: SUPPORTED_APP_LANGUAGES.first()
    }

    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val background = MaterialTheme.colorScheme.background
    val isDark = background.luminance() < 0.5f

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clayBackdrop(
                    isDark = isDark,
                    primary = MaterialTheme.colorScheme.primary,
                    secondary = MaterialTheme.colorScheme.secondary,
                    tertiary = MaterialTheme.colorScheme.tertiary,
                    baseColor = background
                )
        ) {
            // Quick Language Selector on Welcome Screen
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 16.dp)
            ) {
                OutlinedButton(
                    onClick = { showLangMenu = true },
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("welcome_language_picker")
                ) {
                    Text(currentLang.flagEmoji, fontSize = 15.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentLang.nativeName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = strings.settingsLanguageTitle,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showLangMenu,
                    onDismissRequest = { showLangMenu = false }
                ) {
                    SUPPORTED_APP_LANGUAGES.forEach { lang ->
                        val isSelected = lang.code.equals(themePreferences.appLanguage, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(lang.flagEmoji, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = lang.nativeName,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            },
                            onClick = {
                                showLangMenu = false
                                onUpdateThemePreferences(themePreferences.copy(appLanguage = lang.code))
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                // App Logo or Icon (3D Clay tile)
                Card(
                    modifier = Modifier
                        .size(114.dp)
                        .claySurface(
                            shape = RoundedCornerShape(30.dp),
                            isDark = isDark,
                            tintColor = MaterialTheme.colorScheme.surface,
                            elevation = 12.dp,
                            borderWidth = 1.6.dp,
                            cornerRadius = 30.dp,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ),
                    shape = RoundedCornerShape(30.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = XmppDataR.drawable.ic_client_inchat),
                            contentDescription = strings.appLogoDesc,
                            modifier = Modifier.size(78.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = strings.welcomeTagline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Login Button
                Button(
                    onClick = onLoginClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(18.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                ) {
                    Icon(imageVector = Icons.Default.Login, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.loginToAccount,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Register Button
                OutlinedButton(
                    onClick = onRegisterClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.registerNewAccount,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = if (currentVersionName.isNotBlank()) {
                        "XMPP Community Client • v$currentVersionName"
                    } else {
                        "XMPP Community Client"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}
