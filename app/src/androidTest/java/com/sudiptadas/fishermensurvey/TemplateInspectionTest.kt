package com.sudiptadas.fishermensurvey

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TemplateInspectionTest {\n    // CI inspection run used to calibrate the real source-PDF overlay.
    @Test
    fun renderSourceTemplateAndExportTextCoordinates() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val workDir = File(context.getExternalFilesDir(null), "pdf-inspection").apply { mkdirs() }
        val source = File(context.cacheDir, "sample_SD.pdf")
        context.assets.open("sample_SD.pdf").use { input ->
            FileOutputStream(source).use { output -> input.copyTo(output) }
        }

        val report = StringBuilder()
        PDFBoxResourceLoader.init(context)
        PDDocument.load(source).use { document ->
            report.append("PAGE_COUNT=").append(document.numberOfPages).append('\n')
            val stripper = object : PDFTextStripper() {
                var reportPage: Int = 1
                override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                    if (textPositions.isEmpty()) return
                    val left = textPositions.minOf { it.xDirAdj }
                    val top = textPositions.minOf { it.yDirAdj - it.heightDir }
                    val right = textPositions.maxOf { it.xDirAdj + it.widthDirAdj }
                    val bottom = textPositions.maxOf { it.yDirAdj + it.heightDir }
                    report.append(String.format(
                        Locale.US,
                        "P%d x=%.2f top=%.2f w=%.2f h=%.2f | %s%n",
                        reportPage, left, top, right - left, bottom - top,
                        text.replace("\\s+".toRegex(), " ").trim()
                    ))
                }
            }
            for (page in 1..document.numberOfPages) {
                stripper.reportPage = page
                stripper.startPage = page
                stripper.endPage = page
                stripper.getText(document)
            }
        }

        val reportFile = File(workDir, "template-text-coordinates.txt")
        reportFile.writeText(report.toString())

        val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                assertEquals(2, renderer.pageCount)
                for (index in 0 until renderer.pageCount) {
                    renderer.openPage(index).use { page ->
                        val scale = 2.2f
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt(),
                            (page.height * scale).toInt(),
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, Matrix().apply { setScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(File(workDir, "source-page-${index + 1}.png")).use { output ->
                            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                        }
                        bitmap.recycle()
                    }
                }
            }
        }
        assertTrue(reportFile.length() > 100)
    }
}
