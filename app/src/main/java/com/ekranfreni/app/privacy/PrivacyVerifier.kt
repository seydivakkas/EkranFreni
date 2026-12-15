package com.ekranfreni.app.privacy

import android.graphics.Bitmap
import com.ekranfreni.app.ocr.OcrProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface VerificationResult {
    data class Clean(val verifiedBitmap: Bitmap) : VerificationResult
    data class ResidualDetected(
        val redactedBitmap: Bitmap,
        val remaining: List<RedactionCandidate>
    ) : VerificationResult
}

class PrivacyVerifier(
    private val ocrProcessor: OcrProcessor,
    private val detector: SensitiveDataDetector
) {
    suspend fun verify(redactedBitmap: Bitmap): VerificationResult = withContext(Dispatchers.Default) {
        val text = ocrProcessor.analyze(redactedBitmap)
        val remaining = detector.detect(text)
        if (remaining.isEmpty()) {
            VerificationResult.Clean(redactedBitmap)
        } else {
            VerificationResult.ResidualDetected(redactedBitmap, remaining)
        }
    }
}
