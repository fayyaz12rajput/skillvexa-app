package com.skillvexa.app

import android.app.Activity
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

val Purple = Color(0xFF635BEB); val Navy = Color(0xFF172554); val Cyan = Color(0xFF06B6D4)
val Charcoal = Color(0xFF111827); val Success = Color(0xFF22C55E)

sealed interface Screen {
    data object Splash : Screen; data object Auth : Screen; data object Profile : Screen
    data object Home : Screen; data object Enrolled : Screen; data object Settings : Screen
    data object Categories : Screen; data object Menu : Screen
    data class Info(val page: String) : Screen
    data class Detail(val course: Course) : Screen
    data class Player(val course: Course, val lessons: List<Lesson>, val index: Int) : Screen
    data class YouTubeWeb(val course: Course, val lessons: List<Lesson>, val index: Int) : Screen
    data class Quiz(val course: Course) : Screen
    data class AiChat(val courseTitle: String, val channel: String, val videoTitle: String) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DailyReminderWorker.schedule(this)
        Analytics.init(this)
        Analytics.appOpen()
        Ads.init(this)
        setContent { SkillvexaTheme { App() } }
    }
}

@Composable fun SkillvexaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Purple, secondary = Cyan, background = Color.White, surface = Color.White, onBackground = Charcoal, onSurface = Charcoal), content = content)
}

@Composable fun App() {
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
    }
    LaunchedEffect(screen) {
        Analytics.screen(when (screen) {
            Screen.Splash -> "splash"; Screen.Auth -> "auth"; Screen.Profile -> "profile"
            Screen.Home -> "home"; Screen.Enrolled -> "enrolled"; Screen.Settings -> "settings"
            Screen.Categories -> "categories"; Screen.Menu -> "menu"; is Screen.Info -> "info"
            is Screen.Detail -> "course_detail"; is Screen.Player -> "player"
            is Screen.Quiz -> "quiz"; is Screen.AiChat -> "ai_tutor"; is Screen.YouTubeWeb -> "youtube_web"
        })
    }
    // Android back button: step back inside the app; exit only from Home/Auth/Splash.
    BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Auth && screen !is Screen.Splash) {
        screen = when (val s = screen) {
            is Screen.YouTubeWeb -> Screen.Player(s.course, s.lessons, s.index)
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
    Surface(Modifier.fillMaxSize().then(swipeModifier), color = Color.White) {
        when (val s = screen) {
            Screen.Splash -> Splash()
            Screen.Auth -> AuthScreen(store,
                onDone = { screen = if (store.fullName.isBlank()) Screen.Profile else Screen.Home },
                onGuest = { store.guest = true; Analytics.login("guest"); screen = Screen.Home })
            Screen.Profile -> ProfileScreen(store) { screen = Screen.Home }
            Screen.Home -> HomeScreen(store, enrollments, nav,
                presetQuery = homeQuery, presetCat = homeCat, presetLang = homeLang, presetNonce = homeNonce,
                onLangChange = { homeLang = it },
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
                onPlay = { c, lessons, idx ->
                    val act = ctx as? Activity
                    if (act != null) InterstitialAds.showBeforeVideo(act) { screen = Screen.Player(c, lessons, idx) }
                    else screen = Screen.Player(c, lessons, idx)
                },
                onQuiz = { c -> screen = Screen.Quiz(c) },
                onAi = { c -> screen = Screen.AiChat(c.title, c.channel, "") })
            is Screen.Player -> PlayerScreen(s.course, s.lessons, s.index, enrollments[s.course.playlistId],
                onBack = { screen = Screen.Detail(s.course) },
                onIndex = { screen = Screen.Player(s.course, s.lessons, it) },
                onComplete = { vid ->
                    val m = store.enrollments(); val e = m[s.course.playlistId]
                    if (e != null) { m[s.course.playlistId] = e.copy(total = s.lessons.size, completed = e.completed + vid); saveEnroll(m) }
                },
                onAi = { screen = Screen.AiChat(s.course.title, s.course.channel, s.lessons.getOrNull(s.index)?.title ?: "") },
                onWatch = { screen = Screen.YouTubeWeb(s.course, s.lessons, s.index) })
            is Screen.YouTubeWeb -> YouTubeWebScreen(s.course, s.lessons, s.index,
                onBack = { screen = Screen.Player(s.course, s.lessons, s.index) })
            is Screen.Quiz -> QuizScreen(s.course, onBack = { screen = Screen.Detail(s.course) },
                onDone = { score ->
                    val m = store.enrollments(); val e = m[s.course.playlistId]
                    if (e != null) { m[s.course.playlistId] = e.copy(quizScore = score); saveEnroll(m) }
                })
            is Screen.AiChat -> AiChatScreen(s.courseTitle, s.channel, s.videoTitle, nav = if (s.courseTitle.isBlank()) nav else null, onBack = { screen = Screen.Home })
        }
    }
}

@Composable fun Splash() {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.logo_full), null, Modifier.size(260.dp), contentScale = ContentScale.Fit)
        Spacer(Modifier.height(16.dp))
        Text("Learn Skills. Build Your Future.", color = Navy, fontWeight = FontWeight.SemiBold)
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.drawable.logo_text), null, Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Fit)
        Text(if (signup) "Create account" else "Welcome back", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("Your Gmail address is your username.", color = Color.Gray); Spacer(Modifier.height(16.dp))
        if (signup) OutlinedTextField(name, { name = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it.trim() }, label = { Text("Gmail") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation())
        if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.error)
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
            if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) { msg = "Google sign-in is not available yet. Please sign in with your Gmail address."; return@OutlinedButton }
            busy = true
            val opts = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID).requestEmail().build()
            googleLauncher.launch(GoogleSignIn.getClient(ctx, opts).signInIntent)
        }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy) { Text("Continue with Google") }
        TextButton(onClick = { signup = !signup }) { Text(if (signup) "Already have an account? Log in" else "New to Skillvexa? Sign up") }
        OutlinedButton(onClick = onGuest, Modifier.fillMaxWidth().height(50.dp)) { Text("Continue as Guest") }
        Text("Browse courses as a guest. Your progress will be saved on this device only.", color = Color.Gray, fontSize = 12.sp)
        LegalLinks()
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
    onLangChange: (String) -> Unit = {}, onCourse: (Course) -> Unit) {
    var query by remember(presetNonce) { mutableStateOf(presetQuery) }
    var cat by remember(presetNonce) { mutableStateOf(presetCat) }
    var lang by remember(presetNonce, presetLang) { mutableStateOf(presetLang) }
    var courses by remember { mutableStateOf(Seed.courses) }
    var live by remember { mutableStateOf(false) }
    var nextPage by remember { mutableStateOf("") }
    var lastQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun seedFiltered(): List<Course> = Seed.courses.filter {
        (lang == "All" || it.language == lang) &&
        (cat == "All" || it.category == cat) &&
        (query.isBlank() || query.split(" ").any { w -> w.length > 2 &&
            (it.title.contains(w, true) || it.channel.contains(w, true) || it.category.contains(w, true)) })
    }
    fun loadLive(q: String, append: Boolean = false) {
        if (!YouTubeApi.hasKey) { courses = seedFiltered(); live = false; nextPage = ""; return }
        loading = true; lastQuery = q
        scope.launch {
            val page = withContext(Dispatchers.IO) {
                YouTubeApi.searchPlaylists(q, if (cat == "All") "Course" else cat, lang, if (append) nextPage else "")
            }
            if (page.courses.isNotEmpty()) {
                courses = if (append) (courses + page.courses).distinctBy { it.playlistId } else page.courses
                live = true; nextPage = page.nextPageToken
            } else if (!append) { courses = seedFiltered(); live = false; nextPage = "" }
            loading = false
        }
    }
    // Live worldwide discovery on open / language / category / mini-category topic.
    LaunchedEffect(lang, cat, presetNonce) {
        loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" })
    }

    SkillvexaDrawer(store, nav) { openDrawer ->
    Scaffold(topBar = {
        TopAppBar(title = { Text("Skillvexa", fontWeight = FontWeight.Bold, color = Navy) },
            navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } },
            actions = {
            IconButton(onClick = nav.ai) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) }
            IconButton(onClick = nav.enrolled) { Icon(Icons.Default.School, "Enrolled", tint = Purple) }
        })
    }, bottomBar = { Column { BannerAd(); BottomNav("home", nav) } }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                // Slim website-style search bar at the very top, above the hero banner.
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search courses (e.g. Python, Photoshop)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, "Search", tint = Purple) },
                    trailingIcon = {
                        IconButton(onClick = {
                            Analytics.courseSearch(query, lang, cat)
                            loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" })
                        }) { Icon(Icons.Default.ArrowForward, "Search", tint = Purple) }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        Analytics.courseSearch(query, lang, cat)
                        loadLive(query.ifBlank { Seed.categoryQueries[cat] ?: "full course" })
                    }),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(Purple, Color(0xFF4338CA), Cyan))).padding(20.dp)) {
                    Column {
                        Text("Welcome, ${store.fullName.ifBlank { "Learner" }}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Learn Skills. Build Your Future.", color = Color.White)
                        Text("${enrollments.size} enrolled course(s) • Courses from around the world", color = Color.White)
                    }
                }
                Text("Language section", fontWeight = FontWeight.Bold, color = Navy, modifier = Modifier.padding(top = 10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seed.languages.forEach { l ->
                        FilterChip(lang == l, { lang = l; onLangChange(l); Analytics.languageSection(l) }, label = { Text(if (l == "All") "🌍 All Languages" else l) })
                    }
                }
                Text("Category", fontWeight = FontWeight.Bold, color = Navy)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Seed.categories.forEach { c ->
                        FilterChip(cat == c, { cat = c; Analytics.categorySelect(c) }, label = { Text(c) })
                    }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    when {
                        live -> "Live YouTube courses • ${if (lang == "All") "All languages" else lang} • $cat"
                        YouTubeApi.hasKey -> "Curated catalog • ${courses.size} courses"
                        else -> "Showing ${Seed.courses.size} curated courses in English, Hindi, Urdu, Arabic, and Spanish."
                    }, color = Color.Gray, fontSize = 12.sp)
            }
            item { BannerAd() }
            itemsIndexed(courses) { idx, c ->
                Column {
                    CourseCard(c, enrollments[c.playlistId]) { onCourse(c) }
                    if ((idx + 1) % 6 == 0) SquareAd()
                    if ((idx + 1) % 6 == 3) BannerAd()
                }
            }
            if (live && nextPage.isNotBlank()) item {
                Button(onClick = { loadLive(lastQuery, append = true) }, Modifier.fillMaxWidth().height(50.dp), enabled = !loading) {
                    Text(if (loading) "Loading..." else "Load More Courses")
                }
            }
            if (!loading && courses.isEmpty()) item {
                Text("No courses found in this section. Try another language or category.", color = Color.Gray)
            }
            item { BannerAd(); Spacer(Modifier.height(24.dp)) }
        }
    }
    }
}

@Composable fun CourseCard(c: Course, e: Enrollment?, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { Analytics.courseView(c); onClick() }, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))) {
        Row(Modifier.padding(12.dp)) {
            if (c.thumbnail.isNotBlank()) AsyncImage(c.thumbnail, null, Modifier.size(110.dp, 72.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
            else Box(Modifier.size(110.dp, 72.dp).clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(Purple, Cyan))), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayCircle, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, fontWeight = FontWeight.Bold, color = Navy, maxLines = 2)
                Text("by ${c.channel} • YouTube", color = Color.Gray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Badge(containerColor = Purple) { Text(c.language, color = Color.White, fontSize = 10.sp) }
                    Badge(containerColor = Cyan) { Text(c.category, color = Color.White, fontSize = 10.sp) }
                    if (c.country.isNotBlank()) Badge(containerColor = Navy) { Text(c.country, color = Color.White, fontSize = 10.sp) }
                }
                if (e != null) {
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
    LaunchedEffect(course.playlistId) {
        effective = withContext(Dispatchers.IO) { YouTubeApi.resolveCourse(course) }
        lessons = withContext(Dispatchers.IO) { YouTubeApi.playlistLessons(effective.playlistId) }
        loading = false
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Course Detail", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
        actions = { IconButton(onClick = { onAi(effective) }) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) } }) },
        bottomBar = {
            Column {
            BannerAd()
            Column(Modifier.padding(16.dp)) {
                if (enrollment == null) Button(onClick = { onEnroll(effective, lessons.size) }, Modifier.fillMaxWidth().height(54.dp)) { Text("Enroll Now") }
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
            item {
                if (effective.thumbnail.isNotBlank()) AsyncImage(effective.thumbnail, null, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
                Text(effective.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text("Course by ${effective.channel} on YouTube • ${effective.language} • ${effective.category} • Videos play in the official YouTube player.", color = Color.Gray)
                if (effective.description.isNotBlank()) Text(effective.description)
                Spacer(Modifier.height(8.dp))
                Text("What you will learn in this course:", fontWeight = FontWeight.Bold, color = Navy)
                effective.learn.forEach { Row { Icon(Icons.Default.CheckCircle, null, tint = Success, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(it) } }
                Spacer(Modifier.height(8.dp))
                Text("Lessons (${lessons.size})", fontWeight = FontWeight.Bold, color = Navy)
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!loading && lessons.isEmpty()) Text("Lessons could not be loaded. Please check your internet connection and try again.", color = Color.Gray)
            }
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


/** Bridge from the YouTube IFrame API page back to Compose state. */
private class PlayerBridge(
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit
) {
    @JavascriptInterface fun ready() { onReady() }
    @JavascriptInterface fun error(code: String) { onError(code) }
}

/**
 * Loads the official YouTube IFrame API player full-frame inside the
 * WebView. Base URL and origin are both https://www.youtube.com so the
 * embed is not rejected (Error 153 / black screen) the way a bare
 * loadUrl(embed) or a mismatched origin is. Ready/error are reported
 * through the JS bridge so the UI can show loading/error text.
 */
private fun loadYouTubeEmbed(view: WebView, videoId: String) {
    val html = """
        <!DOCTYPE html><html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}
        #player{position:absolute;top:0;left:0;width:100%;height:100%}
        iframe{width:100%;height:100%;border:0}</style></head>
        <body><div id="player"></div>
        <script src="https://www.youtube.com/iframe_api"></script>
        <script>
        var done=false;
        function onYouTubeIframeAPIReady(){
          new YT.Player('player',{
            width:'100%',height:'100%',videoId:'$videoId',
            playerVars:{playsinline:1,rel:0,enablejsapi:1,origin:'https://www.youtube.com'},
            events:{
              onReady:function(){done=true;Android.ready();},
              onError:function(e){done=true;Android.error(''+e.data);}
            }});
        }
        setTimeout(function(){if(!done){Android.error('timeout');}},15000);
        </script></body></html>
    """.trimIndent()
    view.loadDataWithBaseURL(
        "https://www.youtube.com", html, "text/html", "UTF-8", null)
}

/**
 * Keeps playback inside the app: intent://, youtube:// and YouTube watch
 * links are converted back to the https embed instead of showing
 * ERR_UNKNOWN_URL_SCHEME or leaving for the YouTube app.
 * Returns true when the navigation was handled here.
 */
private fun handlePlayerUrl(view: WebView, rawUrl: String): Boolean {
    val url = rawUrl.trim()
    if (url.isBlank() || url == "about:blank") return false
    val videoId = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
        ?: Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
        ?: Regex("youtube\\.com/(?:shorts|live)/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
    val isYouTube = url.contains("youtube.com") || url.contains("youtu.be") ||
        url.startsWith("vnd.youtube:") || url.startsWith("youtube:")
    if (isYouTube && videoId != null) { loadYouTubeEmbed(view, videoId); return true }
    if (url.startsWith("intent://") || url.startsWith("market://") ||
        url.startsWith("vnd.youtube:") || url.startsWith("youtube:")) {
        // Rebuild the https equivalent: intent://m.youtube.com/watch?v=..#Intent;..
        val https = "https://" + url.substringAfter("://").substringBefore("#")
        val id = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(https)?.groupValues?.get(1)
        if (id != null) loadYouTubeEmbed(view, id) else view.loadUrl(https)
        return true
    }
    return false // ordinary https links (embed, accounts) load normally
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PlayerScreen(course: Course, lessons: List<Lesson>, index: Int, enrollment: Enrollment?, onBack: () -> Unit, onIndex: (Int) -> Unit, onComplete: (String) -> Unit, onAi: () -> Unit, onWatch: () -> Unit) {
    val lesson = lessons.getOrNull(index)
    val activity = LocalContext.current as? Activity
    var playerState by remember(lesson?.videoId) { mutableStateOf("loading") }
    var reloadNonce by remember { mutableStateOf(0) }
    LaunchedEffect(lesson?.videoId) { lesson?.let { Analytics.lessonStart(course, it, index) } }
    Scaffold(topBar = { TopAppBar(title = { Text(course.title, maxLines = 1, color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
        actions = { IconButton(onClick = onAi) { Icon(Icons.Default.SmartToy, "AI Tutor", tint = Purple) } }) },
        bottomBar = { BannerAd() }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            if (lesson == null) { Text("Video not found."); return@Column }
            // Official YouTube IFrame embed only, full-frame 16:9.
            // Loaded with a real https base URL + origin so YouTube does not
            // reject the embed (Error 153) the way a bare loadUrl(embed) does.
            Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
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
                        onError = { post { if (playerState != "ready") playerState = "error" } }
                    ), "Android")
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            handlePlayerUrl(view, request.url?.toString() ?: "")
                        @Deprecated("Deprecated in Java")
                        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                            handlePlayerUrl(view, url)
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
                            (act.window.decorView as ViewGroup).addView(
                                view, FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT))
                        }
                        override fun onHideCustomView() {
                            val act = ctx as? Activity
                            customView?.let { (act?.window?.decorView as? ViewGroup)?.removeView(it) }
                            customView = null
                            callback?.onCustomViewHidden(); callback = null
                        }
                    }
                    tag = lesson.videoId + ":" + reloadNonce
                    loadYouTubeEmbed(this, lesson.videoId)
                }
            }, update = { view ->
                val key = lesson.videoId + ":" + reloadNonce
                if (view.tag != key) { view.tag = key; loadYouTubeEmbed(view, lesson.videoId) }
            }, modifier = Modifier.fillMaxSize())
            if (playerState != "ready") {
                Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    if (playerState == "loading") {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(Modifier.height(10.dp))
                        Text("Loading video...", color = Color.White)
                    } else {
                        Text("Video could not load here.", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Tap Watch on YouTube below, or retry.", color = Color.White)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { playerState = "loading"; reloadNonce++ }) { Text("Retry") }
                    }
                }
            }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = {
                // Ad first (capped, never blocks), then the in-app YouTube
                // screen opens inside Skillvexa - never the YouTube app.
                if (activity != null) InterstitialAds.showBeforeVideo(activity) { onWatch() }
                else onWatch()
            }, Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000))) {
                Icon(Icons.Default.PlayCircle, null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Watch on YouTube", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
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
                    // Video complete -> interstitial ad -> next video opens.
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
                OutlinedButton(onClick = { if (index < lessons.lastIndex) { if (activity != null) InterstitialAds.showBeforeVideo(activity) { onIndex(index + 1) } else onIndex(index + 1) } }, Modifier.weight(1f).height(48.dp), enabled = index < lessons.lastIndex, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Next", maxLines = 1, softWrap = false, fontSize = 13.sp) }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onAi, Modifier.fillMaxWidth()) { Icon(Icons.Default.SmartToy, null); Spacer(Modifier.width(6.dp)); Text("Ask AI Tutor about this video") }
            Spacer(Modifier.height(16.dp))
        }
    }
}


/**
 * In-app YouTube screen: m.youtube.com watch page inside Skillvexa.
 * intent://, youtube:// and market:// links are intercepted and kept
 * inside this WebView, so the user never leaves for the YouTube app.
 * Back returns to the player (handled in App()).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun YouTubeWebScreen(course: Course, lessons: List<Lesson>, index: Int, onBack: () -> Unit) {
    val lesson = lessons.getOrNull(index)
    Scaffold(topBar = { TopAppBar(title = { Text("YouTube", maxLines = 1, color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) },
        bottomBar = { BannerAd() }) { pad ->
        if (lesson == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Video not found.") }
            return@Scaffold
        }
        AndroidView(factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                try {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                } catch (e: Exception) { }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        handleYouTubeWebUrl(view, request.url?.toString() ?: "")
                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                        handleYouTubeWebUrl(view, url)
                }
                webChromeClient = object : WebChromeClient() {
                    private var customView: View? = null
                    private var callback: CustomViewCallback? = null
                    override fun onShowCustomView(view: View, cb: CustomViewCallback) {
                        val act = ctx as? Activity ?: return
                        if (customView != null) { cb.onCustomViewHidden(); return }
                        customView = view; callback = cb
                        (act.window.decorView as ViewGroup).addView(
                            view, FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                    override fun onHideCustomView() {
                        val act = ctx as? Activity
                        customView?.let { (act?.window?.decorView as? ViewGroup)?.removeView(it) }
                        customView = null
                        callback?.onCustomViewHidden(); callback = null
                    }
                }
                tag = lesson.videoId
                loadUrl("https://m.youtube.com/watch?v=" + lesson.videoId)
            }
        }, update = { view ->
            if (view.tag != lesson.videoId) {
                view.tag = lesson.videoId
                view.loadUrl("https://m.youtube.com/watch?v=" + lesson.videoId)
            }
        }, modifier = Modifier.padding(pad).fillMaxSize())
    }
}

/** Keeps every YouTube navigation inside the in-app WebView. */
private fun handleYouTubeWebUrl(view: WebView, rawUrl: String): Boolean {
    val url = rawUrl.trim()
    if (url.isBlank() || url == "about:blank") return false
    if (url.startsWith("intent://") || url.startsWith("market://") ||
        url.startsWith("vnd.youtube:") || url.startsWith("youtube:")) {
        val videoId = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
            ?: Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.get(1)
        if (videoId != null) view.loadUrl("https://m.youtube.com/watch?v=" + videoId)
        else {
            val https = "https://" + url.substringAfter("://").substringBefore("#")
            if (https.contains("youtube.com") || https.contains("youtu.be")) view.loadUrl(https)
        }
        return true
    }
    return false // https pages (watch, accounts, consent) load inside
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun EnrolledScreen(store: Store, nav: NavActions, enrollments: Map<String, Enrollment>, onBack: () -> Unit, onCourse: (Enrollment) -> Unit) {
    SkillvexaDrawer(store, nav) { openDrawer ->
    Scaffold(topBar = { TopAppBar(title = { Text("My Enrolled Courses", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } }) },
        bottomBar = { Column { BannerAd(); BottomNav("enrolled", nav) } }) { pad ->
        if (enrollments.isEmpty()) Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("You have not enrolled in any courses yet.") }
        else LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { BannerAd() }
            itemsIndexed(enrollments.values.toList()) { idx, e ->
                Column {
                    CourseCard(Course(e.playlistId, e.title, e.channel, "", e.thumbnail, "", emptyList(), e.total), e) { onCourse(e) }
                    if (e.quizScore >= 0) Text("Quiz score: ${e.quizScore}% ${if (e.quizScore > 80) "• Pass ✓" else ""}", color = Success, fontWeight = FontWeight.Bold)
                    // Multiple ads in Enrolled: native after 2nd, square after 4th, alternating.
                    if ((idx + 1) % 4 == 2) NativeAdBox()
                    if ((idx + 1) % 4 == 0) SquareAd()
                }
            }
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
    Scaffold(topBar = { TopAppBar(title = { Text("Final Quiz", color = Navy, fontWeight = FontWeight.Bold) },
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
            if (courseTitle.isBlank()) "Hello! I am the Skillvexa AI Tutor. Ask me anything about your course."
            else "Hello! Ask me anything about '${courseTitle}'${if (videoTitle.isNotBlank()) " / '$videoTitle'" else ""}, and I will explain it step by step.")))
    }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = { TopAppBar(title = { Text("AI Tutor", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) },
        bottomBar = {
            Column {
            BannerAd()
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, placeholder = { Text("Type your question…") }, singleLine = true, modifier = Modifier.weight(1f), enabled = !busy)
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
            if (!AiTutor.configured) item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED))) {
                    Text("AI Tutor is not available right now. Please try again later.",
                        Modifier.padding(12.dp), color = Charcoal)
                }
            }
            items(messages) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                    Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (m.fromUser) Purple else Color(0xFFF1F5F9)).padding(12.dp)) {
                        Text(m.text, color = if (m.fromUser) Color.White else Charcoal)
                    }
                }
            }
            if (busy) item { Row { CircularProgressIndicator(Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("AI Tutor is thinking…") } }
        }
    }
}

@Composable fun LegalLinks() {
    val ctx = LocalContext.current
    fun open(url: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { open(BuildConfig.PRIVACY_POLICY_URL) }) { Text("Privacy Policy") }
        TextButton(onClick = { open(BuildConfig.TERMS_URL) }) { Text("Terms") }
        TextButton(onClick = { open(BuildConfig.DELETE_ACCOUNT_URL) }) { Text("Delete Account") }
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

    Scaffold(topBar = { TopAppBar(title = { Text("Settings", color = Navy, fontWeight = FontWeight.Bold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Profile", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
            Text(if (store.guest) "Guest mode" else "${store.fullName} • ${store.email}")
            HorizontalDivider()
            Text("Privacy & Legal", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
            LegalLinks()
            OutlinedButton(onClick = { activity?.let { Ads.showPrivacyOptions(it) } }, Modifier.fillMaxWidth()) {
                Text("Ad Privacy Choices")
            }
            Text("Skillvexa courses belong to their YouTube channels, and credit is shown on every course. " +
                "Videos play in the official YouTube player. Skillvexa does not award degrees or accredited qualifications.",
                color = Color.Gray, fontSize = 13.sp)
            HorizontalDivider()
            OutlinedButton(onClick = onLogout, Modifier.fillMaxWidth().height(50.dp)) { Text("Logout") }
            Button(onClick = { confirm = true }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Text(if (busy) "Deleting..." else "Delete Account & Data")
            }
            if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.error)
            Text("Deleting your account removes your profile, enrollments, progress, and quiz scores " +
                "from our servers and this device. This cannot be undone.",
                color = Color.Gray, fontSize = 13.sp)
            BannerAd()
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete your account?") },
        text = { Text("Your Skillvexa account and all learning data will be permanently deleted.") },
        confirmButton = {
            TextButton(onClick = { confirm = false; deleteAccount() }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}
