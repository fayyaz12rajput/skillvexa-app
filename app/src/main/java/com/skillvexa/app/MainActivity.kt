package com.skillvexa.app

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Purple = Color(0xFF635BEB); val Navy = Color(0xFF0A1B4D); val Cyan = Color(0xFF06B6D4)
val Gold = Color(0xFFF5B921); val DeepNavy = Color(0xFF060F33); val LightBg = Color(0xFFF6F7FB)
val Charcoal = Color(0xFF111827); val Success = Color(0xFF22C55E)

sealed interface Screen {
    data object Splash : Screen; data object Auth : Screen; data object Profile : Screen
    data object Home : Screen; data object Enrolled : Screen; data object Settings : Screen
    data object Categories : Screen; data object Menu : Screen
    data class Info(val page: String) : Screen
    data class Detail(val course: Course) : Screen
    data class Player(val course: Course, val lessons: List<Lesson>, val index: Int) : Screen
    data class Quiz(val course: Course) : Screen
    data class AiChat(val courseTitle: String, val channel: String, val videoTitle: String) : Screen
    data class MoreCourses(val query: String) : Screen
}

class MainActivity : ComponentActivity() {
    // Deep link waiting to be opened (skillvexa:// or website link).
    private val deepLink = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Crash-safe start: a failing subsystem never blocks the app.
        try { DailyReminderWorker.schedule(this) } catch (e: Exception) { }
        try { Analytics.init(this); Analytics.appOpen() } catch (e: Exception) { }
        try { YouTubeApi.init(this) } catch (e: Exception) { }
        try { Ads.init(this) } catch (e: Exception) { }
        deepLink.value = intent?.data
        setContent { SkillVexaTheme { UpdateGate { App(deepLink.value) { deepLink.value = null } } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = intent.data // handled by App; unknown links redirect Home
    }
}

@Composable fun SkillVexaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Purple, secondary = Cyan, background = LightBg, surface = Color.White, onBackground = Charcoal, onSurface = Charcoal), content = content)
}

@Composable fun App(deepLinkUri: Uri? = null, onDeepLinkHandled: () -> Unit = {}) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var screen by remember { mutableStateOf<Screen>(Screen.Splash) }
    var enrollments by remember { mutableStateOf(store.enrollments()) }
    var homeQuery by remember { mutableStateOf("") }
    var homeCat by remember { mutableStateOf("All") }
    var homeLang by remember { mutableStateOf("All") }
    var homeNonce by remember { mutableStateOf(0) }
    var detailFromEnrolled by remember { mutableStateOf(false) }
    fun logout() { try { FirebaseAuth.getInstance().signOut() } catch (e: Exception) {}; store.email = ""; store.guest = false; screen = Screen.Auth }
    val nav = NavActions(
        home = { screen = Screen.Home },
        categories = { screen = Screen.Categories },
        enrolled = { screen = Screen.Enrolled },
        ai = { screen = Screen.AiChat("", "", "") },
        menu = { screen = Screen.Menu },
        settings = { screen = Screen.Settings },
        info = { screen = Screen.Info(it) },
        topic = { category, query ->
            homeCat = category; homeQuery = query; homeNonce++
            Analytics.categorySelect(category); screen = Screen.Home
        },
        login = { screen = Screen.Auth },
        logout = { logout() }
    )
    fun saveEnroll(m: MutableMap<String, Enrollment>) { enrollments = m; store.save(m) }

    // Deep-link routing with fallback: unknown/broken links redirect Home.
    var pendingDeep by remember { mutableStateOf<DeepTarget?>(null) }
    var started by remember { mutableStateOf(false) }
    fun signedIn(): Boolean = store.guest || store.email.isNotBlank() ||
        try { FirebaseAuth.getInstance().currentUser != null } catch (e: Exception) { false }
    fun applyDeep(target: DeepTarget) {
        when (target) {
            DeepTarget.Home -> screen = Screen.Home
            DeepTarget.Categories -> screen = Screen.Categories
            DeepTarget.Enrolled -> screen = Screen.Enrolled
            DeepTarget.Ai -> screen = Screen.AiChat("", "", "")
            DeepTarget.Menu -> screen = Screen.Menu
            DeepTarget.Settings -> screen = Screen.Settings
            is DeepTarget.Info -> screen = Screen.Info(target.page)
            is DeepTarget.Search -> {
                homeQuery = target.query
                homeCat = if (target.category in Seed.categories) target.category else "All"
                homeLang = if (target.language in Seed.languages) target.language else "All"
                homeNonce++; screen = Screen.Home
            }
            is DeepTarget.CourseLink -> {
                val seedCourse = Seed.courses.firstOrNull { it.playlistId == target.playlistId }
                detailFromEnrolled = false
                screen = Screen.Detail(seedCourse ?: Course(
                    target.playlistId, target.title.ifBlank { "Course" }, target.channel,
                    "All", "", "", listOf("Complete playlist lessons in order", "Final quiz at the end")
                ))
            }
        }
    }
    LaunchedEffect(deepLinkUri) {
        if (deepLinkUri != null) {
            pendingDeep = DeepLinks.parse(deepLinkUri)
            onDeepLinkHandled()
            // Already past splash and signed in: open it now. Otherwise it
            // is applied right after the normal start/login routing below.
            if (started && signedIn()) { pendingDeep?.let { applyDeep(it) }; pendingDeep = null }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            try { notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) } catch (e: Exception) { }
        }
        kotlinx.coroutines.delay(1400)
        val user = try { FirebaseAuth.getInstance().currentUser } catch (e: Exception) { null }
        screen = when {
            store.guest -> Screen.Home
            user == null && store.email.isBlank() -> Screen.Auth
            store.fullName.isBlank() -> Screen.Profile
            else -> Screen.Home
        }
        started = true
        if (screen == Screen.Home) pendingDeep?.let { applyDeep(it); pendingDeep = null }
    }
    LaunchedEffect(screen) {
        Analytics.screen(when (screen) {
            Screen.Splash -> "splash"; Screen.Auth -> "auth"; Screen.Profile -> "profile"
            Screen.Home -> "home"; Screen.Enrolled -> "enrolled"; Screen.Settings -> "settings"
            Screen.Categories -> "categories"; Screen.Menu -> "menu"; is Screen.Info -> "info"
            is Screen.Detail -> "course_detail"; is Screen.Player -> "player"
            is Screen.Quiz -> "quiz"; is Screen.AiChat -> "ai_tutor"; is Screen.MoreCourses -> "more_courses"
        })
    }
    // Android back button: step back inside the app; exit only from Home/Auth/Splash.
    BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Auth && screen !is Screen.Splash) {
        screen = when (val s = screen) {
            is Screen.Player -> Screen.Detail(s.course)
            is Screen.Quiz -> Screen.Detail(s.course)
            is Screen.Detail -> if (detailFromEnrolled) Screen.Enrolled else Screen.Home
            is Screen.Info -> Screen.Menu
            Screen.Settings -> Screen.Menu
            Screen.Profile -> Screen.Auth
            else -> Screen.Home
        }
    }
    // Swipe left/right between the five main sections, synced with bottom nav.
    val mainIndex = when (val s = screen) {
        Screen.Home -> 0
        Screen.Categories -> 1
        Screen.Enrolled -> 2
        is Screen.AiChat -> if (s.courseTitle.isBlank()) 3 else -1
        Screen.Menu -> 4
        else -> -1
    }
    fun goMain(index: Int) {
        screen = when (index) {
            0 -> Screen.Home
            1 -> Screen.Categories
            2 -> Screen.Enrolled
            3 -> Screen.AiChat("", "", "")
            else -> Screen.Menu
        }
    }
    val swipeModifier = if (mainIndex >= 0) Modifier.pointerInput(mainIndex) {
        var totalDrag = 0f
        detectHorizontalDragGestures(
            onDragStart = { totalDrag = 0f },
            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
            onDragEnd = {
                if (totalDrag < -140f && mainIndex < 4) goMain(mainIndex + 1)
                else if (totalDrag > 140f && mainIndex > 0) goMain(mainIndex - 1)
            }
        )
    } else Modifier
    Surface(Modifier.fillMaxSize().then(swipeModifier), color = LightBg) {
        when (val s = screen) {
            Screen.Splash -> Splash()
            Screen.Auth -> AuthScreen(store,
                onDone = {
                    if (android.os.Build.VERSION.SDK_INT >= 33) { try { notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) } catch (e: Exception) { } }; try { DailyReminderWorker.schedule(ctx) } catch (e: Exception) { }; if (store.fullName.isBlank()) screen = Screen.Profile
                    else { screen = Screen.Home; pendingDeep?.let { applyDeep(it); pendingDeep = null } }
                },
                onGuest = {
                    store.guest = true; Analytics.login("guest"); screen = Screen.Home
                    pendingDeep?.let { applyDeep(it); pendingDeep = null }
                })
            Screen.Profile -> ProfileScreen(store) {
                screen = Screen.Home; pendingDeep?.let { applyDeep(it); pendingDeep = null }
            }
            Screen.Home -> HomeScreen(store, enrollments, nav,
                presetQuery = homeQuery, presetCat = homeCat, presetLang = homeLang, presetNonce = homeNonce,
                onLangChange = { homeLang = it },
                onMoreCourses = { screen = Screen.MoreCourses(it) },
                onCourse = { detailFromEnrolled = false; screen = Screen.Detail(it) })
            Screen.Categories -> CategoriesScreen(store, nav, homeLang) { homeLang = it }
            Screen.Menu -> MenuScreen(store, nav)
            is Screen.Info -> InfoScreen(s.page, onBack = { screen = Screen.Menu })
            Screen.Settings -> SettingsScreen(store,
                onBack = { screen = Screen.Home },
                onDeleted = { enrollments = mutableMapOf(); screen = Screen.Auth },
                onLogout = { logout() })
            Screen.Enrolled -> EnrolledScreen(store, nav, enrollments, onBack = { screen = Screen.Home },
                onCourse = { e -> detailFromEnrolled = true; screen = Screen.Detail(Course(e.playlistId, e.title, e.channel, "", e.thumbnail, "", emptyList(), e.total)) })
            is Screen.Detail -> DetailScreen(s.course, enrollments,
                onBack = { screen = if (detailFromEnrolled) Screen.Enrolled else Screen.Home },
                onEnroll = { c, total ->
                    val m = store.enrollments()
                    if (!m.containsKey(c.playlistId)) m[c.playlistId] =
                        Enrollment(c.playlistId, c.title, c.channel, c.thumbnail, total, emptySet())
                    else if (total > 0) m[c.playlistId] = m[c.playlistId]!!.copy(total = total)
                    saveEnroll(m); Analytics.enroll(c)
                },
                onPlay = { c, lessons, idx -> screen = Screen.Player(c, lessons, idx) },
                onQuiz = { c -> screen = Screen.Quiz(c) },
                onAi = { c -> screen = Screen.AiChat(c.title, c.channel, "") })
            is Screen.Player -> PlayerScreen(s.course, s.lessons, s.index, enrollments[s.course.playlistId],
                onBack = { screen = Screen.Detail(s.course) },
                onIndex = { screen = Screen.Player(s.course, s.lessons, it) },
                onComplete = { vid ->
                    val m = store.enrollments(); val e = m[s.course.playlistId]
                    if (e != null) { m[s.course.playlistId] = e.copy(total = s.lessons.size, completed = e.completed + vid); saveEnroll(m) }
                },
                onAi = { screen = Screen.AiChat(s.course.title, s.course.channel, s.lessons.getOrNull(s.index)?.title ?: "") })
            is Screen.Quiz -> QuizScreen(s.course, onBack = { screen = Screen.Detail(s.course) },
                onDone = { score ->
                    val m = store.enrollments(); val e = m[s.course.playlistId]
                    if (e != null) { m[s.course.playlistId] = e.copy(quizScore = score); saveEnroll(m) }
                })
            is Screen.AiChat -> AiChatScreen(s.courseTitle, s.channel, s.videoTitle, nav = if (s.courseTitle.isBlank()) nav else null, onBack = { screen = Screen.Home })
            is Screen.MoreCourses -> MoreCoursesScreen(s.query, onBack = { screen = Screen.Home })
        }
    }
}

@Composable fun Splash() {
    Column(Modifier.fillMaxSize().background(Color.White).padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.logo_splash), null, Modifier.size(280.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.height(8.dp))
        Text("Learn Anything", color = Navy, fontWeight = FontWeight.Bold, fontSize = 30.sp)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.clip(RoundedCornerShape(50.dp)).background(Gold).padding(horizontal = 28.dp, vertical = 10.dp)) {
            Text("100% Free", color = Navy, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
    }
}

@Composable fun AuthScreen(store: Store, onDone: () -> Unit, onGuest: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }; var signup by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }

    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(res.data).getResult(ApiException::class.java)
                val cred = GoogleAuthProvider.getCredential(account.idToken, null)
                FirebaseAuth.getInstance().signInWithCredential(cred).addOnCompleteListener { t ->
                    busy = false
                    if (t.isSuccessful) {
                        store.email = account.email ?: ""; if (store.fullName.isBlank()) store.fullName = account.displayName ?: ""
                        store.syncProfile(); Analytics.login("google"); onDone()
                    } else msg = "Google login fail: ${t.exception?.message}"
                }
            } catch (e: Exception) { busy = false; msg = "Google login fail: ${e.message}" }
        } else { busy = false; msg = "Google sign-in was canceled." }
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(DeepNavy, Navy, Purple)))
        .verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.logo_full), null, Modifier.fillMaxWidth().height(120.dp), contentScale = ContentScale.Fit)
        Text("Learn Anything, 100% Free", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("LEARN  •  GROW  •  SUCCEED", color = Gold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(20.dp)) {
        Text(if (signup) "Create account" else "Welcome back", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("Your Gmail address is your username.", color = Color.Gray); Spacer(Modifier.height(16.dp))
        if (signup) OutlinedTextField(name, { name = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it.trim() }, label = { Text("Gmail") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        if (msg.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            if (email.isBlank() || pass.length < 6) { msg = "Enter your Gmail address and a password of at least 6 characters."; return@Button }
            busy = true
            val auth = FirebaseAuth.getInstance()
            val task = if (signup) auth.createUserWithEmailAndPassword(email, pass) else auth.signInWithEmailAndPassword(email, pass)
            task.addOnCompleteListener { t ->
                busy = false
                if (t.isSuccessful) { store.email = email; if (name.isNotBlank()) store.fullName = name; store.syncProfile(); if (signup) Analytics.signUp("email") else Analytics.login("email"); onDone() }
                else msg = t.exception?.message ?: "Login fail"
            }
        }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy) { Text(if (signup) "Sign up" else "Login") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = {
            // Web client ID: CI secret if set, else the one Firebase generated
            // into resources from google-services.json (default_web_client_id).
            val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.ifBlank {
                try {
                    val resId = ctx.resources.getIdentifier("default_web_client_id", "string", ctx.packageName)
                    if (resId != 0) ctx.getString(resId) else ""
                } catch (e: Exception) { "" }
            }
            if (webClientId.isBlank()) { msg = "Google sign-in is not available yet. Please sign in with your Gmail address."; return@OutlinedButton }
            busy = true; msg = ""
            val opts = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId).requestEmail().build()
            googleLauncher.launch(GoogleSignIn.getClient(ctx, opts).signInIntent)
        }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy) { Text("Continue with Google") }
        TextButton(onClick = { signup = !signup }) { Text(if (signup) "Already have an account? Log in" else "New to SkillVexa? Sign up") }
        OutlinedButton(onClick = onGuest, Modifier.fillMaxWidth().height(50.dp)) { Text("Continue as Guest") }
        Text("Browse courses as a guest. Your progress will be saved on this device only.", color = Color.Gray, fontSize = 12.sp)
        LegalLinks()
        }
        }
    }
}

@Composable fun ProfileScreen(store: Store, onDone: () -> Unit) {
    var name by remember { mutableStateOf(store.fullName) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.logo_icon), null, Modifier.size(110.dp).align(Alignment.CenterHorizontally))
        Text("Complete your profile", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(name, { name = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(store.email, {}, label = { Text("Gmail (username)") }, enabled = false, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Button(onClick = { if (name.isNotBlank()) { store.fullName = name.trim(); store.syncProfile(); Analytics.profileComplete(); onDone() } },
            Modifier.fillMaxWidth().height(52.dp)) { Text("Save & Start Learning") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HomeScreen(store: Store, enrollments: Map<String, Enrollment>, nav: NavActions,
    presetQuery: String = "", presetCat: String = "All", presetLang: String = "All", presetNonce: Int = 0,
    onLangChange: (String) -> Unit = {}, onMoreCourses: (String) -> Unit = {}, onCourse: (Course) -> Unit) {
    var query by remember(presetNonce) { mutableStateOf(presetQuery) }
    var cat by remember(presetNonce) { mutableStateOf(presetCat) }
    var lang by remember(presetNonce, presetLang) { mutableStateOf(presetLang) }
    var courses by remember { mutableStateOf(Seed.courses) }
    var live by remember { mutableStateOf(false) }
    var nextPage by remember { mutableStateOf("") }
    var lastQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun seedFiltered(): List<Course> = Seed.courses.filter {
        (lang == "All" || it.language == lang) &&
        (cat == "All" || it.category == cat) &&
        (query.isBlank() || query.split(" ").any { w -> w.length > 2 &&
            (it.title.contains(w, true) || it.channel.contains(w, true) || it.category.contains(w, true)) })
    }
    fun loadLive(q: String, append: Boolean = false, explicitSearch: Boolean = false) {
        // No API key / offline: curated seed catalogue, filtered locally.
        if (!YouTubeApi.hasKey) {
            courses = seedFiltered(); live = false; nextPage = ""; loadError = false
            if (explicitSearch && q.isNotBlank()) onMoreCourses(q)
            return
        }
        loading = true; lastQuery = q
        scope.launch {
            val page = withContext(Dispatchers.IO) {
                YouTubeApi.searchPlaylists(q, if (cat == "All") "Course" else cat, lang, if (append) nextPage else "")
            }
            if (page.courses.isNotEmpty()) {
                courses = if (append) (courses + page.courses).distinctBy { it.playlistId } else page.courses
                live = true; nextPage = page.nextPageToken; loadError = false
            } else if (!append) {
                // API quota/cache miss or empty explicit search:
                // automatically open more course results inside the app.
                if (explicitSearch && q.isNotBlank()) onMoreCourses(q)
                // Fall back to seed catalogue. Quota/key limits are NOT
                // the user's internet: show seed silently, no scary card.
                courses = seedFiltered(); live = false; nextPage = ""
                loadError = YouTubeApi.lastError == YouTubeApi.ApiError.NETWORK
            } else loadError = YouTubeApi.lastError == YouTubeApi.ApiError.NETWORK
            loading = false
        }
    }
    // Default Home shows the curated catalog instantly with NO API call
    // (search.list = 100 quota units; auto-searching every open burned
    // the daily quota and caused the "could not load" card). Live
    // discovery runs on explicit search, or when a language/category/
    // topic is chosen; results are cached in YouTubeApi per session.
    LaunchedEffect(lang, cat, presetNonce) {
        if (lang == "All" && cat == "All" && query.isBlank()) {
            courses = seedFiltered(); live = false; loadError = false
        } else loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" }, explicitSearch = query.isNotBlank())
    }

    SkillVexaDrawer(store, nav) { openDrawer ->
    Scaffold(topBar = {
        TopAppBar(title = { Text("SkillVexa", fontWeight = FontWeight.Bold, color = Navy) },
            navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } },
            actions = {
            IconButton(onClick = nav.ai) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) }
            IconButton(onClick = nav.enrolled) { Icon(Icons.Default.School, "Enrolled", tint = Purple) }
        })
    }, bottomBar = { Column { BannerAd(); BottomNav("home", nav) } }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top banner ad at the very top of the home list (v1.7).
            // Collapses to 0 height on no-fill, so no blank white area.
            item { BannerAd() }
            item {
                // Slim website-style search bar at the very top, above the hero banner.
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search courses, skills...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, "Search", tint = Purple) },
                    trailingIcon = {
                        IconButton(onClick = {
                            Analytics.courseSearch(query, lang, cat)
                            loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" }, explicitSearch = query.isNotBlank())
                        }) { Icon(Icons.Default.ArrowForward, "Search", tint = Purple) }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        Analytics.courseSearch(query, lang, cat)
                        loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" }, explicitSearch = query.isNotBlank())
                    }),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(DeepNavy, Purple, Color(0xFF8B5CF6)))).padding(20.dp)) {
                    Column {
                        Text("Learn New Skills Today", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        Text("Start learning for free, ${store.fullName.ifBlank { "Learner" }}", color = Color(0xFFE0E7FF))
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = nav.categories, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy),
                            shape = RoundedCornerShape(20.dp)) { Text("Explore Courses  ›", fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBadge(Icons.Default.Category, "12", "Categories", Purple, Modifier.weight(1f))
                    StatBadge(Icons.Default.Language, "10", "Languages", Color(0xFF2563EB), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBadge(Icons.Default.PlayCircle, "10,000+", "Courses", Color(0xFFDB2777), Modifier.weight(1f))
                    StatBadge(Icons.Default.Favorite, "100%", "Free Forever", Success, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureCard(Icons.Default.SmartToy, "AI Tutor", "Get instant help & answers 24/7", Modifier.weight(1f)) { nav.ai() }
                    FeatureCard(Icons.Default.Quiz, "Quiz System", "Test your knowledge & track progress", Modifier.weight(1f)) { nav.info("quiz_system") }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Language Section", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                    Text("See All", color = Purple, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seed.languages.forEach { l ->
                        FilterChip(lang == l, { lang = l; onLangChange(l); Analytics.languageSection(l) }, label = { Text(if (l == "All") "🌍 All Languages" else l, maxLines = 1, softWrap = false) })
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Category", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                    Text("See All", color = Purple, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { nav.categories() })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seed.categories.forEach { c ->
                        FilterChip(cat == c, { cat = c; Analytics.categorySelect(c) }, label = { Text(c, maxLines = 1, softWrap = false) }, leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(16.dp)) })
                    }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    when {
                        live -> "Live YouTube courses • ${if (lang == "All") "All languages" else lang} • $cat"
                        YouTubeApi.hasKey -> "Curated catalog • ${courses.size} courses"
                        else -> "Showing ${Seed.courses.size} curated courses in 10 languages."
                    }, color = Color.Gray, fontSize = 12.sp)
            }
            item { BannerAd(); SquareAd() } // v2.8 middle banner + square, always present
            if (loadError && !loading) item {
                NetworkErrorCard(
                    "No internet connection. Showing the curated catalog instead."
                ) { loadLive(lastQuery.ifBlank { query.ifBlank { Seed.categoryQueries[cat] ?: "full course" } }) }
            }
            itemsIndexed(courses) { idx, c ->
                Column {
                    CourseCard(c, enrollments[c.playlistId]) { onCourse(c) }
                    if ((idx + 1) % 6 == 0) SquareAd()
                }
            }
            if (live && nextPage.isNotBlank()) item {
                Button(onClick = { loadLive(lastQuery, append = true) }, Modifier.fillMaxWidth().height(50.dp), enabled = !loading) {
                    Text(if (loading) "Loading..." else "Load More Courses")
                }
            }
            if (!loading && courses.isEmpty()) item {
                NetworkErrorCard("No courses found in this section. Try another language or category, or tap Retry.") {
                    loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" }, explicitSearch = query.isNotBlank())
                }
            }
            item { BannerAd(); Spacer(Modifier.height(8.dp)) }
        }
    }
    }
}



@Composable fun StatBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(tint), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column { Text(value, fontWeight = FontWeight.Bold, color = Navy, fontSize = 17.sp)
                Text(label, color = Color.Gray, fontSize = 11.sp) }
        }
    }
}

@Composable fun FeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable { onClick() }, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = DeepNavy), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Purple), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(sub, color = Color(0xFFC7D2FE), fontSize = 12.sp)
        }
    }
}

fun categoryIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector = when {
    name.contains("Program", true) || name.contains("Web", true) -> Icons.Default.Code
    name.contains("Graphic", true) || name.contains("Design", true) -> Icons.Default.Palette
    name.contains("Video", true) -> Icons.Default.Movie
    name.contains("Business", true) || name.contains("Marketing", true) -> Icons.Default.TrendingUp
    name.contains("English", true) || name.contains("Language", true) -> Icons.Default.RecordVoiceOver
    name.contains("Data", true) || name.contains("AI", true) -> Icons.Default.Psychology
    name.contains("Photo", true) -> Icons.Default.PhotoCamera
    name.contains("Music", true) -> Icons.Default.MusicNote
    name.contains("Freelanc", true) -> Icons.Default.Work
    name.contains("Office", true) -> Icons.Default.TableChart
    name.contains("School", true) -> Icons.Default.School
    else -> Icons.Default.Category
}

/**
 * More Courses (v2.7): when the API quota/cache cannot serve an
 * explicit search, more course results open automatically in an
 * in-app WebView. Intent/market/app schemes are intercepted so the
 * user never leaves SkillVexa; Back steps back in the WebView
 * first, then returns to Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MoreCoursesScreen(query: String, onBack: () -> Unit) {
    val searchUrl = remember(query) {
        "https://m.youtube.com/results?search_query=" +
            Uri.encode(query.trim() + " full course playlist")
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onBack()
    }
    Scaffold(topBar = { TopAppBar(title = { Text("More Courses", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        bottomBar = { BannerAd() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
        BannerAd(); SquareAd()
        AndroidView(factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                try {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                } catch (e: Exception) { }
                webViewClient = object : WebViewClient() {
                    private fun intercept(view: WebView, rawUrl: String): Boolean {
                        val url = rawUrl.trim()
                        if (url.startsWith("intent://") || url.startsWith("market://") ||
                            url.startsWith("vnd.youtube:") || url.startsWith("youtube:")) {
                            view.loadUrl(searchUrl) // stay inside SkillVexa
                            return true
                        }
                        return false // https pages load inside the app
                    }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        intercept(view, request.url?.toString() ?: "")
                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                        intercept(view, url)
                }
                webChromeClient = WebChromeClient()
                webView = this
                loadUrl(searchUrl)
            }
        }, onRelease = { view ->
            try { view.stopLoading(); view.loadUrl("about:blank"); view.destroy() } catch (e: Exception) { }
            if (webView === view) webView = null
        }, modifier = Modifier.fillMaxWidth().weight(1f))
        }
    }
}

/** Course banner with placeholder fallback if the thumbnail fails to load. */
@Composable fun CourseThumbnail(url: String, modifier: Modifier) {
    var failed by remember(url) { mutableStateOf(url.isBlank()) }
    if (failed) Box(modifier.background(Brush.horizontalGradient(listOf(Purple, Cyan))),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.PlayCircle, null, tint = Color.White, modifier = Modifier.size(48.dp))
    } else AsyncImage(url, null, modifier, contentScale = ContentScale.Crop,
        placeholder = painterResource(R.drawable.logo_icon),
        error = painterResource(R.drawable.logo_icon),
        onError = { failed = true })
}

@Composable fun CourseCard(c: Course, e: Enrollment?, onClick: () -> Unit) {
    fun open() { Analytics.courseView(c); onClick() }
    Card(Modifier.fillMaxWidth().clickable { open() }, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
        Column {
            // Course banner/thumbnail on TOP, full width (v1.6),
            // with placeholder fallback if the image cannot load.
            CourseThumbnail(c.thumbnail, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Column(Modifier.padding(12.dp)) {
                Text(c.title, fontWeight = FontWeight.Bold, color = Navy, maxLines = 2)
                if (c.channel.isNotBlank()) Text("by ${c.channel} • YouTube", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                // Small language label on one side, small Learn More button beside it.
                // No country badge (v1.6).
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    if (c.language.isNotBlank())
                        Badge(containerColor = Purple) { Text(c.language, color = Color.White, fontSize = 10.sp) }
                    else Spacer(Modifier.width(1.dp))
                    Button(onClick = { open() }, Modifier.height(34.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                        Text("Learn More", fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
                if (e != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { e.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = Success)
                    Text("${e.percent}% complete • ${100 - e.percent}% remaining", fontSize = 12.sp, color = Success)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DetailScreen(course: Course, enrollments: Map<String, Enrollment>, onBack: () -> Unit, onEnroll: (Course, Int) -> Unit, onPlay: (Course, List<Lesson>, Int) -> Unit, onQuiz: (Course) -> Unit, onAi: (Course) -> Unit) {
    var effective by remember { mutableStateOf(course) }
    val activity = LocalContext.current as? Activity
    val enrollment = enrollments[effective.playlistId] ?: enrollments[course.playlistId]
    var lessons by remember { mutableStateOf<List<Lesson>>(emptyList()) }; var loading by remember { mutableStateOf(true) }
    var retryNonce by remember { mutableStateOf(0) }
    LaunchedEffect(course.playlistId, retryNonce) {
        loading = true
        effective = withContext(Dispatchers.IO) { YouTubeApi.resolveCourse(course) }
        lessons = withContext(Dispatchers.IO) { YouTubeApi.playlistLessons(effective.playlistId) }
        // Playlist resolve/load fallback: search by course title once more.
        if (lessons.isEmpty() && YouTubeApi.hasKey) {
            val alt = withContext(Dispatchers.IO) {
                YouTubeApi.searchPlaylists(course.title, course.category, course.language)
                    .courses.firstOrNull { it.playlistId != effective.playlistId }
            }
            if (alt != null) {
                val altLessons = withContext(Dispatchers.IO) { YouTubeApi.playlistLessons(alt.playlistId) }
                if (altLessons.isNotEmpty()) { effective = alt.copy(title = course.title); lessons = altLessons }
            }
        }
        loading = false
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Course Detail", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
        actions = { IconButton(onClick = { onAi(effective) }) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) } }) },
        bottomBar = {
            Column {
            BannerAd()
            Column(Modifier.padding(16.dp)) {
                if (enrollment == null) Button(onClick = { onEnroll(effective, lessons.size) }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Purple)) { Text("Enroll Now - Free", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                else {
                    Text("${enrollment.percent}% complete • ${100 - enrollment.percent}% remaining", color = Success, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(progress = { enrollment.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = Success)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { if (lessons.isNotEmpty()) onPlay(effective, lessons, 0) }, Modifier.weight(1f).height(50.dp), enabled = lessons.isNotEmpty()) { Text("Continue Learning") }
                        OutlinedButton(onClick = {
                            // Course 100% complete -> rewarded ad, then quiz opens.
                            if (enrollment.percent >= 100 && activity != null)
                                RewardedAds.showCourseComplete(activity) { onQuiz(effective) }
                            else onQuiz(effective)
                        }, Modifier.weight(1f).height(50.dp)) { Text("Final Quiz") }
                    }
                }
            }
            }
        }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { BannerAd() } // v2.8 top banner
            item {
                CourseThumbnail(effective.thumbnail, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)))
                Text(effective.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text("Course by ${effective.channel} on YouTube • ${effective.language} • ${effective.category} • Videos play in the official YouTube player.", color = Color.Gray)
                if (effective.description.isNotBlank()) Text(effective.description)
                Spacer(Modifier.height(8.dp))
                Text("What you will learn in this course:", fontWeight = FontWeight.Bold, color = Navy)
                effective.learn.forEach { Row { Icon(Icons.Default.CheckCircle, null, tint = Success, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(it) } }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(containerColor = Success) { Text("100% Free", color = Color.White) }
                    if (effective.language.isNotBlank()) Badge(containerColor = Purple) { Text(effective.language, color = Color.White) }
                    if (effective.category.isNotBlank()) Badge(containerColor = Gold) { Text(effective.category, color = Navy) }
                }
                Spacer(Modifier.height(8.dp))
                Text("Course Chapters (${lessons.size} lessons)", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                // Quota/key limits never show an error card: cache/seed
                // serve silently. Only genuine network failure offers Retry.
                if (!loading && lessons.isEmpty() && YouTubeApi.lastError == YouTubeApi.ApiError.NETWORK) NetworkErrorCard(
                    "No internet connection. Lessons will load when you are back online."
                ) { retryNonce++ }
                else if (!loading && lessons.isEmpty()) Text(
                    "Lessons are being prepared. Please open this course again in a little while.",
                    color = Color.Gray)
            }
            item { SquareAd() } // v2.8 square in content
            items(lessons.withIndex().toList()) { (i, l) ->
                val done = enrollment?.completed?.contains(l.videoId) == true
                Column {
                Card(Modifier.fillMaxWidth().clickable(enabled = enrollment != null) { onPlay(effective, lessons, i) },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (done) Icons.Default.CheckCircle else Icons.Default.PlayCircle, null, tint = if (done) Success else Purple)
                        Spacer(Modifier.width(8.dp)); Text("${i + 1}. ${l.title}", maxLines = 2)
                    }
                }
                if ((i + 1) % 5 == 0) BannerAd()
                }
            }
            item { BannerAd(); Spacer(Modifier.height(16.dp)) }
        }
    }
}


/** Full-screen video: landscape + hidden system bars, or restore portrait. */
private fun applyFullScreen(activity: Activity?, enabled: Boolean) {
    val act = activity ?: return
    act.requestedOrientation = if (enabled)
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    WindowCompat.setDecorFitsSystemWindows(act.window, !enabled)
    val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
    if (enabled) {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

/** Bridge from the YouTube IFrame API page back to Compose state. */
private class PlayerBridge(
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit,
    private val onEnded: () -> Unit
) {
    @JavascriptInterface fun ready() { onReady() }
    @JavascriptInterface fun error(code: String) { onError(code) }
    @JavascriptInterface fun ended() { onEnded() }
}

/**
 * Loads the official YouTube IFrame API player full-frame inside the
 * WebView. Base URL is the SkillVexa site and origin its domain so the
 * embed is not rejected (Error 153 / black screen) the way a bare
 * loadUrl(embed) or a mismatched origin is. Ready/error are reported
 * through the JS bridge so the UI can show loading/error text.
 */
private fun loadYouTubeEmbed(view: WebView, videoId: String) {
    val html = """
        <!DOCTYPE html><html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
        <meta name="referrer" content="strict-origin-when-cross-origin">
        <style>*{margin:0;padding:0;box-sizing:border-box}
        html,body{margin:0;padding:0;background:#000;width:100%;height:100%;overflow:hidden}
        body{position:fixed;top:0;left:0;right:0;bottom:0}
        #player{position:absolute;top:0;left:0;right:0;bottom:0;width:100%;height:100%}
        iframe{position:absolute;top:0;left:0;width:100%!important;height:100%!important;border:0;display:block}</style></head>
        <body><div id="player"></div>
        <script src="https://www.youtube.com/iframe_api"></script>
        <script>
        var done=false;var pstate=-1;var readyAt=0;
        function onYouTubeIframeAPIReady(){
          new YT.Player('player',{
            width:'100%',height:'100%',videoId:'$videoId',
            host:'https://www.youtube.com',playerVars:{autoplay:1,mute:0,playsinline:1,rel:0,fs:1,enablejsapi:1,origin:'https://fayyaz12rajput.github.io'},
            events:{
              onReady:function(e){done=true;readyAt=Date.now();setTimeout(function(){if(pstate!==1&&pstate!==3){Android.error('152');}},8000);try{e.target.unMute();e.target.setVolume(100);e.target.playVideo();}catch(err){}Android.ready();},
              onStateChange:function(e){pstate=e.data;if(e.data===0){Android.ended();}},
              onError:function(e){done=true;Android.error(''+e.data);}
            }});
        }
        setTimeout(function(){if(!done){Android.error('152');}},12000);
        </script></body></html>
    """.trimIndent()
    view.loadDataWithBaseURL(
        "https://fayyaz12rajput.github.io/skillvexa-app/", html, "text/html", "UTF-8", null)
}

/**
 * Keeps playback inside the app and on this one video: watch/intent/
 * youtube:// links (e.g. tapping the title or logo in the embed) are
 * blocked instead of leaving for the YouTube app or loading another
 * video. Ordinary https (the embed itself, accounts) loads normally.
 * Returns true when the navigation was handled here.
 */
private fun handlePlayerUrl(rawUrl: String): Boolean {
    val url = rawUrl.trim()
    if (url.isBlank() || url == "about:blank") return false
    if (url.startsWith("intent://") || url.startsWith("market://") ||
        url.startsWith("vnd.youtube:") || url.startsWith("youtube:")) return true
    val isWatchPage = url.contains("youtube.com/watch") || url.contains("youtu.be/") ||
        url.contains("youtube.com/shorts/") || url.contains("youtube.com/live/")
    if (isWatchPage) return true // never open the watch page / next video
    return false
}

/**
 * Fallback watch-page navigation (embed disabled, Error 101/150/152):
 * the m.youtube.com watch page for THIS video loads inside the same
 * WebView; intent/market/youtube-app schemes (e.g. "Open App") are
 * intercepted and redirected back to the in-app watch page, and taps
 * on other videos are blocked so the next video never plays.
 */
private fun handleFallbackUrl(view: WebView, rawUrl: String, videoId: String): Boolean {
    val url = rawUrl.trim()
    if (url.isBlank() || url == "about:blank") return false
    if (url.startsWith("intent://") || url.startsWith("market://") ||
        url.startsWith("vnd.youtube:") || url.startsWith("youtube:")) {
        view.loadUrl("https://m.youtube.com/watch?v=$videoId")
        return true
    }
    val watchId = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
    if ((url.contains("youtube.com/watch") || url.contains("youtu.be/")) &&
        watchId != null && watchId != videoId) return true
    return false
}

/**
 * Lesson screen (v1.7): NO inline player, NO thumbnail/black screen area;
 * banner under the Watch button and another after the buttons.
 * and NO m.youtube.com watch page. Shows only a big red Watch on YouTube
 * button. Tapping Watch shows the interstitial ad first (capped, no-fill
 * skips), then opens the FULL SCREEN landscape in-app YouTube player.
 * When the video ends, the player closes by itself and returns here;
 * the next video never autoplays.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PlayerScreen(course: Course, lessons: List<Lesson>, index: Int, enrollment: Enrollment?, onBack: () -> Unit, onIndex: (Int) -> Unit, onComplete: (String) -> Unit, onAi: () -> Unit) {
    val lesson = lessons.getOrNull(index)
    val activity = LocalContext.current as? Activity
    var fullScreenPlayer by remember(lesson?.videoId) { mutableStateOf(false) }
    LaunchedEffect(lesson?.videoId) { lesson?.let { Analytics.lessonStart(course, it, index) } }
    // Back while the full-screen player is open only closes the player.
    BackHandler(enabled = fullScreenPlayer) { fullScreenPlayer = false }
    if (fullScreenPlayer && lesson != null) {
        FullScreenYouTubePlayer(lesson.videoId, onClose = { fullScreenPlayer = false })
        return
    }
    fun watch() {
        // Ad first (5-10s, existing 1-per-3-min cap, never blocks on
        // no-fill), then the full-screen player opens automatically.
        if (activity != null) InterstitialAds.showBeforeVideo(activity) { fullScreenPlayer = true }
        else fullScreenPlayer = true
    }
    Scaffold(topBar = { TopAppBar(title = { Text(course.title, maxLines = 1, color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
        actions = { IconButton(onClick = onAi) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) } }) },
        bottomBar = { BannerAd() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            if (lesson == null) { Text("Video not found.", Modifier.padding(16.dp)); return@Column }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = { watch() }, Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000))) {
                    Icon(Icons.Default.PlayCircle, null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Watch on YouTube", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                // Banner ad directly under the Watch button (v1.7).
                Spacer(Modifier.height(8.dp))
                BannerAd()
                Spacer(Modifier.height(8.dp))
                Text("${index + 1} / ${lessons.size}", color = Purple, fontWeight = FontWeight.Bold)
                Text(lesson.title, fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                Text("by ${course.channel} • YouTube", color = Color.Gray)
                if (enrollment != null) {
                    LinearProgressIndicator(progress = { enrollment.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = Success)
                    Text("${enrollment.percent}% complete • ${100 - enrollment.percent}% remaining", color = Success)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { if (index > 0) onIndex(index - 1) }, Modifier.weight(1f).height(48.dp), enabled = index > 0, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Previous", maxLines = 1, softWrap = false, fontSize = 13.sp) }
                    Button(onClick = {
                        Analytics.lessonComplete(course, lesson, index)
                        if (enrollment != null && (enrollment.completed + lesson.videoId).size >= lessons.size) Analytics.courseComplete(course)
                        onComplete(lesson.videoId)
                        // Video complete -> interstitial ad -> next lesson screen.
                        // Last video + course 100% -> rewarded ad instead.
                        val willBeComplete = enrollment != null &&
                            (enrollment.completed + lesson.videoId).size >= lessons.size
                        when {
                            willBeComplete && activity != null ->
                                RewardedAds.showCourseComplete(activity) { }
                            index < lessons.lastIndex && activity != null ->
                                InterstitialAds.showAfterVideo(activity) { onIndex(index + 1) }
                            index < lessons.lastIndex -> onIndex(index + 1)
                        }
                    }, Modifier.weight(1.4f).height(48.dp), contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Mark Complete", maxLines = 1, softWrap = false, fontSize = 13.sp) }
                    OutlinedButton(onClick = { if (index < lessons.lastIndex) onIndex(index + 1) }, Modifier.weight(1f).height(48.dp), enabled = index < lessons.lastIndex, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Next", maxLines = 1, softWrap = false, fontSize = 13.sp) }
                }
                Spacer(Modifier.height(10.dp))
                BannerAd()
                SquareAd()
                Spacer(Modifier.height(10.dp))
                Text("Course Chapters", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                lessons.forEachIndexed { i, l ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { onIndex(i) }, shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (i == index) Color(0xFFEDE9FE) else Color.White)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (enrollment?.completed?.contains(l.videoId) == true) Icons.Default.CheckCircle else Icons.Default.PlayCircle, null,
                                tint = if (enrollment?.completed?.contains(l.videoId) == true) Success else Purple)
                            Spacer(Modifier.width(8.dp)); Text("${i + 1}. ${l.title}", maxLines = 2, fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = DeepNavy)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Quiz, null, tint = Gold); Spacer(Modifier.width(10.dp))
                        Column { Text("Final Quiz", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Complete all lessons, then take the quiz to check your ability.", color = Color(0xFFC7D2FE), fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onAi, Modifier.fillMaxWidth()) { Icon(Icons.Default.SmartToy, null); Spacer(Modifier.width(6.dp)); Text("Ask AI Tutor about this video") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Full-screen landscape in-app YouTube IFrame player: autoplays with
 * sound, fills the whole screen, and closes by itself when the video
 * ends (YT.PlayerState.ENDED via the JS bridge) - the next video never
 * plays (rel=0, single videoId). Back / close button also returns to
 * the lesson screen. WebView is destroyed on close so sound stops.
 */
@Composable fun FullScreenYouTubePlayer(videoId: String, onClose: () -> Unit) {
    val activity = LocalContext.current as? Activity
    var playerState by remember(videoId) { mutableStateOf("loading") }
    var reloadNonce by remember { mutableStateOf(0) }
    var fallback by remember(videoId) { mutableStateOf(false) }
    var closed by remember(videoId) { mutableStateOf(false) }
    fun closeOnce() { if (!closed) { closed = true; onClose() } }
    LaunchedEffect(Unit) { applyFullScreen(activity, true) }
    DisposableEffect(Unit) { onDispose { applyFullScreen(activity, false) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                try {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                } catch (e: Exception) { }
                setBackgroundColor(android.graphics.Color.BLACK)
                addJavascriptInterface(PlayerBridge(
                    onReady = { post { playerState = "ready" } },
                    onError = { code -> post {
                        // 101/150/152 = owner disabled embedding:
                        // fall back to the in-app watch page (same
                        // WebView, stays inside SkillVexa).
                        if (code.filter { it.isDigit() } in listOf("101", "150", "152")) {
                            fallback = true; playerState = "fallback"
                        } else if (playerState != "ready" && playerState != "fallback") playerState = "error"
                    } },
                    onEnded = { post { closeOnce() } }
                ), "Android")
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val u = request.url?.toString() ?: ""
                        return if (fallback) handleFallbackUrl(view, u, videoId) else handlePlayerUrl(u)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                        if (fallback) handleFallbackUrl(view, url, videoId) else handlePlayerUrl(url)
                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) playerState = "error"
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    private var customView: View? = null
                    private var callback: CustomViewCallback? = null
                    override fun onShowCustomView(view: View, cb: CustomViewCallback) {
                        val act = ctx as? Activity ?: return
                        if (customView != null) { cb.onCustomViewHidden(); return }
                        customView = view; callback = cb
                        applyFullScreen(act, true)
                        (act.window.decorView as ViewGroup).addView(
                            view, FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                    override fun onHideCustomView() {
                        val act = ctx as? Activity
                        customView?.let { (act?.window?.decorView as? ViewGroup)?.removeView(it) }
                        customView = null
                        applyFullScreen(act, true) // still in full-screen player
                        callback?.onCustomViewHidden(); callback = null
                    }
                }
                tag = "$videoId:$reloadNonce"
                loadYouTubeEmbed(this, videoId)
            }
        }, update = { view ->
            val key = "$videoId:$reloadNonce" + if (fallback) ":fallback" else ""
            if (view.tag != key) {
                view.tag = key
                if (fallback) view.loadUrl("https://m.youtube.com/watch?v=$videoId")
                else loadYouTubeEmbed(view, videoId)
            }
        }, onRelease = { view ->
            try { view.stopLoading(); view.loadUrl("about:blank"); view.destroy() } catch (e: Exception) { }
        }, modifier = Modifier.fillMaxSize())
        if (playerState != "ready" && playerState != "fallback") {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                if (playerState == "loading") {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    Text("Loading video...", color = Color.White)
                } else {
                    Text("Video could not load here. Tap Retry, or go Back and tap Watch on YouTube again.", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { fallback = false; playerState = "loading"; reloadNonce++ }) { Text("Retry") }
                        OutlinedButton(onClick = { closeOnce() }) { Text("Back", color = Color.White) }
                    }
                }
            }
        }
        IconButton(onClick = { closeOnce() },
            Modifier.align(Alignment.TopEnd).padding(12.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))) {
            Icon(Icons.Default.Close, "Close player", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EnrolledScreen(store: Store, nav: NavActions, enrollments: Map<String, Enrollment>, onBack: () -> Unit, onCourse: (Enrollment) -> Unit) {
    SkillVexaDrawer(store, nav) { openDrawer ->
    Scaffold(topBar = { TopAppBar(title = { Text("My Enrolled Courses", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } }) },
        bottomBar = { Column { BannerAd(); BottomNav("enrolled", nav) } }) { pad ->
        if (enrollments.isEmpty()) LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { BannerAd() }; item { Text("You have not enrolled in any courses yet.") }; item { BannerAd(); SquareAd() }; item { BannerAd() } }
        else LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { BannerAd() }
            itemsIndexed(enrollments.values.toList()) { idx, e ->
                Column {
                    CourseCard(Course(e.playlistId, e.title, e.channel, "", e.thumbnail, "", emptyList(), e.total, language = ""), e) { onCourse(e) }
                    if (e.quizScore >= 0) Text("Quiz score: ${e.quizScore}% ${if (e.quizScore > 80) "• Pass ✓" else ""}", color = Success, fontWeight = FontWeight.Bold)
                    // Multiple ads in Enrolled: native after 2nd, square after 4th, alternating.
                    if ((idx + 1) % 4 == 2) NativeAdBox()
                    if ((idx + 1) % 4 == 0) SquareAd()
                }
            }
            item { BannerAd(); SquareAd() } // v2.8 guaranteed middle banner + square
            item { NativeAdBox(); BannerAd() }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun QuizScreen(course: Course, onBack: () -> Unit, onDone: (Int) -> Unit) {
    val questions = remember { QuizBank.forCourse(course) }
    LaunchedEffect(course.playlistId) { Analytics.quizStart(course, questions.size) }
    var answers by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var result by remember { mutableStateOf<Int?>(null) }
    Scaffold(bottomBar = { BannerAd() }, topBar = { TopAppBar(title = { Text("Final Quiz", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text("${course.title} • ${questions.size} questions • Pass: above 80%", fontWeight = FontWeight.Bold, color = Navy); BannerAd() }
            items(questions.withIndex().toList()) { (qi, q) ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${qi + 1}. ${q.q}", fontWeight = FontWeight.SemiBold)
                        q.options.forEachIndexed { oi, opt ->
                            Row(Modifier.fillMaxWidth().clickable(enabled = result == null) { answers = answers + (qi to oi) }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(answers[qi] == oi, onClick = { if (result == null) answers = answers + (qi to oi) })
                                Text(opt)
                                if (result != null && oi == q.correct) Icon(Icons.Default.CheckCircle, null, tint = Success)
                            }
                        }
                    }
                }
            }
            item { BannerAd(); SquareAd() } // v2.8 middle banner + square
            item {
                if (result == null) Button(onClick = {
                    val correct = questions.countIndexed { i, q -> answers[i] == q.correct }
                    val score = if (questions.isEmpty()) 0 else correct * 100 / questions.size
                    result = score; Analytics.quizComplete(course, score, score > 80, questions.size); onDone(score)
                }, Modifier.fillMaxWidth().height(52.dp), enabled = answers.size == questions.size) { Text("Submit Quiz (${answers.size}/${questions.size})") }
                else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(if (result!! > 80) "Congratulations! Pass ✓" else "Try Again", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (result!! > 80) Success else Navy)
                    Text("Score: ${result}%", fontSize = 18.sp)
                    Button(onClick = onBack) { Text("Back to Course") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
private fun <T> List<T>.countIndexed(pred: (Int, T) -> Boolean) = withIndex().count { pred(it.index, it.value) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AiChatScreen(courseTitle: String, channel: String, videoTitle: String, nav: NavActions? = null, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    var messages by remember(courseTitle, videoTitle) {
        mutableStateOf(listOf(ChatMsg(false,
            if (courseTitle.isBlank()) "Hello! I am the SkillVexa AI Tutor. Ask me anything about your course."
            else "Hello! Ask me anything about '${courseTitle}'${if (videoTitle.isNotBlank()) " / '$videoTitle'" else ""}, and I will explain it step by step.")))
    }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = { TopAppBar(title = { Column { Text("AI Tutor", color = Navy, fontWeight = FontWeight.Bold); Text("● Online - answers 24/7", color = Success, fontSize = 11.sp) } },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) },
        bottomBar = {
            Column {
            BannerAd()
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, placeholder = { Text("Ask anything...") }, singleLine = true, modifier = Modifier.weight(1f), enabled = !busy)
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val q = input.trim(); if (q.isBlank()) return@Button
                    input = ""; messages = messages + ChatMsg(true, q); busy = true; Analytics.aiTutorQuestion(q.length, courseTitle.isNotBlank(), videoTitle.isNotBlank())
                    scope.launch {
                        val ans = withContext(Dispatchers.IO) { AiTutor.ask(q, courseTitle, channel, videoTitle) }
                        messages = messages + ChatMsg(false, ans); busy = false
                    }
                }, enabled = !busy) { Icon(Icons.Default.Send, "Send") }
            }
            if (nav != null) BottomNav("ai", nav)
            }
        }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { BannerAd() }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Explain this lesson", "Give me practice questions", "Summarize this course", "How do I start?").forEach { s ->
                        AssistChip(onClick = { input = s }, label = { Text(s) })
                    }
                }
            }
            if (!AiTutor.configured) item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED))) {
                    Text("AI Tutor is not available right now. Please try again later.",
                        Modifier.padding(12.dp), color = Charcoal)
                }
            }
            items(messages) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                    Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (m.fromUser) Purple else Color.White).padding(12.dp)) {
                        Text(m.text, color = if (m.fromUser) Color.White else Charcoal)
                    }
                }
            }
            item { BannerAd(); SquareAd() } // v2.8 middle banner + square
            if (busy) item { Row { CircularProgressIndicator(Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("AI Tutor is thinking…") } }
        }
    }
}

@Composable fun LegalLinks() {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { Fallback.openFirst(ctx, Urls.PRIVACY, "Privacy Policy") },
            contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Privacy Policy", fontSize = 12.sp, maxLines = 1, softWrap = false) }
        TextButton(onClick = { Fallback.openFirst(ctx, Urls.TERMS, "Terms") },
            contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Terms", fontSize = 12.sp, maxLines = 1, softWrap = false) }
        TextButton(onClick = { Fallback.openFirst(ctx, Urls.DELETE_ACCOUNT, "Delete Account page") },
            contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Delete Account", fontSize = 12.sp, maxLines = 1, softWrap = false) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun SettingsScreen(store: Store, onBack: () -> Unit, onDeleted: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    fun finishLocal() { store.clearAll(); busy = false; onDeleted() }
    fun deleteAccount() {
        busy = true; msg = ""
        val user = try { FirebaseAuth.getInstance().currentUser } catch (e: Exception) { null }
        if (user == null) { finishLocal(); return }
        val db = try { FirebaseFirestore.getInstance() } catch (e: Exception) { null }
        if (db == null) { finishLocal(); return }
        val uid = user.uid
        val userDoc = db.collection("users").document(uid)
        // Delete subcollections first (Firestore does not cascade), then profile, then Auth user.
        var pending = 2
        fun stepDone() {
            pending--
            if (pending == 0) {
                userDoc.delete().addOnCompleteListener {
                    user.delete().addOnCompleteListener { t ->
                        if (t.isSuccessful) finishLocal()
                        else {
                            busy = false
                            msg = "For security, please log in again and then try Delete Account. " +
                                "Or submit a request at ${BuildConfig.DELETE_ACCOUNT_URL}."
                        }
                    }
                }
            }
        }
        listOf("enrollments", "meta").forEach { sub ->
            userDoc.collection(sub).get()
                .addOnSuccessListener { snap ->
                    if (snap.isEmpty) stepDone()
                    else {
                        var left = snap.size()
                        snap.documents.forEach { d ->
                            d.reference.delete().addOnCompleteListener { left--; if (left == 0) stepDone() }
                        }
                    }
                }
                .addOnFailureListener { stepDone() }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Account & Privacy", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = DeepNavy)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountCircle, null, tint = Gold, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.width(12.dp))
                        Column { Text(store.fullName.ifBlank { "Learner" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(if (store.guest) "Guest mode" else store.email, color = Color(0xFFC7D2FE), fontSize = 13.sp) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, null, tint = Success); Spacer(Modifier.width(8.dp))
                        Text("Your Account, Your Privacy - safe and secure learning.", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
            Text("Profile", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
            Text(if (store.guest) "Guest mode" else "${store.fullName} • ${store.email}")
            HorizontalDivider()
            Text("Privacy & Legal", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
            LegalLinks()
            OutlinedButton(onClick = { activity?.let { Ads.showPrivacyOptions(it) } }, Modifier.fillMaxWidth()) {
                Text("Ad Privacy Choices")
            }
            Text("SkillVexa courses belong to their YouTube channels, and credit is shown on every course. " +
                "Videos play in the official YouTube player. SkillVexa does not award degrees or accredited qualifications.",
                color = Color.Gray, fontSize = 13.sp)
            HorizontalDivider()
            OutlinedButton(onClick = onLogout, Modifier.fillMaxWidth().height(50.dp)) { Text("Logout") }
            Button(onClick = { confirm = true }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Text(if (busy) "Deleting..." else "Delete Account & Data")
            }
            if (msg.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            Text("Deleting your account removes your profile, enrollments, progress, and quiz scores " +
                "from our servers and this device. This cannot be undone.",
                color = Color.Gray, fontSize = 13.sp)
            BannerAd()
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete your account?") },
        text = { Text("Your SkillVexa account and all learning data will be permanently deleted.") },
        confirmButton = {
            TextButton(onClick = { confirm = false; deleteAccount() }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}
