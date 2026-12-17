package com.autospanish.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.autospanish.app.data.TranslationDirection
import com.autospanish.app.ocr.OcrBitmapHelper
import com.autospanish.app.ocr.OcrTextExtractor
import com.autospanish.app.translate.rememberIsOnline
import com.autospanish.app.ui.AppViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrCaptureScreen(
    viewModel: AppViewModel,
    targetListId: Long?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val online by rememberIsOnline()
    val onlineLookupEnabled by viewModel.onlineLookupEnabled.collectAsState()
    val canUseOnline = online && onlineLookupEnabled

    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var candidateWords by remember { mutableStateOf(listOf<String>()) }
    var selectedWords by remember { mutableStateOf(setOf<String>()) }
    var isProcessing by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { OcrBitmapHelper.cleanupOcrCache(context) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = photoUri
        if (success && uri != null) {
            isProcessing = true
            candidateWords = emptyList()
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    val bmp = OcrBitmapHelper.decodeAndNormalizeCapture(context, uri)
                    OcrBitmapHelper.cleanupOcrCache(context)
                    bmp
                }
                bitmap = decoded
                candidateWords = if (decoded != null) OcrTextExtractor.extractWords(decoded) else emptyList()
                isProcessing = false
            }
        } else {
            OcrBitmapHelper.cleanupOcrCache(context)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        if (granted) {
            val uri = createCaptureUri(context)
            photoUri = uri
            cameraLauncher.launch(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_word_scan_text)) },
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
                    .padding(Dim.d16),
                verticalArrangement = Arrangement.spacedBy(Dim.d12),
            ) {
            Button(
                onClick = {
                    val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        permissionDenied = false
                        val uri = createCaptureUri(context)
                        photoUri = uri
                        cameraLauncher.launch(uri)
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                Text(stringResource(R.string.ocr_take_photo))
            }

            if (permissionDenied) {
                Text(
                    stringResource(R.string.ocr_permission_required),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dim.d180)
                        .clip(MaterialTheme.shapes.medium),
                )
            }

            if (isProcessing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(Dim.d20), strokeWidth = Dim.d2)
                    Text(
                        stringResource(R.string.ocr_reading_text),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Dim.d10),
                    )
                }
            }

            if (!isProcessing && bitmap != null && candidateWords.isEmpty()) {
                Text(
                    stringResource(R.string.ocr_no_words_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (candidateWords.isNotEmpty()) {
                Text(stringResource(R.string.add_word_tap_to_add), style = MaterialTheme.typography.bodyMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dim.d8)) {
                    items(candidateWords) { word ->
                        FilterChip(
                            selected = word in selectedWords,
                            onClick = { selectedWords = if (word in selectedWords) selectedWords - word else selectedWords + word },
                            label = { Text(word) },
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.addWords(selectedWords.toList(), TranslationDirection.AUTO, canUseOnline, targetListId) { _, _, _ -> }
                        onBack()
                    },
                    enabled = selectedWords.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.add_word_add_selected_count, selectedWords.size)) }
            }
            }
        }
    }
}

private fun createCaptureUri(context: android.content.Context): Uri {
    val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "com.autospanish.app.fileprovider", file)
}
