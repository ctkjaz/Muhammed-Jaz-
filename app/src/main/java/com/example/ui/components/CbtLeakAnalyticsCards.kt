package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CbtConfidenceTag
import com.example.data.model.CbtLeakAnalyticsEngine
import com.example.data.model.CbtPacingTrendSummary
import com.example.data.model.CbtStrategyReport
import com.example.data.model.SessionTimerState
import com.example.ui.theme.AcidLime
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SemanticWarningFill
import com.example.ui.theme.SemanticWrongFill
import com.example.ui.theme.editorialColors
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Isolated 1-second per-question stopwatch pill.
 * Collects ONLY [SessionTimerState.currentQuestionElapsedSeconds] so ticking seconds
 * never recompose the surrounding CBT question card or options list.
 */
@Composable
fun CbtQuestionStopwatchPill(
    timerStateFlow: StateFlow<SessionTimerState>?,
    fallbackSeconds: Int,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors
    val elapsedSec = if (timerStateFlow != null) {
        val state by timerStateFlow.collectAsStateWithLifecycle()
        state.currentQuestionElapsedSeconds
    } else {
        fallbackSeconds
    }

    val isTimeSink = elapsedSec > CbtLeakAnalyticsEngine.TIME_SINK_THRESHOLD_SECONDS
    val isWarning = elapsedSec > 60 && !isTimeSink

    val bgColor = when {
        isTimeSink -> SemanticWrongFill
        isWarning -> SemanticWarningFill
        else -> editorial.elevatedSurface
    }
    val fgColor = when {
        isTimeSink || isWarning -> PureWhite
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        isTimeSink -> SemanticWrongFill
        isWarning -> SemanticWarningFill
        else -> editorial.borderSubtle
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag("cbt_question_stopwatch_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isTimeSink) Icons.Filled.WarningAmber else Icons.Filled.HourglassTop,
                contentDescription = "Question elapsed time",
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (isTimeSink) {
                    "${CbtLeakAnalyticsEngine.formatCompactSeconds(elapsedSec)} · Sink"
                } else {
                    CbtLeakAnalyticsEngine.formatCompactSeconds(elapsedSec)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = fgColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Optional 1-tap confidence toggle during live CBT mocks (Sure vs 50/50 Guess).
 * Feeds the post-submission Negative-Mark Leak & What-If Score Simulator.
 */
@Composable
fun CbtConfidenceTagBar(
    selectedTag: CbtConfidenceTag?,
    onToggleTag: (CbtConfidenceTag) -> Unit,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = editorial.elevatedSurface,
        border = BorderStroke(1.dp, editorial.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TAG",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            ConfidenceChipButton(
                label = CbtConfidenceTag.SURE.label,
                icon = Icons.Filled.CheckCircle,
                selected = selectedTag == CbtConfidenceTag.SURE,
                isRiskyStyle = false,
                onClick = { onToggleTag(CbtConfidenceTag.SURE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("cbt_confidence_sure_btn")
            )

            ConfidenceChipButton(
                label = CbtConfidenceTag.GUESS_50_50.label,
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                selected = selectedTag == CbtConfidenceTag.GUESS_50_50,
                isRiskyStyle = true,
                onClick = { onToggleTag(CbtConfidenceTag.GUESS_50_50) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("cbt_confidence_guess_btn")
            )
        }
    }
}

@Composable
private fun ConfidenceChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    isRiskyStyle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors
    val bgColor = when {
        selected && isRiskyStyle -> SemanticWarningFill
        selected -> editorial.acidLime
        else -> editorial.cardSurface
    }
    val fgColor = when {
        selected && isRiskyStyle -> PureWhite
        selected -> editorial.onAcidLime
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        selected && isRiskyStyle -> SemanticWarningFill
        selected -> editorial.acidLime
        else -> editorial.borderSubtle
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Post-submission CBT Exam-Day Strategy & Negative-Mark Leak Card.
 * Surfaces marks lost to negative marking, What-If skip-risky simulator,
 * confidence calibration, pacing breakdown, and 1-tap Time-Sink Mistakes drill.
 */
@Composable
fun CbtStrategyLeakCard(
    report: CbtStrategyReport,
    onDrillTimeSinks: () -> Unit,
    onDrillRiskyGuesses: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = editorial.cardSurface),
        border = BorderStroke(1.dp, editorial.borderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cbt_strategy_leak_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NEGATIVE-MARK LEAK & PACING",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = editorial.acidLimeForeground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = report.strategyVerdictTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = "Exam pacing diagnostics",
                    tint = editorial.acidLimeForeground,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Verdict insight banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = editorial.elevatedSurface,
                border = BorderStroke(1.dp, editorial.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = report.strategyVerdictTip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Primary Leak vs What-If Simulator row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeakKpiBox(
                    label = "NEG. LEAK",
                    value = "-${String.format(Locale.US, "%.2f", report.marksLostToNegatives)}",
                    subText = "${report.wrongCount} wrong",
                    isAlert = report.marksLostToNegatives > 0.0,
                    isHighlight = false,
                    modifier = Modifier.weight(1f)
                )
                LeakKpiBox(
                    label = "WHAT-IF SCORE",
                    value = String.format(Locale.US, "%.2f", report.whatIfSkipRiskyNetScore),
                    subText = if (report.whatIfRecoverableGain > 0.0) {
                        "+${String.format(Locale.US, "%.2f", report.whatIfRecoverableGain)} if skipped"
                    } else {
                        "Optimal skip"
                    },
                    isAlert = false,
                    isHighlight = report.whatIfRecoverableGain > 0.0,
                    modifier = Modifier.weight(1f)
                )
            }

            // Pacing row: Overall, Correct, Wrong, Time-Sinks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactPacingChip(
                    label = "Avg Pace",
                    value = CbtLeakAnalyticsEngine.formatCompactSeconds(report.avgSecondsOverall),
                    modifier = Modifier.weight(1f)
                )
                CompactPacingChip(
                    label = "Right Avg",
                    value = CbtLeakAnalyticsEngine.formatCompactSeconds(report.avgSecondsCorrect),
                    modifier = Modifier.weight(1f)
                )
                CompactPacingChip(
                    label = "Wrong Avg",
                    value = CbtLeakAnalyticsEngine.formatCompactSeconds(report.avgSecondsWrong),
                    modifier = Modifier.weight(1f)
                )
                CompactPacingChip(
                    label = "Time Sinks",
                    value = "${report.timeSinkWrongIndices.size}",
                    isDanger = report.timeSinkWrongIndices.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Confidence Calibration Breakdown (if user tagged any questions)
            if (report.sureTotal > 0 || report.guessTotal > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = editorial.elevatedSurface,
                    border = BorderStroke(1.dp, editorial.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SURE TAGS",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (report.sureTotal > 0) {
                                    "${report.sureAccuracyPercent}% (${report.sureCorrect}/${report.sureTotal})"
                                } else "None",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = editorial.correctText
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = "50/50 GUESSES",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val impactStr = if (report.guessNetImpact >= 0) {
                                "+${String.format(Locale.US, "%.2f", report.guessNetImpact)}"
                            } else {
                                String.format(Locale.US, "%.2f", report.guessNetImpact)
                            }
                            Text(
                                text = if (report.guessTotal > 0) {
                                    "${report.guessAccuracyPercent}% · $impactStr net"
                                } else "None",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (report.guessNetImpact >= 0) editorial.correctText else editorial.wrongText
                            )
                        }
                    }
                }
            }

            // 1-Tap Actionable Drill CTAs
            if (report.hasActionableTimeSinks) {
                Button(
                    onClick = onDrillTimeSinks,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AcidLime,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cbt_drill_time_sink_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Drill ${report.timeSinkWrongIndices.size} Time-Sink Mistake${if (report.timeSinkWrongIndices.size > 1) "s" else ""} (>90s)",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (report.hasActionableRiskyWrong) {
                Button(
                    onClick = onDrillRiskyGuesses,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AcidLime,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cbt_drill_risky_guess_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Drill ${report.riskyWrongIndices.size} Missed 50/50 Guess${if (report.riskyWrongIndices.size > 1) "es" else ""}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Cross-mock Negative-Mark Leak & Pacing Trends Card for the Stats screen.
 */
@Composable
fun StatsCbtPacingTrendsCard(
    summary: CbtPacingTrendSummary,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = editorial.cardSurface),
        border = BorderStroke(1.dp, editorial.borderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_cbt_pacing_trends_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CBT LEAK & PACING TRENDS",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = editorial.acidLimeForeground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (summary.trackedMocksCount > 0) {
                            "Across ${summary.trackedMocksCount} Timed Mock${if (summary.trackedMocksCount > 1) "s" else ""}"
                        } else {
                            "Exam-Day Score Protection"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = "Negative mark leak trends",
                    tint = if (summary.totalMarksLostToNegatives > 0) editorial.wrongText else editorial.acidLimeForeground,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (summary.trackedMocksCount == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = editorial.elevatedSurface,
                    border = BorderStroke(1.dp, editorial.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summary.coachingSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LeakKpiBox(
                        label = "AVG LEAK / MOCK",
                        value = "-${String.format(Locale.US, "%.2f", summary.avgMarksLostPerMock)}",
                        subText = "Total -${String.format(Locale.US, "%.1f", summary.totalMarksLostToNegatives)}",
                        isAlert = summary.avgMarksLostPerMock >= 2.0,
                        isHighlight = false,
                        modifier = Modifier.weight(1f)
                    )
                    LeakKpiBox(
                        label = "WHAT-IF GAIN",
                        value = "+${String.format(Locale.US, "%.2f", summary.totalRecoverableWhatIfGain)}",
                        subText = if (summary.guessTotal > 0) "50/50 Acc ${summary.guessAccuracyPercent}%" else "Recoverable",
                        isAlert = false,
                        isHighlight = summary.totalRecoverableWhatIfGain > 0.0,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactPacingChip(
                        label = "Avg Pace",
                        value = if (summary.avgSecondsPerQuestion > 0) "${summary.avgSecondsPerQuestion}s/Q" else "--",
                        modifier = Modifier.weight(1f)
                    )
                    CompactPacingChip(
                        label = "Time Sinks",
                        value = "${summary.totalTimeSinksFlagged}",
                        isDanger = summary.totalTimeSinksFlagged > 0,
                        modifier = Modifier.weight(1f)
                    )
                    CompactPacingChip(
                        label = "50/50 Tagged",
                        value = "${summary.guessTotal}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = editorial.elevatedSurface,
                    border = BorderStroke(1.dp, editorial.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summary.coachingSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // Recent mock telemetry mini-rows
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.recentRecords.take(3).forEach { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", rec.netScore)} net · -${String.format(Locale.US, "%.1f", rec.marksLostToNegatives)} leak · ${rec.avgSecondsPerQuestion}s/Q",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeakKpiBox(
    label: String,
    value: String,
    subText: String,
    isAlert: Boolean,
    isHighlight: Boolean,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors
    val valueColor = when {
        isAlert -> editorial.wrongText
        isHighlight -> editorial.acidLimeForeground
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = editorial.elevatedSurface,
        border = BorderStroke(1.dp, editorial.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactPacingChip(
    label: String,
    value: String,
    isDanger: Boolean = false,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = editorial.elevatedSurface,
        border = BorderStroke(1.dp, editorial.borderSubtle),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = if (isDanger) editorial.wrongText else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
