package com.sudiptadas.fishermensurvey

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

/**
 * Keeps sample_SD.pdf as the actual document. A transparent text/signature layer is
 * generated on top; the questionnaire artwork, lines, spacing and pagination are
 * never redrawn or rasterised.
 */
object PdfGenerator {
    private val normal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 6.6f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 6.6f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        isFilterBitmap = true
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 1.15f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun generate(
        context: Context,
        fields: Map<String, String>,
        respondentSignaturePath: String,
        investigatorSignaturePath: String
    ): File {
        val workId = UUID.randomUUID().toString()
        val overlayFile = File(context.cacheDir, "survey-overlay-$workId.pdf")
        val sourceFile = File(context.cacheDir, "survey-source-$workId.pdf")
        val targetDir = File(context.filesDir, "generated").apply { mkdirs() }
        val outputFile = File(targetDir, "survey_${System.currentTimeMillis()}.pdf")

        try {
            context.assets.open("sample_SD.pdf").use { input ->
                FileOutputStream(sourceFile).use { output -> input.copyTo(output) }
            }
            writeTransparentOverlay(
                overlayFile,
                fields,
                respondentSignaturePath,
                investigatorSignaturePath
            )

            PDFBoxResourceLoader.init(context.applicationContext)
            PDDocument.load(sourceFile).use { source ->
                require(source.numberOfPages == 2) {
                    "The bundled questionnaire template must contain exactly two pages."
                }
                PDDocument.load(overlayFile).use { overlay ->
                    require(overlay.numberOfPages == source.numberOfPages) {
                        "The questionnaire overlay does not match the original template page count."
                    }
                    val layerUtility = LayerUtility(source)
                    for (index in 0 until source.numberOfPages) {
                        val form = layerUtility.importPageAsForm(overlay, index)
                        PDPageContentStream(
                            source,
                            source.getPage(index),
                            PDPageContentStream.AppendMode.APPEND,
                            true,
                            true
                        ).use { stream ->
                            stream.drawForm(form)
                        }
                    }
                }
                FileOutputStream(outputFile).use { source.save(it) }
            }
            check(outputFile.exists() && outputFile.length() > 1_000L) {
                "The filled PDF could not be saved."
            }
            return outputFile
        } catch (error: Exception) {
            outputFile.delete()
            throw IllegalStateException(
                error.message ?: "Could not fill the original questionnaire PDF.",
                error
            )
        } finally {
            overlayFile.delete()
            sourceFile.delete()
        }
    }

    private fun writeTransparentOverlay(
        destination: File,
        fields: Map<String, String>,
        respondentPath: String,
        investigatorPath: String
    ) {
        val document = PdfDocument()
        try {
            val first = document.startPage(
                PdfDocument.PageInfo.Builder(PdfTemplate.PAGE_WIDTH, PdfTemplate.PAGE_HEIGHT, 1).create()
            )
            drawPageOne(first.canvas, fields)
            document.finishPage(first)

            val second = document.startPage(
                PdfDocument.PageInfo.Builder(PdfTemplate.PAGE_WIDTH, PdfTemplate.PAGE_HEIGHT, 2).create()
            )
            drawPageTwo(second.canvas, fields, respondentPath, investigatorPath)
            document.finishPage(second)

            destination.parentFile?.mkdirs()
            FileOutputStream(destination).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun drawPageOne(c: Canvas, f: Map<String, String>) {
        // Header values - the printed labels remain part of the supplied PDF.
        afterLabel(c, "Schedule No.:", 48f, 43f, v(f, "schedule_no"), 70f, 6.7f)
        afterLabel(c, "Date:", 264f, 43f, v(f, "survey_date"), 75f, 6.7f)
        afterLabel(c, "Interviewer:", 414f, 43f, v(f, "interviewer"), 130f, 6.7f)

        val left = 47f
        val right = 302.5f
        val rows = floatArrayOf(86f, 100.1f, 114.2f, 128.3f, 142.4f, 156.5f, 170.6f, 184.7f)

        afterLabel(c, "1. District:", left, rows[0], v(f, "district"), 150f)
        afterLabel(c, "2. Block:", right, rows[0], v(f, "block"), 145f)
        afterLabel(c, "3. Gram Panchayat:", left, rows[1], v(f, "gram_panchayat"), 145f)
        afterLabel(c, "4. Village / Mouza:", right, rows[1], v(f, "village"), 145f)
        afterLabel(c, "5. Respondent Name:", left, rows[2], v(f, "respondent_name"), 145f)
        afterLabel(c, "6. Mobile No.:", right, rows[2], v(f, "mobile"), 145f)
        afterLabel(c, "7. Head of Household:", left, rows[3], choice(f, "household_head"), 145f)
        afterLabel(c, "Rel:", left + 155f, rows[3], v(f, "head_relation"), 80f)
        afterLabel(c, "8. Gender:", right, rows[3], v(f, "gender"), 145f)
        afterLabel(c, "9. Age:", left, rows[4], v(f, "age_years") + if (v(f, "age_years").isBlank()) "" else " yrs", 90f)
        afterLabel(c, "Age Group:", right, rows[4], v(f, "age_group"), 145f)
        afterLabel(c, "10. Religion:", left, rows[5], v(f, "religion"), 90f)
        afterLabel(c, "Others:", left + 105f, rows[5], v(f, "religion_other"), 95f)
        afterLabel(c, "11. Caste / Category:", right, rows[5], v(f, "caste"), 145f)
        afterLabel(c, "Marital Status:", left, rows[6], v(f, "marital_status"), 150f)
        afterLabel(c, "12. Education:", right, rows[6], v(f, "education"), 145f)
        afterLabel(c, "13. Family:", left, rows[7], v(f, "family_type"), 95f)
        afterLabel(c, "Total:", left + 103f, rows[7], v(f, "family_total"), 36f)
        afterLabel(c, "M:", left + 150f, rows[7], v(f, "family_male"), 25f)
        afterLabel(c, "F:", left + 184f, rows[7], v(f, "family_female"), 25f)
        afterLabel(c, "Group:", right, rows[7], v(f, "family_size_group"), 140f)

        // Household-members table. Values are centred vertically in the pre-printed cells.
        val widths = floatArrayOf(23f, 139f, 64f, 33f, 31f, 84f, 54f, 83f)
        val xPositions = FloatArray(widths.size)
        var x = PdfTemplate.CONTENT_LEFT
        widths.forEachIndexed { index, width ->
            xPositions[index] = x
            x += width
        }
        for (index in 1..10) {
            val baseline = 230f + 22f + index * 12.7f - 3.7f
            fitText(c, index.toString(), xPositions[0] + 4f, baseline, widths[0] - 7f, 6.15f)
            val values = listOf(
                v(f, "member_${index}_name"),
                v(f, "member_${index}_relation"),
                v(f, "member_${index}_sex"),
                v(f, "member_${index}_age"),
                v(f, "member_${index}_education"),
                v(f, "member_${index}_activity"),
                v(f, "member_${index}_income")
            )
            for (column in values.indices) {
                fitText(
                    c, values[column],
                    xPositions[column + 1] + 3f, baseline,
                    widths[column + 1] - 6f, 6.15f
                )
            }
        }

        // Women's participation and household livelihood.
        afterLabel(c, "14. Adult Women in HH:", 47f, 446f, v(f, "adult_women"), 42f)
        afterLabel(c, "Women in Income-Generating Work:", 185f, 446f, v(f, "women_income_work"), 36f, 6.1f)
        afterLabel(c, "SHG Member:", 432f, 446f, v(f, "shg_member"), 95f)
        val activities = listOf(
            "Fishing (Capture)", "Net Making", "Agriculture / Cultivation",
            "Fish Culture / Aquaculture", "Net Repairing", "Livestock / Poultry",
            "Fish Marketing / Vending", "Fish Drying / Processing", "Handicraft / Cottage Work",
            "Wage / Casual Labour", "Domestic Affairs Only", "Others"
        )
        val selected = f["women_activities"].orEmpty().split('|').toSet()
        activities.forEachIndexed { index, label ->
            val row = index / 3
            val column = index % 3
            val bx = 48f + column * 169f
            val by = 462f + row * 12f
            if (label in selected) drawCheck(c, bx, by)
        }
        afterLabel(c, "Others:", 394f, 498f, v(f, "women_activity_other"), 145f)
        afterLabel(c, "15. Avg. Daily Hours:", 47f, 518f, v(f, "women_daily_hours"), 45f)
        afterLabel(c, "Monthly Income: Rs.", 205f, 518f, v(f, "women_monthly_income"), 64f)
        afterLabel(c, "Decision Role:", 397f, 518f, v(f, "decision_role"), 125f)

        // Craft / boat table.
        val boatWidths = floatArrayOf(220f, 70f, 83f, 68f, 70f)
        val boatX = floatArrayOf(42f, 262f, 332f, 415f, 483f)
        for (index in 1..4) {
            val baseline = 579f + index * 20f - 6f
            if (index == 4) afterLabel(c, "Other", boatX[0] + 4f, baseline, v(f, "boat_4_type_other"), 205f, 6.25f)
            val values = listOf(
                v(f, "boat_${index}_owned"),
                v(f, "boat_${index}_hired"),
                v(f, "boat_${index}_length"),
                v(f, "boat_${index}_motorized")
            )
            for (column in values.indices) {
                fitText(c, values[column], boatX[column + 1] + 4f, baseline, boatWidths[column + 1] - 8f, 6.4f)
            }
        }
    }

    private fun drawPageTwo(c: Canvas, f: Map<String, String>, respondentPath: String, investigatorPath: String) {
        // Fishing gear table on the original second page.
        val gearWidths = floatArrayOf(145f, 54f, 55f, 83f, 174f)
        val gearX = floatArrayOf(42f, 187f, 241f, 296f, 379f)
        for (index in 1..6) {
            val baseline = 71f + index * 15f - 4.4f
            if (index == 6) afterLabel(c, "Traps / Others:", gearX[0] + 3f, baseline, v(f, "gear_6_other"), 138f, 6.0f)
            val values = listOf(
                v(f, "gear_${index}_used"),
                v(f, "gear_${index}_number"),
                v(f, "gear_${index}_mesh"),
                v(f, "gear_${index}_species")
            )
            for (column in values.indices) {
                fitText(c, values[column], gearX[column + 1] + 3f, baseline, gearWidths[column + 1] - 6f, 6.0f)
            }
        }

        afterLabel(c, "16. Fishing Type:", 47f, 198f, v(f, "fishing_type"), 460f)
        afterLabel(c, "17. Distance (K.M.):", 47f, 214f, v(f, "distance_km"), 130f)
        afterLabel(c, "Direction:", 230f, 214f, v(f, "river_direction"), 290f)
        afterLabel(c, "Months/Yr:", 47f, 230f, v(f, "months_per_year"), 55f)
        afterLabel(c, "Days/Mo:", 180f, 230f, v(f, "days_per_month"), 55f)
        afterLabel(c, "Avg. Catch:", 295f, 230f, v(f, "average_catch"), 60f)
        afterLabel(c, "Self-Use:", 47f, 244f, v(f, "self_use_percent"), 35f)
        afterLabel(c, "Avg. Price:", 235f, 244f, v(f, "average_price"), 100f)
        afterLabel(c, "19. Major Fish Species Caught:", 47f, 258f, v(f, "major_species").replace("|", ", "), 310f, 6.2f)
        afterLabel(c, "Others:", 405f, 258f, v(f, "species_other"), 135f, 6.1f)
        afterLabel(c, "20. Marketing Channel:", 47f, 274f, v(f, "marketing_channel"), 450f)

        afterLabel(c, "21. Annual Family Income (Rs.):", 47f, 329f, v(f, "annual_income"), 420f)
        afterLabel(c, "Fishing:", 47f, 345f, v(f, "income_fishing_percent"), 45f)
        afterLabel(c, "Other:", 145f, 345f, v(f, "income_other_percent"), 40f)
        afterLabel(c, "(", 220f, 345f, v(f, "income_other_source"), 105f)
        afterLabel(c, "Bank A/c:", 337f, 345f, v(f, "bank_account"), 55f)
        afterLabel(c, "KCC/ID:", 440f, 345f, v(f, "kcc_id"), 95f)
        afterLabel(c, "Food:", 47f, 361f, v(f, "expense_food"), 65f)
        afterLabel(c, "Education:", 170f, 361f, v(f, "expense_education"), 65f)
        afterLabel(c, "Health:", 300f, 361f, v(f, "expense_health"), 65f)
        afterLabel(c, "Gear/Boat Maint.:", 420f, 361f, v(f, "expense_gear"), 120f)
        afterLabel(c, "Debt?", 47f, 378f, v(f, "has_debt"), 30f)
        afterLabel(c, "Amt: Rs.", 105f, 378f, v(f, "debt_amount"), 80f)
        afterLabel(c, "Source:", 230f, 378f, v(f, "loan_sources").replace("|", ", "), 300f, 6.1f)

        afterLabel(c, "25. House:", 47f, 448f, v(f, "house_type"), 100f)
        afterLabel(c, "Water:", 234f, 448f, v(f, "water_source"), 90f)
        afterLabel(c, "Elec:", 375f, 448f, v(f, "electricity"), 45f)
        afterLabel(c, "Toilet:", 460f, 448f, v(f, "toilet"), 78f)
        afterLabel(c, "House:", 155f, 448f, v(f, "house_ownership"), 65f)
        afterLabel(c, "27. Schemes:", 47f, 466f, v(f, "schemes").replace("|", ", "), 210f, 6.1f)
        afterLabel(c, "Coop:", 270f, 466f, v(f, "cooperative_member"), 62f)
        afterLabel(c, "Training:", 378f, 466f, v(f, "training_received"), 150f)

        val problems = listOf(
            "Declining fish catch / water pollution", "Lack of ice / cold storage / landing facility",
            "Low fish price / middlemen exploitation", "High cost of boats, nets, repair & fuel",
            "Lack of institutional credit / high interest", "Fishing ban / off-season unemployment",
            "Natural disasters (flood / cyclone / erosion)", "Lack of govt. training / extension support"
        )
        val chosen = f["problems"].orEmpty().split('|').toSet()
        problems.forEachIndexed { index, label ->
            val row = index / 2
            val column = index % 2
            val bx = 48f + column * 253f
            val by = 537f + row * 12f
            if (label in chosen) drawCheck(c, bx, by)
        }
        afterLabel(c, "28. Other Problems / Suggestions:", 47f, 592f, v(f, "other_problems"), 485f, 6.15f)

        // The signature fields are contained by the two original signature panels.
        afterLabel(
            c,
            "Investigator Signature & Date:",
            302.5f + 5f,
            PdfTemplate.SIGNATURE_BOX_TOP + 12f,
            v(f, "investigator_date"),
            238f,
            6.25f
        )
        drawSignature(c, respondentPath, PdfTemplate.RESPONDENT_SIGNATURE_AREA)
        drawSignature(c, investigatorPath, PdfTemplate.INVESTIGATOR_SIGNATURE_AREA)
    }

    private fun afterLabel(
        canvas: Canvas,
        label: String,
        labelX: Float,
        baseline: Float,
        value: String,
        maxWidth: Float,
        size: Float = 6.45f
    ) {
        if (value.isBlank()) return
        val labelPaint = normal.apply { textSize = size }
        val valueX = labelX + labelPaint.measureText(label) + 3f
        fitText(canvas, value, valueX, baseline, maxWidth, size)
    }

    private fun fitText(
        canvas: Canvas,
        rawValue: String,
        x: Float,
        baseline: Float,
        maxWidth: Float,
        size: Float
    ) {
        var value = rawValue.replace('\n', ' ').trim()
        if (value.isBlank() || maxWidth <= 2f) return
        val paint = normal.apply { textSize = size }
        while (paint.measureText(value) > maxWidth && paint.textSize > 5.0f) {
            paint.textSize -= 0.2f
        }
        if (paint.measureText(value) > maxWidth) {
            while (value.isNotEmpty() && paint.measureText("$value…") > maxWidth) {
                value = value.dropLast(1)
            }
            if (value.isNotEmpty()) value += "…"
        }
        canvas.drawText(value, x, baseline, paint)
    }

    private fun drawCheck(canvas: Canvas, x: Float, baseline: Float) {
        canvas.drawLine(x + 1.0f, baseline - 3.2f, x + 2.7f, baseline - 1.4f, checkPaint)
        canvas.drawLine(x + 2.7f, baseline - 1.4f, x + 5.5f, baseline - 5.5f, checkPaint)
    }

    private fun drawSignature(canvas: Canvas, path: String, originalArea: RectF) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.isFile) return
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
        try {
            // Preserve the handwriting's own aspect ratio and keep a visible safety margin.
            val paddingX = 5.5f
            val paddingY = 7f
            val maxWidth = (originalArea.width() - 2f * paddingX).coerceAtLeast(1f)
            val maxHeight = (originalArea.height() - 2f * paddingY).coerceAtLeast(1f)
            val scale = min(maxWidth / bitmap.width.toFloat(), maxHeight / bitmap.height.toFloat())
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = originalArea.centerX() - drawWidth / 2f
            val top = originalArea.centerY() - drawHeight / 2f
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(left, top, left + drawWidth, top + drawHeight),
                signaturePaint
            )
        } finally {
            bitmap.recycle()
        }
    }

    private fun choice(fields: Map<String, String>, key: String): String =
        fields[key]?.trim().orEmpty()

    private fun v(fields: Map<String, String>, key: String): String =
        fields[key]?.trim().orEmpty()
}
