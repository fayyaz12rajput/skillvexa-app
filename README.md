# Skillvexa — Learn Skills. Build Your Future.

Android learning app (Kotlin + Jetpack Compose), package `com.skillvexa.app`, v1.0 (1), minSdk 24, targetSdk 36.
Courses are YouTube playlists (one playlist = one course), credited to their channel, played only via the official YouTube IFrame embed. No CNIC, no certificates.

## Features v1
- Login/Signup: Google + Gmail (Firebase Auth), profile = full name + Gmail
- Home categories + search (YouTube Data API v3 playlist search), curated seed courses without key
- Course detail: what you will learn, lessons, Enroll button; enroll required to play
- Enrolled section with % complete / % remaining (local + Firestore)
- Player: official YouTube embed, Previous/Next, Mark Complete; AdMob interstitial/rewarded (see AdMob section)
- Final quiz: max 20 MCQs, pass >80%, score in app only
- AI Tutor chat: course/video context questions via secure backend proxy
- Daily local reminder notification for incomplete courses; email reminder queue doc in Firestore

## Setup (Fayyaz / admin)
1. **Firebase**: create project `skillvexa` → add Android app `com.skillvexa.app` → download `google-services.json` into `app/` → enable Authentication (Email/Password + Google) → create Firestore → publish `firestore.rules`. Copy Web client ID (Authentication → Google) into CI secret `GOOGLE_WEB_CLIENT_ID`.
2. **YouTube API**: Google Cloud Console → enable YouTube Data API v3 → API key (restrict to Android app + API) → CI secret `YOUTUBE_API_KEY`. Without it, seed courses show and search/lessons stay empty.
3. **AI Tutor backend**: deploy `docs/backend-example/index.js` as Firebase Cloud Function, set `AI_API_KEY` server secret (Gemini/OpenAI), put function URL in CI secret `AI_ENDPOINT`. Never put an AI key in the app. Without endpoint, chat shows setup message (no fake answers).
4. **Signing**: create release keystore once, add CI secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. PKCS12 = same store/key password.
5. **Email reminders**: app writes `users/{uid}/meta/reminders` + enrollments with percent. A scheduled backend (Cloud Function + email service) reads incomplete enrollments and emails daily — not included in app, needs email service account.
6. Build: push to GitHub `main` → Actions workflow builds APK+AAB artifact `Skillvexa-v1.0-APK-AAB`, or `./gradlew assembleRelease`.

## Notes
- Quiz bank is topic-based (Python/Java/Design/Web/general); per-course curated questions can replace `Quiz.kt` later.
- Keep channel credit visible; do not claim courses as Skillvexa's own.

## Worldwide courses update — 2026-12-20
- **Language sections on Home:** All Languages, English, Hindi, Urdu, Arabic, Spanish. Hindi section = Hindi courses only, Urdu = Urdu only, English = English only.
- **Categories:** Programming, Graphic Designing, Video Editing, Web/App Dev, Freelancing, Business/Marketing, English Speaking, Data/AI, Office/Excel, Photography, Music, School/College.
- **Seed catalogue: 53 courses** — English 21, Hindi 16, Urdu 12, Arabic 2, Spanish 2. By category: Programming 11, Web/App Dev 8, Graphic Designing 8, Video Editing 4, Business/Marketing 4, Data/AI 3, Office/Excel 3, English Speaking 3, Freelancing 3, School/College 3, Photography 2, Music 1.
- **Direct vs search-resolved:** 7 entries carry direct verified playlist IDs (freeCodeCamp Python, CodeWithHarry Python/Java/JS/React, GFXMentor Photoshop/Illustrator). The other 46 are search-resolved catalogue entries: no invented IDs — each resolves to a real playlist at runtime via YouTube Data API search when the course is opened.
- **Live discovery (needs `YOUTUBE_API_KEY`):** Home loads worldwide playlist results per language + category using `search type=playlist`, `relevanceLanguage` (en/hi/ur/ar/es), `regionCode` (US/IN/PK/SA/ES), category query presets, search bar for any topic, and Load More pagination (`nextPageToken`). Without the key, the 53-course seed catalogue shows filtered by language/category/search and the UI notes live search needs API key setup.
- Course cards show language, category and country badges. Search-resolved courses enroll/play under their resolved real playlist ID.

## AdMob (added 2026-12-20, Fayyaz: setup now, not later)
5 ad unit types in code (`Ads.kt`, Google Mobile Ads SDK + UMP consent):
1. **Banner** (adaptive) — Home (top + bottom), Course Detail, Player (below controls, never over YouTube player), Enrolled, Quiz, AI Tutor.
2. **Square** (medium rectangle 300x250) — Home after every 6th course, Enrolled list.
3. **Native** (native advanced, "Ad" labelled) — Enrolled list (multiple ads: banner + native + square interleaved).
4. **Interstitial** — video Mark Complete -> ad -> next video opens. Frequency cap max 1 per 3 minutes (policy/user protection; short videos back-to-back do not each force an ad). Ad length is set by Google/advertiser (typically 10-15s), app cannot force exact seconds.
5. **Rewarded** — course reaches 100% (last video complete, and before Final Quiz from Detail) -> ad -> quiz opens. Typically ~30s; learner is never blocked if ad fails/closes.

**Setup in AdMob console:** Apps -> Add app (Android, com.skillvexa.app, link Play listing when live) -> copy App ID. Create 5 ad units: Banner, Banner (use as Square/medium-rectangle), Native advanced, Interstitial, Rewarded. Add GitHub Actions secrets: `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_SQUARE_ID`, `ADMOB_NATIVE_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`. Also add `app-ads.txt` on developer website and link AdMob to Play listing after production.
**Test IDs:** blank secrets or DEBUG build automatically use Google official TEST IDs (app `ca-app-pub-3940256099942544~3347511713`). Never click own real ads; test only with test IDs/test device.

## Google Analytics + Crashlytics + Performance (added 2026-12-20)
Complete verification/analytics system in code (`Analytics.kt`) so it does not
need revisiting in later versions:
- **Firebase Analytics** events: `app_open`, `screen_view` (every screen),
  `login`/`sign_up` (method google/email), `profile_complete`, `course_view`,
  `search` (course_search), `language_section`, `category_select`, `enroll`,
  `lesson_start`, `lesson_complete`, `course_complete`, `quiz_start`,
  `quiz_complete` (score/pass), `ai_tutor_question` (length/context only,
  never question text), `ad_impression`/`ad_click` (banner, square, native,
  interstitial, rewarded callbacks). User properties: preferred_language,
  preferred_category. **No name/email/personal data in any event.**
- **Crashlytics + Performance Monitoring** SDKs included; Gradle plugins
  (`com.google.firebase.crashlytics`, `com.google.firebase.firebase-perf`)
  apply automatically once `app/google-services.json` exists, same as the
  google-services plugin. Before that, analytics calls no-op safely.
- **Enable steps:** Firebase console -> project `skillvexa` -> enable Google
  Analytics (link GA4) -> add Android app + `google-services.json` -> open
  Crashlytics and Performance once -> verify events in Analytics DebugView.
  Full one-time list: `docs/verification-checklist.md` (SHA fingerprints,
  app-ads.txt, Play Data Safety, privacy policy URL).

## Context7 (added 2026-12-20)
`context7.json` in repo root (schema https://context7.com/schema/context7.json)
controls Context7 indexing (title, description, docs folder, exclusions,
rules). After pushing the repo: add `skillvexa-app` to the Context7 GitHub
App (only-select-repositories, like the other 3 repos), then Context7
Library Owners -> Claim library -> Add and claim. Alternative public_key
claim: paste the claim modal's `url` + `public_key` into `context7.json`
exactly, push, then Claim Library. Do not invent a public_key.

## Privacy / Terms
Drafts ready to publish: `docs/privacy-policy.md`, `docs/terms.md`
(analytics, ads, YouTube, AI Tutor, account data, deletion by email).
Publish privacy policy at a public URL before Play submission.

## Play Store policy (audit 2026-12-20)
- targetSdk/compileSdk 36, minSdk 24. Permissions: INTERNET,
  POST_NOTIFICATIONS (runtime request), AD_ID only.
- Guest mode (Continue as Guest) + Google/Gmail login; reviewer test
  account still required in Play App access.
- **In-app account deletion**: Settings > Delete Account & Data deletes
  Firestore enrollments/meta/profile + Firebase Auth user + local data;
  web/email path in `docs/delete-account.md`.
- Privacy/Terms/Delete links in Auth + Settings via BuildConfig
  `PRIVACY_POLICY_URL` / `TERMS_URL` / `DELETE_ACCOUNT_URL` properties —
  publish the docs pages at those URLs (or rebuild with real URLs).
- AdMob UMP consent + Settings > Ad Privacy Choices; ads never over player.
- Drafts: `docs/play-listing.md`, `docs/data-safety.md`,
  `docs/content-rating.md`, `docs/privacy-policy.md`, `docs/terms.md`.

## Menu system (2026-12-20)
- Bottom navigation: Home, Categories, Enrolled, AI Tutor, Menu.
- Hamburger drawer on Home/Categories/Enrolled/Menu: profile (name/Gmail),
  Home, Categories with expandable mini-categories, Enrolled, AI Tutor,
  Search help, How to Learn, How to Enroll, Quiz System, Login/Signup
  System, Help/FAQ, About Us, Privacy Policy, Terms, Settings,
  Ad Privacy Choices, Delete Account, Contact/Support, Login/Logout, version.
- 12 categories each with mini-categories (e.g. Programming > Python/Java/
  C++/JavaScript/Kotlin/PHP; Graphic Designing > Photoshop/Illustrator/
  Canva/Logo Design/UI-UX; Video Editing > Premiere Pro/CapCut/After
  Effects/DaVinci Resolve; plus Web/App Dev, Freelancing,
  Business/Marketing, English Speaking, Data/AI, Office/Excel,
  Photography, Music, School/College). Mini-category tap opens Home
  filtered/searched for that topic in the selected language section.
- Info pages in simple English/Roman Urdu: About, How to Learn, How to
  Enroll, Quiz System, Login System, Search System, Help/FAQ, Contact
  (mfayyazrajput1@gmail.com). Privacy/Terms open published web pages.

