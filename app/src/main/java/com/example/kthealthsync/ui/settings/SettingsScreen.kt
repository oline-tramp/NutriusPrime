package com.example.kthealthsync.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kthealthsync.domain.model.AppLanguage
import com.example.kthealthsync.BuildConfig
import com.example.kthealthsync.domain.model.LocalAppStrings
import com.example.kthealthsync.domain.model.NutrientGoals
import com.example.kthealthsync.domain.update.AppUpdateManager
import com.example.kthealthsync.domain.update.AppUpdateState
import com.example.kthealthsync.domain.update.DownloadState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit,
    onLoginClick: () -> Unit,
    onDebugClick: () -> Unit = {},
    onLoggedOut: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    val cookie by viewModel.cookie.collectAsState()
    val syncHour by viewModel.syncHour.collectAsState()
    val syncMinute by viewModel.syncMinute.collectAsState()
    val autoSyncEnabled by viewModel.autoSyncEnabled.collectAsState()
    val dailyNotificationEnabled by viewModel.dailyNotificationEnabled.collectAsState()
    val nutrientGoals by viewModel.nutrientGoals.collectAsState()
    val isSyncingGoals by viewModel.isSyncingGoals.collectAsState()
    val currentAppLanguage by viewModel.appLanguage.collectAsState()
    val useNewUi by viewModel.useNewUi.collectAsState()

    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.toggleDailyNotification(true)
        } else {
            viewModel.toggleDailyNotification(false)
            android.widget.Toast.makeText(context, "Notification permission denied", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    var showGoalsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val timePickerDialog = remember(syncHour, syncMinute) {
        TimePickerDialog(
            context,
            { _, hourOfDay, minuteOfHour ->
                viewModel.updateSyncTime(hourOfDay, minuteOfHour)
            },
            syncHour,
            syncMinute,
            true
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            SettingSectionHeader(strings.uiStyleSectionHeader)
            SettingItem(
                icon = Icons.Default.Settings,
                title = strings.newUiToggleTitle,
                subtitle = if (useNewUi) strings.newUiToggleSubNew else strings.newUiToggleSubOld,
                onClick = { viewModel.toggleUseNewUi(!useNewUi) },
                trailingContent = {
                    Switch(
                        checked = useNewUi,
                        onCheckedChange = { viewModel.toggleUseNewUi(it) }
                    )
                }
            )
            SettingItem(
                icon = Icons.Default.Settings,
                title = strings.appLanguageLabel,
                subtitle = when (currentAppLanguage) {
                    AppLanguage.AUTO -> "Auto (Kalorické Tabulky)"
                    AppLanguage.RU -> "Русский"
                    AppLanguage.CS -> "Čeština"
                    AppLanguage.EN -> "English"
                },
                onClick = { showLanguageDialog = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            SettingSectionHeader("Authentication")
            SettingItem(
                icon = Icons.Default.Info,
                title = "Kalorické Tabulky Login",
                subtitle = if (cookie.isEmpty()) "Not logged in. Tap to log in." else "Logged in. Tap to re-login if sync fails.",
                onClick = onLoginClick
            )
            if (cookie.isNotEmpty()) {
                val logoutTitle = when (strings.language) {
                    AppLanguage.CS -> "Odhlásit se"
                    AppLanguage.EN -> "Log Out"
                    else -> "Выйти из аккаунта"
                }
                val logoutSub = when (strings.language) {
                    AppLanguage.CS -> "Smazat uložené přihlašovací údaje z telefonu a hodinek"
                    AppLanguage.EN -> "Clear saved session and credentials from phone and watch"
                    else -> "Удалить сохранённую сессию и учётные данные с телефона и часов"
                }
                SettingItem(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    title = logoutTitle,
                    subtitle = logoutSub,
                    onClick = { showLogoutDialog = true }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            SettingSectionHeader("Background Synchronization")
            SettingItem(
                icon = Icons.Default.Settings,
                title = "Enable Auto-Sync",
                subtitle = "Automatically fetch yesterday's data in the background.",
                onClick = { viewModel.toggleAutoSync(!autoSyncEnabled) },
                trailingContent = {
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { viewModel.toggleAutoSync(it) }
                    )
                }
            )

            if (autoSyncEnabled) {
                SettingItem(
                    icon = Icons.Default.Info,
                    title = "Sync Time",
                    subtitle = "Current time: ${String.format(Locale.US, "%02d:%02d", syncHour, syncMinute)}.\nTap to choose when the background sync should run.",
                    onClick = { timePickerDialog.show() }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            SettingSectionHeader(strings.dailyNotificationLabel)
            SettingItem(
                icon = Icons.Default.Info,
                title = strings.dailyNotificationLabel,
                subtitle = strings.dailyNotificationSub,
                onClick = {
                    val target = !dailyNotificationEnabled
                    if (target) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.toggleDailyNotification(true)
                        }
                    } else {
                        viewModel.toggleDailyNotification(false)
                    }
                },
                trailingContent = {
                    Switch(
                        checked = dailyNotificationEnabled,
                        onCheckedChange = { target ->
                            if (target) {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                                    androidx.core.content.ContextCompat.checkSelfPermission(
                                        context,
                                        android.Manifest.permission.POST_NOTIFICATIONS
                                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.toggleDailyNotification(true)
                                }
                            } else {
                                viewModel.toggleDailyNotification(false)
                            }
                        }
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            SettingSectionHeader("Daily Nutritional Goals")
            SettingItem(
                icon = Icons.Default.Edit,
                title = "Target Macros & Micros",
                subtitle = "${nutrientGoals.kcal.toInt()} kcal | P: ${nutrientGoals.protein.toInt()}g, C: ${nutrientGoals.carbs.toInt()}g, F: ${nutrientGoals.fat.toInt()}g\nAuto-synced with KT. Tap to edit manually.",
                onClick = { showGoalsDialog = true }
            )
            SettingItem(
                icon = Icons.Default.Settings,
                title = "Force Sync Goals from KT",
                subtitle = if (cookie.isEmpty()) "Log in first to fetch goals" else "Goals auto-sync in background. Tap to force update immediately.",
                onClick = {
                    if (cookie.isNotEmpty()) {
                        viewModel.syncGoalsFromApi { success ->
                            val msg = if (success) "Goals updated from your KT profile!" else "Failed to fetch goals from KT"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        android.widget.Toast.makeText(context, "Please log in first", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                trailingContent = {
                    if (isSyncingGoals) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            val updateManager = remember { AppUpdateManager.getInstance(context) }
            val updateState by updateManager.updateState.collectAsState()
            val downloadState by updateManager.downloadState.collectAsState()

            SettingSectionHeader(strings.updateSectionHeader)
            val updateSubtitle = when (val state = updateState) {
                is AppUpdateState.Checking -> strings.checkingForUpdates
                is AppUpdateState.Available -> {
                    when (val dl = downloadState) {
                        is DownloadState.Downloading -> "${strings.downloadingUpdate} ${dl.progressPercent}%"
                        is DownloadState.ReadyToInstall -> strings.installAction
                        else -> String.format(strings.updateAvailableTitle, state.displayVersion)
                    }
                }
                is AppUpdateState.UpToDate -> strings.appUpToDate
                is AppUpdateState.Error -> strings.updateCheckFailed
                AppUpdateState.Idle -> strings.checkForUpdates
            }
            SettingItem(
                icon = Icons.Default.SystemUpdate,
                title = strings.updateSectionHeader,
                subtitle = updateSubtitle,
                onClick = {
                    val state = updateState
                    if (state is AppUpdateState.Available) {
                        val dl = downloadState
                        if (dl is DownloadState.ReadyToInstall) {
                            updateManager.installApk(context, dl.apkFile)
                        } else {
                            updateManager.downloadAndInstall(context, state.downloadUrl, state.displayVersion)
                        }
                    } else {
                        updateManager.checkForUpdates(force = true)
                    }
                },
                trailingContent = {
                    if (downloadState is DownloadState.Downloading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        when (val state = updateState) {
                            is AppUpdateState.Checking -> {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                            is AppUpdateState.Available -> {
                                Button(
                                    onClick = {
                                        val dl = downloadState
                                        if (dl is DownloadState.ReadyToInstall) {
                                            updateManager.installApk(context, dl.apkFile)
                                        } else {
                                            updateManager.downloadAndInstall(context, state.downloadUrl, state.displayVersion)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF64FFDA),
                                        contentColor = Color(0xFF121212)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    val buttonText = if (downloadState is DownloadState.ReadyToInstall) {
                                        strings.installAction
                                    } else {
                                        strings.updateAction
                                    }
                                    Text(buttonText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            else -> {
                                OutlinedButton(
                                    onClick = { updateManager.checkForUpdates(force = true) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(strings.checkForUpdates, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            )

            val wearUrl = (updateState as? AppUpdateState.Available)?.release?.wearApkDownloadUrl
            if (wearUrl != null) {
                val state = updateState as AppUpdateState.Available
                SettingItem(
                    icon = Icons.Default.SystemUpdate,
                    title = "NutriusPrime Wear (${state.displayVersion})",
                    subtitle = "Скачать APK для часов в папку «Загрузки»",
                    onClick = {
                        updateManager.downloadWearApk(context, wearUrl, state.displayVersion)
                    },
                    trailingContent = {
                        OutlinedButton(
                            onClick = { updateManager.downloadWearApk(context, wearUrl, state.displayVersion) },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Скачать APK", fontSize = 12.sp)
                        }
                    }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF2A2A2A))

            SettingSectionHeader("System")
            SettingItem(
                icon = Icons.Default.Info,
                title = "Health Connect Permissions",
                subtitle = "Review or grant permissions required to write data to Health Connect.",
                onClick = onRequestPermissions
            )
            val diagnosticsTitle = when (strings.language) {
                AppLanguage.CS -> "Diagnostika a logy"
                AppLanguage.EN -> "Diagnostics & Logs"
                else -> "Диагностика и логи"
            }
            val diagnosticsSub = when (strings.language) {
                AppLanguage.CS -> "Zobrazit logy aplikace a sítě pro řešení problémů"
                AppLanguage.EN -> "Inspect app and network logs for troubleshooting"
                else -> "Просмотр логов приложения и сети для отладки"
            }
            SettingItem(
                icon = Icons.Default.BugReport,
                title = diagnosticsTitle,
                subtitle = diagnosticsSub,
                onClick = onDebugClick
            )
            val versionLabel = when (strings.language) {
                AppLanguage.CS -> "Verze"
                AppLanguage.EN -> "Version"
                else -> "Версия"
            }
            val buildLabel = when (strings.language) {
                AppLanguage.CS -> "sestavení"
                AppLanguage.EN -> "build"
                else -> "билд"
            }
            Text(
                text = "$versionLabel ${BuildConfig.VERSION_NAME} · $buildLabel ${BuildConfig.VERSION_CODE} · ${BuildConfig.BUILD_TYPE}",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showGoalsDialog) {
        NutrientGoalsDialog(
            currentGoals = nutrientGoals,
            onDismiss = { showGoalsDialog = false },
            onSave = { updated ->
                viewModel.updateNutrientGoals(updated)
                showGoalsDialog = false
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(strings.appLanguageLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AppLanguage.AUTO to "Auto (Kalorické Tabulky)",
                        AppLanguage.RU to "Русский",
                        AppLanguage.CS to "Čeština",
                        AppLanguage.EN to "English"
                    ).forEach { (lang, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateAppLanguage(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentAppLanguage == lang,
                                onClick = {
                                    viewModel.updateAppLanguage(lang)
                                    showLanguageDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = label, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(strings.close, color = Color(0xFF64FFDA))
                }
            }
        )
    }

    if (showLogoutDialog) {
        val logoutConfirmTitle = when (strings.language) {
            AppLanguage.CS -> "Odhlásit se?"
            AppLanguage.EN -> "Log out?"
            else -> "Выйти из аккаунта?"
        }
        val logoutConfirmBody = when (strings.language) {
            AppLanguage.CS -> "Uložené přihlašovací údaje budou odstraněny z telefonu i hodinek a automatická synchronizace bude pozastavena."
            AppLanguage.EN -> "Saved credentials will be cleared from your phone and watch, and background sync will be stopped."
            else -> "Сохранённые учётные данные будут удалены с телефона и часов, а фоновая синхронизация будет остановлена."
        }
        val logoutConfirmAction = when (strings.language) {
            AppLanguage.CS -> "Odhlásit"
            AppLanguage.EN -> "Log out"
            else -> "Выйти"
        }
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(logoutConfirmTitle) },
            text = { Text(logoutConfirmBody) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.logout {
                        showLogoutDialog = false
                        onLoggedOut()
                    }
                }) {
                    Text(logoutConfirmAction, color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun NutrientGoalsDialog(
    currentGoals: NutrientGoals,
    onDismiss: () -> Unit,
    onSave: (NutrientGoals) -> Unit
) {
    var kcal by remember { mutableStateOf(currentGoals.kcal.toInt().toString()) }
    var protein by remember { mutableStateOf(currentGoals.protein.toInt().toString()) }
    var carbs by remember { mutableStateOf(currentGoals.carbs.toInt().toString()) }
    var fat by remember { mutableStateOf(currentGoals.fat.toInt().toString()) }
    var fiber by remember { mutableStateOf(currentGoals.fiber.toInt().toString()) }
    var sugar by remember { mutableStateOf(currentGoals.sugar.toInt().toString()) }
    var salt by remember { mutableStateOf(currentGoals.salt.toString()) }
    var water by remember {
        val w = if (currentGoals.water > 50) currentGoals.water / 1000.0 else currentGoals.water
        mutableStateOf(if (w > 0) String.format(Locale.US, "%.1f", w) else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily Nutritional Goals") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = kcal, onValueChange = { kcal = it }, label = { Text("Calories (kcal)") }, singleLine = true)
                OutlinedTextField(value = protein, onValueChange = { protein = it }, label = { Text("Protein (g)") }, singleLine = true)
                OutlinedTextField(value = carbs, onValueChange = { carbs = it }, label = { Text("Carbohydrates (g)") }, singleLine = true)
                OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("Fat (g)") }, singleLine = true)
                OutlinedTextField(value = fiber, onValueChange = { fiber = it }, label = { Text("Fiber (g)") }, singleLine = true)
                OutlinedTextField(value = sugar, onValueChange = { sugar = it }, label = { Text("Sugar (g)") }, singleLine = true)
                OutlinedTextField(value = salt, onValueChange = { salt = it }, label = { Text("Salt (g)") }, singleLine = true)
                OutlinedTextField(value = water, onValueChange = { water = it }, label = { Text("Water (L)") }, singleLine = true)
            }
        },
        confirmButton = {
            val strings = LocalAppStrings.current
            Button(onClick = {
                val waterLiters = water.replace(",", ".").toDoubleOrNull() ?: 0.0
                val waterMl = if (waterLiters > 0 && waterLiters < 50) waterLiters * 1000.0 else waterLiters
                val updated = NutrientGoals(
                    kcal = kcal.toDoubleOrNull() ?: currentGoals.kcal,
                    protein = protein.toDoubleOrNull() ?: currentGoals.protein,
                    carbs = carbs.toDoubleOrNull() ?: currentGoals.carbs,
                    fat = fat.toDoubleOrNull() ?: currentGoals.fat,
                    fiber = fiber.toDoubleOrNull() ?: currentGoals.fiber,
                    sugar = sugar.toDoubleOrNull() ?: currentGoals.sugar,
                    salt = salt.toDoubleOrNull() ?: currentGoals.salt,
                    water = if (waterMl > 0) waterMl else currentGoals.water
                )
                onSave(updated)
            }) {
                Text(strings.save)
            }
        },
        dismissButton = {
            val strings = LocalAppStrings.current
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun SettingSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Color.LightGray)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(subtitle, fontSize = 13.sp, color = Color.Gray, lineHeight = 18.sp)
            }
            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(16.dp))
                trailingContent()
            }
        }
    }
}
