package com.sudiptadas.fishermensurvey

import android.content.Context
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
 * Overlays field values on the original questionnaire PDF.
 * Coordinates are calibrated from sampleSDfilled.pdf in PDF top-left points.
 */
object PdfGenerator {
    private const val VALUE_BLUE = 0xFF174C86.toInt()
    private const val VALUE_SIZE = 7.65f
    private const val MIN_VALUE_SIZE = 5.4f

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = VALUE_BLUE
        textSize = VALUE_SIZE
        typeface = Typeface.create("sans-serif", Typeface.ITALIC)
    }
    private val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        isFilterBitmap = true
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = VALUE_BLUE
        style = Paint.Style.STROKE
        strokeWidth = 1.15f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private enum class Align { LEFT, CENTER, RIGHT }
    private data class CheckOption(val x: Float, val y: Float, val aliases: Set<String>)

    fun generate(
        context: Context,
        fields: Map<String, String>,
        respondentSignaturePath: String,
        investigatorSignaturePath: String
    ): File {
        val workId = UUID.randomUUID().toString()
        val overlayFile = File(context.cacheDir, "survey-overlay-" + workId + ".pdf")
        val sourceFile = File(context.cacheDir, "survey-source-" + workId + ".pdf")
        val outputDir = File(context.filesDir, "generated").apply { mkdirs() }
        val outputFile = File(outputDir, "survey_" + System.currentTimeMillis() + ".pdf")

        try {
            context.assets.open("sample_SD.pdf").use { input ->
                FileOutputStream(sourceFile).use { output -> input.copyTo(output) }
            }
            writeTransparentOverlay(overlayFile, fields, respondentSignaturePath, investigatorSignaturePath)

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
                        ).use { it.drawForm(form) }
                    }
                }
                FileOutputStream(outputFile).use { source.save(it) }
            }
            check(outputFile.isFile && outputFile.length() > 1_000L) {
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
        // Header
        text(c, f.v("schedule_no"), 152.0f, 59.96f, 75f)
        drawDate(c, f.v("survey_date"))
        text(c, f.v("interviewer"), 369.3f, 59.96f, 150f)

        // Section A — location and respondent profile
        text(c, f.v("district"), 96.0f, 94.12f, 130f)
        text(c, f.v("block"), 341.0f, 94.12f, 135f)
        text(c, f.v("gram_panchayat"), 131.2f, 109.07f, 150f)
        text(c, f.v("village"), 380.0f, 109.07f, 145f)
        text(c, f.v("respondent_name"), 142.0f, 123.72f, 145f)
        text(c, f.v("mobile"), 361.0f, 123.72f, 120f)

        choice(c, f, "household_head", listOf(
            opt(141.98f, 126.67f, "yes"), opt(169.01f, 126.67f, "no")
        ))
        text(c, f.v("head_relation"), 214.0f, 139.91f, 75f)
        choice(c, f, "gender", listOf(
            opt(345.55f, 126.67f, "male"), opt(383.83f, 126.67f, "female")
        ))
        text(c, f.v("age_years"), 78.5f, 155.82f, 35f)
        choice(c, f, "age_group", listOf(
            opt(176.81f, 142.75f, "below 30", "below30"),
            opt(231.89f, 142.75f, "30–40", "30-40"),
            opt(274.85f, 142.75f, "40–50", "40-50"),
            opt(317.71f, 142.75f, "50–60", "50-60"),
            opt(360.67f, 142.75f, "above 60", "above60")
        ))
        choice(c, f, "religion", listOf(
            opt(101.18f, 158.95f, "hindu"),
            opt(143.30f, 158.95f, "muslim"),
            opt(191.21f, 158.95f, "christian"),
            opt(244.97f, 158.95f, "others", "other")
        ))
        text(c, f.v("religion_other"), 325.0f, 171.90f, 175f)
        choice(c, f, "caste", listOf(
            opt(136.34f, 175.03f, "general"),
            opt(184.01f, 175.03f, "o.b.c.", "obc"),
            opt(224.33f, 175.03f, "s.c.", "sc"),
            opt(254.69f, 175.03f, "s.t.", "st")
        ))
        choice(c, f, "marital_status", listOf(
            opt(360.43f, 175.03f, "married"),
            opt(406.30f, 175.03f, "unmarried"),
            opt(463.30f, 175.03f, "widowed")
        ))
        choice(c, f, "education", listOf(
            opt(109.22f, 191.23f, "illiterate"),
            opt(156.62f, 191.23f, "primary", "primary (1–4)", "primary (1-4)"),
            opt(224.93f, 191.23f, "upper pri.", "upper pri", "upper primary", "upper pri. (5–8)", "upper pri. (5-8)"),
            opt(302.59f, 191.23f, "secondary", "secondary (9–10)", "secondary (9-10)"),
            opt(386.59f, 191.23f, "h.s.", "hs", "higher secondary", "h.s. (11–12)", "h.s. (11-12)"),
            opt(449.26f, 191.23f, "college/degree", "college", "degree")
        ))
        choice(c, f, "family_type", listOf(
            opt(113.42f, 207.31f, "nuclear"), opt(158.06f, 207.31f, "joint")
        ))
        text(c, f.v("family_total"), 227.5f, 220.55f, 25f, 7.4f)
        text(c, f.v("family_male"), 266.0f, 220.55f, 22f, 7.4f)
        text(c, f.v("family_female"), 295.0f, 220.55f, 22f, 7.4f)
        choice(c, f, "family_size_group", listOf(
            opt(322.03f, 207.31f, "<3"),
            opt(345.19f, 207.31f, "3–4", "3-4"),
            opt(373.39f, 207.31f, "4–5", "4-5"),
            opt(401.74f, 207.31f, "5–6", "5-6"),
            opt(429.94f, 207.31f, "6–7", "6-7"),
            opt(458.14f, 207.31f, ">7")
        ))

        // Section B — member table (10 rows)
        for (i in 1..10) {
            val y = 294.0f + (i - 1) * 14.64f
            text(c, f.v("member_" + i + "_name"), 71.7f, y, 188f, 7.25f)
            text(c, f.v("member_" + i + "_relation"), 260f, y, 63f, 7.25f, Align.CENTER)
            text(c, f.v("member_" + i + "_sex"), 322f, y, 27f, 7.25f, Align.CENTER)
            text(c, f.v("member_" + i + "_age"), 348f, y, 28f, 7.25f, Align.CENTER)
            text(c, f.v("member_" + i + "_education"), 376f, y, 60f, 7.0f, Align.CENTER)
            text(c, f.v("member_" + i + "_activity"), 436f, y, 44f, 7.0f, Align.CENTER)
            text(c, f.v("member_" + i + "_income"), 480f, y, 64.5f, 7.2f, Align.RIGHT)
        }

        // Section C — women's participation
        text(c, f.v("adult_women"), 157.0f, 500.56f, 28f)
        text(c, f.v("women_income_work"), 351.0f, 500.56f, 32f)
        choice(c, f, "shg_member", listOf(
            opt(443.14f, 487.32f, "yes"), opt(472.18f, 487.32f, "no")
        ))
        multi(c, f, "women_activities", listOf(
            opt(47.64f, 503.28f, "fishing (capture)", "fishing"),
            opt(215.45f, 503.28f, "net making"),
            opt(383.23f, 503.28f, "agriculture / cultivation", "agriculture", "cultivation"),
            opt(47.64f, 519.24f, "fish culture / aquaculture", "fish culture", "aquaculture"),
            opt(215.45f, 519.24f, "net repairing", "net repair"),
            opt(383.23f, 519.24f, "livestock / poultry", "livestock", "poultry"),
            opt(47.64f, 535.20f, "fish marketing / vending", "fish marketing", "vending"),
            opt(215.45f, 535.20f, "fish drying / processing", "fish drying", "processing"),
            opt(383.23f, 535.20f, "handicraft / cottage work", "handicraft", "cottage"),
            opt(47.64f, 551.16f, "wage / casual labour", "wage", "casual labour"),
            opt(215.45f, 551.16f, "domestic affairs only", "domestic affairs"),
            opt(383.23f, 551.16f, "others", "other")
        ))
        text(c, f.v("women_activity_other"), 442.5f, 564.40f, 105f, 7.0f)
        text(c, f.v("women_daily_hours"), 209.1f, 580.36f, 38f)
        text(c, f.v("women_monthly_income"), 344.4f, 580.36f, 78f)
        choice(c, f, "decision_role", listOf(
            opt(454.90f, 567.12f, "major"),
            opt(492.58f, 567.12f, "joint"),
            opt(47.64f, 581.16f, "minor")
        ))

        // Section D — boat table
        val boatRows = floatArrayOf(655.72f, 671.72f, 687.68f, 703.64f)
        val motorY = floatArrayOf(643.95f, 659.91f, 675.87f, 691.71f)
        for (i in 1..4) {
            val y = boatRows[i - 1]
            text(c, f.v("boat_" + i + "_owned"), 223.36f, y, 70.36f, 7.35f, Align.CENTER)
            text(c, f.v("boat_" + i + "_hired"), 293.72f, y, 98.09f, 7.35f, Align.CENTER)
            text(c, f.v("boat_" + i + "_length"), 391.81f, y, 69.83f, 7.35f, Align.CENTER)
            choice(c, f, "boat_" + i + "_motorized", listOf(
                opt(479.86f, motorY[i - 1], "yes"),
                opt(509.02f, motorY[i - 1], "no")
            ))
        }
        text(c, f.v("boat_4_type_other"), 140.0f, 704.47f, 125f, 7.1f)
    }

    private fun drawPageTwo(
        c: Canvas,
        f: Map<String, String>,
        respondentPath: String,
        investigatorPath: String
    ) {
        // Section D continued — fishing gear
        val usedY = floatArrayOf(62.69f, 79.15f, 95.47f, 111.79f, 128.23f, 150.31f)
        for (i in 1..6) {
            val y = 74.42f + (i - 1) * 16.35f
            if (f.v("gear_" + i + "_used").equals("yes", ignoreCase = true)) {
                check(c, 166.46f, usedY[i - 1])
            }
            text(c, f.v("gear_" + i + "_number"), 211f, y, 43f, 7.35f, Align.CENTER)
            text(c, f.v("gear_" + i + "_mesh"), 282f, y, 58f, 7.1f, Align.CENTER)
            text(c, f.v("gear_" + i + "_species"), 353.4f, y, 184f, 7.1f)
        }
        text(c, f.v("gear_6_other"), 47.2f, 169.31f, 135f, 7.0f)

        // Section E — fishing operations
        choice(c, f, "fishing_type", listOf(
            opt(119.06f, 206.35f, "inland", "inland (river/beel/pond)"),
            opt(237.53f, 206.35f, "estuarine"),
            opt(293.47f, 206.35f, "marine/coastal", "marine", "coastal"),
            opt(374.11f, 206.35f, "aquaculture")
        ))
        choice(c, f, "distance_km", listOf(
            opt(131.42f, 222.91f, "0–5", "0-5"),
            opt(159.74f, 222.91f, "5–10", "5-10"),
            opt(193.01f, 222.91f, "10–15", "10-15"),
            opt(231.41f, 222.91f, "15–20", "15-20"),
            opt(269.81f, 222.91f, "20–25", "20-25"),
            opt(308.23f, 222.91f, "25–30", "25-30"),
            opt(346.63f, 222.91f, ">30")
        ))
        choice(c, f, "river_direction", listOf(
            opt(386.23f, 222.91f, "upstream"),
            opt(439.66f, 222.91f, "downstream"),
            opt(505.18f, 222.91f, "both")
        ))
        text(c, f.v("months_per_year"), 176f, 251.26f, 28f)
        text(c, f.v("days_per_month"), 245f, 251.26f, 30f)
        text(c, f.v("average_catch"), 321.6f, 251.26f, 37f)
        text(c, f.v("self_use_percent"), 423.6f, 251.26f, 30f)
        text(c, f.v("average_price"), 61.5f, 264.06f, 55f)

        multi(c, f, "major_species", listOf(
            opt(176.09f, 267.46f, "imc (rohu/catla/mrigal)", "imc", "rohu", "catla", "mrigal"),
            opt(291.79f, 267.46f, "hilsa"),
            opt(326.83f, 267.46f, "prawn/shrimp", "prawn", "shrimp"),
            opt(400.66f, 267.46f, "catfish"),
            opt(444.10f, 267.46f, "small indigenous fish", "small indigenous"),
            opt(47.64f, 281.38f, "marine/estuarine (bhetki/pomfret/bhola)", "marine/estuarine", "bhetki", "pomfret", "bhola"),
            opt(235.01f, 281.38f, "others (local names)", "others", "other")
        ))
        text(c, f.v("species_other"), 342.0f, 294.62f, 180f, 7.1f)
        choice(c, f, "marketing_channel", listOf(
            opt(146.90f, 297.94f, "direct/self (local market)", "direct", "self"),
            opt(268.85f, 297.94f, "retail vendor", "retail"),
            opt(341.95f, 297.94f, "wholesaler/aratdar", "wholesaler", "aratdar"),
            opt(440.74f, 297.94f, "cooperative society", "cooperative")
        ))

        // Section F — income, expenditure and credit
        choice(c, f, "annual_income", listOf(
            opt(180.65f, 348.46f, "<30,000", "<30000"),
            opt(228.77f, 348.46f, "30k–40k", "30k-40k"),
            opt(278.57f, 348.46f, "40k–50k", "40k-50k"),
            opt(328.27f, 348.46f, "50k–75k", "50k-75k"),
            opt(378.07f, 348.46f, "75k–1,00,000", "75k-100000"),
            opt(448.54f, 348.46f, "above 1,00,000", "above100000")
        ))
        text(c, f.v("income_fishing_percent"), 176f, 377.86f, 38f)
        text(c, f.v("income_other_percent"), 236f, 377.86f, 25f)
        text(c, f.v("income_other_source"), 263f, 377.86f, 65f, 7.0f)
        choice(c, f, "bank_account", listOf(
            opt(378.67f, 364.90f, "yes"), opt(396.70f, 364.90f, "no")
        ))
        choice(c, f, "kcc_id", listOf(
            opt(456.46f, 364.90f, "yes"), opt(474.46f, 364.90f, "no")
        ))
        text(c, f.v("expense_food"), 202.1f, 393.26f, 70f)
        text(c, f.v("expense_education"), 289.2f, 393.26f, 68f)
        text(c, f.v("expense_health"), 362.5f, 393.26f, 61f)
        text(c, f.v("expense_gear"), 480.2f, 393.26f, 55f)
        choice(c, f, "has_debt", listOf(
            opt(148.22f, 396.70f, "yes"), opt(166.34f, 396.70f, "no")
        ))
        text(c, f.v("debt_amount"), 226f, 409.66f, 50f)
        multi(c, f, "loan_sources", listOf(
            opt(307.63f, 396.70f, "bank/coop", "bank", "cooperative"),
            opt(365.83f, 396.70f, "shg"),
            opt(396.10f, 396.70f, "mahajan/aratdar", "mahajan", "aratdar"),
            opt(479.98f, 396.70f, "relatives", "relative")
        ))

        // Section G — housing and support
        choice(c, f, "house_type", listOf(
            opt(93.744f, 447.12f, "kutcha"),
            opt(135.02f, 447.12f, "semi-pucca", "semi pucca"),
            opt(194.81f, 447.12f, "pucca")
        ))
        choice(c, f, "house_ownership", listOf(
            opt(238.49f, 447.12f, "own"),
            opt(47.64f, 461.16f, "rent")
        ))
        choice(c, f, "water_source", listOf(
            opt(345.79f, 447.12f, "tube well", "tubewell"),
            opt(400.06f, 447.12f, "tap"),
            opt(428.26f, 447.12f, "pond")
        ))
        choice(c, f, "electricity", listOf(
            opt(489.0f, 447.12f, "yes"), opt(505.0f, 447.12f, "no")
        ))
        choice(c, f, "toilet", listOf(
            opt(327.0f, 464.44f, "yes"), opt(341.16f, 464.44f, "no")
        ))
        multi(c, f, "schemes", listOf(
            opt(137.30f, 477.72f, "pmmsy"),
            opt(181.97f, 477.72f, "matsyajibi bandhu", "matsyajibi"),
            opt(271.01f, 477.72f, "pds"),
            opt(299.95f, 477.72f, "insurance"),
            opt(352.87f, 477.72f, "none")
        ))
        choice(c, f, "cooperative_member", listOf(
            opt(425.38f, 477.72f, "yes"), opt(443.38f, 477.72f, "no")
        ))
        choice(c, f, "training_received", listOf(
            opt(512.28f, 477.72f, "yes"), opt(47.64f, 491.76f, "no")
        ))

        // Section H — major problems and sign-off
        multi(c, f, "problems", listOf(
            opt(47.64f, 542.16f, "declining fish catch / water pollution", "declining fish catch", "water pollution"),
            opt(299.71f, 542.16f, "lack of ice / cold storage / landing facility", "lack of ice", "cold storage"),
            opt(47.64f, 558.72f, "low fish price / middlemen exploitation", "low fish price", "middlemen"),
            opt(299.71f, 558.72f, "high cost of boats, nets, repair & fuel", "high cost", "boats", "nets"),
            opt(47.64f, 575.28f, "lack of institutional credit / high interest", "institutional credit", "high interest"),
            opt(299.71f, 575.28f, "fishing ban / off-season unemployment", "fishing ban", "off-season"),
            opt(47.64f, 591.84f, "natural disasters (flood / cyclone / erosion)", "natural disasters", "flood", "cyclone", "erosion"),
            opt(299.71f, 591.84f, "lack of govt. training / extension support", "govt. training", "extension support")
        ))
        text(c, f.v("other_problems"), 191.6f, 620.36f, 355f, 7.05f)

        text(c, f.v("investigator_date"), 442.0f, 665.76f, 92f, 7.2f)
        signature(c, respondentPath, RectF(52f, 638f, 290f, 662f))
        signature(c, investigatorPath, RectF(304f, 638f, 438f, 662f))
    }

    private fun drawDate(c: Canvas, raw: String) {
        val match = Regex("^\\s*(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})\\s*$").matchEntire(raw)
        if (match != null) {
            text(c, match.groupValues[1].padStart(2, '0'), 233.0f, 59.96f, 20f)
            text(c, match.groupValues[2].padStart(2, '0'), 257.0f, 59.96f, 20f)
            text(c, match.groupValues[3].takeLast(2), 290.0f, 59.96f, 20f)
        } else {
            text(c, raw, 233.0f, 59.96f, 70f)
        }
    }

    private fun choice(c: Canvas, f: Map<String, String>, key: String, options: List<CheckOption>) {
        val selected = normalize(f.v(key))
        if (selected.isBlank()) return
        options.firstOrNull { option -> option.aliases.any { normalize(it) == selected } }
            ?.let { check(c, it.x, it.y) }
    }

    private fun multi(c: Canvas, f: Map<String, String>, key: String, options: List<CheckOption>) {
        val selected = f.v(key).split('|').map { normalize(it) }.filter { it.isNotBlank() }.toSet()
        if (selected.isEmpty()) return
        options.forEach { option ->
            if (option.aliases.any { normalize(it) in selected }) check(c, option.x, option.y)
        }
    }

    private fun opt(x: Float, y: Float, vararg aliases: String) =
        CheckOption(x, y, aliases.toSet())

    private fun check(c: Canvas, x: Float, y: Float) {
        // Checkbox glyph bounding box includes font ascender space; the printed
        // square itself is inset approximately 1 point horizontally and 3 points vertically.
        c.drawLine(x + 1.1f, y + 7.0f, x + 3.1f, y + 9.0f, checkPaint)
        c.drawLine(x + 3.1f, y + 9.0f, x + 7.2f, y + 4.0f, checkPaint)
    }

    private fun text(
        c: Canvas,
        raw: String,
        x: Float,
        baseline: Float,
        width: Float,
        size: Float = VALUE_SIZE,
        align: Align = Align.LEFT
    ) {
        var value = raw.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        if (value.isBlank() || width <= 1f) return
        val paint = Paint(valuePaint).apply { textSize = size }
        while (paint.measureText(value) > width && paint.textSize > MIN_VALUE_SIZE) {
            paint.textSize -= 0.2f
        }
        if (paint.measureText(value) > width) {
            while (value.isNotEmpty() && paint.measureText(value + "…") > width) {
                value = value.dropLast(1)
            }
            if (value.isNotEmpty()) value += "…"
        }
        val measured = paint.measureText(value)
        val drawX = when (align) {
            Align.LEFT -> x
            Align.CENTER -> x + (width - measured) / 2f
            Align.RIGHT -> x + width - measured
        }
        c.drawText(value, drawX, baseline, paint)
    }

    private fun signature(c: Canvas, path: String, area: RectF) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.isFile) return
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
        try {
            val maxWidth = (area.width() - 3f).coerceAtLeast(1f)
            val maxHeight = (area.height() - 3f).coerceAtLeast(1f)
            val scale = min(maxWidth / bitmap.width.toFloat(), maxHeight / bitmap.height.toFloat())
            val w = bitmap.width * scale
            val h = bitmap.height * scale
            val left = area.centerX() - w / 2f
            val top = area.centerY() - h / 2f
            c.drawBitmap(bitmap, null, RectF(left, top, left + w, top + h), signaturePaint)
        } finally {
            bitmap.recycle()
        }
    }

    private fun normalize(value: String): String = value
        .trim()
        .lowercase()
        .replace('–', '-')
        .replace('—', '-')
        .replace(Regex("\\s+"), "")
        .replace(Regex("[^a-z0-9<>./&-]"), "")

    private fun Map<String, String>.v(key: String): String = this[key]?.trim().orEmpty()
}
