package com.autospanish.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.export.CsvExporter
import com.autospanish.app.export.DocxExporter
import com.autospanish.app.export.PdfExporter
import com.autospanish.app.export.QuizletExporter
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(viewModel: AppViewModel, listId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val words by remember(listId) { viewModel.wordsForList(listId) }.collectAsState(initial = emptyList())

    fun runExport(uri: Uri, writer: (OutputStream) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writer(out)
                    true
                } ?: false
            } catch (e: Exception) {
                false
            }
            withContext(Dispatchers.Main) {
                val msg = if (ok) {
                    context.getString(R.string.export_success, words.size)
                } else {
                    context.getString(R.string.export_failure)
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let { runExport(it) { out -> CsvExporter.export(words, out) } }
    }
    val quizletLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        uri?.let { runExport(it) { out -> QuizletExporter.export(words, out) } }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        uri?.let { runExport(it) { out -> PdfExporter.export("AutoSpanish", words, out) } }
    }
    val docxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    ) { uri: Uri? ->
        uri?.let { runExport(it) { out -> DocxExporter.export("AutoSpanish", words, out) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.export_title)) },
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
                Text(stringResource(R.string.export_count_hint, words.size), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { csvLauncher.launch("autospanish_export.csv") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    Text(stringResource(R.string.export_csv))
                }
                Button(onClick = { quizletLauncher.launch("autospanish_quizlet_import.txt") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    Text(stringResource(R.string.export_quizlet))
                }
                Button(onClick = { pdfLauncher.launch("autospanish_export.pdf") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    Text(stringResource(R.string.export_pdf))
                }
                Button(onClick = { docxLauncher.launch("autospanish_export.docx") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                    Text(stringResource(R.string.export_docx))
                }
            }
        }
    }
}
