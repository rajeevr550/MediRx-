package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClinicProfile
import com.example.util.AdminMasterStore
import com.example.util.RxPrintHelper
import androidx.lifecycle.compose.collectAsStateWithLifecycle

data class ClinicalDietPreset(
    val condition: String,
    val conditionHindi: String,
    val keywords: List<String>,
    val foodsToEat: String,
    val foodsToAvoid: String,
    val lifestyleAdvice: String,
)

val expandedDietPresets = listOf(
    ClinicalDietPreset(
        condition = "बुखार / वायरल (Fever & Typhoid)",
        conditionHindi = "बुखार, वायरल एवं टाइफाइड",
        keywords = listOf("fever", "bukhar", "बुखार", "viral", "typhoid", "dengue", "pyrexia", "body ache", "weakness", "कमजोरी"),
        foodsToEat = "नारियल पानी, हल्की मूंग दाल की खिचड़ी, उबला हुआ पानी, पपीता, अनार, दलिया, उबले अंडे और ओआरएस (ORS) का घोल लें।",
        foodsToAvoid = "तेल-मसालेदार व तला-भुना भोजन, भारी होटल का खाना, ठंडे पेय (कोल्ड ड्रिंक), कच्चा दूध और बाहर का स्ट्रीट फूड बिल्कुल न खाएं।",
        lifestyleAdvice = "पूरा आराम करें, दिन में 3–4 लीटर उबला हुआ पानी पिएं, और बुखार 101°F से अधिक होने पर गुनगुने पानी की पट्टी करें।",
    ),
    ClinicalDietPreset(
        condition = "गैस / एसिडिटी (Acidity & Gas)",
        conditionHindi = "गैस, एसिडिटी एवं पेट में जलन",
        keywords = listOf("acidity", "gas", "गैस", "एसिडिटी", "gerd", "gastritis", "heartburn", "ulcer", "stomach pain", "burning", "indigestion", "पेट दर्द", "जलन"),
        foodsToEat = "ठंडा दूध, नारियल पानी, ओट्स (दलिया), केला, हल्का दही या छाछ, उबली हुई लौकी और उबला सेब लें।",
        foodsToAvoid = "ज्यादा मिर्च-मसाले, तला-भुना नाश्ता, अचार, खट्टे फलों का जूस, अधिक चाय-कॉफी, कोल्ड ड्रिंक और देर रात भारी भोजन से बचें।",
        lifestyleAdvice = "हर 3–4 घंटे में थोड़ा-थोड़ा हल्का भोजन करें, खाना खाने के तुरंत बाद (2 घंटे तक) न लेटें और सोते समय सिर थोड़ा ऊंचा रखें।",
    ),
    ClinicalDietPreset(
        condition = "दस्त / उल्टी (Diarrhea & Vomiting)",
        conditionHindi = "दस्त एवं उल्टी",
        keywords = listOf("diarrhea", "loose motion", "dast", "दस्त", "vomiting", "vomit", "उल्टी", "food poison", "gastroenteritis", "stomach infection"),
        foodsToEat = "बार-बार ओआरएस (ORS) घोल की घूंट लें, दही-चावल, पका केला, उबला आलू, पतली मूंग दाल का पानी और नारियल पानी लें।",
        foodsToAvoid = "दूध, घी, मक्खन, मसालेदार सब्जी, कच्चा सलाद, तली हुई चीज़ें, बाज़ार की मिठाई और कोल्ड ड्रिंक न लें।",
        lifestyleAdvice = "हर पतले दस्त के बाद थोड़ा-थोड़ा ओआरएस पिएं ताकि पानी की कमी न हो, और खाने से पहले हाथ साबुन से अच्छी तरह धोएं।",
    ),
    ClinicalDietPreset(
        condition = "मधुमेह / शुगर (Diabetes)",
        conditionHindi = "मधुमेह (शुगर)",
        keywords = listOf("diabetes", "sugar", "शुगर", "मधुमेह", "diabetic", "hyperglycemia", "glucose", "hba1c"),
        foodsToEat = "करेला, हरी पत्तेदार सब्जियां, ओट्स, अंकुरित अनाज, मेथी दाना, चोकर युक्त आटे की रोटी, खीरा-सलाद और भीगे बादाम लें।",
        foodsToAvoid = "सफेद चीनी, मिठाई, गुड़, शहद, डिब्बाबंद जूस, कोल्ड ड्रिंक, मैदा से बनी चीज़ें, आलू और सफेद ब्रेड से परहेज करें।",
        lifestyleAdvice = "रोज़ाना 30–45 मिनट तेज़ पैदल चलें, तय समय पर भोजन करें और नियमित रूप से खाली पेट व खाने के बाद शुगर की जांच कराएं।",
    ),
    ClinicalDietPreset(
        condition = "हाई बीपी / हृदय (High BP)",
        conditionHindi = "हाई ब्लड प्रेशर एवं हृदय देखभाल",
        keywords = listOf("hypertension", "bp", "बीपी", "blood pressure", "ब्लड प्रेशर", "cardiac", "heart", "chest pain", "cholesterol"),
        foodsToEat = "ताज़ी हरी सब्जियां, फल (केला, सेब), लहसुन, अलसी के बीज, ओट्स, नींबू पानी, बिना मलाई का दूध और कम तेल में बना भोजन लें।",
        foodsToAvoid = "ऊपर से कच्चा नमक, अचार, पापड़, नमकीन, नमकीन मेवे, प्रोसेस्ड भोजन और अधिक चाय या कॉफी से बचें।",
        lifestyleAdvice = "कम नमक वाला आहार लें (दिन में 5 ग्राम से कम नमक), रोज़ाना योग या 30 मिनट टहलें और तनाव कम करने के लिए प्राणायाम करें।",
    ),
    ClinicalDietPreset(
        condition = "यूरिक एसिड / जोड़ दर्द (Uric Acid)",
        conditionHindi = "यूरिक एसिड एवं जोड़ों का दर्द",
        keywords = listOf("uric", "gout", "joint pain", "जोड़ों", "swelling", "arthritis", "gathiya", "गठिया"),
        foodsToEat = "सेब, चेरी, खीरा, नींबू-संतरा जैसे खट्टे फल, जौ का पानी, पर्याप्त पानी (3–4 लीटर), ताज़ा दही और हरी सब्जियां लें।",
        foodsToAvoid = "लाल मांस, अधिक दालें/राजमा/चना, फूलगोभी, मशरूम, शराब/बीयर और ज़्यादा मीठे पेय पदार्थों से परहेज करें।",
        lifestyleAdvice = "यूरिक एसिड को शरीर से बाहर निकालने के लिए रोज़ 3–4 लीटर पानी पिएं, वजन नियंत्रित रखें और लंबे समय तक भूखे न रहें।",
    ),
    ClinicalDietPreset(
        condition = "खांसी / जुकाम (Cough & Cold)",
        conditionHindi = "खांसी, जुकाम एवं गले में खराश",
        keywords = listOf("cough", "खांसी", "cold", "जुकाम", "throat", "गला", "urti", "pharyngitis", "tonsillitis", "bronchitis", "sneeze", "khasi"),
        foodsToEat = "गुनगुना पानी, अदरक-तुलसी की चाय, हल्का गरम सूप, रात को हल्दी वाला दूध और अदरक के रस के साथ शहद लें।",
        foodsToAvoid = "आइसक्रीम, फ्रिज का ठंडा पानी, ठंडा दही या फल, तला-भुना नाश्ता, अधिक मसालेदार खाना और कोल्ड ड्रिंक से बचें।",
        lifestyleAdvice = "दिन में 2 बार भाप (स्टीम) लें, दिन में 3 बार गुनगुने नमक वाले पानी से गरारे करें और छाती व गले को ठंडी हवा से बचाएं।",
    ),
    ClinicalDietPreset(
        condition = "पीलिया / फैटी लिवर (Jaundice & Liver)",
        conditionHindi = "पीलिया एवं फैटी लिवर",
        keywords = listOf("jaundice", "पीलिया", "liver", "fatty liver", "hepatitis", "sgpt", "bilirubin"),
        foodsToEat = "ताज़ा गन्ने का रस, ग्लूकोज़ पानी, उबली हुई सब्जियां, हल्का दलिया, ताज़ा दही, पपीता, ग्रीन टी और उबला सेब लें।",
        foodsToAvoid = "तेल, घी, मक्खन, मसालेदार सब्जी, तली हुई चीज़ें, फास्ट फूड, भारी मांसाहार और शराब बिल्कुल न लें।",
        lifestyleAdvice = "पूरी तरह आराम करें, बिना डॉक्टर की सलाह के दर्द निवारक दवाइयां न खाएं और साफ उबला हुआ पानी पिएं।",
    ),
    ClinicalDietPreset(
        condition = "कब्ज / बवासीर (Constipation & Piles)",
        conditionHindi = "कब्ज एवं बवासीर",
        keywords = listOf("constipation", "कब्ज", "piles", "बवासीर", "fissure", "kabz", "hemorrhoids", "hard stool"),
        foodsToEat = "अधिक फाइबर वाला आहार (पपीता, हरा सलाद, ओट्स, अंजीर), रात को सोने से पहले गुनगुने पानी के साथ इसबगोल की भूसी और 3–4 लीटर पानी लें।",
        foodsToAvoid = "मैदा, बेकरी बिस्कुट/ब्रेड, अधिक लाल मांस, फास्ट फूड, कड़क चाय-कॉफी और तीखा-मसालेदार भोजन न खाएं।",
        lifestyleAdvice = "रोज़ाना 30 मिनट तेज़ टहलें, शौच के दौरान अधिक समय तक न बैठें व ज़ोर न लगाएं, और मल त्याग की इच्छा को कभी न रोकें।",
    ),
    ClinicalDietPreset(
        condition = "पथरी / पेशाब जलन (Kidney Stone & UTI)",
        conditionHindi = "गुर्दे की पथरी एवं पेशाब में जलन",
        keywords = listOf("stone", "pathri", "पथरी", "calculus", "uti", "burning urination", "flank pain", "renal", "kidney"),
        foodsToEat = "नारियल पानी, जौ का पानी, नींबू पानी, तरबूज, खीरा और रोज़ाना 3.5 से 4 लीटर साफ उबला हुआ पानी पिएं।",
        foodsToAvoid = "पालक, बीज वाले टमाटर, चॉकलेट, लाल मांस, अधिक सूखे मेवे, ज़्यादा नमक वाले पापड़-अचार और कोल्ड ड्रिंक से बचें।",
        lifestyleAdvice = "लगातार पर्याप्त पानी पीते रहें (पेशाब साफ आना चाहिए), पेशाब को ज़्यादा देर तक न रोकें और रोज़ हल्की सैर करें।",
    ),
    ClinicalDietPreset(
        condition = "दमा / सांस एलर्जी (Asthma & Allergy)",
        conditionHindi = "दमा एवं श्वास एलर्जी",
        keywords = listOf("asthma", "दमा", "allergy", "wheezing", "breathlessness", "dyspnea", "saans", "सांस", "allergic rhinitis"),
        foodsToEat = "गुनगुनी हर्बल चाय (तुलसी, अदरक, मुलेठी), गरम सूप, लहसुन, सेब, हल्दी वाला दूध और गुनगुना उबला पानी लें।",
        foodsToAvoid = "बर्फ वाले ठंडे पेय, आइसक्रीम, फ्रिज का रखा ठंडा खाना, खमीर वाले भोजन, कृत्रिम रंग वाले खाद्य पदार्थ और रात को खट्टा दही न खाएं।",
        lifestyleAdvice = "धूल और प्रदूषण वाली जगहों पर मास्क पहनें, गुनगुने पानी से गरारे करें और अचानक ठंडी हवा के संपर्क में आने से बचें।",
    ),
    ClinicalDietPreset(
        condition = "त्वचा रोग / खुजली (Skin & Fungal)",
        conditionHindi = "त्वचा रोग, एलर्जी एवं खुजली",
        keywords = listOf("rash", "fungal", "itching", "khujli", "खुजली", "eczema", "scabies", "urticaria", "dermatitis"),
        foodsToEat = "नीम का पानी, खीरा, करेला, लौकी, नारियल पानी, हल्की मूंग दाल और दिन भर भरपूर पानी पिएं।",
        foodsToAvoid = "खमीर वाले भोजन (इडली/डोसा), खट्टा दही व अचार, बैंगन, समुद्री भोजन, अधिक मसालेदार/तली हुई चीज़ें और गुड़ से बचें।",
        lifestyleAdvice = "ढीले और सूती कपड़े पहनें, त्वचा को साफ व सूखा रखें, एंटीसेप्टिक साबुन से नहाएं और कपड़ों को गर्म पानी में धोएं।",
    ),
)

fun findBestDietPreset(diagnosis: String, complaints: String): Int {
    val activeList = AdminMasterStore.dietPresets.value.ifEmpty { expandedDietPresets }
    val query = "$diagnosis $complaints".lowercase()
    if (query.isBlank()) return 0
    activeList.forEachIndexed { index, preset ->
        for (kw in preset.keywords) {
            if (query.contains(kw.lowercase())) {
                return index
            }
        }
    }
    return 0
}

fun findMatchingDietPreset(diagnosis: String, complaints: String = ""): ClinicalDietPreset? {
    val activeList = AdminMasterStore.dietPresets.value.ifEmpty { expandedDietPresets }
    val query = "$diagnosis $complaints".lowercase()
    if (query.isBlank()) return null
    return activeList.firstOrNull { preset ->
        preset.keywords.any { kw -> query.contains(kw.lowercase()) }
    }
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
    val livePresets by AdminMasterStore.dietPresets.collectAsStateWithLifecycle()
    val presetsList = livePresets.ifEmpty { expandedDietPresets }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val detectedIndex = remember(diagnosis, complaintsText, presetsList) {
        findBestDietPreset(diagnosis, complaintsText).coerceIn(0, (presetsList.size - 1).coerceAtLeast(0))
    }

    var selectedConditionIndex by remember(detectedIndex, presetsList.size) { mutableStateOf(detectedIndex) }
    val safeIndex = selectedConditionIndex.coerceIn(0, (presetsList.size - 1).coerceAtLeast(0))
    val currentPreset = presetsList[safeIndex]
    val presetRowState = rememberLazyListState()

    LaunchedEffect(safeIndex) {
        presetRowState.animateScrollToItem(safeIndex)
    }

    var targetPatientName by remember(patientName) { mutableStateOf(patientName.ifBlank { "Patient" }) }
    var foodsToEat by remember(safeIndex, currentPreset) { mutableStateOf(currentPreset.foodsToEat) }
    var foodsToAvoid by remember(safeIndex, currentPreset) { mutableStateOf(currentPreset.foodsToAvoid) }
    var lifestyleAdvice by remember(safeIndex, currentPreset) { mutableStateOf(currentPreset.lifestyleAdvice) }

    // Theme-aware high-contrast colors for Diet boxes (crisp legibility in both Dark & Light mode)
    val eatCardBg = if (isDark) Color(0xFF0D2818) else Color(0xFFF0FDF4)
    val eatBorder = if (isDark) Color(0xFF22C55E).copy(alpha = 0.55f) else Color(0xFF86EFAC)
    val eatTitleColor = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534)
    val eatFieldBg = if (isDark) Color(0xFF071A10) else Color.White
    val eatTextColor = if (isDark) Color(0xFFF0FDF4) else Color(0xFF0F172A)

    val avoidCardBg = if (isDark) Color(0xFF2B1215) else Color(0xFFFEF2F2)
    val avoidBorder = if (isDark) Color(0xFFEF4444).copy(alpha = 0.55f) else Color(0xFFFCA5A5)
    val avoidTitleColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
    val avoidFieldBg = if (isDark) Color(0xFF1C0B0D) else Color.White
    val avoidTextColor = if (isDark) Color(0xFFFEF2F2) else Color(0xFF0F172A)

    val lifeCardBg = if (isDark) Color(0xFF0E1F38) else Color(0xFFEFF6FF)
    val lifeBorder = if (isDark) Color(0xFF3B82F6).copy(alpha = 0.55f) else Color(0xFF93C5FD)
    val lifeTitleColor = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)
    val lifeFieldBg = if (isDark) Color(0xFF091426) else Color.White
    val lifeTextColor = if (isDark) Color(0xFFEFF6FF) else Color(0xFF0F172A)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Auto Diet & Lifestyle Plan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (diagnosis.isNotBlank() || complaintsText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(12.dp))
                            Text(
                                text = "Auto-matched for: ${(diagnosis.ifBlank { complaintsText }).take(30)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF59E0B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diet_patient_name_input"),
                )

                Text(
                    text = "Condition Preset (समस्या चुनें):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                LazyRow(
                    state = presetRowState,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    itemsIndexed(presetsList) { idx, preset ->
                        FilterChip(
                            selected = safeIndex == idx,
                            onClick = { selectedConditionIndex = idx },
                            label = {
                                Text(
                                    text = preset.condition,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier.testTag("diet_preset_chip_$idx"),
                        )
                    }
                }

                // Foods to Eat
                Surface(
                    color = eatCardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, eatBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "🟢 Foods to Eat (क्या खाएं / अनुशंसित आहार):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = eatTitleColor,
                        )
                        OutlinedTextField(
                            value = foodsToEat,
                            onValueChange = { foodsToEat = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = eatTextColor),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = eatTextColor,
                                unfocusedTextColor = eatTextColor,
                                focusedContainerColor = eatFieldBg,
                                unfocusedContainerColor = eatFieldBg,
                                focusedBorderColor = eatBorder,
                                unfocusedBorderColor = eatBorder.copy(alpha = 0.7f),
                                cursorColor = eatTitleColor,
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diet_foods_to_eat_input"),
                        )
                    }
                }

                // Foods to Avoid
                Surface(
                    color = avoidCardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, avoidBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "🔴 Foods to Avoid (क्या न खाएं / सख्त परहेज):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = avoidTitleColor,
                        )
                        OutlinedTextField(
                            value = foodsToAvoid,
                            onValueChange = { foodsToAvoid = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = avoidTextColor),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = avoidTextColor,
                                unfocusedTextColor = avoidTextColor,
                                focusedContainerColor = avoidFieldBg,
                                unfocusedContainerColor = avoidFieldBg,
                                focusedBorderColor = avoidBorder,
                                unfocusedBorderColor = avoidBorder.copy(alpha = 0.7f),
                                cursorColor = avoidTitleColor,
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diet_foods_to_avoid_input"),
                        )
                    }
                }

                // Lifestyle Advice
                Surface(
                    color = lifeCardBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, lifeBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "🏃 Lifestyle Habits & Routine (दिनचर्या एवं व्यायाम):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = lifeTitleColor,
                        )
                        OutlinedTextField(
                            value = lifestyleAdvice,
                            onValueChange = { lifestyleAdvice = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = lifeTextColor),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = lifeTextColor,
                                unfocusedTextColor = lifeTextColor,
                                focusedContainerColor = lifeFieldBg,
                                unfocusedContainerColor = lifeFieldBg,
                                focusedBorderColor = lifeBorder,
                                unfocusedBorderColor = lifeBorder.copy(alpha = 0.7f),
                                cursorColor = lifeTitleColor,
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diet_lifestyle_input"),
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
                            condition = currentPreset.conditionHindi,
                            foodsToEat = foodsToEat,
                            foodsToAvoid = foodsToAvoid,
                            lifestyleAdvice = lifestyleAdvice,
                            onError = onPrintError,
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("diet_print_a4_button"),
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("हिंदी प्रिंट A4", maxLines = 1)
                }
                Button(
                    onClick = {
                        onDismiss()
                        RxPrintHelper.shareDietChartOnWhatsApp(
                            context = context,
                            clinic = clinicProfile,
                            patientName = targetPatientName,
                            condition = currentPreset.conditionHindi,
                            foodsToEat = foodsToEat,
                            foodsToAvoid = foodsToAvoid,
                            lifestyleAdvice = lifestyleAdvice,
                            onError = onPrintError,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("diet_whatsapp_button"),
                ) {
                    Text("WhatsApp", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("diet_close_button"),
            ) {
                Text("Close")
            }
        },
    )
}
