package com.ekranfreni.app.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import kotlinx.coroutines.tasks.await

class OcrProcessor : Closeable {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun analyze(uprightBitmap: Bitmap): Text {
        val image = InputImage.fromBitmap(uprightBitmap, 0)
        return recognizer.process(image).await()
    }

    override fun close() {
        recognizer.close()
    }
}
