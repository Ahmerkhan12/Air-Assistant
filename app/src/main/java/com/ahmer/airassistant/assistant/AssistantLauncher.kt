package com.ahmer.airassistant.assistant

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log

sealed class AssistantLaunchResult {
    data object Success : AssistantLaunchResult()
    data object NoAssistantConfigured : AssistantLaunchResult()
    data class Failure(val message: String) : AssistantLaunchResult()
}

class AssistantLauncher(private val context: Context) {

    private val tag = "AssistantLauncher"

    /** Requests a voice command before falling back to the Gemini app. */
    fun launchAssistant(): AssistantLaunchResult {
        val intents = listOf(
            Intent(Intent.ACTION_VOICE_COMMAND),
            Intent("android.intent.action.VOICE_ASSIST").setPackage("com.google.android.googlequicksearchbox"),
            Intent("android.intent.action.VOICE_ASSIST"),
            Intent(Intent.ACTION_ASSIST)
        )

        for (intent in intents) {
            if (tryLaunch(intent)) return AssistantLaunchResult.Success
        }

        val geminiIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (geminiIntent != null && tryLaunch(geminiIntent)) {
            return AssistantLaunchResult.Success
        }

        Log.e(tag, "No voice assistant could be launched.")
        return AssistantLaunchResult.NoAssistantConfigured
    }

    private fun tryLaunch(intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return try {
            context.startActivity(intent)
            Log.d(tag, "Assistant launch requested via ${intent.action}")
            true
        } catch (e: Exception) {
            Log.d(tag, "Assistant launch failed via ${intent.action}: ${e.message}")
            false
        }
    }


    /**
     * Opens Android System Settings directly to the Default Digital Assistant page.
     */
    fun openAssistantSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        )

        for (intent in intents) {
            try {
                context.startActivity(intent)
                return
            } catch (ignored: Exception) {}
        }
    }

    /**
     * Opens Android Accessibility Settings so the user can enable AirAssistant Key Interceptor.
     */
    fun openAccessibilitySettings() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (ignored: Exception) {}
    }
}
