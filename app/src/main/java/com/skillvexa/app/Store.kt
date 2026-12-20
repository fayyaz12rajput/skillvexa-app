package com.skillvexa.app

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import org.json.JSONArray
import org.json.JSONObject

/** Local-first store; mirrors to Firestore users/{uid} when signed in + Firebase configured. */
class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("skillvexa", Context.MODE_PRIVATE)

    var fullName: String
        get() = prefs.getString("name", "") ?: ""
        set(v) { prefs.edit().putString("name", v).apply(); syncProfile() }
    var email: String
        get() = prefs.getString("email", "") ?: ""
        set(v) = prefs.edit().putString("email", v).apply()
    var guest: Boolean
        get() = prefs.getBoolean("guest", false)
        set(v) = prefs.edit().putBoolean("guest", v).apply()

    /** Wipe all on-device Skillvexa data (account deletion / sign-out reset). */
    fun clearAll() { prefs.edit().clear().apply() }

    fun enrollments(): MutableMap<String, Enrollment> {
        val raw = prefs.getString("enrollments", "{}") ?: "{}"
        val map = mutableMapOf<String, Enrollment>()
        try {
            val obj = JSONObject(raw)
            for (k in obj.keys()) {
                val o = obj.getJSONObject(k)
                val done = mutableSetOf<String>(); val arr = o.optJSONArray("completed") ?: JSONArray()
                for (i in 0 until arr.length()) done += arr.optString(i)
                map[k] = Enrollment(k, o.optString("title"), o.optString("channel"), o.optString("thumb"),
                    o.optInt("total"), done, o.optInt("quiz", -1))
            }
        } catch (e: Exception) { }
        return map
    }

    fun save(map: Map<String, Enrollment>) {
        val obj = JSONObject()
        for ((k, e) in map) obj.put(k, JSONObject()
            .put("title", e.title).put("channel", e.channel).put("thumb", e.thumbnail)
            .put("total", e.total).put("quiz", e.quizScore)
            .put("completed", JSONArray(e.completed.toList())))
        prefs.edit().putString("enrollments", obj.toString()).apply()
        syncEnrollments(map)
    }

    private fun uid(): String? = try { FirebaseAuth.getInstance().currentUser?.uid } catch (e: Exception) { null }

    fun syncProfile() {
        val id = uid() ?: return
        try {
            FirebaseFirestore.getInstance().collection("users").document(id)
                .set(mapOf("fullName" to fullName, "email" to email), SetOptions.merge())
            // Email-reminder queue doc (backend sender reads this; see README).
            FirebaseFirestore.getInstance().collection("users").document(id)
                .collection("meta").document("reminders")
                .set(mapOf("email" to email, "dailyReminder" to true), SetOptions.merge())
        } catch (e: Exception) { }
    }

    private fun syncEnrollments(map: Map<String, Enrollment>) {
        val id = uid() ?: return
        try {
            val col = FirebaseFirestore.getInstance().collection("users").document(id).collection("enrollments")
            for ((k, e) in map) col.document(k).set(mapOf(
                "title" to e.title, "channel" to e.channel, "thumbnail" to e.thumbnail,
                "total" to e.total, "completed" to e.completed.toList(),
                "percent" to e.percent, "quizScore" to e.quizScore), SetOptions.merge())
        } catch (e: Exception) { }
    }
}
