package com.skillvexa.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Full menu system: bottom navigation, hamburger drawer, categories/mini-categories, help pages. */

data class MiniCategory(val name: String, val query: String)
data class CategoryGroup(val name: String, val icon: ImageVector, val minis: List<MiniCategory>)

object MenuData {
    val groups = listOf(
        CategoryGroup("Programming", Icons.Default.Code, listOf("Python", "Java", "C++", "JavaScript", "Kotlin", "PHP").map { MiniCategory(it, "$it programming") }),
        CategoryGroup("Graphic Designing", Icons.Default.Palette, listOf("Photoshop", "Illustrator", "Canva", "Logo Design", "UI/UX").map { MiniCategory(it, it) }),
        CategoryGroup("Video Editing", Icons.Default.Movie, listOf("Premiere Pro", "CapCut", "After Effects", "DaVinci Resolve").map { MiniCategory(it, "$it video editing") }),
        CategoryGroup("Web/App Dev", Icons.Default.Language, listOf("HTML/CSS", "React", "Flutter", "Android", "WordPress").map { MiniCategory(it, it) }),
        CategoryGroup("Freelancing", Icons.Default.Work, listOf("Fiverr", "Upwork", "Gig Creation", "Client Communication").map { MiniCategory(it, "freelancing $it") }),
        CategoryGroup("Business/Marketing", Icons.Default.TrendingUp, listOf("Digital Marketing", "SEO", "Social Media", "E-commerce").map { MiniCategory(it, it) }),
        CategoryGroup("English Speaking", Icons.Default.RecordVoiceOver, listOf("Grammar", "Conversation", "IELTS", "Vocabulary").map { MiniCategory(it, "English $it") }),
        CategoryGroup("Data/AI", Icons.Default.Psychology, listOf("Excel Analytics", "SQL", "Machine Learning", "ChatGPT/AI Tools").map { MiniCategory(it, it) }),
        CategoryGroup("Office/Excel", Icons.Default.TableChart, listOf("Microsoft Excel", "Word", "PowerPoint", "Google Sheets").map { MiniCategory(it, it) }),
        CategoryGroup("Photography", Icons.Default.PhotoCamera, listOf("Mobile Photography", "DSLR", "Lightroom", "Portrait").map { MiniCategory(it, "$it photography") }),
        CategoryGroup("Music", Icons.Default.MusicNote, listOf("Piano", "Guitar", "Singing", "Music Production").map { MiniCategory(it, it) }),
        CategoryGroup("School/College", Icons.Default.School, listOf("Mathematics", "Physics", "Chemistry", "Biology", "Computer Science").map { MiniCategory(it, it) }),
    )

    // Info page key -> (title, body). All UI text is in US English.
    val pages: Map<String, Pair<String, String>> = mapOf(
        "about" to ("About Us" to
            "Skillvexa is a learning app where you can build skills from YouTube course playlists from around the world, with 10 language sections: English, Hindi, Urdu, Arabic, Spanish, French, German, Portuguese, Bengali, and Indonesian.\n\n" +
            "Every course is a YouTube playlist, and the channel name is clearly shown on every course. Videos play in the official YouTube player.\n\n" +
            "Skillvexa does not award degrees or accredited qualifications. It is made for learning: enroll in a course, complete the lessons, track your progress, and check your understanding with the final quiz.\n\n" +
            "Learn Skills. Build Your Future."),
        "how_to_learn" to ("How to Learn" to
            "1. Choose a language section: English, Hindi, Urdu, Arabic, or Spanish.\n" +
            "2. Choose a category or subcategory, such as Programming > Python or Graphic Designing > Photoshop.\n" +
            "3. Open a course and read the \"What you will learn\" section.\n" +
            "4. Tap the Enroll button at the bottom.\n" +
            "5. Watch the lessons one by one. After each video, tap Mark Complete to open the next video.\n" +
            "6. Check your completed and remaining percentage in the Enrolled section.\n" +
            "7. If anything is unclear, ask the AI Tutor about that course or video.\n" +
            "8. When the course is 100% complete, take the Final Quiz."),
        "how_to_enroll" to ("How to Enroll" to
            "1. Choose a course from Home or Categories, or find one with Search.\n" +
            "2. On the course details page, first read what you will learn and review the lesson list.\n" +
            "3. Tap the Enroll Now button at the bottom of the page.\n" +
            "4. The course will be added to your Enrolled / My Courses section.\n" +
            "5. There you can see the completed and remaining percentage for every course.\n" +
            "6. Videos unlock after enrollment, so enroll first and then start learning."),
        "quiz_system" to ("Quiz System" to
            "The Final Quiz unlocks when a course is 100% complete.\n\n" +
            "• Up to 20 multiple-choice questions.\n" +
            "• Choose the correct answer for each question.\n" +
            "• Score above 80% to pass.\n" +
            "• If your score is low, you can try again. Reviewing the lessons first is recommended.\n" +
            "• Your quiz score is saved with the enrolled course.\n\n" +
            "The quiz is only for checking your own understanding."),
        "login_system" to ("Login / Signup System" to
            "You can sign in to Skillvexa in two ways:\n\n" +
            "1. With your Google account. Tap Continue with Google to sign in directly.\n" +
            "2. With Gmail. Create an account with your Gmail address and a password. Your Gmail address is your username.\n\n" +
            "Your profile only contains your full name and Gmail address. No identity documents or home address are requested.\n\n" +
            "Guest mode is also available. You can browse courses without an account, but your progress is saved on this device only. With an account, your progress is saved to your account.\n\n" +
            "To delete your account, go to Settings > Delete Account & Data."),
        "search_help" to ("Search System" to
            "Type a topic in the search bar at the top of the Home page, such as \"Python\", \"Photoshop\", or \"Video Editing\", then tap the search button.\n\n" +
            "• Search works inside your selected language section: Hindi courses in the Hindi section, Urdu courses in Urdu, and English courses in English.\n" +
            "• Results come from YouTube course playlists from around the world.\n" +
            "• Tap Load More to see more courses.\n" +
            "• You can also browse by category and subcategory, such as Programming > Java.\n\n" +
            "Note: Live search requires an internet connection. Without internet, the curated catalog is shown."),
        "faq" to ("Help / FAQ" to
            "Q: How do I start a course?\nA: Open the course, read the details, tap Enroll at the bottom, and start the lessons.\n\n" +
            "Q: Where do the videos play?\nA: Inside the app in the official YouTube player. Only videos from that playlist are played.\n\n" +
            "Q: How can I check my progress?\nA: The Enrolled section shows the completed and remaining percentage for every course.\n\n" +
            "Q: When can I take the quiz?\nA: When the course is 100% complete. There are up to 20 questions, and you pass with a score above 80%.\n\n" +
            "Q: What is the AI Tutor?\nA: Ask a question about your course and the AI Tutor will answer. You can open it from the player and the course page.\n\n" +
            "Q: How do I change the language section?\nA: Choose a language section on Home: English, Hindi, Urdu, Arabic, or Spanish.\n\n" +
            "Q: How do I delete my account?\nA: Go to Menu > Settings > Delete Account & Data.\n\n" +
            "Q: Why are there ads?\nA: The app is free and supported by ads. A short ad may appear after a video, then the next video opens."),
        "contact" to ("Contact / Support" to
            "For questions, problems, or suggestions, email us at:\n\nmfayyazrajput1@gmail.com\n\n" +
            "Please describe the problem clearly and include a screenshot if possible so we can help you faster."),
    )
}

/** Navigation actions shared by drawer, bottom bar and menu screen. */
class NavActions(
    val home: () -> Unit,
    val categories: () -> Unit,
    val enrolled: () -> Unit,
    val ai: () -> Unit,
    val menu: () -> Unit,
    val settings: () -> Unit,
    val info: (String) -> Unit,
    val topic: (category: String, query: String) -> Unit,
    val login: () -> Unit,
    val logout: () -> Unit,
)

@Composable
fun BottomNav(current: String, nav: NavActions) {
    // Icons only, no text labels (Fayyaz order 2027-01-01).
    NavigationBar(containerColor = Color.White) {
        val colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple,
            indicatorColor = Color(0xFFEDE9FE), unselectedIconColor = Navy)
        NavigationBarItem(current == "home", nav.home, icon = { Icon(Icons.Default.Home, "Home") }, label = { Text("", fontSize = 1.sp) }, colors = colors, alwaysShowLabel = false)
        NavigationBarItem(current == "categories", nav.categories, icon = { Icon(Icons.Default.Category, "Categories") }, label = { Text("", fontSize = 1.sp) }, colors = colors, alwaysShowLabel = false)
        NavigationBarItem(current == "enrolled", nav.enrolled, icon = { Icon(Icons.Default.School, "Courses") }, label = { Text("", fontSize = 1.sp) }, colors = colors, alwaysShowLabel = false)
        NavigationBarItem(current == "ai", nav.ai, icon = { Icon(Icons.Default.SmartToy, "AI Tutor") }, label = { Text("", fontSize = 1.sp) }, colors = colors, alwaysShowLabel = false)
        NavigationBarItem(current == "menu", nav.menu, icon = { Icon(Icons.Default.Menu, "More") }, label = { Text("", fontSize = 1.sp) }, colors = colors, alwaysShowLabel = false)
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    NavigationDrawerItem(
        icon = { Icon(icon, null, tint = Purple) },
        label = { Text(label) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillvexaDrawer(store: Store, nav: NavActions, content: @Composable (openDrawer: () -> Unit) -> Unit) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf<String?>(null) }
    fun go(action: () -> Unit) { scope.launch { drawerState.close() }; action() }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(Modifier.widthIn(max = 330.dp)) {
                LazyColumn {
                    item {
                        Column(Modifier.padding(20.dp)) {
                            Image(painterResource(R.drawable.logo_text), null,
                                Modifier.fillMaxWidth().height(64.dp), contentScale = ContentScale.Fit)
                            Spacer(Modifier.height(8.dp))
                            Text(store.fullName.ifBlank { "Learner" }, fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                            Text(if (store.guest) "Guest mode" else store.email, color = Color.Gray, fontSize = 13.sp)
                        }
                        HorizontalDivider()
                    }
                    item { DrawerItem(Icons.Default.Home, "Home") { go(nav.home) } }
                    item { DrawerItem(Icons.Default.Category, "Categories") { go(nav.categories) } }
                    items(MenuData.groups) { group ->
                        Column {
                            NavigationDrawerItem(
                                icon = { Icon(group.icon, null, tint = Purple) },
                                label = { Text(group.name) },
                                badge = {
                                    Icon(if (expanded == group.name) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                                },
                                selected = false,
                                onClick = { expanded = if (expanded == group.name) null else group.name },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            if (expanded == group.name) {
                                group.minis.forEach { mini ->
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Default.PlayCircle, null, tint = Cyan, modifier = Modifier.size(18.dp)) },
                                        label = { Text(mini.name) },
                                        selected = false,
                                        onClick = { go { nav.topic(group.name, mini.query) } },
                                        modifier = Modifier.padding(start = 36.dp, end = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                    item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                    item { DrawerItem(Icons.Default.School, "Enrolled / My Courses") { go(nav.enrolled) } }
                    item { DrawerItem(Icons.Default.SmartToy, "AI Tutor") { go(nav.ai) } }
                    item { DrawerItem(Icons.Default.Search, "Search") { go { nav.info("search_help") } } }
                    item { DrawerItem(Icons.AutoMirrored.Filled.MenuBook, "How to Learn") { go { nav.info("how_to_learn") } } }
                    item { DrawerItem(Icons.Default.HowToReg, "How to Enroll") { go { nav.info("how_to_enroll") } } }
                    item { DrawerItem(Icons.Default.Quiz, "Quiz System") { go { nav.info("quiz_system") } } }
                    item { DrawerItem(Icons.AutoMirrored.Filled.Login, "Login / Signup System") { go { nav.info("login_system") } } }
                    item { DrawerItem(Icons.AutoMirrored.Filled.Help, "Help / FAQ") { go { nav.info("faq") } } }
                    item { DrawerItem(Icons.Default.Info, "About Us") { go { nav.info("about") } } }
                    item { DrawerItem(Icons.Default.PrivacyTip, "Privacy Policy") { go { nav.info("privacy") } } }
                    item { DrawerItem(Icons.Default.Description, "Terms") { go { nav.info("terms") } } }
                    item { DrawerItem(Icons.Default.Settings, "Settings") { go(nav.settings) } }
                    item { DrawerItem(Icons.Default.PrivacyTip, "Ad Privacy Choices") { go(nav.settings) } }
                    item { DrawerItem(Icons.Default.DeleteForever, "Delete Account") { go(nav.settings) } }
                    item { DrawerItem(Icons.Default.ContactMail, "Contact / Support") { go { nav.info("contact") } } }
                    item {
                        if (store.guest || store.email.isBlank())
                            DrawerItem(Icons.AutoMirrored.Filled.Login, "Login / Sign up") { go(nav.login) }
                        else
                            DrawerItem(Icons.Default.Logout, "Logout") { go(nav.logout) }
                    }
                    item {
                        Text("Skillvexa v${BuildConfig.VERSION_NAME}", color = Color.Gray, fontSize = 12.sp,
                            modifier = Modifier.padding(20.dp))
                    }
                }
            }
        }
    ) {
        content { scope.launch { drawerState.open() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(store: Store, nav: NavActions, lang: String, onLang: (String) -> Unit) {
    var expanded by remember { mutableStateOf<String?>(null) }
    SkillvexaDrawer(store, nav) { openDrawer ->
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Categories", color = Navy, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } }
                )
            },
            bottomBar = { Column { BannerAd(); BottomNav("categories", nav) } }
        ) { pad ->
            LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { BannerAd() } // v2.8 top banner
                item {
                    Text("Language section", fontWeight = FontWeight.Bold, color = Navy)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Seed.languages.forEach { l ->
                            FilterChip(lang == l, { onLang(l); Analytics.languageSection(l) },
                                label = { Text(if (l == "All") "🌍 All" else l, maxLines = 1, softWrap = false) })
                        }
                    }
                    Text("Choose Your Path - 12 categories, 100% free courses.",
                        color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Choose a category, then a subcategory. Courses are shown in the selected language.",
                        color = Color.Gray, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    BannerAd()
                }
                items(MenuData.groups) { group ->
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    expanded = if (expanded == group.name) null else group.name
                                }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Purple), contentAlignment = Alignment.Center) {
                                    Icon(group.icon, null, tint = Color.White)
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(group.name, fontWeight = FontWeight.Bold, color = Navy,
                                    modifier = Modifier.weight(1f))
                                Text("${group.minis.size} topics", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Icon(if (expanded == group.name) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                            }
                            if (expanded == group.name) {
                                group.minis.forEach { mini ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable { nav.topic(group.name, mini.query) }
                                            .padding(start = 52.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlayCircle, null, tint = Cyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(mini.name)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
                item { BannerAd(); SquareAd() } // v2.8 middle banner + square
                item { BannerAd(); Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(store: Store, nav: NavActions) {
    SkillvexaDrawer(store, nav) { openDrawer ->
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("More", color = Navy, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } }
                )
            },
            bottomBar = { Column { BannerAd(); BottomNav("menu", nav) } }
        ) { pad ->
            LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.logo_icon), null, Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(store.fullName.ifBlank { "Learner" }, fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                            Text(if (store.guest) "Guest mode" else store.email, color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BannerAd()
                }
                item { MenuRow(Icons.Default.Home, "Home") { nav.home() } }
                item { MenuRow(Icons.Default.Category, "Categories") { nav.categories() } }
                item { MenuRow(Icons.Default.School, "Enrolled / My Courses") { nav.enrolled() } }
                item { MenuRow(Icons.Default.SmartToy, "AI Tutor") { nav.ai() } }
                item { MenuRow(Icons.Default.Search, "Search System") { nav.info("search_help") } }
                item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                item { MenuRow(Icons.AutoMirrored.Filled.MenuBook, "How to Learn") { nav.info("how_to_learn") } }
                item { MenuRow(Icons.Default.HowToReg, "How to Enroll") { nav.info("how_to_enroll") } }
                item { MenuRow(Icons.Default.Quiz, "Quiz System") { nav.info("quiz_system") } }
                item { MenuRow(Icons.AutoMirrored.Filled.Login, "Login / Signup System") { nav.info("login_system") } }
                item { MenuRow(Icons.AutoMirrored.Filled.Help, "Help / FAQ") { nav.info("faq") } }
                item { BannerAd(); SquareAd() } // v2.8 middle banner + square
                item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                item { MenuRow(Icons.Default.Info, "About Us") { nav.info("about") } }
                item { MenuRow(Icons.Default.PrivacyTip, "Privacy Policy") { nav.info("privacy") } }
                item { MenuRow(Icons.Default.Description, "Terms") { nav.info("terms") } }
                item { MenuRow(Icons.Default.Settings, "Settings") { nav.settings() } }
                item { MenuRow(Icons.Default.PrivacyTip, "Ad Privacy Choices") { nav.settings() } }
                item { MenuRow(Icons.Default.DeleteForever, "Delete Account") { nav.settings() } }
                item { MenuRow(Icons.Default.ContactMail, "Contact / Support") { nav.info("contact") } }
                item {
                    if (store.guest || store.email.isBlank())
                        MenuRow(Icons.AutoMirrored.Filled.Login, "Login / Sign up") { nav.login() }
                    else
                        MenuRow(Icons.Default.Logout, "Logout") { nav.logout() }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    Text("Skillvexa v${BuildConfig.VERSION_NAME} • Learn Skills. Build Your Future.",
                        color = Color.Gray, fontSize = 12.sp)
                    BannerAd()
                }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Purple)
        Spacer(Modifier.width(14.dp))
        Text(label, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(page: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    // Privacy / Terms open the published web pages (Play requirement).
    LaunchedEffect(page) {
        val url = when (page) {
            "privacy" -> BuildConfig.PRIVACY_POLICY_URL
            "terms" -> BuildConfig.TERMS_URL
            else -> ""
        }
        if (url.isNotBlank()) {
            // Primary page, redirect to fallback source if it cannot open.
            Fallback.openFirst(ctx, if (page == "privacy") Urls.PRIVACY else Urls.TERMS, titleFor(page))
        }
    }
    val (title, body) = MenuData.pages[page] ?: when (page) {
        "privacy" -> "Privacy Policy" to "The Privacy Policy opens in your browser. If it does not open, use this link:\n\n${BuildConfig.PRIVACY_POLICY_URL}"
        "terms" -> "Terms" to "The Terms open in your browser. If they do not open, use this link:\n\n${BuildConfig.TERMS_URL}"
        else -> "Skillvexa" to ""
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, color = Navy, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                }
            )
        },
        bottomBar = { BannerAd() }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { BannerAd() } // v2.8 top banner
            item {
                Image(painterResource(R.drawable.logo_icon), null, Modifier.size(72.dp))
                Spacer(Modifier.height(8.dp))
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
            }
            item { Text(body, color = Charcoal, lineHeight = 22.sp) }
            item { BannerAd(); SquareAd() } // v2.8 middle banner + square
            if (page == "contact") item {
                Button(onClick = { Fallback.openEmail(ctx, "mfayyazrajput1@gmail.com") },
                    Modifier.fillMaxWidth().height(50.dp)) { Text("Send Email") }
            }
            item { BannerAd() }
        }
    }
}

private fun titleFor(page: String) = if (page == "privacy") "Privacy Policy" else "Terms"
