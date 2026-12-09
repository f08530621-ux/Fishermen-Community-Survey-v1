package com.sudiptadas.fishermensurvey

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Cleans a real camera photograph. It does not draw, synthesize, or alter the handwriting shape.
 * Local-background subtraction suppresses gentle paper shadows; the user can adjust sensitivity.
 */
object SignatureProcessor {
    fun decodeAndProcess(file: File, sensitivity: Int = 0): Bitmap {
        require(file.exists()) { "The captured image could not be found." }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        var sample = 1
        while (options.outWidth / sample > 1800 || options.outHeight / sample > 1800) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IllegalArgumentException("The camera image could not be opened.")
        val oriented = applyExifOrientation(file, decoded)
        return try { process(oriented, sensitivity) } finally { oriented.recycle() }
    }

    fun process(source: Bitmap, sensitivity: Int = 0): Bitmap {
        require(source.width > 5 && source.height > 5) { "The signature image is too small." }
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = IntArray(pixels.size)
        for (i in pixels.indices) {
            val color = pixels[i]
            gray[i] = (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000
        }

        // Integral image gives the local paper brightness in constant time per pixel.
        val stride = width + 1
        val integral = IntArray((width + 1) * (height + 1))
        for (y in 1..height) {
            var rowSum = 0
            val sourceOffset = (y - 1) * width
            val integralOffset = y * stride
            val previousOffset = (y - 1) * stride
            for (x in 1..width) {
                rowSum += gray[sourceOffset + x - 1]
                integral[integralOffset + x] = integral[previousOffset + x] + rowSum
            }
        }

        val radius = max(8, min(width, height) / 48)
        val contrastThreshold = (29 - sensitivity.coerceIn(-15, 15)).coerceIn(12, 44)
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        val mask = BooleanArray(gray.size)
        for (y in 0 until height) {
            val top = max(0, y - radius)
            val bottom = min(height - 1, y + radius)
            for (x in 0 until width) {
                val left = max(0, x - radius)
                val right = min(width - 1, x + radius)
                val area = (right - left + 1) * (bottom - top + 1)
                val sum = integral[(bottom + 1) * stride + right + 1] -
                    integral[top * stride + right + 1] -
                    integral[(bottom + 1) * stride + left] + integral[top * stride + left]
                val localMean = sum / area
                val contrast = localMean - gray[y * width + x]
                if (contrast >= contrastThreshold) {
                    val index = y * width + x
                    mask[index] = true
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        require(maxX >= minX && maxY >= minY) {
            "No clear handwriting was detected. Retake the photo with dark ink on plain white paper."
        }

        val padX = max(8, (maxX - minX + 1) / 18)
        val padY = max(8, (maxY - minY + 1) / 4)
        minX = max(0, minX - padX)
        maxX = min(width - 1, maxX + padX)
        minY = max(0, minY - padY)
        maxY = min(height - 1, maxY + padY)
        val cropW = maxX - minX + 1
        val cropH = maxY - minY + 1
        val scale = min(1200f / cropW, 420f / cropH).coerceAtMost(1f)
        val outW = max(1, (cropW * scale).toInt())
        val outH = max(1, (cropH * scale).toInt())
        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val outputPixels = IntArray(outW * outH) { Color.WHITE }
        for (oy in 0 until outH) {
            val sy = minY + min(cropH - 1, (oy / scale).toInt())
            for (ox in 0 until outW) {
                val sx = minX + min(cropW - 1, (ox / scale).toInt())
                val idx = sy * width + sx
                if (mask[idx]) {
                    val localTop = max(0, sy - radius)
                    val localBottom = min(height - 1, sy + radius)
                    val localLeft = max(0, sx - radius)
                    val localRight = min(width - 1, sx + radius)
                    val area = (localRight - localLeft + 1) * (localBottom - localTop + 1)
                    val sum = integral[(localBottom + 1) * stride + localRight + 1] -
                        integral[localTop * stride + localRight + 1] -
                        integral[(localBottom + 1) * stride + localLeft] + integral[localTop * stride + localLeft]
                    val localMean = sum / area
                    val darkness = (localMean - gray[idx] - contrastThreshold).coerceAtLeast(0)
                    val intensity = (255 - darkness * 3).coerceIn(0, 40)
                    outputPixels[oy * outW + ox] = Color.rgb(intensity, intensity, intensity)
                }
            }
        }
        output.setPixels(outputPixels, 0, outW, 0, 0, outW, outH)
        return output
    }

    /** Crop the already-cleaned signature with user-adjustable normalized edge insets. */
    fun crop(
        source: Bitmap,
        leftInset: Float,
        topInset: Float,
        rightInset: Float,
        bottomInset: Float
    ): Bitmap {
        val left = (source.width * leftInset.coerceIn(0f, 0.45f)).toInt().coerceIn(0, source.width - 2)
        val top = (source.height * topInset.coerceIn(0f, 0.45f)).toInt().coerceIn(0, source.height - 2)
        val right = (source.width * (1f - rightInset.coerceIn(0f, 0.45f))).toInt().coerceIn(left + 2, source.width)
        val bottom = (source.height * (1f - bottomInset.coerceIn(0f, 0.45f))).toInt().coerceIn(top + 2, source.height)
        require(right - left >= 8 && bottom - top >= 8) {
            "The crop area is too small. Widen the crop box and try again."
        }
        return Bitmap.createBitmap(source, left, top, right - left, bottom - top)
    }

    fun savePng(bitmap: Bitmap, destination: File): File {
        destination.parentFile?.mkdirs()
        FileOutputStream(destination).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Could not save the processed signature." }
        }
        return destination
    }

    private fun applyExifOrientation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching { ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }
    }
}
