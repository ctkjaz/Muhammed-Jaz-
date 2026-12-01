package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.os.Build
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

private const val MODE_DEBUG_HARNESS = "debug_harness"
private const val MODE_RECAPTCHA = "recaptcha"
private const val MODE_DEBUG_FALLBACK = "debug_fallback"

@Volatile
internal var activeAppCheckProviderMode: String = ""
    private set

@Volatile
private var appCheckInstalledForProcess: Boolean = false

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
    return runCatching {
        val tokenPrefs = appContext.getSharedPreferences(
            "$TOKEN_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        tokenPrefs.edit().clear().commit()
        Log.d(TAG, "Cleared stale App Check token cache (provider transition: $previousMode -> $newMode).")
        true
    }.getOrDefault(false)
}

private fun installRecaptchaProviderIfConfigured(
    appContext: Context,
    appCheck: FirebaseAppCheck
): Boolean {
    val resId = appContext.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        appContext.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = appContext.getString(resId).trim()
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    appCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
