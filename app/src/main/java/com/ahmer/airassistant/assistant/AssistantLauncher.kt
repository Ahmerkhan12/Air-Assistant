package com.ahmer.airassistant.assistant

import android.app.Activity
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

    fun launchAssistant(): AssistantLaunchResult {
        return try {
            if (context is Activity) {
                if (!context.showAssist(null)) {
                    return AssistantLaunchResult.Failure("Android declined the assistant request.")
                }
            } else {
                context.startActivity(Intent(context, AssistantRequestActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            AssistantLaunchResult.Success
        } catch (e: RuntimeException) {
            Log.w(tag, "Assistant request failed", e)
            AssistantLaunchResult.Failure("Could not request the default assistant.")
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

