package com.skillvexa.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class ChatMsg(val fromUser: Boolean, val text: String)

/**
 * AI Tutor client. NO API key in app. Calls Fayyaz's secure backend proxy
 * (BuildConfig.AI_ENDPOINT) which holds the AI key server-side.
 * POST {question, courseTitle, channel, videoTitle} -> {answer}
 */
object AiTutor {
    private val client = OkHttpClient()
    val configured get() = BuildConfig.AI_ENDPOINT.isNotBlank()

    fun ask(question: String, courseTitle: String, channel: String, videoTitle: String): String {
        if (!configured) return "AI Tutor abhi setup nahi hua. Admin ko backend endpoint lagana hoga (README dekhen). / AI Tutor is not set up yet."
        return try {
            val body = JSONObject()
                .put("question", question).put("courseTitle", courseTitle)
                .put("channel", channel).put("videoTitle", videoTitle)
                .toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(BuildConfig.AI_ENDPOINT).post(body).build()
            client.newCall(req).execute().use { r ->
                val text = r.body?.string() ?: ""
                if (!r.isSuccessful) "AI Tutor se jawab nahi mila (server error ${r.code}). Thodi der baad try karen."
                else JSONObject(text).optString("answer").ifBlank { "AI Tutor ne khaali jawab bheja. Dobara poochhen." }
            }
        } catch (e: Exception) {
            "Internet/server masla hai. Connection check karke dobara try karen."
        }
    }
}
