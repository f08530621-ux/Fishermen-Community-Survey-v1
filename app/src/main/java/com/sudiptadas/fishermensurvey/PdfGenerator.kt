package com.sudiptadas.fishermensurvey

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/** Renders a fixed two-page, black-and-white copy of sample_SD.pdf. */
object PdfGenerator {
    private val normal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 7.2f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 7.4f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 0.75f
    }
    private val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 0.45f
    }

    fun generate(
        context: Context,
        fields: Map<String, String>,
        respondentSignaturePath: String,
        investigatorSignaturePath: String
    ): File {
        val document = PdfDocument()
        try {
            val first = document.startPage(PdfDocument.PageInfo.Builder(PdfTemplate.PAGE_WIDTH, PdfTemplate.PAGE_HEIGHT, 1).create())
            drawPageBorder(first.canvas)
            drawPageOne(first.canvas, fields)
            document.finishPage(first)

            val second = document.startPage(PdfDocument.PageInfo.Builder(PdfTemplate.PAGE_WIDTH, PdfTemplate.PAGE_HEIGHT, 2).create())
            drawPageBorder(second.canvas)
            drawPageTwo(second.canvas, fields, respondentSignaturePath, investigatorSignaturePath)
            document.finishPage(second)

            val targetDir = File(context.filesDir, "generated").apply { mkdirs() }
            val out = File(targetDir, "survey_${System.currentTimeMillis()}.pdf")
            FileOutputStream(out).use { document.writeTo(it) }
            return out
        } finally {
            document.close()
        }
    }

    private fun drawPageBorder(canvas: Canvas) {
        canvas.drawRect(10f, 10f, 585f, 832f, thin)
    }

    private fun drawPageOne(c: Canvas, f: Map<String, String>) {
        centered(c, "SOCIO-ECONOMIC SURVEY QUESTIONNAIRE OF FISHERMEN COMMUNITY", 28f, 10f, true)
        text(c, "Schedule No.: ${v(f, "schedule_no", "________")}    Date: ${v(f, "survey_date", "____/____/20____")}    Interviewer: ${v(f, "interviewer", "________________________")}", 48f, 43f, 7.2f, true)

        section(c, 58f, "SECTION A: LOCATION & RESPONDENT DEMOGRAPHIC PROFILE", 145f)
        val x = PdfTemplate.CONTENT_LEFT
        val w = PdfTemplate.CONTENT_WIDTH
        val split = x + w / 2f
        val rowTop = 75f
        val rowH = 14.1f
        val aRows = listOf(
            "1. District: ${v(f, "district")}" to "2. Block: ${v(f, "block")}",
            "3. Gram Panchayat: ${v(f, "gram_panchayat")}" to "4. Village / Mouza: ${v(f, "village")}",
            "5. Respondent Name: ${v(f, "respondent_name")}" to "6. Mobile No.: ${v(f, "mobile")}",
            "7. Head of Household: ${choice(f, "household_head", listOf("Yes", "No"))} Rel: ${v(f, "head_relation")}" to "8. Gender: ${choice(f, "gender", listOf("Male", "Female"))}",
            "9. Age: ${v(f, "age_years")} yrs" to "Age Group: ${v(f, "age_group")}",
            "10. Religion: ${v(f, "religion")}  Others: ${v(f, "religion_other")}" to "11. Caste / Category: ${v(f, "caste")}",
            "Marital Status: ${v(f, "marital_status")}" to "12. Education: ${v(f, "education")}",
            "13. Family: ${v(f, "family_type")}  Total: ${v(f, "family_total")} (M:${v(f, "family_male")} F:${v(f, "family_female")})" to "Group: ${v(f, "family_size_group")}"
        )
        aRows.forEachIndexed { index, pair ->
            val y = rowTop + index * rowH
            c.drawLine(x, y + 2.4f, x + w, y + 2.4f, thin)
            c.drawLine(split, y + 2.4f, split, y + rowH + 2.4f, thin)
            fitText(c, pair.first, x + 5f, y + 11f, split - x - 9f, 6.8f, true)
            fitText(c, pair.second, split + 5f, y + 11f, x + w - split - 9f, 6.8f, true)
        }
        c.drawLine(x, rowTop + aRows.size * rowH + 2.4f, x + w, rowTop + aRows.size * rowH + 2.4f, thin)

        section(c, 214f, "SECTION B: HOUSEHOLD MEMBERS DETAILS (Include Respondent)", 192f)
        val cols = floatArrayOf(23f, 139f, 64f, 33f, 31f, 84f, 54f, 83f)
        val tableX = x
        var xx = tableX
        val tableTop = 230f
        val headH = 22f
        val rowHeight = 12.7f
        val headers = listOf("Sl.", "Name of Family Member", "Relation", "Sex", "Age", "Education", "Act. Code*", "Income/Mo (Rs.)")
        for (i in cols.indices) {
            c.drawRect(xx, tableTop, xx + cols[i], tableTop + headH + 10 * rowHeight, thin)
            centered(c, headers[i], xx + cols[i] / 2f, tableTop + 13f, true, 6.4f)
            xx += cols[i]
        }
        c.drawLine(x, tableTop + headH, x + w, tableTop + headH, thin)
        for (i in 1..10) {
            val y = tableTop + headH + i * rowHeight
            c.drawLine(x, y, x + w, y, thin)
            var cx = x
            val vals = listOf(
                i.toString(), v(f, "member_${i}_name"), v(f, "member_${i}_relation"),
                v(f, "member_${i}_sex"), v(f, "member_${i}_age"), v(f, "member_${i}_education"),
                v(f, "member_${i}_activity"), v(f, "member_${i}_income")
            )
            vals.forEachIndexed { j, value ->
                fitText(c, value, cx + 3f, y - 3.7f, cols[j] - 5f, 6.4f, false)
                cx += cols[j]
            }
        }
        fitText(c, "*Activity Codes: 1=Fishing  2=Fish Culture  3=Fish Marketing  4=Cultivation  5=Agri/Casual Labour  6=Net Making/Repair", x + 2f, 383f, w - 4f, 6.1f, true)
        fitText(c, "7=Handicraft/Cottage  8=Domestic Affairs  9=Student/Unemployed  10=Other", x + 2f, 391f, w - 4f, 6.1f, true)

        section(c, 414f, "SECTION C: INVOLVEMENT OF WOMEN IN FISHERIES & HOUSEHOLD LIVELIHOOD", 121f)
        text(c, "14. Adult Women in HH: ${v(f, "adult_women")}   |   Women in Income-Generating Work: ${v(f, "women_income_work")}   |   SHG Member: ${v(f, "shg_member")}", x + 5f, 446f, 6.6f, true)
        val activities = listOf(
            "Fishing (Capture)", "Net Making", "Agriculture / Cultivation",
            "Fish Culture / Aquaculture", "Net Repairing", "Livestock / Poultry",
            "Fish Marketing / Vending", "Fish Drying / Processing", "Handicraft / Cottage Work",
            "Wage / Casual Labour", "Domestic Affairs Only", "Others: ${v(f, "women_activity_other")}"
        )
        activities.forEachIndexed { i, item ->
            val row = i / 3
            val col = i % 3
            val key = "women_activities"
            val selected = f[key].orEmpty().split('|').contains(item.substringBefore(":").trim())
            checkText(c, x + 6f + col * 169f, 462f + row * 12f, item, selected, 6.3f, 160f)
        }
        text(c, "15. Avg. Daily Hours: ${v(f, "women_daily_hours")} hrs   |   Monthly Income: Rs. ${v(f, "women_monthly_income")}   |   Decision Role: ${v(f, "decision_role")}", x + 5f, 518f, 6.6f, true)

        section(c, 543f, "SECTION D: CRAFT (BOATS) OWNED / USED", 122f)
        val boatHeaders = listOf("Craft / Boat Type", "Owned (No.)", "Hired / Shared", "Length (ft)", "Motorized?")
        val boatWidths = floatArrayOf(220f, 70f, 83f, 68f, 70f)
        var bx = x
        boatHeaders.forEachIndexed { i, label ->
            c.drawRect(bx, 560f, bx + boatWidths[i], 579f + 4 * 20f, thin)
            centered(c, label, bx + boatWidths[i] / 2f, 572f, true, 6.5f)
            bx += boatWidths[i]
        }
        val boats = listOf("Donga / Dinghy (Traditional)", "Kistri / Plank-built Boat", "Motorized Boat / Trawler", v(f, "boat_4_type_other").ifBlank { "Other (Specify)" })
        boats.forEachIndexed { index, name ->
            val y = 579f + (index + 1) * 20f
            c.drawLine(x, y, x + w, y, thin)
            val values = listOf(name, v(f, "boat_${index + 1}_owned"), v(f, "boat_${index + 1}_hired"), v(f, "boat_${index + 1}_length"), v(f, "boat_${index + 1}_motorized"))
            var cx = x
            values.forEachIndexed { j, value ->
                fitText(c, value, cx + 4f, y - 6f, boatWidths[j] - 8f, 6.6f, false)
                cx += boatWidths[j]
            }
        }
    }

    private fun drawPageTwo(c: Canvas, f: Map<String, String>, respondentPath: String, investigatorPath: String) {
        section(c, 34f, "SECTION D (CONTD.): FISHING GEAR (NETS) OWNED / USED", 128f)
        val x = PdfTemplate.CONTENT_LEFT
        val w = PdfTemplate.CONTENT_WIDTH
        val gearWidths = floatArrayOf(145f, 54f, 55f, 83f, 174f)
        val gearHeaders = listOf("Gear / Net Type", "Used?", "No.", "Mesh / Size", "Main Target Species (List all)")
        var gx = x
        gearHeaders.forEachIndexed { i, label ->
            c.drawRect(gx, 50f, gx + gearWidths[i], 71f + 6 * 15f, thin)
            centered(c, label, gx + gearWidths[i] / 2f, 63f, true, 6.3f)
            gx += gearWidths[i]
        }
        val gearNames = listOf("Drag Net (Ber Jal)", "Gill Net (Phas Jal)", "Cast Net (Khepla Jal)", "Hook & Line (Borshi)", "Scoop / Lift Net", "Traps / Others: ${v(f, "gear_6_other")}")
        gearNames.forEachIndexed { i, name ->
            val y = 71f + (i + 1) * 15f
            c.drawLine(x, y, x + w, y, thin)
            val vals = listOf(name, v(f, "gear_${i + 1}_used"), v(f, "gear_${i + 1}_number"), v(f, "gear_${i + 1}_mesh"), v(f, "gear_${i + 1}_species"))
            var cx = x
            vals.forEachIndexed { j, value ->
                fitText(c, value, cx + 3f, y - 4.4f, gearWidths[j] - 6f, 6.1f, false)
                cx += gearWidths[j]
            }
        }

        section(c, 169f, "SECTION E: FISHING OPERATIONS, PRODUCTION & MARKETING", 119f)
        text(c, "16. Fishing Type: ${v(f, "fishing_type")}", x + 5f, 198f, 6.8f, true)
        text(c, "17. Distance (K.M.): ${v(f, "distance_km")}   |   ${v(f, "river_direction")}", x + 5f, 214f, 6.8f, true)
        text(c, "18. Effort & Catch: Months/Yr: ${v(f, "months_per_year")}   |   Days/Mo: ${v(f, "days_per_month")}   |   Avg. Catch: ${v(f, "average_catch")} kg/day", x + 5f, 230f, 6.8f, true)
        text(c, "Self-Use: ${v(f, "self_use_percent")}%   |   Avg. Price: Rs. ${v(f, "average_price")}/kg", x + 5f, 244f, 6.8f, true)
        fitText(c, "19. Major Fish Species Caught: ${v(f, "major_species").replace("|", ", ")}   Others: ${v(f, "species_other")}", x + 5f, 258f, w - 10f, 6.5f, true)
        fitText(c, "20. Marketing Channel: ${v(f, "marketing_channel")}", x + 5f, 274f, w - 10f, 6.8f, true)

        section(c, 300f, "SECTION F: ANNUAL INCOME, EXPENDITURE & CREDIT ACCESS", 105f)
        fitText(c, "21. Annual Family Income (Rs.): ${v(f, "annual_income")}", x + 5f, 329f, w - 10f, 6.8f, true)
        fitText(c, "22. Income Share (%): Fishing: ${v(f, "income_fishing_percent")}  |  Other: ${v(f, "income_other_percent")} (${v(f, "income_other_source")})  |  Bank A/c: ${v(f, "bank_account")}  |  KCC/ID: ${v(f, "kcc_id")}", x + 5f, 345f, w - 10f, 6.4f, true)
        fitText(c, "23. Monthly Expenditure (Rs.): Food: ${v(f, "expense_food")}  Education: ${v(f, "expense_education")}  Health: ${v(f, "expense_health")}  Gear/Boat Maint.: ${v(f, "expense_gear")}", x + 5f, 361f, w - 10f, 6.4f, true)
        fitText(c, "24. Loan / Credit: Debt? ${v(f, "has_debt")} (Amt: Rs. ${v(f, "debt_amount")})  |  Source: ${v(f, "loan_sources").replace("|", ", ")}", x + 5f, 378f, w - 10f, 6.4f, true)

        section(c, 418f, "SECTION G: HOUSING, BASIC AMENITIES & GOVERNMENT SCHEMES", 77f)
        fitText(c, "25. House: ${v(f, "house_type")}  |  ${v(f, "house_ownership")}     26. Water: ${v(f, "water_source")}  |  Elec: ${v(f, "electricity")}  |  Toilet: ${v(f, "toilet")}", x + 5f, 448f, w - 10f, 6.5f, true)
        fitText(c, "27. Schemes: ${v(f, "schemes").replace("|", ", ")}  |  Coop: ${v(f, "cooperative_member")}  |  Training: ${v(f, "training_received")}", x + 5f, 466f, w - 10f, 6.5f, true)

        section(c, 508f, "SECTION H: MAJOR PROBLEMS FACED, SUGGESTIONS & SIGN-OFF", 167f)
        val problems = listOf(
            "Declining fish catch / water pollution", "Lack of ice / cold storage / landing facility",
            "Low fish price / middlemen exploitation", "High cost of boats, nets, repair & fuel",
            "Lack of institutional credit / high interest", "Fishing ban / off-season unemployment",
            "Natural disasters (flood / cyclone / erosion)", "Lack of govt. training / extension support"
        )
        problems.forEachIndexed { i, problem ->
            val row = i / 2
            val col = i % 2
            val selected = f["problems"].orEmpty().split('|').contains(problem)
            checkText(c, x + 6f + col * 253f, 537f + row * 12f, problem, selected, 6.15f, 248f)
        }
        fitText(c, "28. Other Problems / Suggestions: ${v(f, "other_problems")}", x + 5f, 592f, w - 10f, 6.4f, true)

        val sigTop = PdfTemplate.SIGNATURE_BOX_TOP
        val sigBottom = PdfTemplate.SIGNATURE_BOX_BOTTOM
        val mid = x + w / 2f
        c.drawRect(x, sigTop, x + w, sigBottom, border)
        c.drawLine(mid, sigTop, mid, sigBottom, thin)
        text(c, "Respondent Signature / Thumb Impression:", x + 5f, sigTop + 12f, 6.6f, true)
        text(c, "Investigator Signature & Date: ${v(f, "investigator_date")}", mid + 5f, sigTop + 12f, 6.6f, true)
        drawSignature(c, respondentPath, RectF(
            PdfTemplate.RESPONDENT_SIGNATURE_X,
            PdfTemplate.RESPONDENT_SIGNATURE_Y,
            PdfTemplate.RESPONDENT_SIGNATURE_X + PdfTemplate.RESPONDENT_SIGNATURE_WIDTH,
            PdfTemplate.RESPONDENT_SIGNATURE_Y + PdfTemplate.RESPONDENT_SIGNATURE_HEIGHT
        ))
        drawSignature(c, investigatorPath, RectF(
            PdfTemplate.INVESTIGATOR_SIGNATURE_X,
            PdfTemplate.INVESTIGATOR_SIGNATURE_Y,
            PdfTemplate.INVESTIGATOR_SIGNATURE_X + PdfTemplate.INVESTIGATOR_SIGNATURE_WIDTH,
            PdfTemplate.INVESTIGATOR_SIGNATURE_Y + PdfTemplate.INVESTIGATOR_SIGNATURE_HEIGHT
        ))
    }

    private fun section(c: Canvas, top: Float, title: String, height: Float) {
        val x = PdfTemplate.CONTENT_LEFT
        val right = x + PdfTemplate.CONTENT_WIDTH
        c.drawRect(x, top, right, top + height, border)
        c.drawRect(x, top, right, top + 16f, thin)
        text(c, title, x + 4f, top + 11.2f, 7.1f, true)
    }

    private fun drawSignature(c: Canvas, path: String, area: RectF) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.exists()) return
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
        try {
            val ratio = min(area.width() / bitmap.width.toFloat(), area.height() / bitmap.height.toFloat())
            val width = bitmap.width * ratio
            val height = bitmap.height * ratio
            val target = RectF(area.centerX() - width / 2f, area.centerY() - height / 2f, area.centerX() + width / 2f, area.centerY() + height / 2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { isFilterBitmap = true }
            c.drawBitmap(bitmap, null, target, p)
        } finally {
            bitmap.recycle()
        }
    }

    private fun checkText(c: Canvas, x: Float, y: Float, label: String, checked: Boolean, size: Float, maxWidth: Float) {
        val box = 6f
        c.drawRect(x, y - 6f, x + box, y, thin)
        if (checked) {
            c.drawLine(x + 1f, y - 3f, x + 2.5f, y - 1f, border)
            c.drawLine(x + 2.5f, y - 1f, x + 5.5f, y - 5.5f, border)
        }
        fitText(c, label, x + 9f, y - 0.5f, maxWidth - 10f, size, false)
    }

    private fun choice(f: Map<String, String>, key: String, options: List<String>): String {
        val selected = v(f, key)
        return options.joinToString(" ") { "${if (it == selected) "[X]" else "[ ]"} $it" }
    }

    private fun centered(c: Canvas, value: String, centerX: Float, baseline: Float, isBold: Boolean, size: Float = 7.2f) {
        val p = if (isBold) bold else normal
        p.textSize = size
        c.drawText(value, centerX - p.measureText(value) / 2f, baseline, p)
    }

    private fun text(c: Canvas, value: String, x: Float, baseline: Float, size: Float = 7.2f, isBold: Boolean = false) {
        val p = if (isBold) bold else normal
        p.textSize = size
        c.drawText(value, x, baseline, p)
    }

    private fun fitText(c: Canvas, value: String, x: Float, baseline: Float, maxWidth: Float, size: Float, isBold: Boolean) {
        val p = if (isBold) bold else normal
        p.textSize = size
        var output = value.replace('\n', ' ').trim()
        if (output.isEmpty()) return
        if (p.measureText(output) > maxWidth) {
            while (output.isNotEmpty() && p.measureText("$output…") > maxWidth) output = output.dropLast(1)
            output += "…"
        }
        c.drawText(output, x, baseline, p)
    }

    private fun v(fields: Map<String, String>, key: String, fallback: String = ""): String = fields[key]?.trim().orEmpty().ifBlank { fallback }
}
