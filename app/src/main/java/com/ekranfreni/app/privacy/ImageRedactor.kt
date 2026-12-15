package com.ekranfreni.app.privacy

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

object ImageRedactor {

    private const val MAX_BITMAP_DIMENSION = 4096

    fun paddingFor(bitmapWidth: Int, bitmapHeight: Int): Pair<Int, Int> {
        val padX = (bitmapWidth * 0.008f).toInt().coerceAtLeast(4)
        val padY = (bitmapHeight * 0.005f).toInt().coerceAtLeast(4)
        return padX to padY
    }

    fun loadUprightBitmap(context: Context, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > MAX_BITMAP_DIMENSION) {
                    val scale = MAX_BITMAP_DIMENSION.toFloat() / maxSide
                    val targetW = (info.size.width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
            if (decoded.config == Bitmap.Config.ARGB_8888 && decoded.isMutable) {
                return decoded
            }
            val converted = decoded.copy(Bitmap.Config.ARGB_8888, true)
            decoded.recycle()
            return converted
        }

        // API 26-27: EXIF yönlendirmesini güvenli biçimde oku ve uygula
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        var sampleSize = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / sampleSize > MAX_BITMAP_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IOException("Görüntü okunamadı.")

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }

        val oriented = if (!matrix.isIdentity) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        if (oriented.config == Bitmap.Config.ARGB_8888 && oriented.isMutable) {
            return oriented
        }
        val argb = oriented.copy(Bitmap.Config.ARGB_8888, true)
        if (argb !== oriented) oriented.recycle()
        return argb
    }

    fun applyOpaqueRedaction(source: Bitmap, boxes: List<Rect>): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        val (padX, padY) = paddingFor(output.width, output.height)

        for (box in boxes) {
            val padded = Rect(
                (box.left - padX).coerceAtLeast(0),
                (box.top - padY).coerceAtLeast(0),
                (box.right + padX).coerceAtMost(output.width),
                (box.bottom + padY).coerceAtMost(output.height)
            )
            canvas.drawRect(padded, paint)
        }
        return output
    }

    fun exportToShareUri(context: Context, cleanBitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "redacted").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val file = File(dir, "ekranfreni_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            if (!cleanBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IOException("Paylaşım PNG dosyası yazılamadı.")
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun saveToGallery(context: Context, cleanBitmap: Bitmap): Uri {
        val fileName = "ekranfreni_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EkranFreni")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Galeri kaydı oluşturulamadı.")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!cleanBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("PNG dosyası yazılamadı.")
                }
            } ?: throw IOException("Çıktı akışı açılamadı.")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    fun writePngToUri(context: Context, cleanBitmap: Bitmap, targetUri: Uri) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            if (!cleanBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IOException("PNG dosyası yazılamadı.")
            }
        } ?: throw IOException("Hedef dosya açılamadı.")
    }
}
