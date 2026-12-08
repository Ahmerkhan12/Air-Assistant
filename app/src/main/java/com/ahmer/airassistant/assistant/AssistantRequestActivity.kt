package com.ahmer.airassistant.assistant

import android.app.Activity
import android.util.Log
import android.widget.Toast

class AssistantRequestActivity : Activity() {
    private var requested = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || requested) return
        requested = true
        val result = AssistantLauncher(this).launchAssistant()
        if (result is AssistantLaunchResult.Failure) {
            Log.w("AssistantLauncher", result.message)
            Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
