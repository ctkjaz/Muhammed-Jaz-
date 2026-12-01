package com.example

import com.example.data.model.CbtConfidenceTag
import com.example.data.model.CbtLeakAnalyticsEngine
import com.example.data.model.PlatformCatalogDefaults
import com.example.data.model.Question
import com.example.data.model.QuestionDifficulty
import com.example.data.model.QuestionItem
import com.example.data.model.QuestionProgress
import com.example.data.model.QuestionSourceType
import com.example.data.model.SubjectCatalog
import com.example.data.repository.NursingPrepRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class PhaseCCbtLeakAndRrbExpansionTest {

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
        return PhaseCJsonParser(json).parseValue() as List<Map<String, Any?>>
    }

    private fun normalizeStem(stem: String): String =
        stem.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    private fun sampleItem(id: String, subject: String = "MSN", correctIndex: Int = 0): QuestionItem =
        QuestionItem(
            question = Question(
                id = id,
                category = "mock",
                shiftYear = "",
                subject = subject,
                topicId = PlatformCatalogDefaults.defaultTopicIdFor(subject),
                difficulty = QuestionDifficulty.MEDIUM,
                questionText = "Sample clinical question $id",
                options = listOf("A", "B", "C", "D"),
                correctIndex = correctIndex,
                explanation = "Clinical rationale for $id",
                sourceType = QuestionSourceType.PREDICTED_MOCK
            ),
            progress = QuestionProgress(questionId = id)
        )

    @Test
    fun cbtLeakAnalyticsEngine_computesWhatIfSimulatorTimeSinksCalibrationAndHistorySerialization() {
        val items = listOf(
            sampleItem("Q1", "MSN", correctIndex = 0), // Correct, Sure, 30s
            sampleItem("Q2", "OBG", correctIndex = 1), // Wrong, 50/50 Guess, 110s (Time-Sink!)
            sampleItem("Q3", "Pharm", correctIndex = 2), // Wrong, 50/50 Guess, 12s (Rushed!)
            sampleItem("Q4", "Peds", correctIndex = 3), // Correct, 50/50 Guess, 40s
            sampleItem("Q5", "FON", correctIndex = 0), // Wrong, Sure, 105s (Time-Sink!)
            sampleItem("Q6", "CHN", correctIndex = 1)  // Skipped, 25s
        )
        val answers = mapOf(
            0 to 0, // right
            1 to 0, // wrong
            2 to 0, // wrong
            3 to 3, // right
            4 to 1  // wrong
        )
        val times = mapOf(
            0 to 30,
            1 to 110,
            2 to 12,
            3 to 40,
            4 to 105,
            5 to 25
        )
        val tags = mapOf(
            0 to CbtConfidenceTag.SURE,
            1 to CbtConfidenceTag.GUESS_50_50,
            2 to CbtConfidenceTag.GUESS_50_50,
            3 to CbtConfidenceTag.GUESS_50_50,
            4 to CbtConfidenceTag.SURE
        )

        val report = CbtLeakAnalyticsEngine.analyzeSession(
            questions = items,
            selectedAnswers = answers,
            timeSpentByIndex = times,
            confidenceByIndex = tags,
            negativeMarks = 0.33
        )

        assertEquals(6, report.totalQuestions)
        assertEquals(2, report.correctCount)
        assertEquals(3, report.wrongCount)
        assertEquals(1, report.skippedCount)
        assertEquals(1.01, report.actualNetScore, 0.001)
        assertEquals(0.99, report.marksLostToNegatives, 0.001)

        // Skipping the 2 wrong 50/50 guesses recovers 2 * 0.33 = +0.66
        assertEquals(2, report.whatIfSkippedCount)
        assertEquals(0.66, report.whatIfRecoverableGain, 0.001)
        assertEquals(1.67, report.whatIfSkipRiskyNetScore, 0.001)

        // Confidence calibration
        assertEquals(1, report.sureCorrect)
        assertEquals(1, report.sureWrong)
        assertEquals(50, report.sureAccuracyPercent)
        assertEquals(1, report.guessCorrect)
        assertEquals(2, report.guessWrong)
        assertEquals(33, report.guessAccuracyPercent)

        // Pacing & Time-Sinks (>90s wrong: index 1 (110s) then index 4 (105s))
        assertEquals(listOf(1, 4), report.timeSinkWrongIndices)
        assertEquals(listOf(1, 2), report.riskyWrongIndices)
        assertEquals(1, report.rushedWrongCount)
        assertEquals(35, report.avgSecondsCorrect)
        assertEquals(76, report.avgSecondsWrong)
        assertEquals(25, report.avgSecondsSkipped)
        assertTrue(report.strategyVerdictTitle.isNotBlank())
        assertTrue(report.strategyVerdictTip.isNotBlank())
        assertEquals("1m 50s", CbtLeakAnalyticsEngine.formatCompactSeconds(110))
        assertEquals("45s", CbtLeakAnalyticsEngine.formatCompactSeconds(45))

        // History record + serialization round-trip + trend aggregation
        val rec1 = CbtLeakAnalyticsEngine.buildHistoryRecord(
            report = report,
            examId = PlatformCatalogDefaults.EXAM_RRB_NURSING,
            title = "RRB CBT Mock #1",
            timestampMs = 1_700_000_000_000L
        )
        val rec2 = rec1.copy(
            timestampMs = 1_700_000_100_000L,
            title = "RRB CBT Mock #2",
            netScore = 2.5,
            whatIfNetScore = 3.16
        )
        val serialized = CbtLeakAnalyticsEngine.serializeHistory(listOf(rec1, rec2))
        val restored = CbtLeakAnalyticsEngine.deserializeHistory(serialized)
        assertEquals(2, restored.size)
        assertEquals("RRB CBT Mock #2", restored[0].title)
        assertEquals("RRB CBT Mock #1", restored[1].title)
        assertEquals(rec1.marksLostToNegatives, restored[1].marksLostToNegatives, 0.01)

        val summary = CbtLeakAnalyticsEngine.summarizeHistory(restored, PlatformCatalogDefaults.EXAM_RRB_NURSING)
        assertEquals(2, summary.trackedMocksCount)
        assertEquals(4, summary.totalTimeSinksFlagged)
        assertTrue(summary.totalRecoverableWhatIfGain > 1.3)
        assertTrue(summary.coachingSummary.isNotBlank())
    }

    @Test
    fun rrbPyqExpansionAsset_has180MultiShiftPyqsWithZeroCrossBankDuplicates() {
        val items = parseAssetObjects("rrb_pyq_expansion.json")
        assertEquals("rrb_pyq_expansion.json must contain exactly 180 PYQs", 180, items.size)

        val expansionIds = mutableSetOf<String>()
        val expansionStems = mutableSetOf<String>()
        val shiftCounts = mutableMapOf<String, Int>()
        val subjectsSeen = mutableSetOf<String>()

        items.forEachIndexed { index, obj ->
            val expectedId = String.format(Locale.ROOT, "RRB_EXP_%03d", index + 1)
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
            assertTrue("Duplicate ID inside RRB expansion: $id", expansionIds.add(id))
            assertEquals("Category must be pyq for $id", "pyq", category)
            assertEquals("sourceType must be memory_based for $id", "memory_based", sourceType)
            assertTrue("Shift year must be non-blank for $id", year.isNotBlank())
            assertTrue("Question stem too short for $id", q.trim().length >= 25)
            assertEquals("Must have exactly 4 options for $id", 4, opts.size)
            assertEquals("All 4 options must be distinct for $id", 4, opts.map { it.trim() }.filter { it.isNotEmpty() }.toSet().size)
            assertTrue("Answer index out of bounds for $id", ans in 0..3)
            assertTrue("Rationale too short for $id", exp.trim().length >= 20)
            assertTrue("Duplicate stem inside RRB expansion at $id", expansionStems.add(normalizeStem(q)))

            shiftCounts[year] = (shiftCounts[year] ?: 0) + 1
            subjectsSeen.add(subject)
        }

        // Verify balanced coverage across historic & recent RRB shifts
        assertEquals(30, shiftCounts["2015"])
        assertEquals(30, shiftCounts["2019-S2"])
        assertEquals(20, shiftCounts["2019-S1"])
        assertEquals(20, shiftCounts["2019-S3"])
        assertEquals(16, shiftCounts["2025-S1"])
        assertEquals(16, shiftCounts["2025-S2"])
        assertEquals(16, shiftCounts["2025-S3"])
        assertEquals(16, shiftCounts["2026-S1"])
        assertEquals(16, shiftCounts["2026-S2"])

        assertTrue("Expected Nursing + Non-Nursing coverage", "MSN" in subjectsSeen && "Railways" in subjectsSeen && "Math" in subjectsSeen)

        assertZeroCrossAssetCollisions(
            sourceItems = items,
            sourceIds = expansionIds,
            otherAssetFiles = listOf(
                "builtin_questions.json",
                "norcet_questions.json",
                "pgimer_questions.json",
                "subject_practice_bank.json",
                "predicted_mock_bank.json",
                "all_india_pyqs.json",
                "norcet_pyq_expansion.json",
                "pharma_icu_expansion.json",
                "predicted_mock_expansion.json"
            )
        )
    }

    @Test
    fun predictedMockExpansionAsset_has120CleanMocksZeroPyqLeakageAndSeedVersion15() {
        assertEquals(15, NursingPrepRepository.CURRENT_SEED_VERSION)

        val items = parseAssetObjects("predicted_mock_expansion.json")
        assertEquals("predicted_mock_expansion.json must contain exactly 120 mocks", 120, items.size)

        val mockIds = mutableSetOf<String>()
        val mockStems = mutableSetOf<String>()
        var nursingCount = 0
        var nonNursingCount = 0

        items.forEachIndexed { index, obj ->
            val expectedId = String.format(Locale.ROOT, "PM_EXP_%03d", index + 1)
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
            assertTrue("Duplicate ID inside predicted mock expansion: $id", mockIds.add(id))
            assertEquals("Category must be mock for $id", "mock", category)
            assertEquals("Predicted mocks must have empty year for $id", "", year)
            assertEquals("sourceType must be predicted_mock for $id", "predicted_mock", sourceType)
            assertTrue("Predicted mock must not be Railways subject for $id", subject != "Railways")
            assertTrue("Question stem too short for $id", q.trim().length >= 25)
            assertEquals("Must have exactly 4 options for $id", 4, opts.size)
            assertEquals("All 4 options must be distinct for $id", 4, opts.map { it.trim() }.filter { it.isNotEmpty() }.toSet().size)
            assertTrue("Answer index out of bounds for $id", ans in 0..3)
            assertTrue("Rationale too short for $id", exp.trim().length >= 20)
            assertTrue("Duplicate stem inside predicted mock expansion at $id", mockStems.add(normalizeStem(q)))

            if (SubjectCatalog.isNursingCode(subject)) nursingCount++ else nonNursingCount++

            val mapped = Question(
                id = id,
                category = category,
                shiftYear = year,
                subject = subject,
                topicId = PlatformCatalogDefaults.defaultTopicIdFor(subject),
                difficulty = QuestionDifficulty.fromRaw(obj["d"]?.toString()),
                questionText = q,
                options = opts,
                correctIndex = ans,
                explanation = exp,
                sourceType = QuestionSourceType.PREDICTED_MOCK
            )
            assertTrue("$id must be recognized as predicted mock", mapped.isPredictedMock)
            assertFalse("$id must NOT be tagged as PYQ", mapped.isPyqTagged)
            assertTrue("$id must project into RRB", PlatformCatalogDefaults.shouldVirtuallyProjectQuestion(PlatformCatalogDefaults.EXAM_RRB_NURSING, mapped))
            assertTrue("$id must project into NORCET", PlatformCatalogDefaults.shouldVirtuallyProjectQuestion(PlatformCatalogDefaults.EXAM_AIIMS_NORCET, mapped))
            assertEquals(
                "PGIMER pure-nursing projection mismatch for $id ($subject)",
                SubjectCatalog.isNursingCode(subject),
                PlatformCatalogDefaults.shouldVirtuallyProjectQuestion(PlatformCatalogDefaults.EXAM_PGIMER_NURSING, mapped)
            )
        }

        assertEquals(76, nursingCount)
        assertEquals(44, nonNursingCount)

        assertZeroCrossAssetCollisions(
            sourceItems = items,
            sourceIds = mockIds,
            otherAssetFiles = listOf(
                "builtin_questions.json",
                "norcet_questions.json",
                "pgimer_questions.json",
                "subject_practice_bank.json",
                "predicted_mock_bank.json",
                "all_india_pyqs.json",
                "norcet_pyq_expansion.json",
                "pharma_icu_expansion.json",
                "rrb_pyq_expansion.json"
            )
        )
    }

    private fun assertZeroCrossAssetCollisions(
        sourceItems: List<Map<String, Any?>>,
        sourceIds: Set<String>,
        otherAssetFiles: List<String>
    ) {
        val stemToId = sourceItems.associateBy(
            { normalizeStem(it["q"]?.toString().orEmpty()) },
            { it["id"]?.toString().orEmpty() }
        )
        val collisions = mutableListOf<String>()
        otherAssetFiles.forEach { assetName ->
            val otherItems = parseAssetObjects(assetName)
            otherItems.forEach { obj ->
                val otherId = obj["id"]?.toString().orEmpty()
                val otherStem = normalizeStem(obj["q"]?.toString().orEmpty())
                if (otherId in sourceIds) {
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
}

private class PhaseCJsonParser(private val src: String) {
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
