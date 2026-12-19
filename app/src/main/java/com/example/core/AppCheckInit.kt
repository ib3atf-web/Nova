package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * True only when a real google-services.json was bundled (the google-services
 * plugin then generates the google_app_id string resource). Without it,
 * FirebaseApp.initializeApp(context) returns null and the first Firebase.auth
 * access throws "Default FirebaseApp is not initialized", closing the app on
 * launch. In that case we initialize a placeholder app so optional Firebase
 * calls fail gracefully instead of crashing, and the UI runs in local mode.
 */
fun isFirebaseConfigured(context: Context): Boolean {
    return try {
        val resId = context.resources.getIdentifier(
            "google_app_id", "string", context.packageName
        )
        resId != 0 && context.getString(resId).isNotBlank()
    } catch (e: Exception) {
        false
    }
}

fun ensureFirebaseInitialized(context: Context): Boolean {
    val configured = isFirebaseConfigured(context)
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val app = FirebaseApp.initializeApp(context)
            if (app == null) {
                // No bundled Firebase config: placeholder options keep
                // Firebase.auth / Firestore access from crashing startup.
                // Cloud features stay unavailable until a real
                // google-services.json is added.
                val options = FirebaseOptions.Builder()
                    .setApiKey("nova-local-placeholder")
                    .setApplicationId("1:000000000000:android:0000000000000000000000")
                    .setProjectId("nova-local-placeholder")
                    .build()
                FirebaseApp.initializeApp(context, options)
                Log.w(TAG, "No Firebase config bundled; running in local mode.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Firebase initialization failed; continuing in local mode", e)
    }
    return configured
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (!ensureFirebaseInitialized(context)) {
            // App Check needs a real Firebase project; skip it in local mode.
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the debug token is persisted before provider init.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
