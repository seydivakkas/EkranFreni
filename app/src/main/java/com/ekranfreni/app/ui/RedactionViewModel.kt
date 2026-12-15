package com.ekranfreni.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ekranfreni.app.ocr.OcrProcessor
import com.ekranfreni.app.privacy.ImageRedactor
import com.ekranfreni.app.privacy.PrivacyVerifier
import com.ekranfreni.app.privacy.RedactionCandidate
import com.ekranfreni.app.privacy.RedactionEditorState
import com.ekranfreni.app.privacy.SensitiveDataDetector
import com.ekranfreni.app.privacy.VerificationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportAction {
    SHARE,
    SAVE
}

data class PendingExportWarning(
    val remaining: List<RedactionCandidate>,
    val redactedBitmap: Bitmap,
    val action: ExportAction
)

sealed interface ExportEvent {
    data class ShareReady(val shareUri: Uri) : ExportEvent
    data object RequestLegacySaveUri : ExportEvent
}

class RedactionViewModel(application: Application) : AndroidViewModel(application) {

    private val ocrProcessor = OcrProcessor()
    private val detector = SensitiveDataDetector()
    private val verifier = PrivacyVerifier(ocrProcessor, detector)

    val editorState = RedactionEditorState()

    var sourceBitmap by mutableStateOf<Bitmap?>(null)
        private set

    var isAnalyzing by mutableStateOf(false)
        private set

    var isProcessingExport by mutableStateOf(false)
        private set

    var pendingWarning by mutableStateOf<PendingExportWarning?>(null)
        private set

    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    private val _exportEvents = Channel<ExportEvent>(Channel.BUFFERED)
    val exportEvents = _exportEvents.receiveAsFlow()

    private var pendingLegacySaveBitmap: Bitmap? = null
    private var analyzeJob: Job? = null

    fun loadImage(uri: Uri) {
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            isAnalyzing = true
            pendingWarning = null
            try {
                val (bmp, found) = withContext(Dispatchers.Default) {
                    val upright = ImageRedactor.loadUprightBitmap(getApplication(), uri)
                    val ocrText = ocrProcessor.analyze(upright)
                    upright to detector.detect(ocrText)
                }
                sourceBitmap = bmp
                editorState.loadNewAnalysis(found)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarMessage = "Görüntü yüklenemedi veya analiz edilemedi."
            } finally {
                isAnalyzing = false
            }
        }
    }

    fun requestExport(action: ExportAction) {
        val currentBitmap = sourceBitmap ?: return
        if (isProcessingExport) return

        viewModelScope.launch {
            isProcessingExport = true
            try {
                val activeBoxes = editorState.activeBoxes()
                val candidateBitmap = withContext(Dispatchers.Default) {
                    ImageRedactor.applyOpaqueRedaction(currentBitmap, activeBoxes)
                }
                when (val result = verifier.verify(candidateBitmap)) {
                    is VerificationResult.Clean -> performExport(result.verifiedBitmap, action)
                    is VerificationResult.ResidualDetected -> {
                        pendingWarning = PendingExportWarning(
                            remaining = result.remaining,
                            redactedBitmap = result.redactedBitmap,
                            action = action
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarMessage = "Dışa aktarma sırasında bir hata oluştu."
            } finally {
                isProcessingExport = false
            }
        }
    }

    fun confirmAutoRedactAndExport() {
        val warning = pendingWarning ?: return
        pendingWarning = null
        viewModelScope.launch {
            isProcessingExport = true
            try {
                val extraBoxes = warning.remaining.map { it.boundingBox }
                val fullyRedacted = withContext(Dispatchers.Default) {
                    ImageRedactor.applyOpaqueRedaction(warning.redactedBitmap, extraBoxes)
                }
                performExport(fullyRedacted, warning.action)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarMessage = "Otomatik kapatma ve dışa aktarma başarısız oldu."
            } finally {
                isProcessingExport = false
            }
        }
    }

    fun confirmExportAnyway() {
        val warning = pendingWarning ?: return
        pendingWarning = null
        viewModelScope.launch {
            isProcessingExport = true
            try {
                performExport(warning.redactedBitmap, warning.action)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarMessage = "Dışa aktarma sırasında bir hata oluştu."
            } finally {
                isProcessingExport = false
            }
        }
    }

    fun dismissWarning() {
        pendingWarning = null
    }

    fun savePendingBitmapToDocumentUri(targetUri: Uri?) {
        val bitmap = pendingLegacySaveBitmap
        pendingLegacySaveBitmap = null
        if (targetUri == null || bitmap == null) return

        viewModelScope.launch {
            isProcessingExport = true
            try {
                withContext(Dispatchers.IO) {
                    ImageRedactor.writePngToUri(getApplication(), bitmap, targetUri)
                }
                snackbarMessage = "Sansürlü görüntü kaydedildi."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbarMessage = "Görüntü kaydedilemedi."
            } finally {
                isProcessingExport = false
            }
        }
    }

    fun clearSnackbarMessage() {
        snackbarMessage = null
    }

    private suspend fun performExport(bitmap: Bitmap, action: ExportAction) {
        when (action) {
            ExportAction.SHARE -> {
                val shareUri = withContext(Dispatchers.IO) {
                    ImageRedactor.exportToShareUri(getApplication(), bitmap)
                }
                _exportEvents.send(ExportEvent.ShareReady(shareUri))
            }
            ExportAction.SAVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    withContext(Dispatchers.IO) {
                        ImageRedactor.saveToGallery(getApplication(), bitmap)
                    }
                    snackbarMessage = "Sansürlü görüntü Galeri > EkranFreni klasörüne kaydedildi."
                } else {
                    pendingLegacySaveBitmap = bitmap
                    _exportEvents.send(ExportEvent.RequestLegacySaveUri)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        ocrProcessor.close()
    }
}
