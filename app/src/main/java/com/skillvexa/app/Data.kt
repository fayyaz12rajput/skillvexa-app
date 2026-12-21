package com.skillvexa.app

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/**
 * One course = one YouTube playlist.
 * [searchQuery] blank  -> [playlistId] is a direct, verified playlist ID.
 * [searchQuery] filled -> seed catalogue entry that is resolved to a real playlist
 *                         at runtime via YouTube Data API search (no invented IDs).
 */
data class Course(
    val playlistId: String, val title: String, val channel: String,
    val category: String, val thumbnail: String, val description: String,
    val learn: List<String>, val videoCount: Int = 0,
    val language: String = "English", val country: String = "",
    val searchQuery: String = ""
) {
    val isSearchResolved get() = searchQuery.isNotBlank()
}
data class Lesson(val videoId: String, val title: String, val thumbnail: String)
data class Enrollment(
    val playlistId: String, val title: String, val channel: String,
    val thumbnail: String, val total: Int, val completed: Set<String>,
    val quizScore: Int = -1
) {
    val percent get() = if (total <= 0) 0 else (completed.size * 100 / total).coerceIn(0, 100)
}

object Seed {
    val languages = listOf("All", "English", "Hindi", "Urdu", "Arabic", "Spanish")
    val categories = listOf(
        "All", "Programming", "Graphic Designing", "Video Editing", "Web/App Dev",
        "Freelancing", "Business/Marketing", "English Speaking", "Data/AI",
        "Office/Excel", "Photography", "Music", "School/College"
    )
    // Live-discovery query preset per category (used with relevanceLanguage/regionCode).
    val categoryQueries = mapOf(
        "All" to "full course", "Programming" to "programming full course",
        "Graphic Designing" to "graphic designing full course",
        "Video Editing" to "video editing full course",
        "Web/App Dev" to "web development full course",
        "Freelancing" to "freelancing full course",
        "Business/Marketing" to "digital marketing full course",
        "English Speaking" to "spoken English full course",
        "Data/AI" to "data science machine learning full course",
        "Office/Excel" to "Microsoft Excel full course",
        "Photography" to "photography full course",
        "Music" to "music production full course",
        "School/College" to "school college full course lectures"
    )

    private fun direct(id: String, title: String, channel: String, cat: String, lang: String, country: String, desc: String, learn: List<String>) =
        Course(id, title, channel, cat, "", desc, learn, 0, lang, country, "")

    private fun searchCourse(id: String, title: String, channel: String, cat: String, lang: String, country: String, query: String) =
        Course(id, title, channel, cat, "",
            "$title by $channel ($lang). Lessons load from the official YouTube playlist.",
            listOf("Complete playlist lessons in order", "Learn from $channel", "Practice with every video", "Final quiz at the end"),
            0, lang, country, query)

    val courses = listOf(
        // ---- Direct verified playlist IDs (7) ----
        direct("PLoSWVnSA9vG9qV0CVCpg5WwEy3LiP7udY", "Beginner Python Tutorials", "freeCodeCamp.org", "Programming", "English", "USA", "Learn Python from scratch with freeCodeCamp.", listOf("Python basics", "Variables & loops", "Functions", "Projects")),
        direct("PLu0W_9lII9agICnT8t4iYVSZ3eykIAOME", "Python Complete Course (Hindi/Urdu)", "CodeWithHarry", "Programming", "Hindi", "India", "Complete Python course by CodeWithHarry.", listOf("Python setup", "Data types", "OOP", "Projects")),
        direct("PLu0W_9lII9agS67Uits0UnJyrYiXhDS6q", "Java Tutorials for Beginners", "CodeWithHarry", "Programming", "Hindi", "India", "Complete Java course for beginners.", listOf("Java basics", "OOP in Java", "Collections", "Practice programs")),
        direct("PLu0W_9lII9ajyk081To1Cbt2eI5913SsL", "JavaScript Tutorials (Hindi/Urdu)", "CodeWithHarry", "Web/App Dev", "Hindi", "India", "JavaScript from beginner to advanced.", listOf("JS basics", "DOM", "Events", "Projects")),
        direct("PLu0W_9lII9agx66oZnT6IyhcMIbUMNMdt", "React JS Tutorials", "CodeWithHarry", "Web/App Dev", "Hindi", "India", "Learn React step by step.", listOf("Components", "Props & state", "Hooks", "React projects")),
        direct("PLW-zSkCnZ-gA5Jn6gZtUa6-aG0OoRZyb6", "Photoshop for Beginners (Urdu/Hindi)", "GFXMentor", "Graphic Designing", "Urdu", "Pakistan", "Adobe Photoshop complete beginner series by GFXMentor.", listOf("Photoshop tools", "Layers", "Retouching", "Design practice")),
        direct("PLW-zSkCnZ-gCq0DjkzY-YapCBEk0lA6lR", "Adobe Illustrator Complete Course", "GFXMentor", "Graphic Designing", "Urdu", "Pakistan", "Adobe Illustrator training by GFXMentor.", listOf("Vector basics", "Pen tool", "Logo design", "Illustration")),
        // ---- Search-resolved catalogue (46): resolved live via YouTube API, no invented IDs ----
        searchCourse("search:english-python-full-course", "Python Full Course", "freeCodeCamp.org", "Programming", "English", "USA", "freeCodeCamp python full course playlist"),
        searchCourse("search:english-java-full-course", "Java Full Course", "Bro Code", "Programming", "English", "USA", "Bro Code Java full course playlist"),
        searchCourse("search:english-c---full-course", "C++ Full Course", "freeCodeCamp.org", "Programming", "English", "USA", "freeCodeCamp C++ full course playlist"),
        searchCourse("search:english-web-development-full-course", "Web Development Full Course", "freeCodeCamp.org", "Web/App Dev", "English", "USA", "freeCodeCamp web development full course playlist"),
        searchCourse("search:english-react-full-course", "React Full Course", "freeCodeCamp.org", "Web/App Dev", "English", "USA", "freeCodeCamp React course playlist"),
        searchCourse("search:english-flutter-app-development", "Flutter App Development", "freeCodeCamp.org", "Web/App Dev", "English", "USA", "freeCodeCamp Flutter course playlist"),
        searchCourse("search:english-graphic-design-full-course", "Graphic Design Full Course", "Envato Tuts+", "Graphic Designing", "English", "Australia", "Envato Tuts graphic design course playlist"),
        searchCourse("search:english-photoshop-full-course", "Photoshop Full Course", "PiXimperfect", "Graphic Designing", "English", "India", "PiXimperfect Photoshop tutorial playlist"),
        searchCourse("search:english-premiere-pro-video-editing", "Premiere Pro Video Editing", "Premiere Gal", "Video Editing", "English", "USA", "Premiere Gal Premiere Pro tutorial playlist"),
        searchCourse("search:english-after-effects-full-course", "After Effects Full Course", "SonduckFilm", "Video Editing", "English", "USA", "SonduckFilm After Effects tutorial playlist"),
        searchCourse("search:english-digital-marketing-full-course", "Digital Marketing Full Course", "Simplilearn", "Business/Marketing", "English", "India", "Simplilearn digital marketing full course playlist"),
        searchCourse("search:english-data-science-full-course", "Data Science Full Course", "freeCodeCamp.org", "Data/AI", "English", "USA", "freeCodeCamp data science course playlist"),
        searchCourse("search:english-machine-learning-course", "Machine Learning Course", "Andrew Ng / DeepLearningAI", "Data/AI", "English", "USA", "Andrew Ng machine learning course playlist"),
        searchCourse("search:english-excel-full-course", "Excel Full Course", "Leila Gharani", "Office/Excel", "English", "Austria", "Leila Gharani Excel tutorial playlist"),
        searchCourse("search:english-english-speaking-course", "English Speaking Course", "English with Lucy", "English Speaking", "English", "UK", "English with Lucy speaking playlist"),
        searchCourse("search:english-photography-full-course", "Photography Full Course", "Peter McKinnon", "Photography", "English", "Canada", "Peter McKinnon photography tutorial playlist"),
        searchCourse("search:english-music-production-course", "Music Production Course", "Andrew Huang", "Music", "English", "Canada", "Andrew Huang music production playlist"),
        searchCourse("search:english-freelancing-full-course", "Freelancing Full Course", "Freelancer / Alex Fasulo", "Freelancing", "English", "USA", "freelancing full course playlist English"),
        searchCourse("search:english-college-physics-course", "College Physics Course", "Professor Dave Explains", "School/College", "English", "USA", "Professor Dave physics course playlist"),
        searchCourse("search:english-ui-ux-design-course", "UI/UX Design Course", "DesignCourse", "Graphic Designing", "English", "USA", "DesignCourse UI UX design playlist"),
        searchCourse("search:hindi-python-course-hindi", "Python Course Hindi", "CodeWithHarry", "Programming", "Hindi", "India", "CodeWithHarry Python course Hindi playlist"),
        searchCourse("search:hindi-java-course-hindi", "Java Course Hindi", "Apna College", "Programming", "Hindi", "India", "Apna College Java course Hindi playlist"),
        searchCourse("search:hindi-web-development-hindi", "Web Development Hindi", "CodeWithHarry", "Web/App Dev", "Hindi", "India", "CodeWithHarry web development Hindi playlist"),
        searchCourse("search:hindi-graphic-designing-hindi", "Graphic Designing Hindi", "GFXMentor", "Graphic Designing", "Hindi", "Pakistan", "GFXMentor graphic designing course playlist"),
        searchCourse("search:hindi-video-editing-hindi", "Video Editing Hindi", "Technical Guruji / Editing", "Video Editing", "Hindi", "India", "video editing full course Hindi playlist Premiere Pro"),
        searchCourse("search:hindi-digital-marketing-hindi", "Digital Marketing Hindi", "WsCube Tech", "Business/Marketing", "Hindi", "India", "WsCube Tech digital marketing course Hindi playlist"),
        searchCourse("search:hindi-excel-course-hindi", "Excel Course Hindi", "Learn More", "Office/Excel", "Hindi", "India", "Excel full course Hindi playlist"),
        searchCourse("search:hindi-english-speaking-hindi", "English Speaking Hindi", "English Connection", "English Speaking", "Hindi", "India", "spoken English course Hindi playlist English Connection"),
        searchCourse("search:hindi-data-science-hindi", "Data Science Hindi", "WsCube Tech", "Data/AI", "Hindi", "India", "WsCube Tech data science Hindi playlist"),
        searchCourse("search:hindi-freelancing-hindi", "Freelancing Hindi", "WsCube Tech", "Freelancing", "Hindi", "India", "freelancing full course Hindi playlist"),
        searchCourse("search:hindi-class-10-maths-hindi", "Class 10 Maths Hindi", "Physics Wallah", "School/College", "Hindi", "India", "Physics Wallah class 10 maths playlist Hindi"),
        searchCourse("search:hindi-photography-hindi", "Photography Hindi", "Photography Course Hindi", "Photography", "Hindi", "India", "photography full course Hindi playlist"),
        searchCourse("search:urdu-python-course-urdu", "Python Course Urdu", "CodeWithHarry / Urdu", "Programming", "Urdu", "Pakistan", "Python full course Urdu playlist"),
        searchCourse("search:urdu-web-development-urdu", "Web Development Urdu", "Urdu Programming", "Web/App Dev", "Urdu", "Pakistan", "web development full course Urdu playlist"),
        searchCourse("search:urdu-graphic-designing-urdu", "Graphic Designing Urdu", "GFXMentor", "Graphic Designing", "Urdu", "Pakistan", "GFXMentor Photoshop Urdu course playlist"),
        searchCourse("search:urdu-video-editing-urdu", "Video Editing Urdu", "Video Editing Urdu", "Video Editing", "Urdu", "Pakistan", "Premiere Pro video editing course Urdu playlist"),
        searchCourse("search:urdu-freelancing-urdu", "Freelancing Urdu", "Hisham Sarwar", "Freelancing", "Urdu", "Pakistan", "Hisham Sarwar freelancing course Urdu playlist"),
        searchCourse("search:urdu-digital-marketing-urdu", "Digital Marketing Urdu", "Digital Marketing Urdu", "Business/Marketing", "Urdu", "Pakistan", "digital marketing full course Urdu playlist"),
        searchCourse("search:urdu-english-speaking-urdu", "English Speaking Urdu", "English Speaking Urdu", "English Speaking", "Urdu", "Pakistan", "spoken English course Urdu playlist"),
        searchCourse("search:urdu-excel-course-urdu", "Excel Course Urdu", "Excel Urdu", "Office/Excel", "Urdu", "Pakistan", "Microsoft Excel full course Urdu playlist"),
        searchCourse("search:urdu-amazon---e-commerce-urdu", "Amazon / E-commerce Urdu", "E-commerce Urdu", "Business/Marketing", "Urdu", "Pakistan", "Amazon VA course Urdu playlist Pakistan"),
        searchCourse("search:urdu-school-maths-urdu", "School Maths Urdu", "Maths Urdu", "School/College", "Urdu", "Pakistan", "class 9 10 maths course Urdu playlist"),
        searchCourse("search:arabic-python-course-arabic", "Python Course Arabic", "Elzero Web School", "Programming", "Arabic", "Egypt", "Elzero Python course Arabic playlist"),
        searchCourse("search:arabic-web-development-arabic", "Web Development Arabic", "Elzero Web School", "Web/App Dev", "Arabic", "Egypt", "Elzero web development Arabic playlist"),
        searchCourse("search:spanish-graphic-design-spanish", "Graphic Design Spanish", "Diseño Gráfico", "Graphic Designing", "Spanish", "Spain", "curso diseño gráfico completo playlist español"),
        searchCourse("search:spanish-python-course-spanish", "Python Course Spanish", "HolaMundo", "Programming", "Spanish", "Chile", "HolaMundo curso Python completo playlist"),
    )
}

object YouTubeApi {
    private val client = OkHttpClient()
    val hasKey get() = BuildConfig.YOUTUBE_API_KEY.isNotBlank()
    /** GET with one automatic retry on connection / server failure. */
    private fun get(url: String): JSONObject? {
        repeat(2) { attempt ->
            try {
                client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (r.isSuccessful) return JSONObject(r.body?.string() ?: "{}")
                    if (r.code < 500) return null // client error: retry will not help
                }
            } catch (e: Exception) {
                if (attempt == 1) return null
            }
        }
        return null
    }

    private fun langCode(language: String) = when (language) {
        "Hindi" -> "hi"; "Urdu" -> "ur"; "Arabic" -> "ar"; "Spanish" -> "es"; else -> "en"
    }
    private fun regionCode(language: String) = when (language) {
        "Hindi" -> "IN"; "Urdu" -> "PK"; "Arabic" -> "SA"; "Spanish" -> "ES"; else -> "US"
    }

    data class Page(val courses: List<Course>, val nextPageToken: String)

    /** Worldwide playlist discovery. language="All" searches English/global. */
    fun searchPlaylists(query: String, category: String, language: String = "All", pageToken: String = ""): Page {
        val key = BuildConfig.YOUTUBE_API_KEY; if (key.isBlank()) return Page(emptyList(), "")
        val lang = if (language == "All") "English" else language
        val suffix = when (lang) {
            "Hindi" -> "Hindi full course"; "Urdu" -> "Urdu full course"
            "Arabic" -> "Arabic full course"; "Spanish" -> "curso completo"; else -> "full course"
        }
        val q = URLEncoder.encode("$query $suffix playlist", "UTF-8")
        // NOTE: videoEmbeddable=true is only valid with type=video in
        // search.list (adding it to type=playlist returns HTTP 400), so
        // playlist search cannot use it. Embed-restricted lessons are
        // filtered in playlistLessons() via videos.list status.embeddable,
        // and the player falls back in-app if one still slips through.
        var url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=playlist" +
            "&maxResults=25&order=relevance&safeSearch=moderate" +
            "&relevanceLanguage=${langCode(lang)}&regionCode=${regionCode(lang)}&q=$q&key=$key"
        if (pageToken.isNotBlank()) url += "&pageToken=$pageToken"
        val json = get(url) ?: return Page(emptyList(), "")
        val items = json.optJSONArray("items") ?: return Page(emptyList(), "")
        val out = mutableListOf<Course>()
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            val pid = it.optJSONObject("id")?.optString("playlistId") ?: continue
            if (pid.isBlank()) continue
            val sn = it.optJSONObject("snippet") ?: continue
            val thumb = sn.optJSONObject("thumbnails")?.optJSONObject("high")?.optString("url")
                ?: sn.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url") ?: ""
            out += Course(pid, sn.optString("title"), sn.optString("channelTitle"), category, thumb,
                sn.optString("description").take(300),
                listOf("Complete playlist lessons in order", "Learn from ${sn.optString("channelTitle")}", "Practice with every video", "Final quiz at the end"),
                0, lang, regionCode(lang), "")
        }
        return Page(out, json.optString("nextPageToken"))
    }

    /** Resolve a search-resolved seed entry to its real playlist (first live result). */
    fun resolveCourse(course: Course): Course {
        if (!course.isSearchResolved || !hasKey) return course
        // Fallback chain: exact query -> title + channel -> category query.
        // If every search fails, return the seed course so the screen
        // shows a clear message with Retry instead of a blank page.
        val found = searchPlaylists(course.searchQuery, course.category, course.language).courses.firstOrNull()
            ?: searchPlaylists("${course.title} ${course.channel}", course.category, course.language).courses.firstOrNull()
            ?: searchPlaylists(Seed.categoryQueries[course.category] ?: course.title, course.category, course.language).courses.firstOrNull()
            ?: return course
        return found.copy(
            title = course.title, category = course.category, language = course.language,
            country = course.country, learn = course.learn,
            description = course.description + " Channel: " + found.channel
        )
    }

    fun playlistLessons(playlistId: String): List<Lesson> {
        val key = BuildConfig.YOUTUBE_API_KEY; if (key.isBlank()) return emptyList()
        if (playlistId.startsWith("search:")) return emptyList()
        val out = mutableListOf<Lesson>(); var page = ""
        repeat(4) {
            val url = "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&maxResults=50&playlistId=$playlistId&key=$key" +
                if (page.isNotEmpty()) "&pageToken=$page" else ""
            val json = get(url) ?: return filterEmbeddable(out, key)
            val items = json.optJSONArray("items") ?: return filterEmbeddable(out, key)
            for (i in 0 until items.length()) {
                val sn = items.optJSONObject(i)?.optJSONObject("snippet") ?: continue
                val vid = sn.optJSONObject("resourceId")?.optString("videoId") ?: continue
                if (vid.isBlank() || sn.optString("title") in listOf("Private video", "Deleted video")) continue
                val thumb = sn.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url") ?: ""
                out += Lesson(vid, sn.optString("title"), thumb)
            }
            page = json.optString("nextPageToken"); if (page.isBlank()) return filterEmbeddable(out, key)
        }
        return filterEmbeddable(out, key)
    }

    /**
     * Skip lessons whose owner disabled embedding (player Error
     * 101/150/152) using videos.list part=status (50 IDs per call).
     * If the check fails, keep all lessons - the player's in-app
     * fallback still plays restricted videos. If every lesson is
     * restricted, keep them too, for the same reason (never empty).
     */
    private fun filterEmbeddable(lessons: List<Lesson>, key: String): List<Lesson> {
        if (lessons.isEmpty() || key.isBlank()) return lessons
        val embeddable = mutableSetOf<String>()
        var checked = false
        for (chunk in lessons.chunked(50)) {
            val ids = chunk.joinToString(",") { it.videoId }
            val json = get("https://www.googleapis.com/youtube/v3/videos?part=status&id=$ids&key=$key")
                ?: continue
            val items = json.optJSONArray("items") ?: continue
            checked = true
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                if (it.optJSONObject("status")?.optBoolean("embeddable", true) == true)
                    embeddable += it.optString("id")
            }
        }
        if (!checked) return lessons
        val filtered = lessons.filter { it.videoId in embeddable }
        return if (filtered.isEmpty()) lessons else filtered
    }
}
