package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClinicProfile
import com.example.util.RxPrintHelper

data class ClinicalDietPreset(
    val condition: String,
    val keywords: List<String>,
    val foodsToEat: String,
    val foodsToAvoid: String,
    val lifestyleAdvice: String,
)

val expandedDietPresets = listOf(
    ClinicalDietPreset(
        condition = "Fever, Viral & Typhoid (बुखार / कमजोरी)",
        keywords = listOf("fever", "bukhar", "viral", "typhoid", "dengue", "pyrexia", "body ache", "weakness"),
        foodsToEat = "Tender coconut water, light moong dal khichdi, boiled water, papaya, pomegranate, daliya, boiled eggs, ORS solution.",
        foodsToAvoid = "Oily/deep-fried foods, heavy restaurant food, spicy gravies, chilled drinks, unpasteurized dairy, raw street food.",
        lifestyleAdvice = "Complete bed rest, drink 3-4 liters of boiled water, sponge with lukewarm water if temperature exceeds 101°F.",
    ),
    ClinicalDietPreset(
        condition = "Acidity, Gas & Gastritis (गैस / एसिडिटी)",
        keywords = listOf("acidity", "gas", "gerd", "gastritis", "heartburn", "ulcer", "stomach pain", "burning", "indigestion"),
        foodsToEat = "Cold milk, coconut water, oatmeal, banana, light curd/chaas, boiled bottle gourd (lauki), boiled apples.",
        foodsToAvoid = "Spicy curries, oily snacks, pickles, red chili, citrus juices, tea, coffee, carbonated sodas, late-night dinners.",
        lifestyleAdvice = "Eat small frequent meals (every 3-4 hrs), don't lie down for 2 hrs after eating, elevate headrest while sleeping.",
    ),
    ClinicalDietPreset(
        condition = "Loose Motion & Diarrhea (दस्त / उल्टी)",
        keywords = listOf("diarrhea", "loose motion", "dast", "vomiting", "vomit", "food poison", "gastroenteritis", "stomach infection"),
        foodsToEat = "ORS liquid (frequent sips), boiled rice with curd, banana, boiled potatoes, light moong dal soup, tender coconut water.",
        foodsToAvoid = "Milk, ghee, butter, spicy curries, raw green salads, oily foods, market sweets, carbonated drinks.",
        lifestyleAdvice = "Sip ORS after every loose stool to prevent dehydration, wash hands thoroughly with soap before meals.",
    ),
    ClinicalDietPreset(
        condition = "Diabetes & High Blood Sugar (मधुमेह / शुगर)",
        keywords = listOf("diabetes", "sugar", "diabetic", "hyperglycemia", "glucose", "hba1c"),
        foodsToEat = "Bitter gourd (karela), green leafy vegetables, oats, sprouts, methi seeds, whole wheat roti, cucumber salads, almonds.",
        foodsToAvoid = "White sugar, sweets, jaggery, honey, packaged fruit juices, soft drinks, refined flour (maida), potatoes, white bread.",
        lifestyleAdvice = "30-45 minutes brisk walking daily, maintain fixed meal timings, regular fasting and post-meal sugar monitoring.",
    ),
    ClinicalDietPreset(
        condition = "High BP & Cardiac Care (हाई ब्लड प्रेशर)",
        keywords = listOf("hypertension", "bp", "blood pressure", "cardiac", "heart", "chest pain", "cholesterol"),
        foodsToEat = "Fresh green vegetables, fruits (banana, apple), garlic, flaxseeds, oats, lemon water, skimmed milk, steamed foods.",
        foodsToAvoid = "Added table salt, pickles (achar), papad, namkeen, salted nuts, processed meats, excessive tea/coffee.",
        lifestyleAdvice = "Strict low-sodium diet (<5g salt/day), daily yoga or 30 min walk, practice deep breathing for stress reduction.",
    ),
    ClinicalDietPreset(
        condition = "Uric Acid & Gout (यूरिक एसिड / जोड़ों का दर्द)",
        keywords = listOf("uric", "gout", "joint pain", "swelling", "arthritis", "gathiya"),
        foodsToEat = "Apples, cherries, cucumber, citrus fruits, barley water, adequate water (3-4L), fresh curd, green vegetables.",
        foodsToAvoid = "Red meat, organ meat, excessive lentils/rajma/chana, cauliflower, mushrooms, alcohol/beer, sugary drinks.",
        lifestyleAdvice = "Drink 3-4 liters of water daily to flush uric acid crystals, maintain healthy body weight, avoid sudden starvation.",
    ),
    ClinicalDietPreset(
        condition = "Cough, Cold & Sore Throat (खांसी / जुकाम)",
        keywords = listOf("cough", "cold", "throat", "urti", "pharyngitis", "tonsillitis", "bronchitis", "sneeze", "khasi"),
        foodsToEat = "Warm water, ginger-tulsi tea, light warm soups, turmeric milk (haldi doodh) at night, honey with ginger juice.",
        foodsToAvoid = "Ice cream, chilled water, refrigerated curd/fruits, deep-fried snacks, spicy foods, cold drinks.",
        lifestyleAdvice = "Steam inhalation 2 times daily, warm salt-water gargles 3 times daily, protect chest and throat from cold air.",
    ),
    ClinicalDietPreset(
        condition = "Jaundice & Liver Health (फैटी लिवर / पीलिया)",
        keywords = listOf("jaundice", "liver", "fatty liver", "hepatitis", "sgpt", "bilirubin"),
        foodsToEat = "Sugarcane juice, glucose water, boiled vegetables, light daliya, fresh curd, papaya, green tea, boiled apples.",
        foodsToAvoid = "Oils, ghee, butter, spicy curries, fried snacks, fast food, heavy non-veg meals, alcohol.",
        lifestyleAdvice = "Complete physical rest, avoid unprescribed painkiller tablets, drink clean boiled water.",
    ),
    ClinicalDietPreset(
        condition = "Constipation & Piles (कब्ज / बवासीर)",
        keywords = listOf("constipation", "piles", "fissure", "kabz", "hemorrhoids", "hard stool"),
        foodsToEat = "High fiber foods (papaya, green salads, oats, prunes, figs), Isabgol husk with warm water at bedtime, 3-4L water.",
        foodsToAvoid = "Refined flour (maida), bakery biscuits/bread, excessive red meat, fast food, strong tea/coffee, spicy food.",
        lifestyleAdvice = "Brisk walking 30 mins daily, avoid sitting on toilet seat for long periods, never suppress natural urges.",
    ),
    ClinicalDietPreset(
        condition = "Kidney Stones & UTI (गुर्दे की पथरी / पेशाब में जलन)",
        keywords = listOf("stone", "pathri", "calculus", "uti", "burning urination", "flank pain", "renal", "kidney"),
        foodsToEat = "Tender coconut water, barley water, lemon water, watermelon, cucumber, 3.5 to 4 liters boiled water daily.",
        foodsToAvoid = "Spinach (palak), tomatoes with seeds, chocolate, red meat, nuts, high sodium papad/pickles, dark sodas.",
        lifestyleAdvice = "Maintain continuous hydration (pass clear urine), never hold urine for long periods, daily light walks.",
    ),
    ClinicalDietPreset(
        condition = "Asthma & Allergy (दमा / श्वास एलर्जी)",
        keywords = listOf("asthma", "allergy", "wheezing", "breathlessness", "dyspnea", "saans", "allergic rhinitis"),
        foodsToEat = "Warm herbal teas (tulsi, ginger, mulethi), warm soups, garlic, apples, turmeric milk, boiled water.",
        foodsToAvoid = "Ice-cold drinks, ice creams, cold refrigerated foods, fermented foods, artificial food colorings, sour curds at night.",
        lifestyleAdvice = "Wear mask in dusty/polluted environments, use warm water gargles, avoid sudden exposure to cold air.",
    ),
    ClinicalDietPreset(
        condition = "Skin Allergy & Fungal Infection (त्वचा रोग / खुजली)",
        keywords = listOf("rash", "fungal", "itching", "khujli", "eczema", "scabies", "urticaria", "dermatitis"),
        foodsToEat = "Neem water, cucumber, bitter gourd (karela), bottle gourd (lauki), coconut water, light mung dal, lots of water.",
        foodsToAvoid = "Fermented foods (dosa/idli), sour curd/pickles, brinjals (baingan), seafood, spicy/deep-fried items, jaggery.",
        lifestyleAdvice = "Wear loose breathable cotton clothes, keep skin dry, take bath with antiseptic soap, wash clothes in hot water.",
    ),
)

fun findBestDietPreset(diagnosis: String, complaints: String): Int {
    val query = "$diagnosis $complaints".lowercase()
    if (query.isBlank()) return 0
    expandedDietPresets.forEachIndexed { index, preset ->
        for (kw in preset.keywords) {
            if (query.contains(kw)) {
                return index
            }
        }
    }
    return 0
}

@Composable
fun PatientDietChartDialog(
    isOpen: Boolean,
    clinicProfile: ClinicProfile,
    patientName: String,
    diagnosis: String = "",
    complaintsText: String = "",
    onDismiss: () -> Unit,
    onPrintError: (String) -> Unit,
) {
    if (!isOpen) return

    val context = LocalContext.current
    val detectedIndex = remember(diagnosis, complaintsText) {
        findBestDietPreset(diagnosis, complaintsText)
    }

    var selectedConditionIndex by remember(detectedIndex) { mutableStateOf(detectedIndex) }
    val currentPreset = expandedDietPresets[selectedConditionIndex]

    var targetPatientName by remember { mutableStateOf(patientName.ifBlank { "Patient" }) }
    var foodsToEat by remember(selectedConditionIndex) { mutableStateOf(currentPreset.foodsToEat) }
    var foodsToAvoid by remember(selectedConditionIndex) { mutableStateOf(currentPreset.foodsToAvoid) }
    var lifestyleAdvice by remember(selectedConditionIndex) { mutableStateOf(currentPreset.lifestyleAdvice) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Auto Diet & Lifestyle Plan", style = MaterialTheme.typography.titleMedium)
                    if (diagnosis.isNotBlank() || complaintsText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(12.dp))
                            Text(
                                text = "Auto-matched for: ${(diagnosis.ifBlank { complaintsText }).take(30)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD97706),
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = targetPatientName,
                    onValueChange = { targetPatientName = it },
                    label = { Text("Patient Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Medical Condition Preset (Problem ke anusaar):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    expandedDietPresets.forEachIndexed { idx, preset ->
                        FilterChip(
                            selected = selectedConditionIndex == idx,
                            onClick = { selectedConditionIndex = idx },
                            label = { Text(preset.condition, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Surface(
                    color = Color(0xFFF0FDF4),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "🟢 Foods to Eat (क्या खाएं / अनुशंसित आहार):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF166534),
                        )
                        OutlinedTextField(
                            value = foodsToEat,
                            onValueChange = { foodsToEat = it },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Surface(
                    color = Color(0xFFFEF2F2),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "🔴 Foods to Avoid (क्या न खाएं / सख्त परहेज):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF991B1B),
                        )
                        OutlinedTextField(
                            value = foodsToAvoid,
                            onValueChange = { foodsToAvoid = it },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "🏃 Lifestyle Habits & Routine (दिनचर्या एवं व्यायाम):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E40AF),
                        )
                        OutlinedTextField(
                            value = lifestyleAdvice,
                            onValueChange = { lifestyleAdvice = it },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        onDismiss()
                        RxPrintHelper.printDietChart(
                            context = context,
                            clinic = clinicProfile,
                            patientName = targetPatientName,
                            condition = currentPreset.condition,
                            foodsToEat = foodsToEat,
                            foodsToAvoid = foodsToAvoid,
                            lifestyleAdvice = lifestyleAdvice,
                            onError = onPrintError,
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Print A4")
                }
                Button(
                    onClick = {
                        onDismiss()
                        RxPrintHelper.shareDietChartOnWhatsApp(
                            context = context,
                            clinic = clinicProfile,
                            patientName = targetPatientName,
                            condition = currentPreset.condition,
                            foodsToEat = foodsToEat,
                            foodsToAvoid = foodsToAvoid,
                            lifestyleAdvice = lifestyleAdvice,
                            onError = onPrintError,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("WhatsApp")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
