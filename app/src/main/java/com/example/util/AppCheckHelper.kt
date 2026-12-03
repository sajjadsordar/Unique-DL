package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private const val HARNESS_META_PREFS = "unique_dl_appcheck_harness_meta"
private const val KEY_HARNESS_TOKEN_VERIFIED = "harness_token_verified_v2"
private const val KEY_CUSTOM_DEBUG_ENABLED = "custom_debug_token_enabled_v1"
private const val KEY_CUSTOM_DEBUG_TOKEN = "custom_debug_token_value_v1"
private const val KEY_GENERATED_DEVICE_UUID = "generated_device_debug_uuid_v1"

private fun ensureFirebaseApp(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    return if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    } else {
        FirebaseApp.getInstance()
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        // 1. Ensure default FirebaseApp is initialized
        val app = ensureFirebaseApp(appContext)
        if (app == null) {
            Log.e(
                TAG,
                "FirebaseApp.initializeApp() returned null. Ensure app/google-services.json is bundled in the APK build."
            )
            return
        }

        val persistenceKey = app.persistenceKey
        val debugPrefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        val metaPrefs = appContext.getSharedPreferences(
            HARNESS_META_PREFS,
            Context.MODE_PRIVATE
        )

        if (BuildConfig.DEBUG) {
            // 2A. Priority 1 (AI Studio Emulator): Read debug token from launch Intent extra and persist synchronously
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            if (!intentDebugToken.isNullOrEmpty()) {
                // CRITICAL: synchronous commit() avoids race conditions before provider reads token
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_HARNESS_TOKEN_VERIFIED, true)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret configured from launch Intent.")
                return
            }

            // 2B. Priority 2 (User-registered Debug Token for sideloaded physical Debug APK)
            val isCustomDebugEnabled = metaPrefs.getBoolean(KEY_CUSTOM_DEBUG_ENABLED, false)
            val customDebugToken = metaPrefs.getString(KEY_CUSTOM_DEBUG_TOKEN, null)?.trim()
            if (isCustomDebugEnabled && !customDebugToken.isNullOrEmpty()) {
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, customDebugToken)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Using user-configured App Check debug token.")
                return
            }

            // 2C. Priority 3 (Verified emulator harness token from earlier launch)
            val isHarnessVerified = metaPrefs.getBoolean(KEY_HARNESS_TOKEN_VERIFIED, false)
            val persistedDebugToken = debugPrefs.getString(DEBUG_SECRET_KEY, null)
            if (isHarnessVerified && !persistedDebugToken.isNullOrEmpty()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Using verified harness App Check debug secret.")
                return
            }

            // 2D. Physical phone default: Clear any unregistered random UUID and attest with reCAPTCHA Enterprise
            if (!persistedDebugToken.isNullOrEmpty()) {
                debugPrefs.edit().remove(DEBUG_SECRET_KEY).commit()
                Log.d(TAG, "Cleared stale unregistered App Check debug UUID on physical device.")
            }

            if (installRecaptchaProvider(appContext)) {
                return
            }

            Log.w(TAG, "No debug token or recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } else {
            // 3. Release: Look up recaptcha_site_key safely
            installRecaptchaProvider(appContext)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun isCustomAppCheckDebugMode(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    val metaPrefs = appContext.getSharedPreferences(HARNESS_META_PREFS, Context.MODE_PRIVATE)
    return metaPrefs.getBoolean(KEY_CUSTOM_DEBUG_ENABLED, false) &&
        !metaPrefs.getString(KEY_CUSTOM_DEBUG_TOKEN, null).isNullOrBlank()
}

fun getOrCreateDeviceDebugToken(context: Context): String {
    val appContext = context.applicationContext ?: context
    val metaPrefs = appContext.getSharedPreferences(HARNESS_META_PREFS, Context.MODE_PRIVATE)
    val savedCustom = metaPrefs.getString(KEY_CUSTOM_DEBUG_TOKEN, null)?.trim()
    if (!savedCustom.isNullOrEmpty()) return savedCustom

    val existingUuid = metaPrefs.getString(KEY_GENERATED_DEVICE_UUID, null)?.trim()
    if (!existingUuid.isNullOrEmpty()) return existingUuid

    val generated = UUID.randomUUID().toString().uppercase()
    metaPrefs.edit().putString(KEY_GENERATED_DEVICE_UUID, generated).commit()
    return generated
}

fun applyCustomAppCheckDebugToken(context: Context, rawToken: String): Boolean {
    val cleaned = rawToken.trim()
    if (cleaned.length < 8) return false
    val appContext = context.applicationContext ?: context
    return try {
        val app = ensureFirebaseApp(appContext) ?: return false
        val debugPrefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        val metaPrefs = appContext.getSharedPreferences(HARNESS_META_PREFS, Context.MODE_PRIVATE)

        debugPrefs.edit().putString(DEBUG_SECRET_KEY, cleaned).commit()
        metaPrefs.edit()
            .putBoolean(KEY_CUSTOM_DEBUG_ENABLED, true)
            .putString(KEY_CUSTOM_DEBUG_TOKEN, cleaned)
            .commit()

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "Applied custom App Check debug token at runtime.")
        true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to apply custom App Check debug token", e)
        false
    }
}

fun resetAppCheckToAutoRecaptcha(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return try {
        val app = ensureFirebaseApp(appContext) ?: return false
        val debugPrefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        val metaPrefs = appContext.getSharedPreferences(HARNESS_META_PREFS, Context.MODE_PRIVATE)

        debugPrefs.edit().remove(DEBUG_SECRET_KEY).commit()
        metaPrefs.edit()
            .putBoolean(KEY_CUSTOM_DEBUG_ENABLED, false)
            .commit()

        installRecaptchaProvider(appContext)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to reset App Check to reCAPTCHA", e)
        false
    }
}

fun verifyAppCheckTokenAsync(onResult: (Boolean, String) -> Unit) {
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(true)
            .addOnSuccessListener { token ->
                val hasToken = token.token.isNotBlank()
                if (hasToken) {
                    onResult(true, "App Check token verified. AI Chat is ready!")
                } else {
                    onResult(false, "Received an empty App Check token from Firebase.")
                }
            }
            .addOnFailureListener { err ->
                Log.e(TAG, "App Check verification failed", err)
                onResult(
                    false,
                    err.localizedMessage ?: "App Check token rejected by Firebase."
                )
            }
    } catch (e: Exception) {
        Log.e(TAG, "App Check verification exception", e)
        onResult(false, e.localizedMessage ?: "Unable to verify App Check token.")
    }
}

private fun installRecaptchaProvider(appContext: Context): Boolean {
    val resId = appContext.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        appContext.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = appContext.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
