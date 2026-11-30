package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CriticalLabEntry
import com.example.data.model.CriticalLabPanel
import com.example.data.model.DrugAndCriticalLabCatalog
import com.example.data.model.DrugStudioCategory
import com.example.data.model.HighAlertDrugEntry
import com.example.ui.components.MonochromeFilterPill
import com.example.ui.components.SegmentedPillBar
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.editorialColors

private enum class DrugLabStudioTab(val label: String) {
    DRUGS("Drugs & Antidotes"),
    LABS("Panic Labs"),
    QUIZ("Rapid Quiz")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrugLabStudioScreen(
    onBack: () -> Unit,
    onPracticeAnswer: (questionId: String, isCorrect: Boolean) -> Unit,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val editorial = MaterialTheme.editorialColors

    var activeTab by remember(initialTab) {
        mutableStateOf(DrugLabStudioTab.entries.getOrElse(initialTab.coerceIn(0, 2)) { DrugLabStudioTab.DRUGS })
    }

    // Drugs state
    var drugQuery by remember { mutableStateOf("") }
    var selectedDrugCategory by remember { mutableStateOf(DrugStudioCategory.ALL) }
    val filteredDrugs = remember(drugQuery, selectedDrugCategory) {
        DrugAndCriticalLabCatalog.filterDrugs(drugQuery, selectedDrugCategory)
    }

    // Labs state
    var labQuery by remember { mutableStateOf("") }
    var selectedLabPanel by remember { mutableStateOf(CriticalLabPanel.ALL) }
    val filteredLabs = remember(labQuery, selectedLabPanel) {
        DrugAndCriticalLabCatalog.filterLabs(labQuery, selectedLabPanel)
    }

    // Rapid-fire quiz state
    var quizSeed by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val quizQuestions = remember(quizSeed) {
        DrugAndCriticalLabCatalog.generateRapidFireQuiz(count = 10, seed = quizSeed)
    }
    var quizIndex by remember(quizSeed) { mutableIntStateOf(0) }
    val quizAnswers = remember(quizSeed) { mutableStateMapOf<Int, Int>() }
    var quizFinished by remember(quizSeed) { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Pocket Drug & Panic Lab Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${DrugAndCriticalLabCatalog.HIGH_ALERT_DRUGS.size} High-Alert Drugs · ${DrugAndCriticalLabCatalog.CRITICAL_LAB_VALUES.size} Panic Labs · 100% Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("drug_lab_studio_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from Drug and Lab Studio"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp)
                    .align(Alignment.TopCenter)
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SegmentedPillBar(
                        options = DrugLabStudioTab.entries,
                        selected = activeTab,
                        labelOf = { it.label },
                        onSelect = { activeTab = it },
                        testTagOf = { "drug_lab_tab_${it.name.lowercase()}" }
                    )
                }

                when (activeTab) {
                    DrugLabStudioTab.DRUGS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "drug_search_and_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = drugQuery,
                                        onValueChange = { drugQuery = it },
                                        placeholder = { Text("Search drug, antidote, toxicity (e.g., Heparin, Phentolamine, MgSO4)...") },
                                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                        trailingIcon = {
                                            if (drugQuery.isNotEmpty()) {
                                                IconButton(onClick = { drugQuery = "" }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = editorial.acidLimeForeground,
                                            unfocusedBorderColor = editorial.borderSubtle
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("drug_studio_search_input")
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DrugStudioCategory.entries.forEach { cat ->
                                            MonochromeFilterPill(
                                                label = cat.label,
                                                selected = selectedDrugCategory == cat,
                                                onClick = { selectedDrugCategory = cat },
                                                modifier = Modifier.testTag("drug_cat_${cat.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${filteredDrugs.size} high-alert entries shown",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            items(
                                items = filteredDrugs,
                                key = { it.id },
                                contentType = { "drug_card" }
                            ) { entry ->
                                HighAlertDrugCard(entry = entry)
                            }

                            item(key = "drug_bottom_spacer") {
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }
                    }

                    DrugLabStudioTab.LABS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "lab_search_and_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = labQuery,
                                        onValueChange = { labQuery = it },
                                        placeholder = { Text("Search panic lab (e.g., Potassium, Lactate, INR, ANC, Bilirubin)...") },
                                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                        trailingIcon = {
                                            if (labQuery.isNotEmpty()) {
                                                IconButton(onClick = { labQuery = "" }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = editorial.acidLimeForeground,
                                            unfocusedBorderColor = editorial.borderSubtle
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lab_studio_search_input")
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CriticalLabPanel.entries.forEach { panel ->
                                            MonochromeFilterPill(
                                                label = panel.label,
                                                selected = selectedLabPanel == panel,
                                                onClick = { selectedLabPanel = panel },
                                                modifier = Modifier.testTag("lab_panel_${panel.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${filteredLabs.size} critical panic thresholds shown",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            items(
                                items = filteredLabs,
                                key = { it.id },
                                contentType = { "panic_lab_card" }
                            ) { lab ->
                                CriticalLabPanicCard(entry = lab)
                            }

                            item(key = "lab_bottom_spacer") {
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }
                    }

                    DrugLabStudioTab.QUIZ -> {
                        RapidFireDrugLabQuizView(
                            questions = quizQuestions,
                            currentIndex = quizIndex,
                            answers = quizAnswers,
                            finished = quizFinished,
                            onSelectOption = { idx ->
                                val q = quizQuestions.getOrNull(quizIndex) ?: return@RapidFireDrugLabQuizView
                                if (!quizAnswers.containsKey(quizIndex)) {
                                    quizAnswers[quizIndex] = idx
                                    onPracticeAnswer(q.id, idx == q.correctIndex)
                                }
                            },
                            onNext = {
                                if (quizIndex + 1 < quizQuestions.size) {
                                    quizIndex += 1
                                } else {
                                    quizFinished = true
                                }
                            },
                            onRestartNewShuffle = {
                                quizSeed = System.currentTimeMillis()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HighAlertDrugCard(entry: HighAlertDrugEntry) {
    val editorial = MaterialTheme.editorialColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = editorial.cardSurface,
        border = BorderStroke(1.dp, editorial.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drug_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Medication,
                        contentDescription = null,
                        tint = editorial.acidLimeForeground,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = entry.drugName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.drugClass,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = editorial.wrongBg
                ) {
                    Text(
                        text = "HIGH-ALERT",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = editorial.wrongText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Antidote Highlight Pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = editorial.elevatedSurface,
                border = BorderStroke(1.dp, editorial.acidLimeForeground.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "SPECIFIC ANTIDOTE / REVERSAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = editorial.acidLimeForeground
                    )
                    Text(
                        text = entry.specificAntidote,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = entry.antidoteDose,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Therapeutic Range
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "TARGET:",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = editorial.correctText
                )
                Text(
                    text = entry.therapeuticRange,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Toxicity Signs
            Text(
                text = "Toxicity: ${entry.toxicitySigns}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            HorizontalDivider(color = editorial.borderSubtle)

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = editorial.warningText,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
                Text(
                    text = entry.nursingSafetyAlert,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )
            }

            Text(
                text = "NORCET Pearl: ${entry.examPearl}",
                style = MaterialTheme.typography.labelSmall,
                color = editorial.acidLimeForeground,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun CriticalLabPanicCard(entry: CriticalLabEntry) {
    val editorial = MaterialTheme.editorialColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = editorial.cardSurface,
        border = BorderStroke(1.dp, editorial.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("panic_lab_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Biotech,
                        contentDescription = null,
                        tint = editorial.acidLimeForeground,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = entry.analyte,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = editorial.elevatedSurface
                ) {
                    Text(
                        text = entry.unit,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // 3-column Monospace Telemetry Bar: LOW PANIC | NORMAL | HIGH PANIC
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PanicThresholdTile(
                    label = "LOW PANIC",
                    value = entry.criticalLow,
                    isCritical = entry.criticalLow != "N/A",
                    isNormal = false,
                    modifier = Modifier.weight(1f)
                )
                PanicThresholdTile(
                    label = "NORMAL",
                    value = entry.normalRange,
                    isCritical = false,
                    isNormal = true,
                    modifier = Modifier.weight(1.15f)
                )
                PanicThresholdTile(
                    label = "HIGH PANIC",
                    value = entry.criticalHigh,
                    isCritical = entry.criticalHigh != "N/A",
                    isNormal = false,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Bedside Action: ${entry.immediateBedsideAction}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp
            )

            Text(
                text = "Hallmark: ${entry.clinicalHallmark}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun PanicThresholdTile(
    label: String,
    value: String,
    isCritical: Boolean,
    isNormal: Boolean,
    modifier: Modifier = Modifier
) {
    val editorial = MaterialTheme.editorialColors
    val bg = when {
        isCritical -> editorial.wrongBg
        isNormal -> editorial.correctBg
        else -> editorial.elevatedSurface
    }
    val fg = when {
        isCritical -> editorial.wrongText
        isNormal -> editorial.correctText
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RapidFireDrugLabQuizView(
    questions: List<com.example.data.model.DrugLabQuizQuestion>,
    currentIndex: Int,
    answers: Map<Int, Int>,
    finished: Boolean,
    onSelectOption: (Int) -> Unit,
    onNext: () -> Unit,
    onRestartNewShuffle: () -> Unit
) {
    val editorial = MaterialTheme.editorialColors
    if (questions.isEmpty()) return

    val correctCount = answers.entries.count { (qIdx, ansIdx) ->
        questions.getOrNull(qIdx)?.correctIndex == ansIdx
    }

    if (finished) {
        val pct = ((correctCount.toFloat() / questions.size.toFloat()) * 100f).toInt()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "quiz_summary_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = editorial.cardSurface,
                    border = BorderStroke(1.5.dp, editorial.acidLime),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Quiz,
                            contentDescription = null,
                            tint = editorial.acidLimeForeground,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "RAPID-FIRE DRILL COMPLETE",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = editorial.acidLimeForeground
                        )
                        Text(
                            text = "$correctCount / ${questions.size} Correct ($pct%)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "XP awarded for every question answered. Launch a newly shuffled mix of Antidotes, Therapeutic Ranges, and Panic Labs anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onRestartNewShuffle,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = editorial.acidLime,
                                contentColor = editorial.onAcidLime
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("drug_lab_quiz_restart_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Start Fresh Shuffled 10Q Drill", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    val currentQ = questions[currentIndex.coerceIn(0, questions.lastIndex)]
    val selectedOpt = answers[currentIndex]
    val isAnswered = selectedOpt != null
    val letters = listOf("A", "B", "C", "D")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "quiz_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = editorial.elevatedSurface
                    ) {
                        Text(
                            text = "${currentQ.badge} · Q${currentIndex + 1}/${questions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = editorial.acidLimeForeground,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "SCORE $correctCount/${answers.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
                    color = editorial.acidLime,
                    trackColor = editorial.elevatedSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                )
            }
        }

        item(key = "quiz_stem_${currentQ.id}") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = editorial.cardSurface,
                border = BorderStroke(1.dp, editorial.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = currentQ.prompt,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        currentQ.options.forEachIndexed { idx, optText ->
            item(key = "quiz_opt_${currentQ.id}_$idx") {
                val isSelected = selectedOpt == idx
                val isCorrectOption = idx == currentQ.correctIndex
                val borderColor = when {
                    !isAnswered -> editorial.borderSubtle
                    isCorrectOption -> editorial.correctText
                    isSelected -> editorial.wrongText
                    else -> editorial.borderSubtle
                }
                val bgColor = when {
                    !isAnswered -> editorial.cardSurface
                    isCorrectOption -> editorial.correctBg
                    isSelected -> editorial.wrongBg
                    else -> editorial.cardSurface.copy(alpha = 0.65f)
                }

                Surface(
                    onClick = { onSelectOption(idx) },
                    enabled = !isAnswered,
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(if (isAnswered && (isCorrectOption || isSelected)) 1.5.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("drug_lab_quiz_opt_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                isAnswered && isCorrectOption -> editorial.correctText
                                isAnswered && isSelected -> editorial.wrongText
                                else -> editorial.elevatedSurface
                            }
                        ) {
                            Text(
                                text = letters.getOrElse(idx) { "${idx + 1}" },
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isAnswered && (isCorrectOption || isSelected)) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = optText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnswered && isCorrectOption) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Correct",
                                tint = editorial.correctText,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (isAnswered && isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Incorrect",
                                tint = editorial.wrongText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "quiz_rationale_${currentQ.id}") {
            AnimatedVisibility(visible = isAnswered, enter = fadeIn()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = editorial.elevatedSurface,
                        border = BorderStroke(1.dp, editorial.acidLimeForeground.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (selectedOpt == currentQ.correctIndex) "SPOT ON! +XP" else "CLINICAL REVIEW",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedOpt == currentQ.correctIndex) editorial.correctText else editorial.wrongText
                            )
                            Text(
                                text = currentQ.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 19.sp
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestartNewShuffle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("drug_lab_quiz_reshuffle_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "New shuffle", modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = onNext,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = editorial.acidLime,
                                contentColor = editorial.onAcidLime
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("drug_lab_quiz_next_btn")
                        ) {
                            Text(
                                text = if (currentIndex + 1 < questions.size) "Next Question" else "Finish Drill",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
