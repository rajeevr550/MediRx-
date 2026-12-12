package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClinicProfile
import com.example.util.RxPrintHelper

enum class LeafletLanguage(val label: String) {
    HINDI("हिंदी"),
    ENGLISH("English"),
    BOTH("दोनों / Both"),
}

data class CareLeafletPreset(
    val id: String,
    val emoji: String,
    val shortLabel: String,
    val titleEn: String,
    val titleHi: String,
    val keywords: List<String>,
    val dosEn: List<String>,
    val dosHi: List<String>,
    val dontsEn: List<String>,
    val dontsHi: List<String>,
    val warningSignsEn: List<String>,
    val warningSignsHi: List<String>,
)

object PatientCareLeafletsCatalog {
    val leaflets: List<CareLeafletPreset> = listOf(
        CareLeafletPreset(
            id = "dengue_fever",
            emoji = "🦟",
            shortLabel = "Dengue / Fever",
            titleEn = "Dengue & Viral Fever Home Care Guide",
            titleHi = "डेंगू एवं वायरल बुखार — घर पर देखभाल गाइड",
            keywords = listOf("dengue", "viral", "fever", "malaria", "typhoid", "बुखार", "डेंगू"),
            dosEn = listOf(
                "Drink plenty of fluids: ORS, coconut water, lemon water, dal soup (2.5–3 L/day).",
                "Use ONLY Paracetamol for fever/body ache as prescribed; do lukewarm sponging if temp > 101°F.",
                "Take complete physical rest and monitor urine output (passing urine at least 4–6 times/day).",
                "Repeat CBC / Platelet count only on the day advised by your doctor.",
            ),
            dosHi = listOf(
                "खूब तरल पदार्थ लें: ORS घोल, नारियल पानी, नींबू पानी, दाल का पानी (दिन में 2.5–3 लीटर)।",
                "बुखार या बदन दर्द के लिए केवल डॉक्टर द्वारा दी गई पैरासिटामोल लें; 101°F से अधिक बुखार पर गुनगुने पानी की पट्टी करें।",
                "पूरा आराम करें और ध्यान रखें कि दिन में कम से कम 4–6 बार पेशाब ठीक से हो।",
                "डॉक्टर की सलाह के अनुसार समय पर CBC / प्लेटलेट जांच करवाएं।",
            ),
            dontsEn = listOf(
                "NEVER take Aspirin, Ibuprofen, Diclofenac, Combiflam or painkiller injections (risk of bleeding).",
                "Do not panic if fever drops on Day 3–5 — stay alert for warning signs during this phase.",
                "Avoid oily, spicy street food and papaya leaf overdose if causing vomiting.",
            ),
            dontsHi = listOf(
                "एस्पिरिन, इबुप्रोफेन, डाइक्लोफेनाक, कॉम्बिफ्लैम या कोई भी पेनकिलर बिल्कुल न लें (खून बहने का खतरा)।",
                "तीसरे से पांचवें दिन बुखार उतरने पर लापरवाही न करें — इस समय खास सतर्कता रखें।",
                "तला-भुना, बाहर का खाना और उल्टी बढ़ाने वाले घरेलू नुस्खे न लें।",
            ),
            warningSignsEn = listOf(
                "Severe stomach pain or persistent vomiting (> 3 times/day)",
                "Bleeding from gums/nose, blood in vomit/stool, or red skin spots",
                "Extreme weakness, drowsiness, cold hands/feet, or reduced urine output",
            ),
            warningSignsHi = listOf(
                "पेट में तेज दर्द या लगातार उल्टी (दिन में 3 से ज्यादा बार)",
                "मसूड़ों/नाक से खून आना, उल्टी/मल में खून या शरीर पर लाल दाने",
                "बहुत ज्यादा कमजोरी, बेहोशी, हाथ-पैर ठंडे पड़ना या पेशाब बहुत कम आना",
            ),
        ),
        CareLeafletPreset(
            id = "diabetes",
            emoji = "🩸",
            shortLabel = "Diabetes",
            titleEn = "Diabetes & Blood Sugar Control Guide",
            titleHi = "डायबिटीज (शुगर) कंट्रोल — मरीज देखभाल गाइड",
            keywords = listOf("diabetes", "sugar", "dm", "hba1c", "metformin", "शुगर", "मधुमेह"),
            dosEn = listOf(
                "Follow the Healthy Plate rule: 50% green vegetables/salad, 25% dal/protein, 25% whole grain roti/millets.",
                "Walk briskly for 30 minutes daily (especially 15 min after dinner).",
                "Check feet daily for cuts/blisters, keep toes dry, and wear comfortable closed footwear.",
                "Take medicines/insulin at the exact same time daily and check HbA1c every 3 months.",
            ),
            dosHi = listOf(
                "थाली का नियम अपनाएं: 50% हरी सब्जियां/सलाद, 25% दाल/प्रोटीन, 25% मल्टीग्रेन रोटी।",
                "रोज़ाना कम से कम 30 मिनट तेज चलें (खासकर रात के खाने के बाद 15 मिनट टहलें)।",
                "रोज़ पैरों की जांच करें कि कोई घाव या छाला न हो; हमेशा आरामदायक जूते-चप्पल पहनें।",
                "दवाई/इंसुलिन रोज़ तय समय पर लें और हर 3 महीने में HbA1c जांच करवाएं।",
            ),
            dontsEn = listOf(
                "Avoid sugar, jaggery (gur), honey, fruit juices, sweets, maida, and sugary tea/cold drinks.",
                "Never skip meals after taking diabetes pills or insulin (can cause dangerous low sugar).",
                "Do not walk barefoot inside or outside the house.",
            ),
            dontsHi = listOf(
                "चीनी, गुड़, शहद, मिठाई, फलों का जूस, मैदा और मीठी चाय/कोल्ड ड्रिंक से बचें।",
                "शुगर की दवाई या इंसुलिन लेने के बाद खाना कभी न छोड़ें (लो शुगर का खतरा)।",
                "घर के अंदर या बाहर नंगे पैर बिल्कुल न चलें।",
            ),
            warningSignsEn = listOf(
                "Low Sugar (< 70 mg/dL): Sweating, trembling, dizziness — immediately take 3 tsp glucose/sugar water & recheck in 15 min.",
                "High Sugar (> 300 mg/dL) with vomiting, deep breathing, or confusion — go to ER immediately.",
            ),
            warningSignsHi = listOf(
                "लो शुगर (< 70): अचानक पसीना, कंपकंपी, चक्कर — तुरंत 3 चम्मच ग्लूकोज या मीठा पानी पिएं और 15 मिनट में शुगर जांचें।",
                "हाई शुगर (> 300) के साथ उल्टी, तेज सांस या बेहोशी होने पर तुरंत अस्पताल जाएं।",
            ),
        ),
        CareLeafletPreset(
            id = "hypertension",
            emoji = "❤️",
            shortLabel = "High BP",
            titleEn = "High Blood Pressure & Heart Care Guide",
            titleHi = "हाई ब्लड प्रेशर (BP) और हृदय देखभाल गाइड",
            keywords = listOf("hypertension", "htn", "bp", "blood pressure", "telmisartan", "amlodipine", "बीपी"),
            dosEn = listOf(
                "Limit total salt intake to less than 1 teaspoon (5g) per day across all meals.",
                "Take BP medicines every single day even if you feel completely fine.",
                "Exercise 30 min daily (walking/yoga/pranayama) and maintain healthy weight.",
                "Check BP at home seated calmly for 5 minutes and keep a written log for your doctor.",
            ),
            dosHi = listOf(
                "पूरे दिन में नमक की मात्रा 1 छोटे चम्मच (5 ग्राम) से कम रखें।",
                "बिल्कुल ठीक महसूस होने पर भी बीपी की दवाई रोज़ नियमित समय पर लेते रहें।",
                "रोज़ 30 मिनट टहलना/योग/प्राणायाम करें और वजन नियंत्रित रखें।",
                "घर पर 5 मिनट शांत बैठने के बाद बीपी मापें और डायरी में नोट करके डॉक्टर को दिखाएं।",
            ),
            dontsEn = listOf(
                "Avoid pickles (achaar), papad, namkeen, chips, bakery biscuits, sauces, and extra table salt.",
                "Do not stop BP medicines abruptly — sudden stoppage can trigger dangerous rebound BP spike.",
                "Avoid smoking, tobacco, excess alcohol, and frequent painkillers.",
            ),
            dontsHi = listOf(
                "अचार, पापड़, नमकीन, चिप्स, सॉस और ऊपर से कच्चा नमक खाना बंद करें।",
                "बीपी की दवाई अपने आप अचानक बंद न करें — इससे बीपी खतरनाक स्तर तक बढ़ सकता है।",
                "धूम्रपान, तंबाकू, शराब और बार-बार दर्द की गोलियों से बचें।",
            ),
            warningSignsEn = listOf(
                "Chest pain/tightness, shortness of breath, or pain radiating to left arm/jaw",
                "Severe sudden headache, blurred vision, slurred speech, or one-sided weakness",
            ),
            warningSignsHi = listOf(
                "सीने में दर्द/जकड़न, सांस फूलना या बाएं हाथ/जबड़े में दर्द",
                "अचानक तेज सिरदर्द, धुंधला दिखना, बोली लड़खड़ाना या शरीर के एक हिस्से में कमजोरी",
            ),
        ),
        CareLeafletPreset(
            id = "child_ors",
            emoji = "👶",
            shortLabel = "Child ORS / Fever",
            titleEn = "Child Fever, Vomiting & Diarrhea (ORS) Guide",
            titleHi = "बच्चों में बुखार, उल्टी एवं दस्त (ORS) गाइड",
            keywords = listOf("pediatric", "child", "diarrhea", "loose motion", "ors", "zinc", "vomit", "दस्त", "बच्चा", "उल्टी"),
            dosEn = listOf(
                "Mix 1 full WHO ORS packet in 1 litre clean drinking water; give frequent small sips after every loose stool.",
                "Continue breastfeeding / home soft foods (khichdi, dal water, curd rice, banana) — do NOT starve the child.",
                "Give prescribed Zinc syrup daily for the full 14 days to prevent repeat diarrhea.",
                "Measure syrup strictly with the marked dropper/cap in ml — never guess with household spoons.",
            ),
            dosHi = listOf(
                "1 पूरा WHO ORS पैकेट 1 लीटर साफ पानी में घोलें; हर पतले दस्त के बाद बच्चे को थोड़ा-थोड़ा घूंट पिलाएं।",
                "मां का दूध और हल्का घर का खाना (खिचड़ी, दाल का पानी, दही-चावल, केला) जारी रखें — बच्चे को भूखा न रखें।",
                "डॉक्टर द्वारा दिया गया जिंक सिरप पूरे 14 दिन तक रोज़ पिलाएं ताकि दस्त दोबारा न हों।",
                "सिरप हमेशा मापने वाले ढक्कन/ड्रॉपर से सटीक ml में ही पिलाएं।",
            ),
            dontsEn = listOf(
                "Do not keep prepared ORS solution beyond 24 hours; discard leftover and make fresh.",
                "Avoid packaged fruit juices, colas, glucose-only drinks, or unprescribed anti-diarrheal drops.",
                "Never use ice-cold water or alcohol for fever sponging.",
            ),
            dontsHi = listOf(
                "बनाया हुआ ORS घोल 24 घंटे से ज्यादा न रखें; अगले दिन ताजा घोल बनाएं।",
                "पैकेट वाले जूस, कोल्ड ड्रिंक या बिना डॉक्टर की सलाह के दस्त रोकने की दवा न दें।",
                "बुखार उतारने के लिए बर्फ वाले ठंडे पानी की पट्टी न करें (गुनगुना/सादा पानी उपयोग करें)।",
            ),
            warningSignsEn = listOf(
                "Child not passing urine for > 6 hours, crying without tears, sunken eyes or dry tongue",
                "Unable to drink, repeated vomiting, blood in stool, fast breathing, or fits/drowsiness",
            ),
            warningSignsHi = listOf(
                "6 घंटे से ज्यादा पेशाब न होना, बिना आंसू के रोना, आंखें धंसना या जीभ सूखना",
                "पानी न पी पाना, लगातार उल्टी, मल में खून, तेज सांस चलना या सुस्ती/झटके आना",
            ),
        ),
        CareLeafletPreset(
            id = "asthma_inhaler",
            emoji = "🫁",
            shortLabel = "Asthma / Inhaler",
            titleEn = "Asthma, Cough & Inhaler Care Guide",
            titleHi = "अस्थमा, खांसी और इनहेलर उपयोग गाइड",
            keywords = listOf("asthma", "wheeze", "copd", "inhaler", "cough", "bronchitis", "breath", "खांसी", "दमा", "सांस"),
            dosEn = listOf(
                "Use your inhaler with a Spacer for better lung delivery; shake well before each puff.",
                "Breathe out gently, seal lips around mouthpiece, press puff once, inhale slowly & hold breath for 10 seconds.",
                "ALWAYS gargle & rinse mouth with water after using any steroid/controller inhaler.",
                "Keep your rescue inhaler handy and take controller inhaler daily even when symptom-free.",
            ),
            dosHi = listOf(
                "इनहेलर को हमेशा स्पेसर (Spacer) के साथ इस्तेमाल करें और हर पफ से पहले अच्छी तरह हिलाएं।",
                "धीरे सांस बाहर छोड़ें, पफ दबाकर गहरी सांस अंदर लें और 10 सेकंड तक सांस रोककर रखें।",
                "स्टेरॉयड/नियमित इनहेलर लेने के बाद हमेशा साफ पानी से कुल्ला करें और पानी थूक दें।",
                "इमरजेंसी इनहेलर पास रखें और नियमित इनहेलर बिना नागा रोज़ लें।",
            ),
            dontsEn = listOf(
                "Avoid mosquito coils, agarbatti smoke, cigarette smoke, dust, cold drinks, and strong sprays.",
                "Never fear inhalers — inhalers use micro-doses and are MUCH safer than oral steroid tablets.",
            ),
            dontsHi = listOf(
                "मच्छर कॉइल, अगरबत्ती, सिगरेट के धुएं, धूल और बहुत ठंडे पेय पदार्थों से बचें।",
                "इनहेलर से न डरें — इनहेलर में बहुत कम दवा होती है और यह गोलियों से कहीं ज्यादा सुरक्षित है।",
            ),
            warningSignsEn = listOf(
                "Breathlessness not improving after rescue inhaler, difficulty speaking full sentences, or SpO2 < 94%",
                "Bluish lips/nails or rapid chest indrawing — rush to Emergency immediately.",
            ),
            warningSignsHi = listOf(
                "इनहेलर लेने के बाद भी सांस न खुलना, पूरा वाक्य बोलने में दिक्कत या SpO2 < 94%",
                "होंठ/नाखून नीले पड़ना या सांस बहुत तेज चलना — तुरंत इमरजेंसी जाएं।",
            ),
        ),
        CareLeafletPreset(
            id = "acidity_gastritis",
            emoji = "🫄",
            shortLabel = "Acidity / Gas",
            titleEn = "Acidity, GERD & Stomach Care Guide",
            titleHi = "एसिडिटी, गैस और पेट देखभाल गाइड",
            keywords = listOf("acidity", "gerd", "gastritis", "gas", "ulcer", "reflux", "pantoprazole", "एसिडिटी", "गैस", "पेट"),
            dosEn = listOf(
                "Take acidity/PPI capsules (Pantoprazole/Rabeprazole) 30 minutes BEFORE breakfast on an empty stomach.",
                "Eat smaller, timely meals and keep a 2–3 hour gap between dinner and lying down.",
                "Drink lukewarm water, buttermilk (chaas), and include fibre-rich fruits/vegetables.",
            ),
            dosHi = listOf(
                "एसिडिटी की खाली पेट वाली दवा (Pantoprazole/Rabeprazole) नाश्ते से 30 मिनट पहले लें।",
                "थोड़ा-थोड़ा और समय पर भोजन करें; रात के खाने के 2–3 घंटे बाद ही लेटें।",
                "गुनगुना पानी, छाछ और फाइबर युक्त ताजा खाना खाएं।",
            ),
            dontsEn = listOf(
                "Avoid tea/coffee on an empty stomach, fried/spicy food, late-night heavy dinners, and smoking/alcohol.",
                "Do not take over-the-counter painkillers (NSAIDs) frequently as they cause stomach ulcers.",
            ),
            dontsHi = listOf(
                "खाली पेट चाय/कॉफी, तला-मसालेदार खाना, देर रात भारी भोजन और तंबाकू/शराब से बचें।",
                "बार-बार बिना सलाह के दर्द की गोलियां न खाएं — इनसे पेट में छाले (अल्सर) हो सकते हैं।",
            ),
            warningSignsEn = listOf(
                "Black tarry stools, vomiting blood, unexplained weight loss, or pain radiating to chest/left arm.",
            ),
            warningSignsHi = listOf(
                "काला मल आना, खून की उल्टी, बिना कारण वजन घटना या सीने/बाएं हाथ में दर्द फैलना।",
            ),
        ),
    )

    fun findBestMatch(clinicalText: String): CareLeafletPreset {
        val lower = clinicalText.lowercase()
        if (lower.isNotBlank()) {
            val match = leaflets.firstOrNull { preset ->
                preset.keywords.any { kw -> lower.contains(kw) }
            }
            if (match != null) return match
        }
        return leaflets.first()
    }

    fun buildWhatsAppText(
        clinic: ClinicProfile,
        patientName: String,
        preset: CareLeafletPreset,
        language: LeafletLanguage,
    ): String = buildString {
        appendLine("*${clinic.clinicName}*")
        if (clinic.doctorName.isNotBlank()) appendLine("${clinic.doctorName} ${if (clinic.qualification.isNotBlank()) "(${clinic.qualification})" else ""}".trim())
        appendLine("------------------------")
        if (patientName.isNotBlank()) appendLine("Patient: *$patientName*")
        when (language) {
            LeafletLanguage.HINDI -> {
                appendLine("${preset.emoji} *${preset.titleHi}*")
                appendLine()
                appendLine("✅ *क्या करें (जरूरी बातें):*")
                preset.dosHi.forEach { appendLine("• $it") }
                appendLine()
                appendLine("🚫 *क्या न करें (परहेज):*")
                preset.dontsHi.forEach { appendLine("• $it") }
                appendLine()
                appendLine("🚨 *खतरे के लक्षण (तुरंत डॉक्टर/अस्पताल जाएं):*")
                preset.warningSignsHi.forEach { appendLine("• $it") }
            }
            LeafletLanguage.ENGLISH -> {
                appendLine("${preset.emoji} *${preset.titleEn}*")
                appendLine()
                appendLine("✅ *DO's (Home Care):*")
                preset.dosEn.forEach { appendLine("• $it") }
                appendLine()
                appendLine("🚫 *DON'Ts (Avoid):*")
                preset.dontsEn.forEach { appendLine("• $it") }
                appendLine()
                appendLine("🚨 *Warning Signs (Seek Urgent Care):*")
                preset.warningSignsEn.forEach { appendLine("• $it") }
            }
            LeafletLanguage.BOTH -> {
                appendLine("${preset.emoji} *${preset.titleHi}*")
                appendLine("_${preset.titleEn}_")
                appendLine()
                appendLine("✅ *क्या करें / DO's:*")
                preset.dosHi.forEachIndexed { i, hi ->
                    appendLine("• $hi")
                    preset.dosEn.getOrNull(i)?.let { appendLine("  _${it}_") }
                }
                appendLine()
                appendLine("🚫 *क्या न करें / DON'Ts:*")
                preset.dontsHi.forEachIndexed { i, hi ->
                    appendLine("• $hi")
                    preset.dontsEn.getOrNull(i)?.let { appendLine("  _${it}_") }
                }
                appendLine()
                appendLine("🚨 *खतरे के लक्षण / Warning Signs:*")
                preset.warningSignsHi.forEachIndexed { i, hi ->
                    appendLine("• $hi")
                    preset.warningSignsEn.getOrNull(i)?.let { appendLine("  _${it}_") }
                }
            }
        }
        if (clinic.contactNumber.isNotBlank()) {
            appendLine()
            appendLine("📞 Helpline: ${clinic.contactNumber}")
        }
    }.trim()

    fun printLeaflet(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        preset: CareLeafletPreset,
        language: LeafletLanguage,
        onError: (String) -> Unit = {},
    ) {
        try {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
                override fun onPageFinished(view: WebView, url: String?) {
                    val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (pm == null) {
                        onError("Print service unavailable")
                        return
                    }
                    val jobName = "CareGuide_${preset.id}"
                    pm.print(
                        jobName,
                        view.createPrintDocumentAdapter(jobName),
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build(),
                    )
                }
            }
            webView.loadDataWithBaseURL(null, buildLeafletHtml(clinic, patientName, preset, language), "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to print care leaflet")
        }
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun buildLeafletHtml(
        clinic: ClinicProfile,
        patientName: String,
        preset: CareLeafletPreset,
        language: LeafletLanguage,
    ): String {
        fun renderList(hi: List<String>, en: List<String>): String = when (language) {
            LeafletLanguage.HINDI -> hi.joinToString("") { "<li>${esc(it)}</li>" }
            LeafletLanguage.ENGLISH -> en.joinToString("") { "<li>${esc(it)}</li>" }
            LeafletLanguage.BOTH -> hi.mapIndexed { idx, h ->
                val e = en.getOrNull(idx).orEmpty()
                "<li><strong>${esc(h)}</strong><br/><span style='color:#475569;font-size:12px;'>${esc(e)}</span></li>"
            }.joinToString("")
        }

        val heading = when (language) {
            LeafletLanguage.HINDI -> esc(preset.titleHi)
            LeafletLanguage.ENGLISH -> esc(preset.titleEn)
            LeafletLanguage.BOTH -> "${esc(preset.titleHi)}<div style='font-size:13px;font-weight:600;color:#0f766e;margin-top:2px;'>${esc(preset.titleEn)}</div>"
        }

        return """
        <!DOCTYPE html>
        <html><head><meta charset="utf-8"/>
        <style>
          @page { size: A4; margin: 14mm; }
          body { font-family: 'Noto Sans Devanagari', 'Segoe UI', sans-serif; color: #0f172a; margin: 0; padding: 0; line-height: 1.5; }
          .hdr { border-bottom: 3px solid #0b5e5b; padding-bottom: 10px; margin-bottom: 16px; display: flex; justify-content: space-between; align-items: flex-end; }
          .clinic { font-size: 20px; font-weight: 800; color: #074341; }
          .doc { font-size: 12px; color: #334155; margin-top: 2px; }
          .badge { background: #e6f4f3; color: #074341; font-size: 11px; font-weight: 700; padding: 4px 10px; border-radius: 999px; border: 1px solid #99d5d0; }
          .title-box { background: #f0fdfa; border: 1.5px solid #5eead4; border-radius: 12px; padding: 12px 16px; margin-bottom: 16px; }
          .title { font-size: 17px; font-weight: 800; color: #074341; }
          .patient { font-size: 12px; color: #475569; margin-top: 4px; }
          .card { border-radius: 12px; padding: 12px 16px; margin-bottom: 14px; }
          .dos { background: #f0fdf4; border: 1.5px solid #86efac; }
          .donts { background: #fffbeb; border: 1.5px solid #fcd34d; }
          .warn { background: #fef2f2; border: 2px solid #f87171; }
          h3 { margin: 0 0 8px 0; font-size: 14px; font-weight: 800; }
          ul { margin: 0; padding-left: 18px; font-size: 13px; }
          li { margin-bottom: 6px; }
          .footer { margin-top: 18px; border-top: 1px solid #cbd5e1; padding-top: 8px; font-size: 11px; color: #64748b; display: flex; justify-content: space-between; }
        </style></head>
        <body>
          <div class="hdr">
            <div>
              <div class="clinic">${esc(clinic.clinicName)}</div>
              <div class="doc">${esc(clinic.doctorName)} ${if (clinic.qualification.isNotBlank()) "· ${esc(clinic.qualification)}" else ""} ${if (clinic.contactNumber.isNotBlank()) "· Tel: ${esc(clinic.contactNumber)}" else ""}</div>
            </div>
            <div class="badge">PATIENT CARE LEAFLET</div>
          </div>
          <div class="title-box">
            <div class="title">${preset.emoji} $heading</div>
            ${if (patientName.isNotBlank()) "<div class='patient'>Prepared for: <strong>${esc(patientName)}</strong> · Date: ${esc(RxPrintHelper.formatDisplayDate(RxPrintHelper.todayIso()))}</div>" else ""}
          </div>
          <div class="card dos">
            <h3 style="color:#166534;">✅ ${if (language == LeafletLanguage.ENGLISH) "DO's — Essential Home Care" else "क्या करें (जरूरी देखभाल)"}</h3>
            <ul>${renderList(preset.dosHi, preset.dosEn)}</ul>
          </div>
          <div class="card donts">
            <h3 style="color:#92400e;">🚫 ${if (language == LeafletLanguage.ENGLISH) "DON'Ts — What to Avoid" else "क्या न करें (सावधानियां एवं परहेज)"}</h3>
            <ul>${renderList(preset.dontsHi, preset.dontsEn)}</ul>
          </div>
          <div class="card warn">
            <h3 style="color:#991b1b;">🚨 ${if (language == LeafletLanguage.ENGLISH) "Danger / Warning Signs — Seek Urgent Hospital Care" else "खतरे के लक्षण — तुरंत डॉक्टर या इमरजेंसी में संपर्क करें"}</h3>
            <ul>${renderList(preset.warningSignsHi, preset.warningSignsEn)}</ul>
          </div>
          <div class="footer">
            <span>${esc(clinic.address)}</span>
            <span>Patient Education Sheet · Follow doctor's prescribed medicines</span>
          </div>
        </body></html>
        """.trimIndent()
    }
}

@Composable
fun PatientCareLeafletsDialog(
    clinicProfile: ClinicProfile,
    patientName: String,
    patientPhone: String,
    clinicalContextText: String,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedPreset by remember(clinicalContextText) {
        mutableStateOf(PatientCareLeafletsCatalog.findBestMatch(clinicalContextText))
    }
    var language by remember { mutableStateOf(LeafletLanguage.BOTH) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("patient_care_leaflets_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Disease Care Leaflets (रोग देखभाल गाइड)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "1-Click Print or WhatsApp to patient",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_leaflets_dialog_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Disease selector strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PatientCareLeafletsCatalog.leaflets.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset.id == preset.id,
                            onClick = { selectedPreset = preset },
                            label = {
                                Text(
                                    text = "${preset.emoji} ${preset.shortLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedPreset.id == preset.id) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Language selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LeafletLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                // Scrollable Leaflet Preview
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = when (language) {
                            LeafletLanguage.HINDI -> "${selectedPreset.emoji} ${selectedPreset.titleHi}"
                            LeafletLanguage.ENGLISH -> "${selectedPreset.emoji} ${selectedPreset.titleEn}"
                            LeafletLanguage.BOTH -> "${selectedPreset.emoji} ${selectedPreset.titleHi}\n${selectedPreset.titleEn}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    LeafletSectionCard(
                        title = if (language == LeafletLanguage.ENGLISH) "✅ DO's (Home Care)" else "✅ क्या करें (जरूरी देखभाल)",
                        bgColor = Color(0xFFF0FDF4),
                        borderColor = Color(0xFF86EFAC),
                        titleColor = Color(0xFF166534),
                        hiItems = selectedPreset.dosHi,
                        enItems = selectedPreset.dosEn,
                        language = language,
                    )
                    LeafletSectionCard(
                        title = if (language == LeafletLanguage.ENGLISH) "🚫 DON'Ts (Avoid)" else "🚫 क्या न करें (परहेज)",
                        bgColor = Color(0xFFFFFBEB),
                        borderColor = Color(0xFFFCD34D),
                        titleColor = Color(0xFF92400E),
                        hiItems = selectedPreset.dontsHi,
                        enItems = selectedPreset.dontsEn,
                        language = language,
                    )
                    LeafletSectionCard(
                        title = if (language == LeafletLanguage.ENGLISH) "🚨 Warning Signs (Go to ER)" else "🚨 खतरे के लक्षण (तुरंत अस्पताल जाएं)",
                        bgColor = Color(0xFFFEF2F2),
                        borderColor = Color(0xFFF87171),
                        titleColor = Color(0xFF991B1B),
                        hiItems = selectedPreset.warningSignsHi,
                        enItems = selectedPreset.warningSignsEn,
                        language = language,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Print & WhatsApp buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            PatientCareLeafletsCatalog.printLeaflet(
                                context = context,
                                clinic = clinicProfile,
                                patientName = patientName,
                                preset = selectedPreset,
                                language = language,
                                onError = onShowMessage,
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_care_leaflet_button"),
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print A4", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val msg = PatientCareLeafletsCatalog.buildWhatsAppText(
                                clinic = clinicProfile,
                                patientName = patientName,
                                preset = selectedPreset,
                                language = language,
                            )
                            val url = RxPrintHelper.buildWhatsAppShareUrl(patientPhone, msg)
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "Unable to open WhatsApp")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF15803D),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("whatsapp_care_leaflet_button"),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send WhatsApp", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeafletSectionCard(
    title: String,
    bgColor: Color,
    borderColor: Color,
    titleColor: Color,
    hiItems: List<String>,
    enItems: List<String>,
    language: LeafletLanguage,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = titleColor,
            )
            when (language) {
                LeafletLanguage.HINDI -> hiItems.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
                }
                LeafletLanguage.ENGLISH -> enItems.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
                }
                LeafletLanguage.BOTH -> hiItems.forEachIndexed { i, hi ->
                    Text("• $hi", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A))
                    enItems.getOrNull(i)?.let { en ->
                        Text("  $en", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    }
                }
            }
        }
    }
}
