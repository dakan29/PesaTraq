package ke.pesatrack.app.data.settings

import android.content.Context

/** Remembers the last Insights prompt so a reply shared back can be paired with it. */
class AiInsightsPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("ai_insights_share", Context.MODE_PRIVATE)

    fun awaitingReply(): Boolean = prefs.getBoolean(KEY_AWAITING, false)

    fun lastPrompt(): String = prefs.getString(KEY_PROMPT, "").orEmpty()

    fun markAwaitingReply(prompt: String) {
        prefs.edit()
            .putBoolean(KEY_AWAITING, true)
            .putString(KEY_PROMPT, prompt)
            .apply()
    }

    fun consumeAwaitingReply(): String? {
        if (!awaitingReply()) return null
        val prompt = lastPrompt()
        prefs.edit().putBoolean(KEY_AWAITING, false).apply()
        return prompt
    }

    private companion object {
        const val KEY_AWAITING = "awaiting_reply"
        const val KEY_PROMPT = "prompt"
    }
}
