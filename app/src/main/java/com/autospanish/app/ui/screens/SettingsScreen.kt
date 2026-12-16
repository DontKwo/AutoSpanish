package com.autospanish.app.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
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
import com.autospanish.app.DistributionInfo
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
    var downloading by remember { mutableStateOf(false) }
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
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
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
                SettingsSection(title = "Appearance", icon = Icons.Filled.Palette) {
                    DarkModeOption("Follow system", darkModeOverride == 0) { viewModel.setDarkModeOverride(0) }
                    DarkModeOption("Light", darkModeOverride == 1) { viewModel.setDarkModeOverride(1) }
                    DarkModeOption("Dark", darkModeOverride == 2) { viewModel.setDarkModeOverride(2) }
                }

                SettingsSection(title = "Word display", icon = Icons.Filled.Translate) {
                    DarkModeOption("Spanish first", spanishFirst) { viewModel.setSpanishFirst(true) }
                    DarkModeOption("English first", !spanishFirst) { viewModel.setSpanishFirst(false) }
                }

                if (DistributionInfo.HAS_ML_KIT) {
                    SettingsSection(title = "Offline translation", icon = Icons.Filled.CloudDownload) {
                        Text(
                            if (modelsDownloaded) "Offline Spanish/English models are downloaded." else "Offline models not downloaded yet. Requires internet once.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = {
                                downloading = true
                                viewModel.downloadOfflineModels { success ->
                                    downloading = false
                                    Toast.makeText(
                                        context,
                                        if (success) "Models downloaded" else "Download failed: check connection",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            enabled = !downloading,
                            modifier = Modifier.padding(top = Dim.d10).fillMaxWidth(),
                        ) { Text(if (downloading) "Downloading..." else "Download offline models") }
                    }
                }

                SettingsSection(title = "Online lookup", icon = Icons.Filled.Public) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Allow MyMemory online fallback", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = onlineLookupEnabled, onCheckedChange = { viewModel.setOnlineLookupEnabled(it) })
                    }
                    Text(
                        "When a word is not in the offline dictionary, send it to the MyMemory translation service (mymemory.translated.net). Off by default. Only the text you type is sent.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Dim.d8),
                    )
                }

                SettingsSection(title = "Data", icon = Icons.Filled.Save) {
                    OutlinedButton(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) { Text("Backup & Restore") }
                }

                SettingsSection(title = "About", icon = Icons.Filled.Info) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dim.d6)) {
                        Text("AutoSpanish $versionName", style = MaterialTheme.typography.bodyMedium)
                        Text("App code: MIT License, by DontKwo.", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Dictionary: derived from English Wiktionary through Kaikki.org, licensed CC BY-SA 4.0. Entries were filtered and reshaped for this app.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Your words and progress stay on this phone. No account, no ads, no analytics added by this app.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (DistributionInfo.HAS_ML_KIT) {
                            Text(
                                "This build includes Google ML Kit for offline phrase translation and camera text recognition.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Dim.d8), modifier = Modifier.padding(top = Dim.d4)) {
                            TextButton(onClick = { uriHandler.openUri("https://github.com/DontKwo/AutoSpanish") }) { // noqa: 26
                                Text("Source code")
                            }
                            TextButton(onClick = { uriHandler.openUri("https://creativecommons.org/licenses/by-sa/4.0/") }) { // noqa: 26
                                Text("Dictionary license")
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
