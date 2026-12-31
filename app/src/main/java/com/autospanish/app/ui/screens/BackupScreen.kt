package com.autospanish.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.ui.theme.FocusStageScrim
import com.autospanish.app.export.RestoreResult
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canUndoReplaceAll by viewModel.canUndoReplaceAll.collectAsState()
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var confirmReplaceUri by remember { mutableStateOf<Uri?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun runRestore(uri: Uri, merge: Boolean) {
        isBusy = true
        scope.launch {
            val result = try {
                context.contentResolver.openInputStream(uri)?.use { viewModel.restoreBackup(it, merge) } ?: RestoreResult.Rejected
            } catch (e: Exception) {
                RestoreResult.Rejected
            }
            isBusy = false
            val message = when (result) {
                is RestoreResult.Restored -> context.getString(R.string.backup_restored_summary, result.words, result.lists)
                RestoreResult.Rejected -> context.getString(R.string.backup_invalid_file)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            isBusy = true
            scope.launch {
                val ok = try {
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        viewModel.exportBackup(out)
                        true
                    } ?: false
                } catch (e: Exception) {
                    false
                }
                isBusy = false
                val msg = context.getString(if (ok) R.string.backup_saved else R.string.backup_save_failed)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        pendingRestoreUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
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
                verticalArrangement = Arrangement.spacedBy(Dim.d12),
            ) {
                Text(stringResource(R.string.backup_description), style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { exportLauncher.launch("autospanish_backup.json") },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dim.d18).padding(end = Dim.d8),
                            strokeWidth = Dim.d2,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    }
                    Text(stringResource(if (isBusy) R.string.backup_working else R.string.backup_export))
                }
                OutlinedButton(
                    onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    Text(stringResource(R.string.backup_restore))
                }
                if (canUndoReplaceAll) {
                    val triggerUndo = {
                        isBusy = true
                        viewModel.undoReplaceBackup { res ->
                            isBusy = false
                            val msg = when (res) {
                                is RestoreResult.Restored -> context.getString(R.string.backup_safety_restored, res.words, res.lists)
                                RestoreResult.Rejected -> context.getString(R.string.backup_no_safety_copy)
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                    OutlinedButton(
                        onClick = triggerUndo,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_undo_replace))
                    }
                }
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        FocusStageScrim(visible = true, scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f), onDismiss = { pendingRestoreUri = null }) {}
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(stringResource(R.string.backup_dialog_restore_title)) },
            text = { Text(stringResource(R.string.backup_dialog_restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    runRestore(uri, merge = true)
                }) { Text(stringResource(R.string.backup_action_merge)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(Dim.d8)) {
                    TextButton(onClick = { pendingRestoreUri = null }) { Text(stringResource(R.string.action_cancel)) }
                    TextButton(
                        onClick = {
                            pendingRestoreUri = null
                            confirmReplaceUri = uri
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.backup_action_replace_all)) }
                }
            },
        )
    }

    confirmReplaceUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmReplaceUri = null },
            title = { Text(stringResource(R.string.backup_dialog_replace_title)) },
            text = { Text(stringResource(R.string.backup_dialog_replace_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReplaceUri = null
                        runRestore(uri, merge = false)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.backup_action_delete_and_replace)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceUri = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
