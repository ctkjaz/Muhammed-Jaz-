package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "ClinEdgeAppCheck"
internal const val EXTRA_DEBUG_TOKEN = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val TOKEN_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "clinedge_appcheck_meta"
private const val KEY_HARNESS_DEBUG_ACTIVE = "harness_debug_token_active"
private const val KEY_LAST_PROVIDER_MODE = "last_appcheck_provider_mode"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal const val MODE_DEBUG_HARNESS = "debug_harness"
internal const val MODE_RECAPTCHA = "recaptcha"
internal const val MODE_DEBUG_FALLBACK = "debug_fallback"
internal const val RECAPTCHA_RESET_COOLDOWN_MS = 15_000L

@Volatile
internal var activeAppCheckProviderMode: String = ""
    private set

@Volatile
private var appCheckInstalledForProcess: Boolean = false

@Volatile
private var initializedAppContext: Context? = null

@Volatile
private var configuredRecaptchaSiteKey: String = ""

@Volatile
private var lastRecaptchaResetElapsedMs: Long = Long.MIN_VALUE

private val resetLock = Any()

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase calls.
 * Must be called in MainActivity.onCreate() immediately after super.onCreate(), and
 * again in MainActivity.onNewIntent() if a fresh FIREBASE_APPCHECK_DEBUG_TOKEN extra arrives.
 *
 * Strategy:
 * - Debug + FIREBASE_APPCHECK_DEBUG_TOKEN intent extra (AI Studio streaming emulator / test harness):
 *   synchronously persists DEBUG_SECRET via .commit() and installs DebugAppCheckProviderFactory.
 * - Debug on an emulator relaunched without intent extra: reuses the previously committed harness
 *   debug token with DebugAppCheckProviderFactory.
 * - Physical Android devices installing a sideloaded Debug APK (no harness token) AND all Release
 *   builds: installs RecaptchaAppCheckProviderFactory with the provisioned recaptcha_site_key,
 *   clearing any stale cached token store when switching providers.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext
        initializedAppContext = appContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        val firebaseApp = FirebaseApp.getInstance()
        val appCheck = FirebaseAppCheck.getInstance()
        val persistenceKey = firebaseApp.persistenceKey
        val metaPrefs = appContext.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
        val incomingDebugToken = if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_DEBUG_TOKEN)?.trim().orEmpty()
        } else {
            ""
        }

        // Avoid redundant provider re-installation on Activity recreations unless a fresh token arrived.
        if (appCheckInstalledForProcess && incomingDebugToken.isEmpty()) {
            return
        }

        if (BuildConfig.DEBUG) {
            val debugStorePrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            if (incomingDebugToken.isNotEmpty()) {
                // CRITICAL: synchronous commit() before installing DebugAppCheckProviderFactory
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, incomingDebugToken)
                    .commit()
                clearStaleTokenStoreIfProviderChanged(
                    appContext = appContext,
                    persistenceKey = persistenceKey,
                    metaPrefs = metaPrefs,
                    newMode = MODE_DEBUG_HARNESS,
                    forceClear = true
                )
                metaPrefs.edit()
                    .putBoolean(KEY_HARNESS_DEBUG_ACTIVE, true)
                    .putString(KEY_LAST_PROVIDER_MODE, MODE_DEBUG_HARNESS)
                    .commit()
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                activeAppCheckProviderMode = MODE_DEBUG_HARNESS
                appCheckInstalledForProcess = true
                Log.d(TAG, "App Check debug secret committed; DebugAppCheckProviderFactory installed.")
                return
            }

            val storedDebugSecret = debugStorePrefs.getString(DEBUG_SECRET_KEY, "").orEmpty().trim()
            val hasHarnessToken = metaPrefs.getBoolean(KEY_HARNESS_DEBUG_ACTIVE, false)
            if (isRunningOnEmulator() && hasHarnessToken && storedDebugSecret.isNotEmpty()) {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                activeAppCheckProviderMode = MODE_DEBUG_HARNESS
                appCheckInstalledForProcess = true
                Log.d(TAG, "Reusing persisted emulator harness debug token for App Check.")
                return
            }

            // Physical device running sideloaded debug APK: use real reCAPTCHA Enterprise attestation.
            if (!isRunningOnEmulator() && hasHarnessToken) {
                // Clear any emulator-backed-up harness flag on a real physical device.
                metaPrefs.edit().putBoolean(KEY_HARNESS_DEBUG_ACTIVE, false).commit()
            }
            clearStaleTokenStoreIfProviderChanged(
                appContext = appContext,
                persistenceKey = persistenceKey,
                metaPrefs = metaPrefs,
                newMode = MODE_RECAPTCHA,
                forceClear = false
            )
            if (installRecaptchaProviderIfConfigured(appContext, appCheck)) {
                metaPrefs.edit()
                    .putString(KEY_LAST_PROVIDER_MODE, MODE_RECAPTCHA)
                    .commit()
                activeAppCheckProviderMode = MODE_RECAPTCHA
                appCheckInstalledForProcess = true
                Log.d(TAG, "Installed RecaptchaAppCheckProviderFactory for device attestation.")
                return
            }

            // Fallback when recaptcha_site_key is absent in a local debug environment
            clearStaleTokenStoreIfProviderChanged(
                appContext = appContext,
                persistenceKey = persistenceKey,
                metaPrefs = metaPrefs,
                newMode = MODE_DEBUG_FALLBACK,
                forceClear = false
            )
            metaPrefs.edit()
                .putString(KEY_LAST_PROVIDER_MODE, MODE_DEBUG_FALLBACK)
                .commit()
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            activeAppCheckProviderMode = MODE_DEBUG_FALLBACK
            appCheckInstalledForProcess = true
            Log.w(TAG, "recaptcha_site_key unavailable; fell back to DebugAppCheckProviderFactory.")
        } else {
            clearStaleTokenStoreIfProviderChanged(
                appContext = appContext,
                persistenceKey = persistenceKey,
                metaPrefs = metaPrefs,
                newMode = MODE_RECAPTCHA,
                forceClear = false
            )
            if (installRecaptchaProviderIfConfigured(appContext, appCheck)) {
                metaPrefs.edit()
                    .putString(KEY_LAST_PROVIDER_MODE, MODE_RECAPTCHA)
                    .commit()
                activeAppCheckProviderMode = MODE_RECAPTCHA
                appCheckInstalledForProcess = true
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Re-installs a fresh RecaptchaAppCheckProvider instance when Firebase App Check's internal
 * RetryManager has locked out the process with "Too many attempts." (e.g., after an earlier
 * cold-start or offline attestation hiccup triggered by background Firestore listeners).
 *
 * Strictly cooldown-guarded (15s) so it can never spam attestation exchanges.
 * Returns true if a fresh provider was installed, false if unavailable or on cooldown.
 */
internal fun resetRecaptchaProviderIfAllowed(
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): Boolean {
    synchronized(resetLock) {
        if (activeAppCheckProviderMode != MODE_RECAPTCHA) return false
        val appContext = initializedAppContext ?: return false
        val siteKey = configuredRecaptchaSiteKey.ifBlank { resolveRecaptchaSiteKey(appContext) }
        if (siteKey.isBlank()) return false

        val lastReset = lastRecaptchaResetElapsedMs
        if (lastReset != Long.MIN_VALUE && (nowElapsedMs - lastReset) < RECAPTCHA_RESET_COOLDOWN_MS) {
            Log.w(TAG, "Skipping App Check provider reset (cooldown active).")
            return false
        }

        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val firebaseApp = FirebaseApp.getInstance()
            clearTokenStorePrefs(appContext, firebaseApp.persistenceKey)
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            lastRecaptchaResetElapsedMs = nowElapsedMs
            Log.w(TAG, "Reinstalled fresh RecaptchaAppCheckProviderFactory to clear stale RetryManager backoff.")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reset RecaptchaAppCheckProviderFactory", e)
            false
        }
    }
}

internal fun computeRecaptchaResetCooldownRemainingSeconds(
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): Int {
    val lastReset = lastRecaptchaResetElapsedMs
    if (lastReset == Long.MIN_VALUE) return 0
    val remainingMs = RECAPTCHA_RESET_COOLDOWN_MS - (nowElapsedMs - lastReset)
    return if (remainingMs <= 0L) 0 else ((remainingMs + 999L) / 1000L).toInt()
}

private fun isRunningOnEmulator(): Boolean {
    val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
    val model = Build.MODEL.orEmpty().lowercase()
    val hardware = Build.HARDWARE.orEmpty().lowercase()
    val product = Build.PRODUCT.orEmpty().lowercase()
    val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
    return fingerprint.startsWith("generic") ||
        fingerprint.startsWith("unknown") ||
        fingerprint.contains("emulator") ||
        model.contains("google_sdk") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        hardware.contains("goldfish") ||
        hardware.contains("ranchu") ||
        product.contains("sdk_gphone") ||
        product.contains("emulator") ||
        manufacturer.contains("genymotion")
}

private fun clearStaleTokenStoreIfProviderChanged(
    appContext: Context,
    persistenceKey: String,
    metaPrefs: android.content.SharedPreferences,
    newMode: String,
    forceClear: Boolean
): Boolean {
    val previousMode = metaPrefs.getString(KEY_LAST_PROVIDER_MODE, null)
    if (!forceClear && previousMode == newMode) return false
    val cleared = clearTokenStorePrefs(appContext, persistenceKey)
    if (cleared) {
        Log.d(TAG, "Cleared stale App Check token cache (provider transition: $previousMode -> $newMode).")
    }
    return cleared
}

private fun clearTokenStorePrefs(appContext: Context, persistenceKey: String): Boolean {
    return runCatching {
        val tokenPrefs = appContext.getSharedPreferences(
            "$TOKEN_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        tokenPrefs.edit().clear().commit()
        true
    }.getOrDefault(false)
}

private fun resolveRecaptchaSiteKey(appContext: Context): String {
    val resId = appContext.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        appContext.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return ""
    }
    val siteKey = appContext.getString(resId).trim()
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return ""
    }
    return siteKey
}

private fun installRecaptchaProviderIfConfigured(
    appContext: Context,
    appCheck: FirebaseAppCheck
): Boolean {
    val siteKey = resolveRecaptchaSiteKey(appContext)
    if (siteKey.isBlank()) return false
    configuredRecaptchaSiteKey = siteKey
    appCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
