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
        if (!configured) return "AI Tutor is not set up yet. Please try again later."
        // Retry once on a connection/server failure before giving up.
        val first = askOnce(question, courseTitle, channel, videoTitle)
        return if (first.startsWith("Connection problem") || first.contains("server error"))
            askOnce(question, courseTitle, channel, videoTitle).let {
                if (it.startsWith("Connection problem") || it.contains("server error"))
                    "AI Tutor could not connect. Please check your internet connection and ask again."
                else it
            }
        else first
    }

    private fun askOnce(question: String, courseTitle: String, channel: String, videoTitle: String): String {
        return try {
            val body = JSONObject()
                .put("question", question).put("courseTitle", courseTitle)
                .put("channel", channel).put("videoTitle", videoTitle)
                .toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(BuildConfig.AI_ENDPOINT).post(body).build()
            client.newCall(req).execute().use { r ->
                val text = r.body?.string() ?: ""
                if (!r.isSuccessful) "AI Tutor could not respond (server error ${r.code}). Please try again later."
                else JSONObject(text).optString("answer").ifBlank { "AI Tutor sent an empty response. Please ask again." }
            }
        } catch (e: Exception) {
            "Connection problem. Please check your internet connection and try again."
        }
    }
}
