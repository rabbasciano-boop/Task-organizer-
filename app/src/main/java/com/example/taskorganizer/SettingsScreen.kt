package com.example.taskorganizer

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.taskorganizer.ui.theme.OrganizerTheme

@Composable
fun SettingsScreen(
    selectedTheme: OrganizerTheme,
    followSystemTheme: Boolean,
    onThemeChanged: (OrganizerTheme) -> Unit,
    onFollowSystemThemeChanged: (Boolean) -> Unit,
    security: AppSecurity,
    biometricAvailable: Boolean,
    onRequestBiometric: ((Boolean, String?) -> Unit) -> Unit,
    onSecurityChanged: () -> Unit,
    onOpenBackup: () -> Unit,
    nickname: String,
    onNicknameChanged: (String) -> Unit,
    signedInAccount: SignedInAccount?,
    accountWorking: Boolean,
    accountMessage: String?,
    onGoogleSignIn: () -> Unit,
    onSignOut: (deleteLocalData: Boolean) -> Unit,
    onDeleteAccount: (deleteLocalData: Boolean) -> Unit,
    onDeleteGuestData: () -> Unit,
    openAccountProfile: Boolean = false,
    onAccountProfileOpened: () -> Unit = {}
) {
    var section by rememberSaveable { mutableStateOf("root") }
    var sectionHistory by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(openAccountProfile) {
        if (openAccountProfile) {
            sectionHistory = listOf("root", "account")
            section = "accountProfile"
            onAccountProfileOpened()
        }
    }
    fun openSection(destination: String) {
        if (destination != section) {
            sectionHistory = sectionHistory + section
            section = destination
        }
    }
    fun goBack() {
        section = sectionHistory.lastOrNull() ?: "root"
        sectionHistory = sectionHistory.dropLast(1)
    }
    BackHandler(enabled = section != "root") { goBack() }
    when (section) {
        "root" -> SettingsHubScreen(signedInAccount = signedInAccount, onOpen = ::openSection, onOpenPrivacy = { openSection("privacy") })
        "account" -> AccountHubScreen(
            signedInAccount = signedInAccount,
            onBack = ::goBack,
            onOpenProfile = { openSection("accountProfile") },
            onOpenBackup = onOpenBackup,
            onOpenPrivacy = { openSection("privacy") },
            accountWorking = accountWorking,
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
            onDeleteGuestData = onDeleteGuestData
        )
        "accountProfile" -> AccountProfileScreen(
            nickname = nickname,
            onNicknameChanged = onNicknameChanged,
            signedInAccount = signedInAccount,
            accountWorking = accountWorking,
            accountMessage = accountMessage,
            onGoogleSignIn = onGoogleSignIn,
            onBack = ::goBack
        )
        "appearance" -> AppearanceSettingsScreen(
            selectedTheme = selectedTheme,
            followSystemTheme = followSystemTheme,
            onThemeChanged = onThemeChanged,
            onFollowSystemThemeChanged = onFollowSystemThemeChanged,
            onBack = ::goBack
        )
        "home" -> HomeSettingsScreen(onBack = ::goBack)
        "pro" -> ProSettingsScreen(onBack = ::goBack)
        "security" -> SecuritySettingsScreen(
            security = security,
            biometricAvailable = biometricAvailable,
            onRequestBiometric = onRequestBiometric,
            onSecurityChanged = onSecurityChanged,
            onBack = ::goBack
        )
        "information" -> InformationSettingsScreen(onBack = ::goBack, onOpenLicenses = { openSection("licenses") })
        "licenses" -> OpenSourceLicensesScreen(onBack = ::goBack)
        "howItWorks" -> HowItWorksScreen(onBack = ::goBack)
        "terms" -> SettingsPlaceholderScreen(title = androidx.compose.ui.res.stringResource(R.string.settings_terms_title), onBack = ::goBack)
        "support" -> SupportScreen(onBack = ::goBack)
        "privacy" -> PrivacyInfoScreen(onBack = ::goBack)
        else -> SettingsHubScreen(signedInAccount = signedInAccount, onOpen = ::openSection, onOpenPrivacy = { openSection("privacy") })
    }
}
