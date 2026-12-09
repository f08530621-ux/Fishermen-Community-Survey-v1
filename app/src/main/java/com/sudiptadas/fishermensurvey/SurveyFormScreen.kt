package com.sudiptadas.fishermensurvey

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val activityCodes = listOf(
    "1 - Fishing", "2 - Fish Culture", "3 - Fish Marketing", "4 - Cultivation",
    "5 - Agri/Casual Labour", "6 - Net Making/Repair", "7 - Handicraft/Cottage",
    "8 - Domestic Affairs", "9 - Student/Unemployed", "10 - Other"
)

@Composable
fun SurveyFormScreen(
    fields: MutableMap<String, String>,
    respondentSignatureReady: Boolean,
    investigatorSignatureReady: Boolean,
    onCaptureRespondent: () -> Unit,
    onCaptureInvestigator: () -> Unit,
    onGeneratePreview: () -> Unit,
    validationMessage: String?,
    isGenerating: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("QUESTIONNAIRE · OFFLINE", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text("Socio-economic survey", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Complete the original schedule section by section. Fields not applicable to the respondent may remain blank.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
                Text("Required for PDF: respondent name · survey date · both signatures", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("Tap a section to expand it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        SectionCard("Schedule details") {
            TextEntry(fields, "schedule_no", "Schedule No.", Modifier.fillMaxWidth(0.48f))
            TextEntry(fields, "survey_date", "Date (DD/MM/YYYY)", Modifier.fillMaxWidth(0.48f))
            TextEntry(fields, "interviewer", "Interviewer", Modifier.fillMaxWidth())
        }

        SectionCard("SECTION A · LOCATION & RESPONDENT DEMOGRAPHIC PROFILE") {
            PairInputs(fields, "district", "District", "block", "Block")
            PairInputs(fields, "gram_panchayat", "Gram Panchayat", "village", "Village / Mouza")
            PairInputs(fields, "respondent_name", "Respondent Name *", "mobile", "Mobile No.")
            ChoiceField(fields, "household_head", "Head of Household", listOf("Yes", "No"))
            TextEntry(fields, "head_relation", "Relation (if No)")
            ChoiceField(fields, "gender", "Gender", listOf("Male", "Female"))
            PairInputs(fields, "age_years", "Age (years)", "age_group", "Age Group", optionsSecond = listOf("Below 30", "30–40", "40–50", "50–60", "Above 60"))
            ChoiceField(fields, "religion", "Religion", listOf("Hindu", "Muslim", "Christian", "Others"))
            TextEntry(fields, "religion_other", "Religion (specify if Others)")
            ChoiceField(fields, "caste", "Caste / Category", listOf("General", "O.B.C.", "S.C.", "S.T."))
            ChoiceField(fields, "marital_status", "Marital Status", listOf("Married", "Unmarried", "Widowed"))
            ChoiceField(fields, "education", "Education", listOf("Illiterate", "Primary (1–4)", "Upper Pri. (5–8)", "Secondary (9–10)", "H.S. (11–12)", "College/Degree"))
            ChoiceField(fields, "family_type", "Family Type", listOf("Nuclear", "Joint"))
            PairInputs(fields, "family_total", "Total family members", "family_male", "Male members")
            PairInputs(fields, "family_female", "Female members", "family_size_group", "Family size group", optionsSecond = listOf("<3", "3–4", "4–5", "5–6", "6–7", ">7"))
        }

        SectionCard("SECTION B · HOUSEHOLD MEMBERS DETAILS (Include Respondent)") {
            Text("Enter up to 10 members, including the respondent. Activity codes are listed below the table in the source questionnaire.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (1..10).forEach { index -> MemberEntryCard(fields, index) }
            Text("Activity codes: 1 Fishing · 2 Fish Culture · 3 Fish Marketing · 4 Cultivation · 5 Agri/Casual Labour · 6 Net Making/Repair · 7 Handicraft/Cottage · 8 Domestic Affairs · 9 Student/Unemployed · 10 Other", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard("SECTION C · INVOLVEMENT OF WOMEN IN FISHERIES & HOUSEHOLD LIVELIHOOD") {
            PairInputs(fields, "adult_women", "Adult women in HH", "women_income_work", "Women in income-generating work")
            ChoiceField(fields, "shg_member", "SHG Member", listOf("Yes", "No"))
            MultiChoiceField(fields, "women_activities", "Women’s activities", listOf(
                "Fishing (Capture)", "Net Making", "Agriculture / Cultivation", "Fish Culture / Aquaculture",
                "Net Repairing", "Livestock / Poultry", "Fish Marketing / Vending", "Fish Drying / Processing",
                "Handicraft / Cottage Work", "Wage / Casual Labour", "Domestic Affairs Only", "Others"
            ))
            TextEntry(fields, "women_activity_other", "Other activity (specify)")
            PairInputs(fields, "women_daily_hours", "Average daily hours", "women_monthly_income", "Monthly income (Rs.)")
            ChoiceField(fields, "decision_role", "Decision role", listOf("Major", "Joint", "Minor"))
        }

        SectionCard("SECTION D · CRAFT (BOATS) OWNED / USED") {
            Text("Record owned quantity, hired/shared use, length and motorization for each craft type.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val boats = listOf("Donga / Dinghy (Traditional)", "Kistri / Plank-built Boat", "Motorized Boat / Trawler", "Other")
            boats.forEachIndexed { index, type ->
                Text("${index + 1}. $type", fontWeight = FontWeight.SemiBold)
                if (index == 3) TextEntry(fields, "boat_4_type_other", "Other craft type")
                PairInputs(fields, "boat_${index + 1}_owned", "Owned (No.)", "boat_${index + 1}_hired", "Hired / Shared")
                PairInputs(fields, "boat_${index + 1}_length", "Length (ft)", "boat_${index + 1}_motorized", "Motorized", optionsSecond = listOf("Yes", "No"))
            }
        }

        SectionCard("SECTION D (CONTINUED) · FISHING GEAR (NETS) OWNED / USED") {
            val gears = listOf("Drag Net (Ber Jal)", "Gill Net (Phas Jal)", "Cast Net (Khepla Jal)", "Hook & Line (Borshi)", "Scoop / Lift Net", "Traps / Others")
            gears.forEachIndexed { index, name ->
                Text("${index + 1}. $name", fontWeight = FontWeight.SemiBold)
                ChoiceField(fields, "gear_${index + 1}_used", "Used?", listOf("Yes", "No"))
                PairInputs(fields, "gear_${index + 1}_number", "Number", "gear_${index + 1}_mesh", "Mesh / Size")
                TextEntry(fields, "gear_${index + 1}_species", "Main target species (list all)")
            }
            TextEntry(fields, "gear_6_other", "Other gear / trap (specify)")
        }

        SectionCard("SECTION E · FISHING OPERATIONS, PRODUCTION & MARKETING") {
            ChoiceField(fields, "fishing_type", "Fishing type", listOf("Inland (River/Beel/Pond)", "Estuarine", "Marine/Coastal", "Aquaculture"))
            ChoiceField(fields, "distance_km", "Distance (K.M.)", listOf("0–5", "5–10", "10–15", "15–20", "20–25", "25–30", ">30"))
            ChoiceField(fields, "river_direction", "Direction", listOf("Upstream", "Downstream", "Both"))
            PairInputs(fields, "months_per_year", "Months / year", "days_per_month", "Days / month")
            PairInputs(fields, "average_catch", "Average catch (kg/day)", "self_use_percent", "Self-use (%)")
            TextEntry(fields, "average_price", "Average price (Rs./kg)", keyboardType = KeyboardType.Decimal)
            MultiChoiceField(fields, "major_species", "Major fish species caught", listOf(
                "IMC (Rohu/Catla/Mrigal)", "Hilsa", "Prawn/Shrimp", "Catfish", "Small Indigenous Fish",
                "Marine/Estuarine (Bhetki/Pomfret/Bhola)", "Others (Local Names)"
            ))
            TextEntry(fields, "species_other", "Other fish species (local names)")
            ChoiceField(fields, "marketing_channel", "Marketing channel", listOf("Direct/Self (Local Market)", "Retail Vendor", "Wholesaler/Aratdar", "Cooperative Society"))
        }

        SectionCard("SECTION F · ANNUAL INCOME, EXPENDITURE & CREDIT ACCESS") {
            ChoiceField(fields, "annual_income", "Annual family income (Rs.)", listOf("<30,000", "30k–40k", "40k–50k", "50k–75k", "75k–1,00,000", "Above 1,00,000"))
            PairInputs(fields, "income_fishing_percent", "Fishing income share (%)", "income_other_percent", "Other income share (%)")
            TextEntry(fields, "income_other_source", "Other income source")
            PairInputs(fields, "bank_account", "Bank account", "kcc_id", "KCC / ID", listOf("Yes", "No"), listOf("Yes", "No"))
            TextEntry(fields, "expense_food", "Monthly food expenditure (Rs.)", keyboardType = KeyboardType.Decimal)
            TextEntry(fields, "expense_education", "Monthly education expenditure (Rs.)", keyboardType = KeyboardType.Decimal)
            TextEntry(fields, "expense_health", "Monthly health expenditure (Rs.)", keyboardType = KeyboardType.Decimal)
            TextEntry(fields, "expense_gear", "Monthly gear / boat maintenance (Rs.)", keyboardType = KeyboardType.Decimal)
            ChoiceField(fields, "has_debt", "Debt / credit?", listOf("Yes", "No"))
            TextEntry(fields, "debt_amount", "Loan amount (Rs.)", keyboardType = KeyboardType.Decimal)
            MultiChoiceField(fields, "loan_sources", "Loan source", listOf("Bank/Coop", "SHG", "Mahajan/Aratdar", "Relatives"))
        }

        SectionCard("SECTION G · HOUSING, BASIC AMENITIES & GOVERNMENT SCHEMES") {
            ChoiceField(fields, "house_type", "House type", listOf("Kutcha", "Semi-Pucca", "Pucca"))
            ChoiceField(fields, "house_ownership", "House", listOf("Own", "Rent"))
            ChoiceField(fields, "water_source", "Water source", listOf("Tube Well", "Tap", "Pond"))
            PairInputs(fields, "electricity", "Electricity", "toilet", "Toilet", listOf("Yes", "No"), listOf("Yes", "No"))
            MultiChoiceField(fields, "schemes", "Schemes", listOf("PMMSY", "Matsyajibi Bandhu", "PDS", "Insurance", "None"))
            PairInputs(fields, "cooperative_member", "Cooperative member", "training_received", "Training received", listOf("Yes", "No"), listOf("Yes", "No"))
        }

        SectionCard("SECTION H · MAJOR PROBLEMS FACED, SUGGESTIONS & SIGN-OFF") {
            MultiChoiceField(fields, "problems", "Major problems faced", listOf(
                "Declining fish catch / water pollution", "Lack of ice / cold storage / landing facility",
                "Low fish price / middlemen exploitation", "High cost of boats, nets, repair & fuel",
                "Lack of institutional credit / high interest", "Fishing ban / off-season unemployment",
                "Natural disasters (flood / cyclone / erosion)", "Lack of govt. training / extension support"
            ))
            TextEntry(fields, "other_problems", "Other problems / suggestions", maxLines = 4)
            TextEntry(fields, "investigator_date", "Investigator signature date")
            SignatureStatus("Respondent Signature / Thumb Impression", respondentSignatureReady, onCaptureRespondent)
            SignatureStatus("Investigator Signature", investigatorSignatureReady, onCaptureInvestigator)
        }

        if (validationMessage != null) {
            Surface(color = Color(0xFFFFEAE8), shape = RoundedCornerShape(15.dp)) {
                Text(
                    validationMessage,
                    color = Color(0xFFB42318),
                    modifier = Modifier.padding(13.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(21.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ready to create the document?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("The preview checks the final black-and-white, two-page PDF before you save it.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = onGeneratePreview,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(15.dp)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(9.dp))
                        Text("Preparing PDF…")
                    } else {
                        Text("Preview two-page PDF", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowForward, contentDescription = null)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    var expanded by remember(title) {
        mutableStateOf(title == "Schedule details")
    }
    val sectionCode = if (title.startsWith("SECTION ")) title.substringAfter("SECTION ").substringBefore(" ·") else "START"
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(11.dp)) {
                    Text(
                        sectionCode,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, lineHeight = 19.sp)
                    Text(
                        if (expanded) "Tap to collapse" else "Tap to enter details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse section" else "Expand section",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    content()
                }
            }
        }
    }
}

@Composable
private fun MemberEntryCard(fields: MutableMap<String, String>, index: Int) {
    var expanded by remember(index) { mutableStateOf(index == 1) }
    val memberName = fields["member_${index}_name"].orEmpty().trim()
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFD)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Member $index", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text(
                        memberName.ifBlank { "Household member · optional" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse member" else "Expand member",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextEntry(fields, "member_${index}_name", "Name of family member")
                    PairInputs(fields, "member_${index}_relation", "Relation", "member_${index}_sex", "Sex", optionsSecond = listOf("Male", "Female"))
                    PairInputs(fields, "member_${index}_age", "Age", "member_${index}_education", "Education")
                    TextEntry(fields, "member_${index}_activity", "Activity code (1–10)", keyboardType = KeyboardType.Number)
                    TextEntry(fields, "member_${index}_income", "Monthly income (Rs.)", keyboardType = KeyboardType.Number)
                }
            }
        }
    }
}

@Composable
private fun PairInputs(
    fields: MutableMap<String, String>,
    firstKey: String,
    firstLabel: String,
    secondKey: String,
    secondLabel: String,
    optionsFirst: List<String>? = null,
    optionsSecond: List<String>? = null
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        if (optionsFirst == null) TextEntry(fields, firstKey, firstLabel, Modifier.weight(1f))
        else ChoiceField(fields, firstKey, firstLabel, optionsFirst, Modifier.weight(1f))
        if (optionsSecond == null) TextEntry(fields, secondKey, secondLabel, Modifier.weight(1f))
        else ChoiceField(fields, secondKey, secondLabel, optionsSecond, Modifier.weight(1f))
    }
}

@Composable
private fun TextEntry(
    fields: MutableMap<String, String>,
    key: String,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    maxLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = fields[key].orEmpty(),
        onValueChange = { fields[key] = it },
        label = { Text(label) },
        modifier = modifier,
        singleLine = maxLines == 1,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceField(
    fields: MutableMap<String, String>,
    key: String,
    label: String,
    options: List<String>,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = fields[key] == option,
                    onClick = { fields[key] = if (fields[key] == option) "" else option },
                    label = { Text(option, fontSize = 12.sp) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiChoiceField(fields: MutableMap<String, String>, key: String, label: String, options: List<String>) {
    val selected = fields[key].orEmpty().split('|').filter { it.isNotBlank() }.toMutableSet()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = option in selected,
                    onClick = {
                        if (option in selected) selected.remove(option) else selected.add(option)
                        fields[key] = selected.joinToString("|")
                    },
                    label = { Text(option, fontSize = 12.sp) }
                )
            }
        }
    }
}

@Composable
private fun SignatureStatus(title: String, captured: Boolean, onCapture: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (captured) Color(0xFFEAF8F0) else MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (captured) Color(0xFFBCE7CC) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (captured) Color(0xFFD1F1DE) else MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    if (captured) Icons.Filled.CheckCircle else Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    tint = if (captured) Color(0xFF16834A) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(21.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (captured) "Captured and processed" else "Required · use a real paper signature",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (captured) Color(0xFF16834A) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onCapture) { Text(if (captured) "Retake" else "Capture") }
        }
    }
}
