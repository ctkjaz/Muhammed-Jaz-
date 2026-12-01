package com.example

import com.example.data.model.GamificationLogic
import com.example.data.model.GamificationState
import com.example.data.model.PlatformCatalogDefaults
import com.example.data.model.Question
import com.example.data.model.QuestionDifficulty
import com.example.data.model.QuestionSourceType
import com.example.data.model.UnfoldingClinicalCasesCatalog
import com.example.data.repository.NursingPrepRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class PhaseAClinicalCasesAndNorcetPyqTest {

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
        return PhaseAJsonParser(json).parseValue() as List<Map<String, Any?>>
    }

    private fun normalizeStem(stem: String): String =
        stem.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    @Test
    fun unfoldingClinicalCasesCatalog_has10CompleteClinicallyValidCases() {
        val cases = UnfoldingClinicalCasesCatalog.ALL_CASES
        assertEquals("Expected 10 NORCET Mains unfolding clinical cases", 10, cases.size)

        val uniqueCaseIds = cases.map { it.id }.toSet()
        assertEquals("All clinical case IDs must be unique", cases.size, uniqueCaseIds.size)

        val specialties = cases.map { it.specialty }.toSet()
        assertTrue(
            "Expected ICU/MSN specialty coverage",
            specialties.any { it.contains("ICU", ignoreCase = true) || it.contains("MSN", ignoreCase = true) }
        )
        assertTrue("Expected OBG specialty coverage", specialties.any { it.contains("OBG", ignoreCase = true) })
        assertTrue(
            "Expected Peds/NICU specialty coverage",
            specialties.any { it.contains("Ped", ignoreCase = true) || it.contains("NICU", ignoreCase = true) }
        )
        assertTrue("Expected Emergency specialty coverage", specialties.any { it.contains("Emergency", ignoreCase = true) })

        cases.forEach { c ->
            assertTrue("Case ${c.id} must have title", c.title.isNotBlank())
            assertTrue("Case ${c.id} must have patient profile", c.patientProfile.isNotBlank())
            assertTrue("Case ${c.id} must have at least 3 linked stages", c.stages.size >= 3)
            assertTrue("Case ${c.id} must have at least 3 debrief pearls", c.debriefPearls.size >= 3)

            c.stages.forEachIndexed { idx, stage ->
                assertEquals("Stage index ${idx + 1} mismatch in ${c.id}", idx + 1, stage.stageNumber)
                assertTrue("Stage clinicalUpdate blank in ${c.id}#${stage.stageNumber}", stage.clinicalUpdate.isNotBlank())
                assertTrue("Stage prompt blank in ${c.id}#${stage.stageNumber}", stage.prompt.isNotBlank())
                assertEquals("Stage must have 4 options in ${c.id}#${stage.stageNumber}", 4, stage.options.size)
                assertEquals(
                    "Stage options must be distinct in ${c.id}#${stage.stageNumber}",
                    4,
                    stage.options.map { it.trim().lowercase(Locale.ROOT) }.toSet().size
                )
                assertTrue(
                    "Stage correctIndex out of range in ${c.id}#${stage.stageNumber}",
                    stage.correctIndex in 0..3
                )
                assertTrue("Stage rationale blank in ${c.id}#${stage.stageNumber}", stage.rationale.isNotBlank())
                assertTrue("Stage criticalPearl blank in ${c.id}#${stage.stageNumber}", stage.criticalPearl.isNotBlank())
                assertTrue("Stage vitals HR blank in ${c.id}#${stage.stageNumber}", stage.vitals.hr.isNotBlank())
                assertTrue("Stage vitals BP blank in ${c.id}#${stage.stageNumber}", stage.vitals.bp.isNotBlank())
                assertTrue("Stage vitals SpO2 blank in ${c.id}#${stage.stageNumber}", stage.vitals.spo2.isNotBlank())
            }
        }
    }

    @Test
    fun unfoldingClinicalCases_scoringAntiFarmingXpAndSerializationWork() {
        assertEquals(100, UnfoldingClinicalCasesCatalog.computeCaseScorePercent(4, 4))
        assertEquals(75, UnfoldingClinicalCasesCatalog.computeCaseScorePercent(3, 4))
        assertEquals(0, UnfoldingClinicalCasesCatalog.computeCaseScorePercent(0, 0))

        // First completion awards XP: 40 base + 10 per correct stage
        val firstRunXp = UnfoldingClinicalCasesCatalog.xpForCaseCompletion(
            correctStages = 3,
            totalStages = 4,
            alreadyCompleted = false
        )
        assertEquals(70, firstRunXp)

        // Replay awards 0 XP (anti-farming protection)
        val replayXp = UnfoldingClinicalCasesCatalog.xpForCaseCompletion(
            correctStages = 4,
            totalStages = 4,
            alreadyCompleted = true
        )
        assertEquals(0, replayXp)

        // Serialization round-trip
        val ids = setOf("case_stemi_shock", "case_dka_transition", "case_preeclampsia_mgso4")
        val serialized = UnfoldingClinicalCasesCatalog.serializeCompletedCaseIds(ids)
        val restored = UnfoldingClinicalCasesCatalog.deserializeCompletedCaseIds(serialized)
        assertEquals(ids, restored)
        assertTrue(UnfoldingClinicalCasesCatalog.deserializeCompletedCaseIds(null).isEmpty())

        // GamificationLogic integration
        val initial = GamificationState(totalXp = 100, weeklyXp = 20)
        val result = GamificationLogic.recordClinicalCaseCompleted(
            current = initial,
            xpAwarded = firstRunXp,
            correctStages = 3,
            totalStages = 4,
            lifetimeAnsweredCount = 15,
            longestStreakDays = 3,
            weekKey = "2026-W48"
        )
        assertEquals(170, result.updatedState.totalXp)
        assertEquals(4, result.updatedState.weeklyQuestions)
        assertEquals(3, result.updatedState.weeklyCorrect)
        assertEquals(1, result.updatedState.completedSessionsCount)
    }

    @Test
    fun norcetPyqExpansionAsset_has300UniqueVerifiedQuestionsWithZeroDuplicatesAcrossBank() {
        val items = parseAssetObjects("norcet_pyq_expansion.json")
        assertEquals("norcet_pyq_expansion.json must contain exactly 300 MCQs", 300, items.size)

        val expansionIds = mutableSetOf<String>()
        val expansionStems = mutableSetOf<String>()
        val yearCounts = mutableMapOf<String, Int>()
        val subjectsSeen = mutableSetOf<String>()

        items.forEach { obj ->
            val id = obj["id"]?.toString().orEmpty()
            val category = obj["c"]?.toString().orEmpty()
            val year = obj["y"]?.toString().orEmpty()
            val subject = obj["s"]?.toString().orEmpty()
            val sourceType = obj["sourceType"]?.toString().orEmpty()
            val q = obj["q"]?.toString().orEmpty()
            val opts = (obj["o"] as? List<*>)?.map { it?.toString().orEmpty() }.orEmpty()
            val ans = (obj["a"] as? Number)?.toInt() ?: -1
            val exp = obj["e"]?.toString().orEmpty()

            assertTrue("ID $id must start with N_EXP_", id.startsWith("N_EXP_"))
            assertTrue("Duplicate ID inside expansion pack: $id", expansionIds.add(id))
            assertEquals("Category must be pyq for $id", "pyq", category)
            assertEquals("sourceType must be memory_based for $id", "memory_based", sourceType)
            assertTrue("Question stem too short for $id", q.trim().length >= 25)
            assertEquals("Must have exactly 4 options for $id", 4, opts.size)

            val distinctOpts = opts.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            assertEquals("All 4 options must be distinct and non-empty for $id", 4, distinctOpts.size)
            assertTrue("Answer index out of range for $id", ans in 0..3)
            assertTrue("Rationale blank for $id", exp.trim().length >= 20)

            val norm = normalizeStem(q)
            assertTrue("Duplicate normalized stem inside expansion pack at $id", expansionStems.add(norm))

            yearCounts[year] = (yearCounts[year] ?: 0) + 1
            subjectsSeen.add(subject)

            // Verify section mapping resolves cleanly to NORCET Nursing or GK/Aptitude
            val sectionId = PlatformCatalogDefaults.sectionIdForNorcetSubject(subject)
            assertTrue(
                "Unexpected NORCET sectionId $sectionId for $id ($subject)",
                sectionId == PlatformCatalogDefaults.SECTION_NORCET_NURSING ||
                    sectionId == PlatformCatalogDefaults.SECTION_NORCET_GK_APTITUDE
            )
        }

        // Verify exact balanced coverage across NORCET-5 through NORCET-10 (50 each)
        listOf("NORCET-10", "NORCET-9", "NORCET-8", "NORCET-7", "NORCET-6", "NORCET-5").forEach { shift ->
            assertEquals("Expected 50 PYQs for $shift", 50, yearCounts[shift])
        }

        // Verify both Nursing & Prelims GK/Aptitude sections are represented
        assertTrue("Expected MSN coverage", "MSN" in subjectsSeen)
        assertTrue("Expected OBG coverage", "OBG" in subjectsSeen)
        assertTrue("Expected Peds coverage", "Peds" in subjectsSeen)
        assertTrue("Expected Pharm coverage", "Pharm" in subjectsSeen)
        assertTrue(
            "Expected Prelims Math/Reasoning/GK coverage",
            "Math" in subjectsSeen && "Reasoning" in subjectsSeen && "Static-GK" in subjectsSeen
        )

        // Cross-check ZERO ID collisions and ZERO normalized stem collisions against all existing asset banks
        val existingAssetFiles = listOf(
            "builtin_questions.json",
            "norcet_questions.json",
            "pgimer_questions.json",
            "subject_practice_bank.json",
            "predicted_mock_bank.json",
            "all_india_pyqs.json"
        )
        val stemToExpansionId = items.associateBy({ normalizeStem(it["q"]?.toString().orEmpty()) }, { it["id"]?.toString().orEmpty() })
        val collisions = mutableListOf<String>()
        existingAssetFiles.forEach { assetName ->
            val otherItems = parseAssetObjects(assetName)
            otherItems.forEach { obj ->
                val otherId = obj["id"]?.toString().orEmpty()
                val otherStem = normalizeStem(obj["q"]?.toString().orEmpty())
                if (otherId in expansionIds) {
                    collisions.add("ID collision: $otherId in $assetName")
                }
                val dupExpId = stemToExpansionId[otherStem]
                if (dupExpId != null) {
                    collisions.add("Stem duplicate: $dupExpId == $assetName:$otherId")
                }
            }
        }
        assertTrue("Found cross-asset collisions: ${collisions.joinToString("; ")}", collisions.isEmpty())
    }

    @Test
    fun norcetPyqExpansion_mapsToStrictPyqQuestionsAndRepositoryUsesSeedVersion13OrHigher() {
        assertTrue(NursingPrepRepository.CURRENT_SEED_VERSION >= 13)

        val items = parseAssetObjects("norcet_pyq_expansion.json")
        val mapped = items.map { obj ->
            val subject = obj["s"]?.toString().orEmpty()
            val category = obj["c"]?.toString().orEmpty()
            val year = obj["y"]?.toString().orEmpty()
            val rawSourceType = obj["sourceType"]?.toString()
            val resolvedSourceType = QuestionSourceType.infer(
                category = category,
                shiftYear = year,
                sourceStatus = Question.SOURCE_UNVERIFIED,
                sourceNote = "",
                rawSourceType = rawSourceType
            )
            Question(
                id = obj["id"]?.toString().orEmpty(),
                category = category,
                shiftYear = year,
                subject = subject,
                topicId = PlatformCatalogDefaults.defaultTopicIdFor(subject),
                difficulty = QuestionDifficulty.fromRaw(obj["d"]?.toString()),
                questionText = obj["q"]?.toString().orEmpty(),
                options = (obj["o"] as? List<*>)?.map { it?.toString().orEmpty() }.orEmpty(),
                correctIndex = (obj["a"] as? Number)?.toInt() ?: 0,
                explanation = obj["e"]?.toString().orEmpty(),
                sourceType = resolvedSourceType,
                examYear = year,
                examShift = year
            )
        }
        assertEquals(300, mapped.size)
        assertTrue("Every expansion item must be strictly PYQ-tagged", mapped.all { it.isPyqTagged })
        assertTrue("Every expansion item must have non-blank examYear", mapped.all { it.examYear.isNotBlank() })
    }
}

private class PhaseAJsonParser(private val src: String) {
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

    private fun parseObject(): Map<String, Any?> {
        idx++ // {
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (src[idx] == '}') { idx++; return map }
        while (true) {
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
    }

    private fun parseArray(): List<Any?> {
        idx++ // [
        val list = ArrayList<Any?>()
        skipWs()
        if (src[idx] == ']') { idx++; return list }
        while (true) {
            list.add(parseValue())
            skipWs()
            when (src[idx]) {
                ',' -> idx++
                ']' -> { idx++; return list }
                else -> error("Expected ',' or ']' at $idx")
            }
        }
    }

    private fun parseString(): String {
        idx++ // "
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
        while (idx < src.length && (src[idx].isDigit() || src[idx] in ".eE+-")) idx++
        val token = src.substring(start, idx)
        return if ('.' in token || 'e' in token || 'E' in token) token.toDouble() else token.toLong()
    }

    private fun skipWs() {
        while (idx < src.length && src[idx].isWhitespace()) idx++
    }
}
