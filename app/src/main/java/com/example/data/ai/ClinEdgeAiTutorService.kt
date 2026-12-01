package com.example.data.ai

import android.util.Log
import com.example.data.model.Question
import com.example.data.notifications.CloudDoubt
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.Collections

private const val TAG = "ClinEdgeAiTutor"

// Supported Gemini 3.x models via Firebase AI Logic (zero API key required).
// Default primary is gemini-3.8-flash per Firebase AI Logic guidance, with gemini-3.5-flash-lite fallback.
internal const val PRIMARY_AI_MODEL_NAME = "gemini-3.8-flash"
internal const val FALLBACK_AI_MODEL_NAME = "gemini-3.5-flash-lite"

private const val FIRST_TOKEN_WATCHDOG_MS = 22_000L
private const val STREAM_TOTAL_TIMEOUT_MS = 60_000L
private const val UNARY_TIMEOUT_MS = 60_000L
private const val APP_CHECK_RETRY_REFRESH_TIMEOUT_MS = 20_000L
private const val MAX_CACHE_ENTRIES = 40

sealed interface AiTutorUiState {
    data object Idle : AiTutorUiState
    data class Loading(val promptLabel: String = "Analyzing clinical concept...") : AiTutorUiState
    data class Streaming(val text: String, val promptLabel: String = "") : AiTutorUiState
    data class Success(val text: String, val promptLabel: String = "") : AiTutorUiState
    data class Error(val message: String) : AiTutorUiState
}

sealed interface AiStreamEvent {
    data class Status(val message: String) : AiStreamEvent
    data class Partial(val accumulatedText: String) : AiStreamEvent
    data class Completed(val finalText: String) : AiStreamEvent
}

/**
 * Firebase AI Logic clinical tutoring & admin faculty draft service.
 * Strictly uses Firebase.ai with lazy model initialization and App Check — zero API keys.
 *
 * Key reliability guarantees:
 * 1. Uses gemini-3.8-flash as primary (with automatic fallback to gemini-3.5-flash-lite).
 * 2. Does NOT set a tiny maxOutputTokens cap (Gemini 3.x thinking tokens count toward
 *    maxOutputTokens; capping at ~550 starves responses and produces empty output).
 * 3. Acquires App Check tokens cleanly via cached getAppCheckToken(false) so Firebase.ai reuses
 *    the exact cached token without duplicate attestation requests; automatically recovers from
 *    stale in-memory RetryManager "Too many attempts." lockouts via a cooldown-guarded provider
 *    reset, and never masks real underlying attestation errors with force-refresh backoff.
 * 4. Streams via generateContentStream() with a 60s realistic timeout and falls back cleanly
 *    to unary generateContent() / backup model if SSE is buffered or primary model is busy.
 * 5. Preserves CancellationException and surfaces real error details to UI state.
 */
class ClinEdgeAiTutorService internal constructor(
    private val fetchAppCheckToken: suspend (forceRefresh: Boolean) -> String = { forceRefresh ->
        withTimeout(APP_CHECK_RETRY_REFRESH_TIMEOUT_MS) {
            FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await().token
        }
    },
    private val resetAppCheckProvider: () -> Boolean = { resetRecaptchaProviderIfAllowed() },
    private val cooldownRemainingSecondsProvider: () -> Int = { computeRecaptchaResetCooldownRemainingSeconds() },
    private val providerModeProvider: () -> String = { activeAppCheckProviderMode }
) {
    constructor() : this(
        fetchAppCheckToken = { forceRefresh ->
            withTimeout(APP_CHECK_RETRY_REFRESH_TIMEOUT_MS) {
                FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await().token
            }
        },
        resetAppCheckProvider = { resetRecaptchaProviderIfAllowed() },
        cooldownRemainingSecondsProvider = { computeRecaptchaResetCooldownRemainingSeconds() },
        providerModeProvider = { activeAppCheckProviderMode }
    )

    private val explanationCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > MAX_CACHE_ENTRIES
        }
    )

    private val tutorSystemInstruction by lazy {
        content {
            text(
                "You are ClinEdge AI Clinical Tutor, an Indian Nursing Officer exam faculty " +
                    "(AIIMS NORCET, RRB Nursing, ESIC, PGIMER, JIPMER, DSSSB, State CHO). " +
                    "Align with Brunner & Suddarth, Potter & Perry, Dutta OBG, Ghai Pediatrics, Park PSM, and INC guidelines. " +
                    "Be crisp, high-yield, and concise so students can read fast on mobile. Never fabricate doses."
            )
        }
    }

    private val adminSystemInstruction by lazy {
        content {
            text(
                "Draft an official faculty reply for the ClinEdge Nursing Prep Owner Admin to review before sending to a student. " +
                    "Warm, authoritative, textbook-aligned tone (4-7 concise sentences or short bullets). " +
                    "Answer the doubt directly with the key exam takeaway. No bracket placeholders."
            )
        }
    }

    private val primaryTutorModel: GenerativeModel by lazy {
        buildModel(PRIMARY_AI_MODEL_NAME, temp = 0.3f, system = tutorSystemInstruction)
    }

    private val fallbackTutorModel: GenerativeModel by lazy {
        buildModel(FALLBACK_AI_MODEL_NAME, temp = 0.3f, system = tutorSystemInstruction)
    }

    private val primaryAdminDraftModel: GenerativeModel by lazy {
        buildModel(PRIMARY_AI_MODEL_NAME, temp = 0.25f, system = adminSystemInstruction)
    }

    private val fallbackAdminDraftModel: GenerativeModel by lazy {
        buildModel(FALLBACK_AI_MODEL_NAME, temp = 0.25f, system = adminSystemInstruction)
    }

    private fun buildModel(
        modelName: String,
        temp: Float,
        system: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = temp
        },
        systemInstruction = system
    )

    fun explainMcqEvents(
        question: Question,
        selectedOptionIndex: Int?,
        activeExamName: String,
        followUpPrompt: String? = null,
        previousExplanation: String? = null
    ): Flow<AiStreamEvent> = flow {
        val cleanFollowUp = followUpPrompt?.trim().orEmpty()
        val isInitialRequest = cleanFollowUp.isEmpty()
        val cacheKey = "${question.id}|${selectedOptionIndex ?: -1}|$activeExamName"

        if (isInitialRequest) {
            val cached = explanationCache[cacheKey]
            if (!cached.isNullOrBlank()) {
                emit(AiStreamEvent.Completed(cached))
                return@flow
            }
        }

        val optionLetters = listOf("A", "B", "C", "D", "E", "F")
        val optionsBlock = question.options.mapIndexed { idx, opt ->
            val letter = optionLetters.getOrElse(idx) { "${idx + 1}" }
            val marker = buildString {
                if (idx == question.correctIndex) append(" [KEY]")
                if (selectedOptionIndex != null && idx == selectedOptionIndex) append(" [PICKED]")
            }
            "$letter) $opt$marker"
        }.joinToString("\n")

        val prompt = if (isInitialRequest) {
            buildString {
                appendLine("Exam: $activeExamName | Subject: ${question.subject}")
                appendLine("Q: ${question.questionText}")
                appendLine(optionsBlock)
                if (question.explanation.isNotBlank()) {
                    appendLine("Note: ${question.explanation.take(300)}")
                }
                appendLine()
                appendLine("Give a concise, mobile-scannable breakdown under these 3 short headings (max 180 words total):")
                appendLine("1. Core Concept & Priority")
                appendLine("2. Quick Option Elimination (1 short line per option)")
                appendLine("3. Bedside Mnemonic / Exam Trap")
            }
        } else {
            buildString {
                appendLine("MCQ ($activeExamName • ${question.subject}): ${question.questionText}")
                appendLine(optionsBlock)
                if (!previousExplanation.isNullOrBlank()) {
                    appendLine("Prior summary: ${previousExplanation.take(700)}")
                }
                appendLine()
                appendLine("Follow-up: $cleanFollowUp")
                appendLine("Reply concisely in 3-5 crisp bullets with direct nursing exam relevance.")
            }
        }

        val finalText = executeWithAppCheckRecovery(
            prompt = prompt,
            primaryModel = primaryTutorModel,
            fallbackModel = fallbackTutorModel,
            onStatus = { status -> emit(AiStreamEvent.Status(status)) },
            onPartial = { partial -> emit(AiStreamEvent.Partial(partial)) }
        )

        if (isInitialRequest && finalText.isNotBlank()) {
            explanationCache[cacheKey] = finalText
        }
        emit(AiStreamEvent.Completed(finalText))
    }.flowOn(Dispatchers.IO)

    fun explainOptionByOptionEvents(
        question: Question,
        selectedOptionIndex: Int?,
        activeExamName: String
    ): Flow<AiStreamEvent> = flow {
        val cacheKey = "options|${question.id}|${selectedOptionIndex ?: -1}|$activeExamName"
        val cached = explanationCache[cacheKey]
        if (!cached.isNullOrBlank()) {
            emit(AiStreamEvent.Completed(cached))
            return@flow
        }

        val optionLetters = listOf("A", "B", "C", "D", "E", "F")
        val optionsBlock = question.options.mapIndexed { idx, opt ->
            val letter = optionLetters.getOrElse(idx) { "${idx + 1}" }
            val marker = buildString {
                if (idx == question.correctIndex) append(" [CORRECT KEY]")
                if (selectedOptionIndex != null && idx == selectedOptionIndex) append(" [USER PICK]")
            }
            "$letter) $opt$marker"
        }.joinToString("\n")

        val prompt = buildString {
            appendLine("Exam: $activeExamName | Subject: ${question.subject}")
            appendLine("Question: ${question.questionText}")
            appendLine(optionsBlock)
            if (question.explanation.isNotBlank()) {
                appendLine("Reference note: ${question.explanation.take(350)}")
            }
            appendLine()
            appendLine("Provide a clean option-by-option clinical rationale for EVERY option (A, B, C, D) in max 220 words:")
            appendLine("- For the CORRECT option: state why it is the exact priority/right clinical choice.")
            appendLine("- For EACH INCORRECT distractor: explain why it is wrong here AND briefly note when it WOULD be right in another clinical context (if applicable).")
            appendLine("- Finish with 1 short 'Nursing Priority / Exam Pearl' bullet. Keep it crisp and textbook-grounded.")
        }

        val finalText = executeWithAppCheckRecovery(
            prompt = prompt,
            primaryModel = primaryTutorModel,
            fallbackModel = fallbackTutorModel,
            onStatus = { status -> emit(AiStreamEvent.Status(status)) },
            onPartial = { partial -> emit(AiStreamEvent.Partial(partial)) }
        )
        if (finalText.isNotBlank()) {
            explanationCache[cacheKey] = finalText
        }
        emit(AiStreamEvent.Completed(finalText))
    }.flowOn(Dispatchers.IO)

    fun draftAdminDoubtReplyEvents(
        doubt: CloudDoubt
    ): Flow<AiStreamEvent> = flow {
        val prompt = buildString {
            appendLine("Student: ${doubt.studentName.ifBlank { "Aspirant" }} | Exam: ${doubt.examId.ifBlank { "Nursing Officer" }} | Subject: ${doubt.subject}")
            if (doubt.questionPreview.isNotBlank()) {
                appendLine("Linked MCQ: ${doubt.questionPreview.take(300)}")
            }
            appendLine("Doubt: ${doubt.doubtText}")
            appendLine()
            appendLine("Draft a concise, accurate faculty reply:")
        }

        val finalText = executeWithAppCheckRecovery(
            prompt = prompt,
            primaryModel = primaryAdminDraftModel,
            fallbackModel = fallbackAdminDraftModel,
            onStatus = { status -> emit(AiStreamEvent.Status(status)) },
            onPartial = { partial -> emit(AiStreamEvent.Partial(partial)) }
        )
        emit(AiStreamEvent.Completed(finalText))
    }.flowOn(Dispatchers.IO)

    /**
     * Ensures a valid cached App Check token is available (zero extra network calls when cached;
     * single attestation exchange when uncached, which Firebase.ai immediately reuses from cache).
     * If Firebase App Check's internal RetryManager is locked out with "Too many attempts." from
     * an earlier cold-start/offline call, performs a cooldown-guarded provider reset once and
     * retries cleanly without hammering getAppCheckToken(true).
     */
    private suspend fun executeWithAppCheckRecovery(
        prompt: String,
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        onStatus: suspend (String) -> Unit,
        onPartial: suspend (String) -> Unit
    ): String {
        return runWithAppCheckRecovery(
            onStatus = onStatus,
            executeCall = {
                executeModelWithFallback(
                    prompt = prompt,
                    primaryModel = primaryModel,
                    fallbackModel = fallbackModel,
                    onStatus = onStatus,
                    onPartial = onPartial
                )
            }
        )
    }

    internal suspend fun runWithAppCheckRecovery(
        onStatus: suspend (String) -> Unit,
        executeCall: suspend () -> String
    ): String {
        ensureAppCheckTokenReady(onStatus)

        return try {
            executeCall()
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "AI Tutor generation timed out", e)
                throw IllegalStateException("AI Tutor timed out after 60 seconds. Please tap Retry.", e)
            }
            throw e
        } catch (e: Exception) {
            if (!isAppCheckError(e)) {
                Log.e(TAG, "Firebase AI generation failed", e)
                throw mapFriendlyError(e)
            }

            if (isAppCheckBackoffError(e)) {
                Log.w(TAG, "App Check backoff encountered during AI call (${e.message}); attempting provider reset.")
                if (resetAppCheckProvider()) {
                    onStatus("Resetting app verification...")
                    val freshErr = tryAcquireAppCheckToken(forceRefresh = false)
                    if (freshErr != null) {
                        Log.e(TAG, "Fresh App Check token after reset failed", freshErr)
                        throw mapTokenFailureError(freshErr, originalFallbackError = e)
                    }
                    return executeRetryAfterRecovery(executeCall)
                }
                throw buildAppCheckDiagnosticError(e)
            }

            Log.w(TAG, "Backend rejected cached App Check token (${e.message}); attempting one token refresh.")
            onStatus("Refreshing app verification token...")
            val refreshErr = tryAcquireAppCheckToken(forceRefresh = true)
            if (refreshErr != null) {
                Log.e(TAG, "App Check force-refresh failed", refreshErr)
                // Never mask the original backend App Check error with a secondary RetryManager backoff.
                val errorToSurface = if (isAppCheckBackoffError(refreshErr)) e else refreshErr
                throw mapTokenFailureError(errorToSurface, originalFallbackError = e)
            }

            executeRetryAfterRecovery(executeCall)
        }
    }

    private suspend fun ensureAppCheckTokenReady(onStatus: suspend (String) -> Unit) {
        val firstErr = tryAcquireAppCheckToken(forceRefresh = false) ?: return

        if (isAppCheckBackoffError(firstErr)) {
            Log.w(TAG, "Detected stale App Check RetryManager lockout (${firstErr.message}); resetting provider.")
            if (resetAppCheckProvider()) {
                onStatus("Resetting app verification...")
                val postResetErr = tryAcquireAppCheckToken(forceRefresh = false) ?: return
                Log.e(TAG, "App Check attestation failed on fresh provider", postResetErr)
                throw mapTokenFailureError(postResetErr)
            }
            Log.w(TAG, "App Check provider reset is on cooldown; surfacing rate-limit guidance.")
            throw buildAppCheckDiagnosticError(firstErr)
        }

        Log.e(TAG, "App Check token preflight failed", firstErr)
        throw mapTokenFailureError(firstErr)
    }

    private suspend fun executeRetryAfterRecovery(executeCall: suspend () -> String): String {
        return try {
            executeCall()
        } catch (retryErr: CancellationException) {
            if (retryErr is TimeoutCancellationException) {
                throw IllegalStateException("AI Tutor timed out after 60 seconds. Please tap Retry.", retryErr)
            }
            throw retryErr
        } catch (retryErr: Exception) {
            Log.e(TAG, "Firebase AI retry after App Check recovery failed", retryErr)
            if (isAppCheckError(retryErr)) {
                throw buildAppCheckDiagnosticError(retryErr)
            }
            throw mapFriendlyError(retryErr)
        }
    }

    private suspend fun tryAcquireAppCheckToken(forceRefresh: Boolean): Exception? {
        return try {
            val token = fetchAppCheckToken(forceRefresh)
            if (token.isBlank()) {
                IllegalStateException("App Check returned an empty token.")
            } else {
                null
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                IllegalStateException("App verification timed out on this network.", e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            e
        }
    }

    private fun mapTokenFailureError(
        err: Exception,
        originalFallbackError: Exception? = null
    ): Exception {
        if (isNetworkError(err)) {
            return IllegalStateException(
                "No stable internet connection. Check mobile data/Wi-Fi and tap Retry.",
                err
            )
        }
        val chosen = if (isAppCheckBackoffError(err) && originalFallbackError != null && !isAppCheckBackoffError(originalFallbackError)) {
            originalFallbackError
        } else {
            err
        }
        return buildAppCheckDiagnosticError(chosen)
    }

    private suspend fun executeModelWithFallback(
        prompt: String,
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        onStatus: suspend (String) -> Unit,
        onPartial: suspend (String) -> Unit
    ): String {
        onStatus("Generating clinical breakdown...")
        return try {
            streamWithFirstTokenWatchdog(
                model = primaryModel,
                prompt = prompt,
                onPartial = onPartial
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Primary stream timed out; falling back to direct request", e)
                onStatus("Switching to direct AI response...")
                runUnaryWithFallback(prompt, primaryModel, fallbackModel, onStatus)
            } else {
                throw e
            }
        } catch (primaryErr: FirstTokenStalledException) {
            Log.w(TAG, "Primary SSE stalled before first token; trying direct request", primaryErr)
            onStatus("Switching to direct AI response...")
            runUnaryWithFallback(prompt, primaryModel, fallbackModel, onStatus)
        } catch (primaryErr: Exception) {
            if (isAppCheckError(primaryErr) || isNetworkError(primaryErr)) {
                throw primaryErr
            }
            Log.w(TAG, "Primary stream failed (${primaryErr.message}); trying direct & backup model", primaryErr)
            onStatus("Connecting to backup AI model...")
            runUnaryWithFallback(prompt, fallbackModel, primaryModel, onStatus)
        }
    }

    private suspend fun streamWithFirstTokenWatchdog(
        model: GenerativeModel,
        prompt: String,
        onPartial: suspend (String) -> Unit
    ): String = coroutineScope {
        val accumulated = StringBuilder()
        val chunkChannel = Channel<String>(capacity = Channel.UNLIMITED)
        var streamError: Throwable? = null

        val producer = launch {
            try {
                withTimeout(STREAM_TOTAL_TIMEOUT_MS) {
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            chunkChannel.trySend(delta)
                        }
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    streamError = e
                } else {
                    throw e
                }
            } catch (e: Throwable) {
                streamError = e
            } finally {
                chunkChannel.close()
            }
        }

        val firstDelta = try {
            withTimeout(FIRST_TOKEN_WATCHDOG_MS) {
                chunkChannel.receiveCatching().getOrNull()
            }
        } catch (e: TimeoutCancellationException) {
            producer.cancel()
            throw FirstTokenStalledException("No tokens received within ${FIRST_TOKEN_WATCHDOG_MS / 1000}s")
        }

        if (firstDelta == null) {
            producer.join()
            streamError?.let { err ->
                if (err is Exception) throw err
                throw IllegalStateException(err.message ?: "AI stream failed.", err)
            }
            throw IllegalStateException("AI Tutor returned an empty response.")
        }

        accumulated.append(firstDelta)
        onPartial(accumulated.toString())

        for (delta in chunkChannel) {
            accumulated.append(delta)
            onPartial(accumulated.toString())
        }
        producer.join()

        if (accumulated.isBlank()) {
            streamError?.let { err ->
                if (err is Exception) throw err
                throw IllegalStateException(err.message ?: "AI stream failed.", err)
            }
            throw IllegalStateException("AI Tutor returned an empty response.")
        }
        accumulated.toString()
    }

    private suspend fun runUnaryWithFallback(
        prompt: String,
        firstModel: GenerativeModel,
        secondModel: GenerativeModel?,
        onStatus: suspend (String) -> Unit
    ): String {
        var firstError: Exception? = null
        try {
            val response = withTimeout(UNARY_TIMEOUT_MS) {
                firstModel.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isNotBlank()) return text
            firstError = IllegalStateException("AI Tutor returned an empty response.")
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                firstError = IllegalStateException("AI request timed out after 60 seconds.", e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (secondModel == null || isAppCheckError(e) || isNetworkError(e)) {
                throw e
            }
            firstError = e
            Log.w(TAG, "Direct AI request failed (${e.message}); trying secondary model")
        }

        if (secondModel != null) {
            onStatus("Trying backup AI model...")
            try {
                val response = withTimeout(UNARY_TIMEOUT_MS) {
                    secondModel.generateContent(prompt)
                }
                val text = response.text?.trim().orEmpty()
                if (text.isNotBlank()) return text
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    throw IllegalStateException("AI Tutor timed out after 60 seconds. Please tap Retry.", e)
                }
                throw e
            } catch (e: Exception) {
                throw e
            }
        }
        throw firstError ?: IllegalStateException("AI Tutor returned an empty response. Please tap Retry.")
    }

    internal fun isAppCheckBackoffError(e: Throwable): Boolean {
        val raw = collectErrorMessages(e)
        return raw.contains("too many attempts", ignoreCase = true) ||
            raw.contains("throttl", ignoreCase = true)
    }

    internal fun isAppCheckError(e: Throwable): Boolean {
        val raw = collectErrorMessages(e)
        return raw.contains("app check", ignoreCase = true) ||
            raw.contains("attestation", ignoreCase = true) ||
            raw.contains("recaptcha", ignoreCase = true) ||
            raw.contains("firebase app check token is invalid", ignoreCase = true) ||
            isAppCheckBackoffError(e)
    }

    internal fun isNetworkError(e: Throwable): Boolean {
        val raw = collectErrorMessages(e)
        return raw.contains("unable to resolve host", ignoreCase = true) ||
            raw.contains("failed to connect", ignoreCase = true) ||
            raw.contains("network is unreachable", ignoreCase = true) ||
            raw.contains("no address associated with hostname", ignoreCase = true)
    }

    private fun collectErrorMessages(e: Throwable): String {
        val sb = StringBuilder()
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 5) {
            val m = cur.message?.trim().orEmpty()
            if (m.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append(" | ")
                sb.append(m)
            }
            cur = cur.cause
            depth++
        }
        return sb.toString()
    }

    internal fun buildAppCheckDiagnosticError(e: Exception): Exception {
        val cleanDetail = collectErrorMessages(e).take(220).trimEnd('.', ' ')
        val mode = providerModeProvider().ifBlank { "uninitialized" }
        if (isAppCheckBackoffError(e)) {
            val waitSec = cooldownRemainingSecondsProvider().coerceAtLeast(15)
            return IllegalStateException(
                "App verification is temporarily rate-limited ($mode). Wait about $waitSec seconds (and disable any VPN/ad-blocker), then tap Retry.",
                e
            )
        }
        val suffix = if (cleanDetail.isNotBlank()) ": $cleanDetail" else ""
        return IllegalStateException(
            "App verification failed ($mode)$suffix. Check your internet connection, disable any VPN/ad-blocker, ensure Google Play Services is updated, and tap Retry.",
            e
        )
    }

    private fun mapFriendlyError(e: Exception): Exception {
        if (e is TimeoutCancellationException) {
            return IllegalStateException(
                "AI Tutor timed out after 60 seconds. Please tap Retry.",
                e
            )
        }
        return when {
            isAppCheckError(e) -> buildAppCheckDiagnosticError(e)
            isNetworkError(e) -> IllegalStateException(
                "No stable internet connection. Check mobile data/Wi-Fi and tap Retry.",
                e
            )
            else -> {
                val detail = collectErrorMessages(e).take(260)
                if (detail.isNotBlank()) IllegalStateException(detail, e) else e
            }
        }
    }

    private class FirstTokenStalledException(message: String) : Exception(message)
}
