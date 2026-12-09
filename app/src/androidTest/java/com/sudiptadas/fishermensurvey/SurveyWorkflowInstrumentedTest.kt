package com.sudiptadas.fishermensurvey

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.os.Build
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class SurveyWorkflowInstrumentedTest {
    @Test
    fun signatureCleanupFindsAndCropsGenuineInk() {
        val paper = Bitmap.createBitmap(500, 260, Bitmap.Config.ARGB_8888)
        paper.eraseColor(Color.WHITE)
        Canvas(paper).drawLine(150f, 125f, 330f, 96f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        })
        val result = SignatureProcessor.process(paper)
        assertTrue("Ink bounds should be cropped, not retain the full paper", result.width < paper.width)
        assertTrue("The output must remain a legible image", result.width > 20 && result.height > 5)
        assertEquals(Color.WHITE, result.getPixel(0, 0))
        result.recycle()
        paper.recycle()
    }

    @Test
    fun pdfGeneratorAlwaysCreatesTwoPages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val signatureDir = File(context.cacheDir, "signature-test").apply { mkdirs() }
        val signature = Bitmap.createBitmap(220, 70, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            Canvas(this).drawLine(20f, 40f, 200f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 5f
                strokeCap = Paint.Cap.ROUND
            })
        }
        val signatureFile = File(signatureDir, "signature.png")
        FileOutputStream(signatureFile).use { signature.compress(Bitmap.CompressFormat.PNG, 100, it) }
        signature.recycle()

        val pdf = PdfGenerator.generate(
            context,
            mapOf("respondent_name" to "Test Respondent", "survey_date" to "09/12/2026"),
            signatureFile.absolutePath,
            signatureFile.absolutePath
        )
        val descriptor = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
        descriptor.use { pfd -> PdfRenderer(pfd).use { renderer -> assertEquals(2, renderer.pageCount) } }
        assertTrue(pdf.length() > 1_000L)
    }
    @Test
    fun freeformSignatureCropUsesSelectedRectangle() {
        val image = Bitmap.createBitmap(400, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val cropped = SignatureProcessor.crop(image, 0.25f, 0.20f, 0.25f, 0.30f)
        assertEquals(200, cropped.width)
        assertEquals(50, cropped.height)
        cropped.recycle()
        image.recycle()
    }

}
