package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Optional 1-tap confidence marker used during CBT mocks to diagnose
 * whether negative-mark leaks stem from risky 50/50 guessing or overconfident traps.
 */
enum class CbtConfidenceTag(val label: String, val shortLabel: String) {
    SURE("Sure", "Sure"),
    GUESS_50_50("50/50 Guess", "50/50")
}

enum class CbtQuestionOutcome {
    CORRECT,
    WRONG,
    SKIPPED
}

@Immutable
data class CbtStrategyReport(
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val skippedCount: Int = 0,
    val negativeMarksPerWrong: Double = 0.33,
    val actualNetScore: Double = 0.0,
    val marksLostToNegatives: Double = 0.0,
    val whatIfSkipRiskyNetScore: Double = 0.0,
    val whatIfRecoverableGain: Double = 0.0,
    val whatIfSkippedCount: Int = 0,
    val sureCorrect: Int = 0,
    val sureWrong: Int = 0,
    val guessCorrect: Int = 0,
    val guessWrong: Int = 0,
    val untaggedWrong: Int = 0,
    val avgSecondsOverall: Int = 0,
    val avgSecondsCorrect: Int = 0,
    val avgSecondsWrong: Int = 0,
    val avgSecondsSkipped: Int = 0,
    val totalTrackedSeconds: Int = 0,
    val timeSinkWrongIndices: List<Int> = emptyList(),
    val timeSinkAllIndices: List<Int> = emptyList(),
    val riskyWrongIndices: List<Int> = emptyList(),
    val rushedWrongCount: Int = 0,
    val strategyVerdictTitle: String = "",
    val strategyVerdictTip: String = ""
) {
    val sureTotal: Int get() = sureCorrect + sureWrong
    val sureAccuracyPercent: Int
        get() = if (sureTotal > 0) ((sureCorrect.toDouble() / sureTotal) * 100.0).roundToInt() else 0

    val guessTotal: Int get() = guessCorrect + guessWrong
    val guessAccuracyPercent: Int
        get() = if (guessTotal > 0) ((guessCorrect.toDouble() / guessTotal) * 100.0).roundToInt() else 0

    val guessNetImpact: Double
        get() = guessCorrect - (guessWrong * negativeMarksPerWrong)

    val hasActionableTimeSinks: Boolean get() = timeSinkWrongIndices.isNotEmpty()
    val hasActionableRiskyWrong: Boolean get() = riskyWrongIndices.isNotEmpty()
}

@Immutable
data class CbtTelemetryHistoryRecord(
    val timestampMs: Long,
    val examId: String,
    val title: String,
    val totalQuestions: Int,
    val netScore: Double,
    val whatIfNetScore: Double,
    val marksLostToNegatives: Double,
    val avgSecondsPerQuestion: Int,
    val timeSinkCount: Int,
    val guessCorrectCount: Int,
    val guessWrongCount: Int
) {
    val recoverableGain: Double
        get() = (whatIfNetScore - netScore).coerceAtLeast(0.0)
}

@Immutable
data class CbtPacingTrendSummary(
    val trackedMocksCount: Int = 0,
    val avgMarksLostPerMock: Double = 0.0,
    val totalMarksLostToNegatives: Double = 0.0,
    val totalRecoverableWhatIfGain: Double = 0.0,
    val avgSecondsPerQuestion: Int = 0,
    val totalTimeSinksFlagged: Int = 0,
    val totalGuessCorrect: Int = 0,
    val totalGuessWrong: Int = 0,
    val recentRecords: List<CbtTelemetryHistoryRecord> = emptyList(),
    val coachingSummary: String = ""
) {
    val guessTotal: Int get() = totalGuessCorrect + totalGuessWrong
    val guessAccuracyPercent: Int
        get() = if (guessTotal > 0) ((totalGuessCorrect.toDouble() / guessTotal) * 100.0).roundToInt() else 0
}

object CbtLeakAnalyticsEngine {

    const val TIME_SINK_THRESHOLD_SECONDS = 90
    const val RUSHED_THRESHOLD_SECONDS = 15
    const val MAX_STORED_HISTORY_RECORDS = 20

    fun formatCompactSeconds(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return if (safe < 60) {
            "${safe}s"
        } else {
            val mins = safe / 60
            val rem = safe % 60
            String.format(Locale.US, "%dm %02ds", mins, rem)
        }
    }

    fun analyzeSession(
        questions: List<QuestionItem>,
        selectedAnswers: Map<Int, Int>,
        timeSpentByIndex: Map<Int, Int>,
        confidenceByIndex: Map<Int, CbtConfidenceTag>,
        negativeMarks: Double
    ): CbtStrategyReport {
        val safeNeg = negativeMarks.coerceAtLeast(0.0)
        var right = 0
        var wrong = 0
        var skipped = 0

        var sureRight = 0
        var sureWrong = 0
        var guessRight = 0
        var guessWrong = 0
        var untaggedWrong = 0

        var totalSecSum = 0
        var trackedCount = 0
        var rightSecSum = 0
        var wrongSecSum = 0
        var skippedSecSum = 0
        var skippedTracked = 0

        val timeSinkWrong = mutableListOf<Pair<Int, Int>>() // index to seconds
        val timeSinkAll = mutableListOf<Pair<Int, Int>>()
        val riskyWrong = mutableListOf<Int>()
        var rushedWrong = 0

        questions.forEachIndexed { idx, item ->
            val chosen = selectedAnswers[idx]
            val sec = (timeSpentByIndex[idx] ?: 0).coerceAtLeast(0)
            val tag = confidenceByIndex[idx]

            if (sec > 0) {
                totalSecSum += sec
                trackedCount++
            }

            when {
                chosen == null -> {
                    skipped++
                    if (sec > 0) {
                        skippedSecSum += sec
                        skippedTracked++
                    }
                    if (sec > TIME_SINK_THRESHOLD_SECONDS) {
                        timeSinkAll.add(idx to sec)
                    }
                }
                chosen == item.question.correctIndex -> {
                    right++
                    rightSecSum += sec
                    when (tag) {
                        CbtConfidenceTag.SURE -> sureRight++
                        CbtConfidenceTag.GUESS_50_50 -> guessRight++
                        null -> Unit
                    }
                }
                else -> {
                    wrong++
                    wrongSecSum += sec
                    when (tag) {
                        CbtConfidenceTag.SURE -> sureWrong++
                        CbtConfidenceTag.GUESS_50_50 -> {
                            guessWrong++
                            riskyWrong.add(idx)
                        }
                        null -> untaggedWrong++
                    }
                    if (sec > TIME_SINK_THRESHOLD_SECONDS) {
                        timeSinkWrong.add(idx to sec)
                        timeSinkAll.add(idx to sec)
                    }
                    if (sec in 1..RUSHED_THRESHOLD_SECONDS) {
                        rushedWrong++
                    }
                }
            }
        }

        val actualNet = right - (wrong * safeNeg)
        val marksLost = wrong * safeNeg

        // What-If Simulator:
        // If the candidate tagged 50/50 guesses, simulate skipping wrong 50/50 guesses
        // (and if no 50/50 tags were used, simulate skipping wrong >90s time-sinks as a fallback insight).
        val simulatedSkippedWrong = when {
            guessWrong > 0 -> guessWrong
            timeSinkWrong.isNotEmpty() -> timeSinkWrong.size
            else -> 0
        }
        val whatIfGain = simulatedSkippedWrong * safeNeg
        val whatIfNet = actualNet + whatIfGain

        val avgOverall = if (trackedCount > 0) (totalSecSum.toDouble() / trackedCount).roundToInt() else 0
        val avgRight = if (right > 0) (rightSecSum.toDouble() / right).roundToInt() else 0
        val avgWrong = if (wrong > 0) (wrongSecSum.toDouble() / wrong).roundToInt() else 0
        val avgSkipped = if (skippedTracked > 0) (skippedSecSum.toDouble() / skippedTracked).roundToInt() else 0

        val sortedTimeSinkWrong = timeSinkWrong.sortedByDescending { it.second }.map { it.first }
        val sortedTimeSinkAll = timeSinkAll.sortedByDescending { it.second }.map { it.first }

        val (verdictTitle, verdictTip) = buildStrategyVerdict(
            wrong = wrong,
            marksLost = marksLost,
            guessCorrect = guessRight,
            guessWrong = guessWrong,
            sureWrong = sureWrong,
            timeSinkWrongCount = sortedTimeSinkWrong.size,
            rushedWrongCount = rushedWrong,
            negativeMarks = safeNeg
        )

        return CbtStrategyReport(
            totalQuestions = questions.size,
            correctCount = right,
            wrongCount = wrong,
            skippedCount = skipped,
            negativeMarksPerWrong = safeNeg,
            actualNetScore = actualNet,
            marksLostToNegatives = marksLost,
            whatIfSkipRiskyNetScore = whatIfNet,
            whatIfRecoverableGain = whatIfGain,
            whatIfSkippedCount = simulatedSkippedWrong,
            sureCorrect = sureRight,
            sureWrong = sureWrong,
            guessCorrect = guessRight,
            guessWrong = guessWrong,
            untaggedWrong = untaggedWrong,
            avgSecondsOverall = avgOverall,
            avgSecondsCorrect = avgRight,
            avgSecondsWrong = avgWrong,
            avgSecondsSkipped = avgSkipped,
            totalTrackedSeconds = totalSecSum,
            timeSinkWrongIndices = sortedTimeSinkWrong,
            timeSinkAllIndices = sortedTimeSinkAll,
            riskyWrongIndices = riskyWrong,
            rushedWrongCount = rushedWrong,
            strategyVerdictTitle = verdictTitle,
            strategyVerdictTip = verdictTip
        )
    }

    private fun buildStrategyVerdict(
        wrong: Int,
        marksLost: Double,
        guessCorrect: Int,
        guessWrong: Int,
        sureWrong: Int,
        timeSinkWrongCount: Int,
        rushedWrongCount: Int,
        negativeMarks: Double
    ): Pair<String, String> {
        val guessTotal = guessCorrect + guessWrong
        val guessNet = guessCorrect - (guessWrong * negativeMarks)
        return when {
            wrong == 0 -> {
                "Zero Negative-Mark Leak" to
                    "Clean execution with zero negative penalty. Maintain this selective skipping discipline on exam day."
            }
            guessTotal >= 3 && guessNet < 0.0 -> {
                "50/50 Guess Drain Detected" to
                    "Your 50/50 guesses lost ${String.format(Locale.US, "%.2f", -guessNet)} net marks ($guessCorrect right vs $guessWrong wrong). Skip uncertain pairs unless you can eliminate 2 options with certainty."
            }
            timeSinkWrongCount >= 2 -> {
                "Time-Sink Trap ($timeSinkWrongCount Qs > 90s)" to
                    "You spent over 90 seconds on $timeSinkWrongCount questions and still missed them. Cap hard stems at 60s, mark for review, and protect time for high-yield nursing MCQs."
            }
            rushedWrongCount >= 3 -> {
                "Rushed Misreads ($rushedWrongCount Qs <= 15s)" to
                    "$rushedWrongCount wrong answers were picked in 15 seconds or less. Slow down on EXCEPT/NOT/PRIORITY keywords before tapping Save & Next."
            }
            sureWrong >= 3 -> {
                "Overconfidence Traps ($sureWrong 'Sure' Misses)" to
                    "$sureWrong answers marked 'Sure' were incorrect. Review those rationales closely—they highlight high-yield distractor traps."
            }
            marksLost >= 3.0 -> {
                "Heavy Negative-Mark Bleed (-${String.format(Locale.US, "%.2f", marksLost)})" to
                    "Negative marking erased ${String.format(Locale.US, "%.2f", marksLost)} marks. Use the 50/50 tag during mocks to calibrate when guessing actually adds net score."
            }
            else -> {
                "Balanced Exam-Day Pacing" to
                    "Controlled negative exposure (-${String.format(Locale.US, "%.2f", marksLost)}). Keep tagging 'Sure' vs '50/50' in mocks to sharpen skip-vs-attempt discipline."
            }
        }
    }

    fun buildHistoryRecord(
        report: CbtStrategyReport,
        examId: String,
        title: String,
        timestampMs: Long = System.currentTimeMillis()
    ): CbtTelemetryHistoryRecord = CbtTelemetryHistoryRecord(
        timestampMs = timestampMs,
        examId = examId.ifBlank { PlatformCatalogDefaults.EXAM_RRB_NURSING },
        title = title.trim().ifBlank { "CBT Mock" }.take(64),
        totalQuestions = report.totalQuestions,
        netScore = report.actualNetScore,
        whatIfNetScore = report.whatIfSkipRiskyNetScore,
        marksLostToNegatives = report.marksLostToNegatives,
        avgSecondsPerQuestion = report.avgSecondsOverall,
        timeSinkCount = report.timeSinkWrongIndices.size,
        guessCorrectCount = report.guessCorrect,
        guessWrongCount = report.guessWrong
    )

    fun summarizeHistory(
        records: List<CbtTelemetryHistoryRecord>,
        examId: String? = null
    ): CbtPacingTrendSummary {
        val scoped = if (examId.isNullOrBlank()) {
            records
        } else {
            val matching = records.filter { it.examId == examId }
            matching.ifEmpty { records }
        }.sortedByDescending { it.timestampMs }

        if (scoped.isEmpty()) {
            return CbtPacingTrendSummary(
                coachingSummary = "Complete a CBT Mock and tap Sure / 50/50 tags to track negative-mark leaks, pacing, and What-If score recovery here."
            )
        }

        val count = scoped.size
        val totalLost = scoped.sumOf { it.marksLostToNegatives }
        val avgLost = totalLost / count
        val totalRecoverable = scoped.sumOf { it.recoverableGain }
        val trackedPacing = scoped.filter { it.avgSecondsPerQuestion > 0 }
        val avgSec = if (trackedPacing.isNotEmpty()) {
            trackedPacing.map { it.avgSecondsPerQuestion }.average().roundToInt()
        } else 0
        val totalTimeSinks = scoped.sumOf { it.timeSinkCount }
        val totalGuessRight = scoped.sumOf { it.guessCorrectCount }
        val totalGuessWrong = scoped.sumOf { it.guessWrongCount }

        val coaching = when {
            totalRecoverable >= 1.0 ->
                "Skipping risky 50/50 wrong guesses & time-sinks would have recovered +${String.format(Locale.US, "%.2f", totalRecoverable)} marks across your last $count CBT mock${if (count > 1) "s" else ""}."
            totalTimeSinks >= 3 ->
                "$totalTimeSinks time-sink mistakes (>90s) detected across recent mocks. Enforce a 60s bailout rule to protect accuracy in late sections."
            avgSec > 65 ->
                "Average pace is ${avgSec}s/Q—slightly above the 54s/Q NORCET/RRB target. Practice rapid stem elimination on first pass."
            else ->
                "Strong exam-day control across $count mock${if (count > 1) "s" else ""}: avg ${if (avgSec > 0) "${avgSec}s/Q" else "on pace"} with -${String.format(Locale.US, "%.2f", avgLost)} avg negative bleed."
        }

        return CbtPacingTrendSummary(
            trackedMocksCount = count,
            avgMarksLostPerMock = avgLost,
            totalMarksLostToNegatives = totalLost,
            totalRecoverableWhatIfGain = totalRecoverable,
            avgSecondsPerQuestion = avgSec,
            totalTimeSinksFlagged = totalTimeSinks,
            totalGuessCorrect = totalGuessRight,
            totalGuessWrong = totalGuessWrong,
            recentRecords = scoped.take(5),
            coachingSummary = coaching
        )
    }

    private const val FIELD_SEP = "\u001F"
    private const val RECORD_SEP = "\u001E"

    fun serializeHistory(records: List<CbtTelemetryHistoryRecord>): String {
        if (records.isEmpty()) return ""
        return records
            .sortedByDescending { it.timestampMs }
            .take(MAX_STORED_HISTORY_RECORDS)
            .joinToString(RECORD_SEP) { r ->
                val cleanTitle = r.title.replace(FIELD_SEP, " ").replace(RECORD_SEP, " ").trim()
                val cleanExam = r.examId.replace(FIELD_SEP, "").replace(RECORD_SEP, "").trim()
                listOf(
                    r.timestampMs.toString(),
                    cleanExam,
                    cleanTitle,
                    r.totalQuestions.toString(),
                    String.format(Locale.US, "%.3f", r.netScore),
                    String.format(Locale.US, "%.3f", r.whatIfNetScore),
                    String.format(Locale.US, "%.3f", r.marksLostToNegatives),
                    r.avgSecondsPerQuestion.toString(),
                    r.timeSinkCount.toString(),
                    r.guessCorrectCount.toString(),
                    r.guessWrongCount.toString()
                ).joinToString(FIELD_SEP)
            }
    }

    fun deserializeHistory(raw: String?): List<CbtTelemetryHistoryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(RECORD_SEP).mapNotNull { line ->
            val parts = line.split(FIELD_SEP)
            if (parts.size < 11) return@mapNotNull null
            runCatching {
                CbtTelemetryHistoryRecord(
                    timestampMs = parts[0].toLong(),
                    examId = parts[1],
                    title = parts[2],
                    totalQuestions = parts[3].toInt().coerceAtLeast(0),
                    netScore = parts[4].toDouble(),
                    whatIfNetScore = parts[5].toDouble(),
                    marksLostToNegatives = parts[6].toDouble().coerceAtLeast(0.0),
                    avgSecondsPerQuestion = parts[7].toInt().coerceAtLeast(0),
                    timeSinkCount = parts[8].toInt().coerceAtLeast(0),
                    guessCorrectCount = parts[9].toInt().coerceAtLeast(0),
                    guessWrongCount = parts[10].toInt().coerceAtLeast(0)
                )
            }.getOrNull()
        }.sortedByDescending { it.timestampMs }.take(MAX_STORED_HISTORY_RECORDS)
    }
}
