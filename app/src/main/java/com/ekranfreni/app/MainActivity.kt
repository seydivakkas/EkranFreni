package com.ekranfreni.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import com.ekranfreni.app.ui.ExportAction
import com.ekranfreni.app.ui.ExportEvent
import com.ekranfreni.app.ui.PrivacyWarningDialog
import com.ekranfreni.app.ui.RedactionScreen
import com.ekranfreni.app.ui.RedactionViewModel
import com.ekranfreni.app.ui.theme.EkranFreniTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RedactionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            extractSharedImageUri(intent)?.let { viewModel.loadImage(it) }
        }

        setContent {
            EkranFreniTheme {
                val snackbarHostState = remember { SnackbarHostState() }

                val picker = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.loadImage(uri)
                    }
                }

                val legacySaveLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("image/png")
                ) { targetUri ->
                    viewModel.savePendingBitmapToDocumentUri(targetUri)
                }

                val snackbarMessage = viewModel.snackbarMessage
                LaunchedEffect(snackbarMessage) {
                    if (snackbarMessage != null) {
                        snackbarHostState.showSnackbar(snackbarMessage)
                        viewModel.clearSnackbarMessage()
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.exportEvents.collect { event ->
                        when (event) {
                            is ExportEvent.ShareReady -> shareImageUri(event.shareUri)
                            is ExportEvent.RequestLegacySaveUri -> {
                                legacySaveLauncher.launch("ekranfreni_${System.currentTimeMillis()}.png")
                            }
                        }
                    }
                }

                RedactionScreen(
                    sourceBitmap = viewModel.sourceBitmap,
                    editorState = viewModel.editorState,
                    isAnalyzing = viewModel.isAnalyzing,
                    isProcessingExport = viewModel.isProcessingExport,
                    snackbarHostState = snackbarHostState,
                    onPickImage = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSaveRedacted = {
                        viewModel.requestExport(ExportAction.SAVE)
                    },
                    onShareRedacted = {
                        viewModel.requestExport(ExportAction.SHARE)
                    }
                )

                viewModel.pendingWarning?.let { warning ->
                    PrivacyWarningDialog(
                        remaining = warning.remaining,
                        action = warning.action,
                        onAutoRedactAndProceed = { viewModel.confirmAutoRedactAndExport() },
                        onBackToEdit = { viewModel.dismissWarning() },
                        onProceedAnyway = { viewModel.confirmExportAnyway() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedImageUri(intent)?.let { viewModel.loadImage(it) }
    }

    private fun shareImageUri(shareUri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            clipData = ClipData.newRawUri("Sansürlü görüntü", shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(shareIntent, "Sansürlü görüntüyü paylaş"))
        } catch (_: ActivityNotFoundException) {
            // Cihazda paylaşım alıcısı bulunamadı
        }
    }

    private fun extractSharedImageUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        return streamUri ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }
}
