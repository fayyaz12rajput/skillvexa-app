package com.skillvexa.app

import android.content.Context
import android.os.Bundle
import com.google.android.gms.ads.AdListener
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance

/**
 * Skillvexa Google Analytics (Firebase Analytics) + Crashlytics + Performance.
 *
 * Privacy rule: events carry only product/usage data (screen, course public
 * title/channel/language/category, counts, scores, ad type). NEVER name,
 * email, password, AI question text, or any personal identifier.
 * All calls are fail-safe: before google-services.json is added (or if
 * Firebase is not initialised) they silently no-op instead of crashing.
 */
object Analytics {
    private var analytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        try {
            analytics = FirebaseAnalytics.getInstance(context.applicationContext)
            analytics?.setAnalyticsCollectionEnabled(true)
            // Crashlytics + Performance start automatically with their SDKs;
            // touch them once so collection is on from first launch.
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
            FirebasePerformance.getInstance().isPerformanceCollectionEnabled = true
        } catch (e: Exception) {
            analytics = null
        }
    }

    private fun clean(value: String) = value.take(100)
    private fun bundle(params: Map<String, Any?>): Bundle = Bundle().apply {
        params.forEach { (k, v) ->
            when (v) {
                is String -> putString(k, clean(v))
                is Int -> putLong(k, v.toLong())
                is Long -> putLong(k, v)
                is Boolean -> putString(k, v.toString())
                is Double -> putDouble(k, v)
                null -> Unit
                else -> putString(k, clean(v.toString()))
            }
        }
    }

    fun log(event: String, params: Map<String, Any?> = emptyMap()) {
        try { analytics?.logEvent(event, bundle(params)) } catch (e: Exception) { }
    }

    private fun userProperty(name: String, value: String) {
        try { analytics?.setUserProperty(name, clean(value)) } catch (e: Exception) { }
    }

    fun appOpen() = log("app_open")

    fun screen(name: String) = log(
        FirebaseAnalytics.Event.SCREEN_VIEW,
        mapOf(FirebaseAnalytics.Param.SCREEN_NAME to name, FirebaseAnalytics.Param.SCREEN_CLASS to "Skillvexa")
    )

    fun login(method: String) = log(FirebaseAnalytics.Event.LOGIN, mapOf(FirebaseAnalytics.Param.METHOD to method))
    fun signUp(method: String) = log(FirebaseAnalytics.Event.SIGN_UP, mapOf(FirebaseAnalytics.Param.METHOD to method))
    fun profileComplete() = log("profile_complete")

    private fun courseParams(c: Course) = mapOf<String, Any?>(
        "course_id" to c.playlistId, "course_title" to c.title, "channel" to c.channel,
        "language" to c.language, "category" to c.category
    )

    fun courseView(c: Course) {
        log("course_view", courseParams(c))
        userProperty("preferred_language", c.language)
        userProperty("preferred_category", c.category)
    }

    // Search TEXT is not sent to Analytics (data minimisation); only length.
    fun courseSearch(query: String, language: String, category: String) = log(
        "course_search",
        mapOf("query_length" to query.length, "language" to language, "category" to category)
    )

    fun languageSection(language: String) {
        log("language_section", mapOf("language" to language))
        userProperty("preferred_language", language)
    }

    fun categorySelect(category: String) {
        log("category_select", mapOf("category" to category))
        userProperty("preferred_category", category)
    }

    fun enroll(c: Course) = log("enroll", courseParams(c))

    fun lessonStart(c: Course, lesson: Lesson, index: Int) = log(
        "lesson_start", courseParams(c) + mapOf("lesson_index" to index, "video_id" to lesson.videoId)
    )

    fun lessonComplete(c: Course, lesson: Lesson, index: Int) = log(
        "lesson_complete", courseParams(c) + mapOf("lesson_index" to index, "video_id" to lesson.videoId)
    )

    fun courseComplete(c: Course) = log("course_complete", courseParams(c))

    fun quizStart(c: Course, questions: Int) =
        log("quiz_start", courseParams(c) + mapOf("questions" to questions))

    fun quizComplete(c: Course, score: Int, pass: Boolean, questions: Int) = log(
        "quiz_complete",
        courseParams(c) + mapOf("score" to score, "pass" to pass, "questions" to questions)
    )

    /** Question TEXT is never sent — only length/context flags. */
    fun aiTutorQuestion(questionLength: Int, hasCourse: Boolean, hasVideo: Boolean) = log(
        "ai_tutor_question",
        mapOf("question_length" to questionLength, "has_course" to hasCourse, "has_video" to hasVideo)
    )

    fun adEvent(adType: String, action: String) =
        log("ad_$action", mapOf("ad_type" to adType, "ad_action" to action))

    /** Banner/square listener: impression + click (ad_impression / ad_click). */
    fun adListener(adType: String): AdListener = object : AdListener() {
        override fun onAdImpression() = adEvent(adType, "impression")
        override fun onAdClicked() = adEvent(adType, "click")
    }
}
