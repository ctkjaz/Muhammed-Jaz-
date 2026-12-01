package com.example

import com.example.data.ai.ClinEdgeAiTutorService
import com.example.data.ai.MODE_RECAPTCHA
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiTutorAppCheckRecoveryTest {

    @Test
    fun happyPathUsesCachedTokenOnceAndNeverForceRefreshes() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        var resetCalls = 0
        var aiCalls = 0
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                "valid-token-123"
            },
            resetAppCheckProvider = {
                resetCalls++
                true
            },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val result = service.runWithAppCheckRecovery(
            onStatus = {},
            executeCall = {
                aiCalls++
                "Protozoa are unicellular eukaryotes."
            }
        )

        assertEquals("Protozoa are unicellular eukaryotes.", result)
        assertEquals(listOf(false), forceFlags)
        assertEquals(0, resetCalls)
        assertEquals(1, aiCalls)
    }

    @Test
    fun staleTooManyAttemptsLockoutResetsRecaptchaProviderOnceAndSucceeds() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        val statuses = mutableListOf<String>()
        var resetCalls = 0
        var tokenAttempt = 0
        var aiCalls = 0

        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                tokenAttempt++
                if (tokenAttempt == 1) {
                    throw RuntimeException("Too many attempts.")
                }
                "fresh-token-after-reset"
            },
            resetAppCheckProvider = {
                resetCalls++
                true
            },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val result = service.runWithAppCheckRecovery(
            onStatus = { statuses.add(it) },
            executeCall = {
                aiCalls++
                "1. Core Concept: Protozoa are eukaryotes."
            }
        )

        assertEquals("1. Core Concept: Protozoa are eukaryotes.", result)
        assertEquals(1, resetCalls)
        assertEquals(listOf(false, false), forceFlags)
        assertEquals(1, aiCalls)
        assertTrue(statuses.any { it.contains("Resetting app verification") })
    }

    @Test
    fun tooManyAttemptsOnCooldownDoesNotForceRefreshAndShowsCleanMessage() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                throw RuntimeException("Too many attempts.")
            },
            resetAppCheckProvider = { false },
            cooldownRemainingSecondsProvider = { 12 },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val thrown = runCatching {
            service.runWithAppCheckRecovery(
                onStatus = {},
                executeCall = { "should not execute" }
            )
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(listOf(false), forceFlags)
        val msg = thrown?.message.orEmpty()
        assertTrue("Expected rate-limit guidance, got: $msg", msg.contains("temporarily rate-limited (recaptcha)"))
        assertFalse("Should not contain double dots: $msg", msg.contains(".."))
    }

    @Test
    fun realAttestationErrorSurfacesDirectlyWithoutForceRefreshOrDoublePeriod() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                throw IllegalStateException("Error returned from API. code: 403 body: App attestation failed.")
            },
            resetAppCheckProvider = { true },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val thrown = runCatching {
            service.runWithAppCheckRecovery(
                onStatus = {},
                executeCall = { "should not execute" }
            )
        }.exceptionOrNull()

        assertEquals(listOf(false), forceFlags)
        val msg = thrown?.message.orEmpty()
        assertTrue("Expected original 403 detail, got: $msg", msg.contains("code: 403"))
        assertFalse("Should not contain double dots: $msg", msg.contains(".."))
    }

    @Test
    fun backendRejectionDoesNotMaskRootErrorWhenForceRefreshHitsBackoff() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                if (!force) "cached-token" else throw RuntimeException("Too many attempts.")
            },
            resetAppCheckProvider = { false },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val thrown = runCatching {
            service.runWithAppCheckRecovery(
                onStatus = {},
                executeCall = {
                    throw IllegalStateException("Firebase App Check token is invalid.")
                }
            )
        }.exceptionOrNull()

        assertEquals(listOf(false, true), forceFlags)
        val msg = thrown?.message.orEmpty()
        assertTrue("Expected original backend error preserved, got: $msg", msg.contains("Firebase App Check token is invalid"))
        assertFalse("Should not mask with Too many attempts: $msg", msg.contains("Too many attempts"))
        assertFalse("Should not contain double dots: $msg", msg.contains(".."))
    }

    @Test
    fun backendRejectionRecoversWhenForceRefreshSucceeds() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        var aiCalls = 0
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { force ->
                forceFlags.add(force)
                if (!force) "stale-cached-token" else "fresh-refreshed-token"
            },
            resetAppCheckProvider = { false },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val result = service.runWithAppCheckRecovery(
            onStatus = {},
            executeCall = {
                aiCalls++
                if (aiCalls == 1) {
                    throw IllegalStateException("Firebase App Check token is invalid.")
                }
                "Recovered response"
            }
        )

        assertEquals("Recovered response", result)
        assertEquals(listOf(false, true), forceFlags)
        assertEquals(2, aiCalls)
    }

    @Test
    fun cancellationExceptionIsRethrownImmediately() = runTest {
        val service = ClinEdgeAiTutorService(
            fetchAppCheckToken = { "valid-token" },
            resetAppCheckProvider = { false },
            providerModeProvider = { MODE_RECAPTCHA }
        )

        val thrown = runCatching {
            service.runWithAppCheckRecovery(
                onStatus = {},
                executeCall = { throw CancellationException("user dismissed sheet") }
            )
        }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }
}
