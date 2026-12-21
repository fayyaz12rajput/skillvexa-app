package com.skillvexa.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Central error / redirect / fallback system (v2.0).
 *
 * Nothing in Skillvexa is a dead end: every external page has a primary
 * URL and a fallback URL, every network fetch retries or falls back to
 * bundled/curated data, and every failure shows a plain US-English
 * message with a way forward (Retry / Back / Home). These helpers are
 * internal plumbing only - there is no user-facing system screen.
 */
object Urls {
    const val SITE = "https://fayyaz12rajput.github.io/skillvexa-app/"
    const val REPO = "https://github.com/fayyaz12rajput/skillvexa-app"
    const val RELEASES_LATEST = "$REPO/releases/latest"
    // version.json: primary GitHub Pages, fallback raw file in the repo.
    val VERSION_JSON = listOf(
        SITE + "version.json",
        "https://raw.githubusercontent.com/fayyaz12rajput/skillvexa-app/main/docs/version.json"
    )
    // Legal pages: primary published HTML, fallback markdown source in repo.
    val PRIVACY = listOf(BuildConfig.PRIVACY_POLICY_URL, "$REPO/blob/main/docs/privacy-policy.md", SITE)
    val TERMS = listOf(BuildConfig.TERMS_URL, "$REPO/blob/main/docs/terms.md", SITE)
    val DELETE_ACCOUNT = listOf(BuildConfig.DELETE_ACCOUNT_URL, "$REPO/blob/main/docs/delete-account.md", SITE)
    val UPDATE = listOf(RELEASES_LATEST, SITE)
}

object Fallback {
    fun toast(ctx: Context, message: String) {
        try { Toast.makeText(ctx, message, Toast.LENGTH_LONG).show() } catch (e: Exception) { }
    }

    /**
     * Open the first URL that works. If the primary cannot be opened
     * (no browser, bad link), redirect to the next fallback. If none
     * open, tell the user plainly instead of failing silently.
     */
    fun openFirst(ctx: Context, urls: List<String>, label: String = "page"): Boolean {
        for (url in urls) {
            if (url.isBlank()) continue
            try {
                ctx.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return true
            } catch (e: Exception) { /* try the next fallback */ }
        }
        toast(ctx, "Could not open the $label. Please check your internet connection and try again.")
        return false
    }

    fun openUrl(ctx: Context, primary: String, fallback: String, label: String = "page"): Boolean =
        openFirst(ctx, listOf(primary, fallback), label)

    /** Email with fallback: if no mail app, show the address to copy. */
    fun openEmail(ctx: Context, address: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            toast(ctx, "No email app found. Please email us at $address")
        }
    }

    /**
     * Fetch text from the first URL that answers (primary, then each
     * fallback). Returns null when every source fails, so callers can
     * fall back to bundled data instead of showing a blank screen.
     */
    suspend fun fetchText(urls: List<String>): String? = withContext(Dispatchers.IO) {
        for (url in urls) {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000; conn.readTimeout = 5000
                conn.setRequestProperty("Cache-Control", "no-cache")
                conn.instanceFollowRedirects = true
                if (conn.responseCode in 200..299) {
                    return@withContext conn.inputStream.bufferedReader().use { it.readText() }
                }
            } catch (e: Exception) { /* redirect to next fallback */ }
        }
        null
    }
}

/** Friendly network-error card with Retry - never a blank/black screen. */
@Composable
fun NetworkErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED))
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.CloudOff, null, tint = Purple, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(message, color = Charcoal, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Button(onClick = onRetry, Modifier.height(44.dp)) { Text("Retry") }
        }
    }
}

/** Where a deep link should land inside the app. Unknown links go Home. */
sealed interface DeepTarget {
    data object Home : DeepTarget
    data object Categories : DeepTarget
    data object Enrolled : DeepTarget
    data object Ai : DeepTarget
    data object Menu : DeepTarget
    data object Settings : DeepTarget
    data class Info(val page: String) : DeepTarget
    data class Search(val query: String, val category: String, val language: String) : DeepTarget
    data class CourseLink(val playlistId: String, val title: String, val channel: String) : DeepTarget
}

object DeepLinks {
    private val infoPages = setOf(
        "about", "how_to_learn", "how_to_enroll", "quiz_system",
        "login_system", "search_help", "faq", "contact", "privacy", "terms"
    )

    /**
     * Parse skillvexa://... and https://fayyaz12rajput.github.io/skillvexa-app/...
     * links. Anything unknown or broken redirects to Home - never a crash
     * or a dead screen.
     */
    fun parse(uri: Uri?): DeepTarget {
        if (uri == null) return DeepTarget.Home
        return try {
            val scheme = uri.scheme?.lowercase() ?: ""
            val host = uri.host?.lowercase() ?: ""
            val segments = uri.pathSegments.map { it.lowercase() }
            // Route name: skillvexa://courses -> "courses";
            // https://.../skillvexa-app/courses.html -> "courses".
            val route = when {
                scheme == "skillvexa" -> host.ifBlank { segments.firstOrNull() ?: "" }
                scheme == "https" || scheme == "http" ->
                    segments.lastOrNull { it != "skillvexa-app" }
                        ?.removeSuffix(".html")?.removeSuffix(".md") ?: ""
                else -> return DeepTarget.Home
            }
            fun param(vararg names: String): String =
                names.firstNotNullOfOrNull { uri.getQueryParameter(it)?.takeIf { v -> v.isNotBlank() } } ?: ""
            when (route) {
                "", "home", "index" -> DeepTarget.Home
                "categories", "courses" -> {
                    val q = param("q", "query", "search")
                    if (q.isNotBlank() || param("category").isNotBlank())
                        DeepTarget.Search(q, param("category").ifBlank { "All" }, param("language", "lang").ifBlank { "All" })
                    else DeepTarget.Categories
                }
                "search" -> DeepTarget.Search(
                    param("q", "query"), param("category").ifBlank { "All" },
                    param("language", "lang").ifBlank { "All" }
                )
                "enrolled", "my-courses", "mycourses" -> DeepTarget.Enrolled
                "ai", "ai-tutor", "aitutor" -> DeepTarget.Ai
                "menu" -> DeepTarget.Menu
                "settings" -> DeepTarget.Settings
                "course", "playlist" -> {
                    val pid = param("playlistId", "playlist", "id", "list")
                    if (pid.isBlank()) DeepTarget.Home
                    else DeepTarget.CourseLink(pid, param("title"), param("channel"))
                }
                "privacy", "privacy-policy" -> DeepTarget.Info("privacy")
                "terms" -> DeepTarget.Info("terms")
                "delete-account" -> DeepTarget.Settings
                "about" -> DeepTarget.Info("about")
                "contact" -> DeepTarget.Info("contact")
                "info", "help" -> {
                    val page = param("page").lowercase()
                    if (page in infoPages) DeepTarget.Info(page) else DeepTarget.Home
                }
                else -> DeepTarget.Home // unknown link -> redirect Home
            }
        } catch (e: Exception) {
            DeepTarget.Home
        }
    }
}
