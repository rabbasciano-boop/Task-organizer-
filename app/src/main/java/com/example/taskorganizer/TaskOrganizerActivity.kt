package com.example.taskorganizer

import android.content.Context
import android.Manifest
import android.content.Intent
import android.app.NotificationManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.ActivityResultLauncher
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.SunsetDuskColors
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
internal val NightBlue get() = OrganizerPalette.background
internal val CardBlue get() = OrganizerPalette.card
internal val CardBlueLight get() = OrganizerPalette.cardLight
internal val Gold get() = OrganizerPalette.accent
internal val SoftText get() = OrganizerPalette.muted
internal val MainText get() = OrganizerPalette.text
internal val AccentSecondary get() = OrganizerPalette.accentSecondary
internal val Success get() = OrganizerPalette.success
internal val Danger get() = OrganizerPalette.danger
internal const val DefaultCardColor = "default"
internal val TaskCardColorOptions = listOf(
    DefaultCardColor to R.string.card_color_default,
    "oceano" to R.string.card_color_ocean,
    "salvia" to R.string.card_color_sage,
    "prugna" to R.string.card_color_plum,
    "corallo" to R.string.card_color_coral,
    "miele" to R.string.card_color_honey
)


open class TaskOrganizerActivity : FragmentActivity() {
    private var widgetQuickAdd by mutableStateOf(false)
    private var notificationPermissionAllowed by mutableStateOf(true)
    private var pendingBackupImportUri by mutableStateOf<Uri?>(null)
    private var pendingBackupExportUri by mutableStateOf<Uri?>(null)
    private lateinit var backupImportLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var backupExportLauncher: ActivityResultLauncher<BackupDocumentRequest>
    private lateinit var workCsvExportLauncher: ActivityResultLauncher<String>
    private val uiSession by lazy(LazyThreadSafetyMode.NONE) {
        ViewModelProvider(this, UiSessionViewModelFactory(AppSecurity(this).hasPin()))[UiSessionViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { cleanDriveBackupCopies(java.io.File(cacheDir, "backup-share")) }
            val profileStores = java.io.File(filesDir, "organizer-profiles").listFiles().orEmpty()
                .filter { it.isDirectory }
                .mapNotNull { runCatching { EncryptedTaskStore(this@TaskOrganizerActivity, profileId = it.name) }.getOrNull() }
            (profileStores + EncryptedTaskStore(this@TaskOrganizerActivity)).forEach { runCatching { it.pruneExpiredSafetyCopies() } }
        }
        backupImportLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val owner = uiSession.pendingBackupImportProfile
            if (uri != null && LocalProfiles.mayAccess(owner, LocalProfiles.currentId(), LocalProfiles.isSwitching())) {
                pendingBackupImportUri = uri
            } else {
                pendingBackupImportUri = null
                uiSession.pendingBackupImportProfile = null
                if (uri != null) Toast.makeText(this, R.string.profile_import_interrupted, Toast.LENGTH_LONG).show()
            }
        }
        backupExportLauncher = registerForActivityResult(BackupDocumentContract()) { uri ->
            val owner = uiSession.pendingBackupExportProfile
            if (uri == null || !LocalProfiles.mayAccess(owner, LocalProfiles.currentId(), LocalProfiles.isSwitching())) {
                uiSession.clearBackupExportPassword()
                uiSession.pendingBackupExportProfile = null
                pendingBackupExportUri = null
                if (uri != null) Toast.makeText(this, R.string.profile_export_interrupted, Toast.LENGTH_LONG).show()
            } else {
                pendingBackupExportUri = uri
            }
        }
        workCsvExportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            val export = uiSession.pendingWorkCsv
            uiSession.pendingWorkCsv = null
            val owner = uiSession.pendingWorkCsvProfile
            uiSession.pendingWorkCsvProfile = null
            when {
                uri == null -> Toast.makeText(this, R.string.export_cancelled, Toast.LENGTH_SHORT).show()
                !LocalProfiles.mayAccess(owner, LocalProfiles.currentId(), LocalProfiles.isSwitching()) -> Toast.makeText(this, R.string.export_profile_changed, Toast.LENGTH_LONG).show()
                export == null -> Toast.makeText(this, R.string.export_failure_summary, Toast.LENGTH_LONG).show()
                else -> exportWorkCsv(uri, export.second)
            }
        }
        widgetQuickAdd = intent.getBooleanExtra(EXTRA_OPEN_NEW_TASK, false)
        if (savedInstanceState == null) uiSession.tomorrowReminder = TomorrowReminderRequest.from(intent)
        val initialSettings = getSharedPreferences("task_organizer_settings", MODE_PRIVATE)
        val initialTheme = OrganizerTheme.fromStorage(
            initialSettings.getString("theme_mode", null),
            initialSettings.getBoolean("dark_theme", false), initialSettings.contains("dark_theme")
        )
        val initialEffectiveTheme = if (initialSettings.getBoolean("follow_system_theme", false)) systemTheme() else initialTheme
        updateSystemBars(initialEffectiveTheme)
        window.setBackgroundDrawable(ColorDrawable(initialBackgroundColor(initialEffectiveTheme)))
        updateSecureWindow()
        LocalProfiles.clearUnscopedNotificationsOnce(this)
        TaskReminderScheduler.ensureNotificationChannels(this)
        notificationPermissionAllowed = TaskReminderScheduler.notificationsAllowed(this)
        setContent {
            val preferences = remember { getSharedPreferences("task_organizer_settings", MODE_PRIVATE) }
            val security = remember { AppSecurity(this) }
            val session = uiSession
            val accountManager = remember { FirebaseAccountManager(this@TaskOrganizerActivity) }
            var signedInAccount by remember { mutableStateOf(accountManager.currentAccount()) }
            var accountWorking by remember { mutableStateOf(false) }
            var accountMessage by remember { mutableStateOf(accountManager.takePendingResultMessage()) }
            var showAccountChoice by rememberSaveable {
                mutableStateOf(signedInAccount == null && EncryptedTaskStore(this@TaskOrganizerActivity).hasArchive())
            }
            var archiveRevision by remember { mutableIntStateOf(0) }
            val unlockedStateHolder = rememberSaveableStateHolder()
            val accountScope = rememberCoroutineScope()
            val profileId = remember(signedInAccount) { if (signedInAccount == null) LocalProfiles.GUEST else LocalProfiles.currentId() }
            var associationDismissed by remember(profileId) { mutableStateOf(false) }
            var associationWorking by remember(profileId) { mutableStateOf(false) }
            var associationError by remember(profileId) { mutableStateOf<String?>(null) }
            val needsAssociation = remember(profileId, archiveRevision) { LegacyProfileAssociation.needsConfirmation(this@TaskOrganizerActivity, profileId) }
            fun prepareProfileSwitch(onReady: () -> Unit) {
                ViewModelProvider(this@TaskOrganizerActivity)["time_log_undo_$profileId", TimeLogUndoViewModel::class.java].discardPending()
                pendingBackupImportUri = null
                pendingBackupExportUri = null
                uiSession.pendingBackupImportProfile = null
                uiSession.pendingBackupExportProfile = null
                uiSession.pendingWorkCsv = null
                uiSession.pendingWorkCsvProfile = null
                uiSession.clearBackupExportPassword()
                LocalProfiles.beginSwitch()
                accountScope.launch {
                    val prepared = withContext(Dispatchers.IO) {
                        runCatching { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }.isSuccess
                    }
                    if (prepared) onReady() else {
                        LocalProfiles.endSwitch()
                        val current = accountManager.currentAccount()
                        if (current != signedInAccount) {
                            signedInAccount = current
                            showAccountChoice = current == null
                        }
                        accountWorking = false
                        accountMessage = getString(R.string.account_switch_prepare_error)
                    }
                }
            }
            fun finishProfileSwitch(onFinished: () -> Unit) {
                LocalProfiles.endSwitch()
                accountScope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { TaskReminderScheduler.rescheduleAll(this@TaskOrganizerActivity) }
                        runCatching { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }
                    }
                    onFinished()
                }
            }
            DisposableEffect(accountManager, accountWorking) {
                val unsubscribe = accountManager.observeAccount { current ->
                    if (!accountWorking && current != signedInAccount) {
                        accountWorking = true
                        prepareProfileSwitch {
                            getSystemService(NotificationManager::class.java).cancelAll()
                            finishProfileSwitch {
                                signedInAccount = current
                                showAccountChoice = current == null
                                accountWorking = false
                            }
                        }
                    }
                }
                onDispose { unsubscribe() }
            }
            val signIn: () -> Unit = signIn@{
                if (accountWorking) return@signIn
                accountWorking = true
                accountMessage = null
                prepareProfileSwitch {
                accountManager.signInWithGoogle { account, message ->
                    accountMessage = message
                    if (account != null) getSystemService(NotificationManager::class.java).cancelAll()
                    finishProfileSwitch {
                    if (account != null) {
                        signedInAccount = account
                        showAccountChoice = false
                    }
                    accountWorking = false
                    }
                }
                }
            }
            var selectedTheme by remember {
                mutableStateOf(
                    OrganizerTheme.fromStorage(
                        preferences.getString("theme_mode", null),
                        preferences.getBoolean("dark_theme", false), preferences.contains("dark_theme")
                    )
                )
            }
            var followSystemTheme by remember { mutableStateOf(preferences.getBoolean("follow_system_theme", false)) }
            val effectiveTheme = if (followSystemTheme) {
                if (isSystemInDarkTheme()) OrganizerTheme.ORIGINAL_DARK else OrganizerTheme.CARTA_DORATA
            } else selectedTheme
            LaunchedEffect(effectiveTheme) {
                updateSystemBars(effectiveTheme)
                Thread { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }.start()
            }
            var privacyAcknowledged by remember { mutableStateOf(preferences.getBoolean("privacy_acknowledged", false)) }
            var notificationSetupPending by remember { mutableStateOf(preferences.getBoolean("notification_onboarding_pending", false)) }
            LaunchedEffect(privacyAcknowledged, notificationSetupPending, notificationPermissionAllowed) {
                if (privacyAcknowledged && notificationSetupPending && notificationPermissionAllowed) {
                    preferences.edit().remove("notification_onboarding_pending").apply()
                    notificationSetupPending = false
                }
            }
            LaunchedEffect(privacyAcknowledged, notificationPermissionAllowed) {
                if (privacyAcknowledged && notificationPermissionAllowed) {
                    InactivityNotifications.markUsed(this@TaskOrganizerActivity)
                    RoutineNotifications.rescheduleAll(this@TaskOrganizerActivity)
                }
            }
            LaunchedEffect(session.showOpening) {
                if (!session.showOpening) return@LaunchedEffect
                delay(1_250)
                session.showOpening = false
            }
            TaskOrganizerTheme(effectiveTheme) {
                if (session.showOpening) {
                    OpeningScreen()
                } else if (!privacyAcknowledged) {
                    FirstRunScreen(
                        resumeGoogle = preferences.getBoolean("first_google_pending", false),
                        working = accountWorking, message = accountMessage,
                        signedIn = signedInAccount != null, onGoogle = {
                            preferences.edit().putBoolean("first_google_pending", true).apply()
                            signIn()
                        },
                        onFinish = {
                            showAccountChoice = false
                            preferences.edit().remove("first_google_pending").putBoolean("privacy_acknowledged", true).putBoolean("notification_onboarding_pending", true).apply()
                            notificationSetupPending = true
                            privacyAcknowledged = true
                        }
                    )
                } else if (notificationSetupNeedsPermission(notificationSetupPending, notificationPermissionAllowed)) {
                    FirstRunNotifications(onEnable = ::requestNotificationPermission)
                } else {
                    RoyalSparklesContainer(enabled = effectiveTheme == OrganizerTheme.AGENDA_REALE && session.isUnlocked) {
                        // Dialogs open in their own windows above the lock overlay, so locked content must leave composition.
                        if (session.isUnlocked) unlockedStateHolder.SaveableStateProvider("unlocked") {
                        if (showAccountChoice && signedInAccount == null) {
                            AccountSwitchScreen(working = accountWorking, message = accountMessage, onGoogle = signIn, onGuest = { showAccountChoice = false })
                        } else {
                        key(profileId, archiveRevision) {
                        TaskOrganizerApp(
                        selectedTheme = effectiveTheme,
                        followSystemTheme = followSystemTheme,
                        onThemeChanged = { theme ->
                            selectedTheme = theme
                            preferences.edit()
                                .putString("theme_mode", theme.storageKey)
                                .putBoolean("dark_theme", theme.isDark)
                                .putBoolean("follow_system_theme", false)
                                .apply()
                            followSystemTheme = false
                            Thread { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }.start()
                        },
                        onFollowSystemThemeChanged = { enabled ->
                            followSystemTheme = enabled
                            preferences.edit().putBoolean("follow_system_theme", enabled).apply()
                            Thread { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }.start()
                        },
                        security = security,
                        biometricAvailable = canUseBiometrics(),
                        onRequestBiometric = { onResult -> authenticateWithBiometrics(onResult) },
                        openNewFromWidget = widgetQuickAdd,
                        onWidgetQuickAddHandled = { widgetQuickAdd = false },
                        signedInAccount = signedInAccount,
                        accountWorking = accountWorking,
                        accountMessage = accountMessage,
                        onGoogleSignIn = signIn,
                        onSignOut = { onFinished ->
                            accountWorking = true
                            prepareProfileSwitch {
                            accountManager.signOut {
                                onFinished()
                                getSystemService(NotificationManager::class.java).cancelAll()
                                finishProfileSwitch {
                                    signedInAccount = null
                                    showAccountChoice = true
                                    accountWorking = false
                                }
                            }
                            }
                        },
                        onDeleteAccount = { onFinished ->
                            accountWorking = true
                            accountMessage = null
                            prepareProfileSwitch {
                            accountManager.deleteAccountWithGoogleConfirmation { deleted, message ->
                                if (deleted) getSystemService(NotificationManager::class.java).cancelAll()
                                accountMessage = message
                                onFinished(deleted)
                                finishProfileSwitch {
                                    if (deleted) {
                                        signedInAccount = null
                                        showAccountChoice = true
                                    }
                                    accountWorking = false
                                }
                            }
                            }
                        },
                        notificationPermissionAllowed = notificationPermissionAllowed,
                        onRequestNotificationPermission = ::requestNotificationPermission,
                        pendingBackupImportUri = pendingBackupImportUri.takeIf { uiSession.pendingBackupImportProfile == profileId },
                        onOpenBackupImport = {
                            uiSession.pendingBackupImportProfile = profileId
                            backupImportLauncher.launch(arrayOf("application/octet-stream", "application/*"))
                        },
                        onBackupImportHandled = { pendingBackupImportUri = null; uiSession.pendingBackupImportProfile = null },
                        pendingBackupExportUri = pendingBackupExportUri.takeIf { uiSession.pendingBackupExportProfile == profileId },
                        onCreateBackupExport = { fileName, password, destination ->
                            uiSession.pendingBackupExportProfile = profileId
                            uiSession.setBackupExportPassword(password)
                            backupExportLauncher.launch(BackupDocumentRequest(fileName, destination))
                        },
                        takeBackupExportPassword = uiSession::takeBackupExportPassword,
                        onBackupExportHandled = { pendingBackupExportUri = null; uiSession.pendingBackupExportProfile = null },
                        onExportWorkCsv = { fileName, content ->
                            uiSession.pendingWorkCsv = fileName to content
                            uiSession.pendingWorkCsvProfile = profileId
                            workCsvExportLauncher.launch(fileName)
                        },
                        onSecurityChanged = {
                            updateSecureWindow()
                            Thread { runCatching { TaskWidgetUpdater.updateAll(applicationContext) } }.start()
                            if (!security.hasPin()) session.unlock()
                        },
                        profileId = profileId
                        )
                        }
                        }
                        }
                        if (accountWorking && !(showAccountChoice && signedInAccount == null)) {
                            Box(Modifier.fillMaxSize().clickable { }) { OpeningScreen() }
                        }
                        if (signedInAccount != null && needsAssociation && !associationDismissed && session.isUnlocked && !accountWorking) {
                            val account = signedInAccount!!
                            AlertDialog(
                                onDismissRequest = { if (!associationWorking) associationDismissed = true },
                                containerColor = CardBlue,
                                title = { Text(stringResource(R.string.associate_archive_title), color = MainText) },
                                text = {
                                    Column {
                                        Text(stringResource(R.string.associate_archive_description, account.email), color = SoftText)
                                        associationError?.let { Text(it, color = Danger) }
                                    }
                                },
                                confirmButton = {
                                    TextButton(enabled = !associationWorking, onClick = {
                                        associationWorking = true
                                        associationError = null
                                        accountScope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                runCatching { LegacyProfileAssociation.associate(this@TaskOrganizerActivity, profileId) }
                                            }
                                            associationWorking = false
                                            result.onSuccess {
                                                archiveRevision++
                                                associationDismissed = true
                                                Thread {
                                                    runCatching { TaskReminderScheduler.rescheduleAll(this@TaskOrganizerActivity) }
                                                    runCatching { TaskWidgetUpdater.updateAll(this@TaskOrganizerActivity) }
                                                }.start()
                                            }.onFailure { associationError = getString(R.string.associate_archive_error, it.localizedMessage ?: "") }
                                        }
                                    }) { Text(stringResource(R.string.associate_archive_confirm), color = Gold) }
                                },
                                dismissButton = {
                                    TextButton(enabled = !associationWorking, onClick = { associationDismissed = true }) {
                                        Text(stringResource(R.string.associate_archive_later), color = SoftText)
                                    }
                                }
                            )
                        }
                        session.tomorrowReminder?.let { request ->
                            if (session.isUnlocked && !accountWorking && !showAccountChoice &&
                                (!needsAssociation || associationDismissed)
                            ) key(request) {
                                TomorrowReminderDialog(request) { session.tomorrowReminder = null }
                            }
                        }
                        if (!session.isUnlocked) {
                            AppLockScreen(
                                security = security,
                                biometricAvailable = canUseBiometrics(),
                                onUnlocked = session::unlock,
                                onRequestBiometric = { onResult -> authenticateWithBiometrics(onResult) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun updateSystemBars(theme: OrganizerTheme) {
        val style = if (theme.isDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun systemTheme(): OrganizerTheme = if (
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    ) OrganizerTheme.ORIGINAL_DARK else OrganizerTheme.CARTA_DORATA

    private fun initialBackgroundColor(theme: OrganizerTheme): Int = when (theme) {
        OrganizerTheme.ORIGINAL_DARK -> AndroidColor.rgb(6, 11, 25)
        OrganizerTheme.CARTA_DORATA -> AndroidColor.rgb(246, 240, 229)
        OrganizerTheme.AURORA_MIDNIGHT -> AndroidColor.rgb(7, 10, 24)
        OrganizerTheme.AURORA_NORDIC -> AndroidColor.rgb(238, 246, 248)
        OrganizerTheme.ATELIER -> AndroidColor.rgb(244, 247, 251)
        OrganizerTheme.SUNSET_GLOW -> AndroidColor.rgb(255, 237, 224)
        OrganizerTheme.SUNSET_GLOW_DARK -> SunsetDuskColors.sky.toArgb()
        OrganizerTheme.AGENDA_REALE -> AndroidColor.rgb(35, 11, 46)
    }

    /** Runs off the main thread: a cloud document provider can take seconds to answer. */
    private fun exportWorkCsv(uri: Uri, content: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val encoded = encodeWorkCsv(content)
            val written = runCatching {
                contentResolver.openOutputStream(uri)?.use { stream -> stream.write(encoded.bytes) }
                    ?: error(getString(R.string.export_open_file_failed))
            }.isSuccess
            val message = when {
                !written -> R.string.export_failure
                encoded.needsUtf8 -> R.string.export_success_utf8_notice
                else -> R.string.export_success
            }
            withContext(Dispatchers.Main) { Toast.makeText(this@TaskOrganizerActivity, message, Toast.LENGTH_LONG).show() }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && AppSecurity(this).hasPin()) uiSession.lock()
    }

    override fun onDestroy() {
        if (LocalProfiles.isSwitching()) {
            LocalProfiles.endSwitch()
            val appContext = applicationContext
            Thread { runCatching { TaskWidgetUpdater.updateAll(appContext) } }.start()
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        notificationPermissionAllowed = TaskReminderScheduler.notificationsAllowed(this)
        InactivityNotifications.markUsed(this)
        RoutineNotifications.rescheduleAll(this)
        val appContext = applicationContext
        val languageTag = widgetLocaleContext(appContext).resources.configuration.locales.toLanguageTags()
        val preferences = appContext.getSharedPreferences(LOCALE_REFRESH_PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getString(LOCALE_REFRESH_LAST_TAGS, null) != languageTag) {
            Thread {
                if (!LocalProfiles.isSwitching()) {
                    runCatching { refreshLocaleSensitiveContent(appContext) }.onSuccess {
                        if (widgetLocaleContext(appContext).resources.configuration.locales.toLanguageTags() == languageTag) {
                            preferences.edit().putString(LOCALE_REFRESH_LAST_TAGS, languageTag).apply()
                        }
                    }
                }
            }.start()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            notificationPermissionAllowed = TaskReminderScheduler.notificationsAllowed(this)
        }
    }

    private fun requestNotificationPermission() {
        if (TaskReminderScheduler.notificationsAllowed(this)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val preferences = getSharedPreferences("task_organizer_settings", MODE_PRIVATE)
            if (!preferences.getBoolean("notification_permission_requested", false)) {
                preferences.edit().putBoolean("notification_permission_requested", true).apply()
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST)
                return
            }
        }
        // ACTION_APP_NOTIFICATION_SETTINGS e EXTRA_APP_PACKAGE richiedono API 26.
        // Su API 24-25 apriamo i dettagli generali dell'app come fallback.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startActivity(
                android.content.Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        } else {
            startActivity(
                android.content.Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(android.net.Uri.parse("package:$packageName"))
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NEW_TASK, false)) widgetQuickAdd = true
        TomorrowReminderRequest.from(intent)?.let { uiSession.tomorrowReminder = it }
    }

    private fun canUseBiometrics(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
            BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        else -> false
    }

    private fun updateSecureWindow() {
        if (AppSecurity(this).hasPin()) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun authenticateWithBiometrics(onResult: (Boolean, String?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(false, getString(R.string.biometric_unavailable))
            return
        }
        val prompt = BiometricPrompt(this, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true, null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false, errString.toString())
            }
        })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_unlock_title))
            .setSubtitle(getString(R.string.security_settings_conferma_la_tua_identita))
            .setNegativeButtonText(getString(R.string.biometric_use_pin))
            .build()
        prompt.authenticate(promptInfo)
    }

    companion object {
        const val EXTRA_OPEN_NEW_TASK = "open_new_task"
        private const val NOTIFICATION_PERMISSION_REQUEST = 1
    }
}


@Composable
internal fun OptionField(label: String, value: String, options: List<Pair<String, String>>, onSelected: (String) -> Unit) {
    var pickerOpen by remember { mutableStateOf(false) }
    Text(label, color = SoftText, fontSize = 13.sp)
    OutlinedButton(
        onClick = { pickerOpen = true },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SoftText),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBlue, contentColor = MainText)
    ) {
        Text(options.firstOrNull { it.first == value }?.second ?: value, color = MainText, modifier = Modifier.fillMaxWidth())
        Text("⌄", color = Gold, fontSize = 20.sp)
    }
    if (pickerOpen) {
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            containerColor = CardBlue,
            title = { Text(label, color = MainText) },
            text = {
                Column {
                    options.forEach { (key, display) ->
                        Text(display, color = if (key == value) Gold else MainText, modifier = Modifier.fillMaxWidth().clickable { onSelected(key); pickerOpen = false }.padding(vertical = 12.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.task_organizer_chiudi), color = Gold) } }
        )
    }
}

@Composable
internal fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MainText,
    unfocusedTextColor = MainText,
    focusedContainerColor = CardBlue,
    unfocusedContainerColor = CardBlue,
    focusedBorderColor = Gold,
    unfocusedBorderColor = SoftText,
    focusedLabelColor = Gold,
    unfocusedLabelColor = SoftText,
    cursorColor = Gold,
    focusedPlaceholderColor = SoftText,
    unfocusedPlaceholderColor = SoftText
)

@Composable
internal fun compactEditorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MainText,
    unfocusedTextColor = MainText,
    focusedContainerColor = CardBlueLight.copy(alpha = if (obsidianTheme) 0.80f else 0.62f),
    unfocusedContainerColor = CardBlueLight.copy(alpha = if (obsidianTheme) 0.80f else 0.48f),
    focusedBorderColor = Gold.copy(alpha = if (obsidianTheme) 1f else 0.75f),
    unfocusedBorderColor = if (obsidianTheme) com.example.taskorganizer.ui.theme.ObsidianColors.border else SoftText.copy(alpha = 0.22f),
    focusedLabelColor = Gold,
    unfocusedLabelColor = SoftText,
    cursorColor = Gold,
    focusedPlaceholderColor = SoftText,
    unfocusedPlaceholderColor = SoftText
)

@Preview(showBackground = true, backgroundColor = 0xFF060B19)
@Composable
private fun TaskOrganizerPreview() {
    val context = LocalContext.current
    TaskOrganizerTheme(OrganizerTheme.ORIGINAL_DARK) {
        TaskOrganizerApp(
            selectedTheme = OrganizerTheme.ORIGINAL_DARK,
            followSystemTheme = false,
            onThemeChanged = {},
            onFollowSystemThemeChanged = {},
            security = AppSecurity(context),
            biometricAvailable = false,
            onRequestBiometric = {},
            openNewFromWidget = false,
            onWidgetQuickAddHandled = {},
            signedInAccount = null,
            accountWorking = false,
            accountMessage = null,
            onGoogleSignIn = {},
            onSignOut = { it() },
            onDeleteAccount = { it(false) },
            notificationPermissionAllowed = true,
            onRequestNotificationPermission = {},
            pendingBackupImportUri = null,
            onOpenBackupImport = {},
            onBackupImportHandled = {},
            pendingBackupExportUri = null,
            onCreateBackupExport = { _, password, _ -> password.fill('\u0000') },
            takeBackupExportPassword = { null },
            onBackupExportHandled = {},
            onExportWorkCsv = { _, _ -> },
            onSecurityChanged = {},
            profileId = LocalProfiles.GUEST
        )
    }
}

