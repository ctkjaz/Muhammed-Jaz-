package com.example

import com.example.data.ai.FALLBACK_AI_MODEL_NAME
import com.example.data.ai.PRIMARY_AI_MODEL_NAME
import com.example.data.model.CriticalLabPanel
import com.example.data.model.DrugAndCriticalLabCatalog
import com.example.data.model.DrugStudioCategory
import com.example.data.model.PlatformCatalogDefaults
import com.example.data.model.Question
import com.example.data.model.QuestionDifficulty
import com.example.data.model.QuestionSourceType
import com.example.data.model.SubjectCatalog
import com.example.data.repository.NursingPrepRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class PhaseBDrugLabAndPharmaExpansionTest {

    private fun resolveAssetFile(fileName: String): File {
        val candidates = listOf(
            File("src/main/assets/$fileName"),
            File("app/src/main/assets/$fileName")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Asset file not found: $fileName (cwd=${File(".").absolutePath})")
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseAssetObjects(fileName: String): List<Map<String, Any?>> {
        val json = resolveAssetFile(fileName).readText(Charsets.UTF_8)
        return PhaseBJsonParser(json).parseValue() as List<Map<String, Any?>>
    }

    private fun normalizeStem(stem: String): String =
        stem.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    @Test
    fun drugAndCriticalLabCatalog_hasCompleteEntriesFiltersAndRapidFireQuiz() {
        val drugs = DrugAndCriticalLabCatalog.HIGH_ALERT_DRUGS
        val labs = DrugAndCriticalLabCatalog.CRITICAL_LAB_VALUES

        assertTrue("Expected at least 25 high-alert drugs", drugs.size >= 25)
        assertTrue("Expected at least 30 critical panic lab values", labs.size >= 30)
        assertEquals("All high-alert drug IDs must be unique", drugs.size, drugs.map { it.id }.toSet().size)
        assertEquals("All critical lab IDs must be unique", labs.size, labs.map { it.id }.toSet().size)

        drugs.forEach { d ->
            assertTrue("Blank drugName for ${d.id}", d.drugName.isNotBlank())
            assertTrue("Blank drugClass for ${d.id}", d.drugClass.isNotBlank())
            assertTrue("Blank therapeuticRange for ${d.id}", d.therapeuticRange.isNotBlank())
            assertTrue("Blank toxicitySigns for ${d.id}", d.toxicitySigns.isNotBlank())
            assertTrue("Blank specificAntidote for ${d.id}", d.specificAntidote.isNotBlank())
            assertTrue("Blank antidoteDose for ${d.id}", d.antidoteDose.isNotBlank())
            assertTrue("Blank nursingSafetyAlert for ${d.id}", d.nursingSafetyAlert.isNotBlank())
            assertTrue("Blank examPearl for ${d.id}", d.examPearl.isNotBlank())
        }

        labs.forEach { l ->
            assertTrue("Blank analyte for ${l.id}", l.analyte.isNotBlank())
            assertTrue("Blank unit for ${l.id}", l.unit.isNotBlank())
            assertTrue("Blank normalRange for ${l.id}", l.normalRange.isNotBlank())
            assertTrue("At least one critical threshold needed for ${l.id}", l.criticalLow != "N/A" || l.criticalHigh != "N/A")
            assertTrue("Blank immediateBedsideAction for ${l.id}", l.immediateBedsideAction.isNotBlank())
            assertTrue("Blank clinicalHallmark for ${l.id}", l.clinicalHallmark.isNotBlank())
        }

        // Category and search filtering
        val heparinHits = DrugAndCriticalLabCatalog.filterDrugs("protamine", DrugStudioCategory.ANTICOAGULANTS)
        assertTrue("Expected Protamine search hit under Anticoagulants", heparinHits.any { it.id == "drug_heparin" })
        val potassiumHits = DrugAndCriticalLabCatalog.filterLabs("potassium", CriticalLabPanel.ELECTROLYTES)
        assertTrue("Expected Potassium hit under Electrolytes panel", potassiumHits.isNotEmpty())

        // Rapid-fire quiz generation (deterministic seed)
        val quiz = DrugAndCriticalLabCatalog.generateRapidFireQuiz(count = 10, seed = 42L)
        assertEquals("Expected 10 rapid-fire quiz questions", 10, quiz.size)
        assertEquals("Quiz IDs must be distinct", 10, quiz.map { it.id }.toSet().size)
        quiz.forEach { q ->
            assertTrue("Blank prompt for ${q.id}", q.prompt.isNotBlank())
            assertEquals("Expected 4 options for ${q.id}", 4, q.options.size)
            assertEquals("Expected 4 distinct options for ${q.id}", 4, q.options.toSet().size)
            assertTrue("correctIndex out of bounds for ${q.id}", q.correctIndex in 0..3)
            assertTrue("Blank rationale for ${q.id}", q.rationale.isNotBlank())
        }
    }

    @Test
    fun pharmaIcuExpansionAsset_has250UniqueClinicalMcqsWithZeroCrossBankDuplicates() {
        val items = parseAssetObjects("pharma_icu_expansion.json")
        assertEquals("pharma_icu_expansion.json must contain exactly 250 MCQs", 250, items.size)

        val expansionIds = mutableSetOf<String>()
        val expansionStems = mutableSetOf<String>()
        val subjectCounts = mutableMapOf<String, Int>()

        items.forEachIndexed { index, obj ->
            val expectedId = String.format(Locale.ROOT, "PH_EXP_%03d", index + 1)
            val id = obj["id"]?.toString().orEmpty()
            val category = obj["c"]?.toString().orEmpty()
            val year = obj["y"]?.toString().orEmpty()
            val subject = obj["s"]?.toString().orEmpty()
            val sourceType = obj["sourceType"]?.toString().orEmpty()
            val q = obj["q"]?.toString().orEmpty()
            val opts = (obj["o"] as? List<*>)?.map { it?.toString().orEmpty() }.orEmpty()
            val ans = (obj["a"] as? Number)?.toInt() ?: -1
            val exp = obj["e"]?.toString().orEmpty()

            assertEquals("Sequential ID mismatch at index $index", expectedId, id)
            assertTrue("Duplicate ID inside pharma expansion: $id", expansionIds.add(id))
            assertEquals("Category must be nur for $id", "nur", category)
            assertEquals("Non-PYQ practice pack must have empty year for $id", "", year)
            assertEquals("sourceType must be practice for $id", "practice", sourceType)
            assertTrue("Subject must be a valid nursing code for $id ($subject)", SubjectCatalog.isNursingCode(subject))
            assertTrue("Question stem too short for $id", q.trim().length >= 25)
            assertEquals("Must have exactly 4 options for $id", 4, opts.size)

            val distinctOpts = opts.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            assertEquals("All 4 options must be distinct and non-empty for $id", 4, distinctOpts.size)
            assertTrue("Answer index out of range for $id", ans in 0..3)
            assertTrue("Rationale too short for $id", exp.trim().length >= 20)

            val norm = normalizeStem(q)
            assertTrue("Duplicate normalized stem inside pharma expansion at $id", expansionStems.add(norm))

            subjectCounts[subject] = (subjectCounts[subject] ?: 0) + 1
        }

        // Subject distribution sanity checks
        assertTrue("Expected >=100 Pharm MCQs", (subjectCounts["Pharm"] ?: 0) >= 100)
        assertTrue("Expected >=90 MSN/ICU MCQs", (subjectCounts["MSN"] ?: 0) >= 90)
        assertTrue("Expected FON coverage", (subjectCounts["FON"] ?: 0) >= 20)
        assertTrue("Expected Peds coverage", (subjectCounts["Peds"] ?: 0) >= 10)
        assertTrue("Expected OBG coverage", (subjectCounts["OBG"] ?: 0) >= 10)

        // Zero ID or normalized-stem collisions against ALL existing asset banks
        val existingAssetFiles = listOf(
            "builtin_questions.json",
            "norcet_questions.json",
            "pgimer_questions.json",
            "subject_practice_bank.json",
            "predicted_mock_bank.json",
            "all_india_pyqs.json",
            "norcet_pyq_expansion.json"
        )
        val stemToId = items.associateBy({ normalizeStem(it["q"]?.toString().orEmpty()) }, { it["id"]?.toString().orEmpty() })
        val collisions = mutableListOf<String>()
        existingAssetFiles.forEach { assetName ->
            val otherItems = parseAssetObjects(assetName)
            otherItems.forEach { obj ->
                val otherId = obj["id"]?.toString().orEmpty()
                val otherStem = normalizeStem(obj["q"]?.toString().orEmpty())
                if (otherId in expansionIds) {
                    collisions.add("ID collision: $otherId in $assetName")
                }
                val dupId = stemToId[otherStem]
                if (dupId != null) {
                    collisions.add("Stem duplicate: $dupId == $assetName:$otherId")
                }
            }
        }
        assertTrue("Found cross-asset collisions: ${collisions.joinToString("; ")}", collisions.isEmpty())
    }

    @Test
    fun pharmaIcuExpansion_projectsVirtuallyIntoAllExamsWithoutPyqLeakageAndSeedVersionIs14OrHigher() {
        assertTrue(NursingPrepRepository.CURRENT_SEED_VERSION >= 14)
        assertTrue(PlatformCatalogDefaults.isVirtualSharedBankId("PH_EXP_001"))

        val sampleQuestion = Question(
            id = "PH_EXP_001",
            category = "nur",
            shiftYear = "",
            subject = "Pharm",
            topicId = PlatformCatalogDefaults.defaultTopicIdFor("Pharm"),
            difficulty = QuestionDifficulty.HARD,
            questionText = "Which reversal agent is given for Unfractionated Heparin overdose?",
            options = listOf("Protamine Sulfate", "Vitamin K", "Naloxone", "Flumazenil"),
            correctIndex = 0,
            explanation = "Protamine sulfate neutralizes heparin.",
            sourceStatus = Question.SOURCE_UNVERIFIED,
            sourceType = QuestionSourceType.PRACTICE
        )

        assertFalse(sampleQuestion.isPyqTagged)
        PlatformCatalogDefaults.DEFAULT_EXAMS.forEach { exam ->
            assertTrue(
                "PH_EXP_ nursing MCQ must project virtually into ${exam.id}",
                PlatformCatalogDefaults.shouldVirtuallyProjectQuestion(exam.id, sampleQuestion)
            )
        }
    }

    @Test
    fun firebaseAiTutor_usesRecommendedGemini3FlashModels() {
        assertEquals("gemini-3.8-flash", PRIMARY_AI_MODEL_NAME)
        assertEquals("gemini-3.5-flash-lite", FALLBACK_AI_MODEL_NAME)
    }
}

private class PhaseBJsonParser(private val src: String) {
    private var idx = 0

    fun parseValue(): Any? {
        skipWs()
        if (idx >= src.length) error("Unexpected EOF")
        return when (src[idx]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> { idx += 4; true }
            'f' -> { idx += 5; false }
            'n' -> { idx += 4; null }
            else -> parseNumber()
        }
    }

    private fun skipWs() {
        while (idx < src.length && src[idx] <= ' ') idx++
    }

    private fun parseObject(): Map<String, Any?> {
        idx++
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (idx < src.length && src[idx] == '}') {
            idx++
            return map
        }
        while (idx < src.length) {
            skipWs()
            val key = parseString()
            skipWs()
            if (src[idx] != ':') error("Expected ':' at $idx")
            idx++
            map[key] = parseValue()
            skipWs()
            when (src[idx]) {
                ',' -> idx++
                '}' -> { idx++; return map }
                else -> error("Expected ',' or '}' at $idx")
            }
        }
        error("Unterminated object")
    }

    private fun parseArray(): List<Any?> {
        idx++
        val list = ArrayList<Any?>()
        skipWs()
        if (idx < src.length && src[idx] == ']') {
            idx++
            return list
        }
        while (idx < src.length) {
            list.add(parseValue())
            skipWs()
            when (src[idx]) {
                ',' -> idx++
                ']' -> { idx++; return list }
                else -> error("Expected ',' or ']' at $idx")
            }
        }
        error("Unterminated array")
    }

    private fun parseString(): String {
        if (src[idx] != '"') error("Expected '\"' at $idx")
        idx++
        val sb = StringBuilder()
        while (idx < src.length) {
            val ch = src[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    val esc = src[idx++]
                    when (esc) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, idx + 4)
                            sb.append(hex.toInt(16).toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        error("Unterminated string")
    }

    private fun parseNumber(): Number {
        val start = idx
        if (src[idx] == '-') idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
        var isFloat = false
        if (idx < src.length && src[idx] == '.') {
            isFloat = true
            idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
            isFloat = true
            idx++
            if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        val token = src.substring(start, idx)
        return if (isFloat) token.toDouble() else token.toLong()
    }
}
