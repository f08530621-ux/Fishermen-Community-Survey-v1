package com.sudiptadas.fishermensurvey

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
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
class TemplateInspectionTest {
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

        renderPages(source, workDir, "source")
        assertTrue(reportFile.length() > 10)
    }

    @Test
    fun renderGeneratedOverlayForVisualAlignmentReview() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val workDir = File(context.getExternalFilesDir(null), "pdf-inspection").apply { mkdirs() }

        val signature = Bitmap.createBitmap(420, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(23, 76, 134)
                strokeWidth = 5f
                strokeCap = Paint.Cap.ROUND
                style = Paint.Style.STROKE
            }
            Canvas(this).apply {
                drawLine(22f, 75f, 100f, 45f, paint)
                drawLine(100f, 45f, 130f, 78f, paint)
                drawLine(130f, 78f, 210f, 35f, paint)
                drawLine(210f, 35f, 270f, 78f, paint)
                drawLine(270f, 78f, 390f, 42f, paint)
            }
        }
        val signatureFile = File(context.cacheDir, "qa-signature.png")
        FileOutputStream(signatureFile).use { signature.compress(Bitmap.CompressFormat.PNG, 100, it) }
        signature.recycle()

        val fields = mapOf(
            "schedule_no" to "TEST-001",
            "survey_date" to "09/12/2026",
            "interviewer" to "FIELD TEST",
            "district" to "PURBA MEDINIPUR",
            "block" to "RAMNAGAR-I",
            "gram_panchayat" to "TEST GRAM PANCHAYAT",
            "village" to "TEST VILLAGE",
            "respondent_name" to "TEST RESPONDENT",
            "mobile" to "9000000000",
            "household_head" to "Yes",
            "gender" to "Male",
            "age_years" to "42",
            "age_group" to "40–50",
            "religion" to "Hindu",
            "caste" to "General",
            "marital_status" to "Married",
            "education" to "Secondary (9–10)",
            "family_type" to "Joint",
            "family_total" to "5",
            "family_male" to "3",
            "family_female" to "2",
            "family_size_group" to "4–5",
            "member_1_name" to "TEST RESPONDENT",
            "member_1_relation" to "Self",
            "member_1_sex" to "Male",
            "member_1_age" to "42",
            "member_1_education" to "Secondary",
            "member_1_activity" to "1",
            "member_1_income" to "10,000",
            "member_2_name" to "TEST MEMBER TWO",
            "member_2_relation" to "Wife",
            "member_2_sex" to "Female",
            "member_2_age" to "38",
            "member_2_education" to "Primary",
            "member_2_activity" to "6, 8",
            "member_2_income" to "2,000",
            "adult_women" to "2",
            "women_income_work" to "1",
            "shg_member" to "Yes",
            "women_activities" to "Net Making|Livestock / Poultry",
            "women_daily_hours" to "3.5",
            "women_monthly_income" to "1,500",
            "decision_role" to "Joint",
            "boat_1_owned" to "1",
            "boat_1_hired" to "-",
            "boat_1_length" to "18",
            "boat_1_motorized" to "No",
            "boat_2_owned" to "-",
            "boat_2_hired" to "1 (Shared)",
            "boat_2_length" to "26",
            "boat_2_motorized" to "Yes",
            "gear_1_used" to "Yes",
            "gear_1_number" to "1",
            "gear_1_mesh" to "20 mm",
            "gear_1_species" to "Prawn, Small Fish",
            "gear_2_used" to "Yes",
            "gear_2_number" to "2",
            "gear_2_mesh" to "45–60 mm",
            "gear_2_species" to "Hilsa, Bhetki",
            "gear_5_used" to "No",
            "gear_6_used" to "No",
            "fishing_type" to "Estuarine",
            "distance_km" to "5–10",
            "river_direction" to "Both",
            "months_per_year" to "9",
            "days_per_month" to "22",
            "average_catch" to "8.5",
            "self_use_percent" to "10",
            "average_price" to "180",
            "major_species" to "Hilsa|Prawn/Shrimp|Catfish",
            "species_other" to "Parse, Tangra, Topse",
            "marketing_channel" to "Direct/Self (Local Market)",
            "annual_income" to "75k–1,00,000",
            "income_fishing_percent" to "85",
            "income_other_percent" to "15",
            "income_other_source" to "Net/Poultry",
            "bank_account" to "Yes",
            "kcc_id" to "No",
            "expense_food" to "4,200",
            "expense_education" to "800",
            "expense_health" to "650",
            "expense_gear" to "1,100",
            "has_debt" to "Yes",
            "debt_amount" to "25,000",
            "loan_sources" to "SHG|Bank/Coop",
            "house_type" to "Semi-Pucca",
            "house_ownership" to "Own",
            "water_source" to "Tube Well",
            "electricity" to "Yes",
            "toilet" to "Yes",
            "schemes" to "Matsyajibi Bandhu|PDS",
            "cooperative_member" to "Yes",
            "training_received" to "No",
            "problems" to "Declining fish catch / water pollution|Lack of ice / cold storage / landing facility",
            "other_problems" to "TEST SUGGESTION: improved ice storage and affordable credit.",
            "investigator_date" to "09/12/2026"
        )

        val generated = PdfGenerator.generate(
            context,
            fields,
            signatureFile.absolutePath,
            signatureFile.absolutePath
        )
        val reviewPdf = File(workDir, "generated-preview.pdf")
        FileInputStreamCompat.copy(generated, reviewPdf)
        renderPages(reviewPdf, workDir, "generated")
        assertTrue(reviewPdf.length() > 1_000L)
    }

    private fun renderPages(pdf: File, outputDir: File, prefix: String) {
        val descriptor = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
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
                        bitmap.eraseColor(Color.WHITE)
                        page.render(
                            bitmap,
                            null,
                            Matrix().apply { setScale(scale, scale) },
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                        )
                        FileOutputStream(File(outputDir, prefix + "-page-" + (index + 1) + ".png")).use { output ->
                            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                        }
                        bitmap.recycle()
                    }
                }
            }
        }
    }
}

/** Small helper to avoid retaining a second in-memory copy of the generated PDF. */
private object FileInputStreamCompat {
    fun copy(source: File, destination: File) {
        source.inputStream().use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
    }
}
