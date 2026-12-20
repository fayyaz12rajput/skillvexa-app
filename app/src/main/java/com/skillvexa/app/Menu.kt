package com.skillvexa.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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

    // Info page key -> (title, body). Simple English / Roman Urdu mix.
    val pages: Map<String, Pair<String, String>> = mapOf(
        "about" to ("About Us" to
            "Skillvexa ek learning app hai jahan aap duniya bhar ke YouTube course playlists se skills seekh sakte hain — English, Hindi, Urdu, Arabic aur Spanish sections mein.\n\n" +
            "Har course ek YouTube playlist hai aur channel ka naam har course par saaf likha hota hai. Videos official YouTube player mein chalti hain.\n\n" +
            "Skillvexa koi degree ya accredited qualification nahi deta. Ye sirf seekhne ke liye hai: enroll karen, lessons complete karen, progress dekhen aur final quiz se apni samajh check karen.\n\n" +
            "Learn Skills. Build Your Future."),
        "how_to_learn" to ("How to Learn" to
            "1. Language section chunen: English, Hindi, Urdu, Arabic ya Spanish.\n" +
            "2. Category ya mini-category chunen, jaise Programming > Python, ya Graphic Designing > Photoshop.\n" +
            "3. Course kholen aur 'Is course mein aap seekhenge' wali detail parhen.\n" +
            "4. Neeche Enroll button dabayen.\n" +
            "5. Lessons ek ek karke dekhen. Video ke baad Mark Complete dabayen, next video khul jayegi.\n" +
            "6. Enrolled section mein dekhen kitne percent complete hua aur kitna baaki hai.\n" +
            "7. Samajh na aaye to AI Tutor se usi course/video par sawal poochhen.\n" +
            "8. Course 100% complete ho jaye to Final Quiz den."),
        "how_to_enroll" to ("How to Enroll" to
            "1. Home ya Categories se apna course chunen. Search se bhi course mil sakta hai.\n" +
            "2. Course detail page par pehle ye parhen ke is playlist mein aap kya kya seekhenge, aur lessons ki list dekhen.\n" +
            "3. Page ke neeche Enroll Now button dabayen.\n" +
            "4. Course aapke Enrolled / My Courses section mein chala jayega.\n" +
            "5. Wahan har course ka percent complete aur percent baaki dikhega.\n" +
            "6. Enroll ke baghair videos play nahi hoti — pehle enroll, phir learning shuru."),
        "quiz_system" to ("Quiz System" to
            "Jab course 100% complete ho jaye, Final Quiz khulta hai.\n\n" +
            "• Maximum 20 MCQs (multiple choice sawal) hote hain.\n" +
            "• Har sawal ke options mein se sahi jawab chunen.\n" +
            "• 80% se zyada score aaye to Pass.\n" +
            "• Score kam aaye to dobara try kar sakte hain — pehle lessons dobara dekh lena behtar hai.\n" +
            "• Quiz score aapke Enrolled course par save ho jata hai.\n\n" +
            "Quiz sirf apni samajh check karne ke liye hai."),
        "login_system" to ("Login / Signup System" to
            "Skillvexa mein login do tareeqon se hota hai:\n\n" +
            "1. Google account se — Continue with Google dabayen, direct login ho jayega.\n" +
            "2. Gmail se signup — apna Gmail aur password likh kar account banayen. Gmail hi aapka username hoga.\n\n" +
            "Login ke baad profile mein sirf apna full name aur Gmail hota hai. Koi identity document ya address nahi manga jata.\n\n" +
            "Guest mode bhi hai: baghair account courses dekh sakte hain, lekin progress sirf is device par save hogi. Account se progress aapke account mein save hoti hai.\n\n" +
            "Account delete karna ho to Settings > Delete Account & Data."),
        "search_help" to ("Search System" to
            "Home page par search bar mein topic likhen, jaise 'Python', 'Photoshop' ya 'Video Editing', phir search button dabayen.\n\n" +
            "• Search aapke selected language section ke andar hoti hai: Hindi section mein Hindi courses, Urdu mein Urdu, English mein English.\n" +
            "• Results duniya bhar ki YouTube course playlists se aate hain.\n" +
            "• Load More dabane se aur courses aate hain.\n" +
            "• Category aur mini-category se bhi courses milte hain, jaise Programming > Java.\n\n" +
            "Note: Live search ke liye internet chahiye. Baghair internet curated catalogue dikhega."),
        "faq" to ("Help / FAQ" to
            "Sawal: Course kaise shuru karun?\nJawab: Course kholen, detail parhen, neeche Enroll dabayen, phir lessons dekhen.\n\n" +
            "Sawal: Videos kahan chalti hain?\nJawab: App ke andar official YouTube player mein. Sirf usi playlist ki videos chalti hain.\n\n" +
            "Sawal: Progress kaise pata chalega?\nJawab: Enrolled section mein har course ka percent complete aur baaki dikhta hai.\n\n" +
            "Sawal: Quiz kab hota hai?\nJawab: Course 100% complete hone par. 20 MCQs, 80% se zyada par Pass.\n\n" +
            "Sawal: AI Tutor kya hai?\nJawab: Course se related sawal poochhen, AI Tutor jawab dega. Player aur course page se bhi khulta hai.\n\n" +
            "Sawal: Language kaise badlun?\nJawab: Home par language section chunen — English, Hindi, Urdu, Arabic, Spanish.\n\n" +
            "Sawal: Account delete kaise karun?\nJawab: Menu > Settings > Delete Account & Data.\n\n" +
            "Sawal: Ads kyun aate hain?\nJawab: App free hai, ads se chalta hai. Video complete hone par chhota ad aata hai, phir next video."),
        "contact" to ("Contact / Support" to
            "Koi sawal, masla ya suggestion ho to email karen:\n\nmfayyazrajput1@gmail.com\n\n" +
            "Email mein apna masla saaf likhen aur ho sake to screenshot bhi bhejen, taake jaldi madad ho sake."),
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
    NavigationBar(containerColor = Color.White) {
        NavigationBarItem(current == "home", nav.home, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
        NavigationBarItem(current == "categories", nav.categories, icon = { Icon(Icons.Default.Category, null) }, label = { Text("Categories") })
        NavigationBarItem(current == "enrolled", nav.enrolled, icon = { Icon(Icons.Default.School, null) }, label = { Text("Enrolled") })
        NavigationBarItem(current == "ai", nav.ai, icon = { Icon(Icons.Default.SmartToy, null) }, label = { Text("AI Tutor") })
        NavigationBarItem(current == "menu", nav.menu, icon = { Icon(Icons.Default.Menu, null) }, label = { Text("Menu") })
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
            bottomBar = { BottomNav("categories", nav) }
        ) { pad ->
            LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Language section", fontWeight = FontWeight.Bold, color = Navy)
                    Row(
                        Modifier.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Seed.languages.forEach { l ->
                            FilterChip(lang == l, { onLang(l); Analytics.languageSection(l) },
                                label = { Text(if (l == "All") "🌍 All" else l) })
                        }
                    }
                    Text("Category chunen, phir mini-category — courses usi language mein milenge.",
                        color = Color.Gray, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    BannerAd()
                }
                items(MenuData.groups) { group ->
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
                    ) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    expanded = if (expanded == group.name) null else group.name
                                }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(group.icon, null, tint = Purple)
                                Spacer(Modifier.width(12.dp))
                                Text(group.name, fontWeight = FontWeight.Bold, color = Navy,
                                    modifier = Modifier.weight(1f))
                                Text("${group.minis.size}", color = Color.Gray)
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
                    title = { Text("Menu", color = Navy, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = openDrawer) { Icon(Icons.Default.Menu, "Menu") } }
                )
            },
            bottomBar = { BottomNav("menu", nav) }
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
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { }
        }
    }
    val (title, body) = MenuData.pages[page] ?: when (page) {
        "privacy" -> "Privacy Policy" to "Privacy Policy web page par khul rahi hai. Agar na khule to browser mein ye link kholen:\n\n${BuildConfig.PRIVACY_POLICY_URL}"
        "terms" -> "Terms" to "Terms web page par khul rahe hain. Agar na khule to browser mein ye link kholen:\n\n${BuildConfig.TERMS_URL}"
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
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Image(painterResource(R.drawable.logo_icon), null, Modifier.size(72.dp))
                Spacer(Modifier.height(8.dp))
                Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
            }
            item { Text(body, color = Charcoal, lineHeight = 22.sp) }
            if (page == "contact") item {
                Button(onClick = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:mfayyazrajput1@gmail.com")))
                    } catch (e: Exception) { }
                }, Modifier.fillMaxWidth().height(50.dp)) { Text("Email karen") }
            }
            item { BannerAd() }
        }
    }
}
