package com.autospanish.app.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.core.content.ContextCompat
import com.autospanish.app.notifications.ReminderScheduler
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.autospanish.app.DistributionInfo
import com.autospanish.app.R
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: AppViewModel, onBack: () -> Unit, onOpenBackup: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val darkModeOverride by viewModel.darkModeOverride.collectAsState()
    val modelsDownloaded by viewModel.modelsDownloaded.collectAsState()
    val spanishFirst by viewModel.spanishFirst.collectAsState()
    val onlineLookupEnabled by viewModel.onlineLookupEnabled.collectAsState()
    val reminderEnabled by viewModel.reminderEnabled.collectAsState()
    val reminderHour by viewModel.reminderHour.collectAsState()
    val reminderMinute by viewModel.reminderMinute.collectAsState()
    var downloading by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setReminderEnabled(true)
            ReminderScheduler.schedule(context, reminderHour, reminderMinute)
        } else {
            Toast.makeText(context, context.getString(R.string.notification_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }
    val versionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = Sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(Dim.d20),
                verticalArrangement = Arrangement.spacedBy(Dim.d16),
            ) {
                SettingsSection(title = stringResource(R.string.settings_appearance), icon = Icons.Filled.Palette) {
                    DarkModeOption(stringResource(R.string.theme_follow_system), darkModeOverride == 0) { viewModel.setDarkModeOverride(0) }
                    DarkModeOption(stringResource(R.string.theme_light), darkModeOverride == 1) { viewModel.setDarkModeOverride(1) }
                    DarkModeOption(stringResource(R.string.theme_dark), darkModeOverride == 2) { viewModel.setDarkModeOverride(2) }
                }

                SettingsSection(title = stringResource(R.string.settings_word_display), icon = Icons.Filled.Translate) {
                    DarkModeOption(stringResource(R.string.word_display_spanish_first), spanishFirst) { viewModel.setSpanishFirst(true) }
                    DarkModeOption(stringResource(R.string.word_display_english_first), !spanishFirst) { viewModel.setSpanishFirst(false) }
                }

                if (DistributionInfo.HAS_ML_KIT) {
                    SettingsSection(title = stringResource(R.string.settings_offline_translation), icon = Icons.Filled.CloudDownload) {
                        Text(
                            stringResource(if (modelsDownloaded) R.string.offline_models_ready else R.string.offline_models_missing),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = {
                                downloading = true
                                viewModel.downloadOfflineModels { success ->
                                    downloading = false
                                    Toast.makeText(
                                        context,
                                        context.getString(if (success) R.string.offline_models_downloaded else R.string.offline_models_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            enabled = !downloading,
                            modifier = Modifier.padding(top = Dim.d10).fillMaxWidth(),
                        ) { Text(stringResource(if (downloading) R.string.offline_models_downloading else R.string.offline_models_download)) }
                    }
                }

                SettingsSection(title = stringResource(R.string.settings_online_lookup), icon = Icons.Filled.Public) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.online_lookup_toggle), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = onlineLookupEnabled, onCheckedChange = { viewModel.setOnlineLookupEnabled(it) })
                    }
                    Text(
                        stringResource(R.string.online_lookup_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Dim.d8),
                    )
                }

                SettingsSection(title = stringResource(R.string.settings_data), icon = Icons.Filled.Save) {
                    OutlinedButton(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.backup_title)) }
                }

                SettingsSection(title = stringResource(R.string.settings_daily_reminder), icon = Icons.Filled.Notifications) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.reminder_toggle), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    viewModel.setReminderEnabled(false)
                                    ReminderScheduler.cancel(context)
                                } else if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setReminderEnabled(true)
                                    ReminderScheduler.schedule(context, reminderHour, reminderMinute)
                                }
                            },
                        )
                    }
                    if (reminderEnabled) {
                        val timeText = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        viewModel.setReminderTime(h, m)
                                        ReminderScheduler.schedule(context, h, m)
                                    },
                                    reminderHour,
                                    reminderMinute,
                                    true,
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = Dim.d8),
                        ) { Text(stringResource(R.string.reminder_time_format, timeText)) }
                    }
                }

                SettingsSection(title = stringResource(R.string.settings_about), icon = Icons.Filled.Info) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dim.d6)) {
                        Text(stringResource(R.string.about_version, versionName), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.about_code_license), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.about_dictionary_license),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            stringResource(R.string.about_privacy),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (DistributionInfo.HAS_ML_KIT) {
                            Text(
                                stringResource(R.string.about_mlkit),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Dim.d8), modifier = Modifier.padding(top = Dim.d4)) {
                            TextButton(onClick = { uriHandler.openUri("https://github.com/DontKwo/AutoSpanish") }) { // noqa: 26
                                Text(stringResource(R.string.about_source_code))
                            }
                            TextButton(onClick = { uriHandler.openUri("https://creativecommons.org/licenses/by-sa/4.0/") }) { // noqa: 26
                                Text(stringResource(R.string.about_dict_license_link))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = Dim.d0),
    ) {
        Column(modifier = Modifier.padding(Dim.d16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = Dim.d8))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.padding(top = Dim.d10), content = content)
        }
    }
}

@Composable
private fun DarkModeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, modifier = Modifier.padding(start = Dim.d8))
    }
}
