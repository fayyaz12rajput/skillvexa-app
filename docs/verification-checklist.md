# Skillvexa verification checklist (do once, in order)

## Firebase / Google Analytics
- [ ] Firebase project `skillvexa` created (account mfayyazrajput1@gmail.com),
      Google Analytics enabled for the project (Analytics -> enable/link GA4).
- [ ] Android app `com.skillvexa.app` added; `google-services.json` placed in
      `app/` (this switches on google-services + Crashlytics + Performance
      Gradle plugins automatically).
- [ ] Authentication: Email/Password + Google enabled; Web client ID copied
      to CI secret `GOOGLE_WEB_CLIENT_ID`.
- [ ] Firestore created + `firestore.rules` published.
- [ ] SHA fingerprints added in Firebase Project settings -> Android app:
      debug SHA-1/SHA-256, release/upload SHA-1/SHA-256, and Play App Signing
      SHA-1/SHA-256 after first Play upload (needed for Google Sign-In).
      Get them with: `keytool -list -v -keystore <keystore> -alias <alias>`.
      Re-download `google-services.json` after adding SHA and commit it.
- [ ] Crashlytics: open Firebase console -> Crashlytics, run app once, force
      a test crash in a debug build, confirm report arrives.
- [ ] Performance: console -> Performance, run app, confirm traces appear
      (can take some hours for first data).
- [ ] Analytics DebugView: `adb shell setprop debug.firebase.analytics.app com.skillvexa.app`,
      use the app, confirm events: app_open, screen_view, login/sign_up,
      profile_complete, course_search, language_section, category_select,
      course_view, enroll, lesson_start, lesson_complete, course_complete,
      quiz_start, quiz_complete, ai_tutor_question, ad_impression, ad_click.
      Turn off with `adb shell setprop debug.firebase.analytics.app .none.`

## YouTube API
- [ ] YouTube Data API v3 enabled; key restricted (Android app
      com.skillvexa.app + release SHA-1, API restriction = YouTube Data API v3);
      CI secret `YOUTUBE_API_KEY`. Watch daily quota (search is expensive).

## AdMob
- [ ] AdMob app created (Android, com.skillvexa.app), 5 units created
      (banner, square/medium-rectangle banner, native advanced, interstitial,
      rewarded); secrets ADMOB_APP_ID/BANNER/SQUARE/NATIVE/INTERSTITIAL/REWARDED.
- [ ] `app-ads.txt` hosted at developer-website root with real publisher ID
      (see docs/app-ads.txt.example); developer website URL set on Play listing.
- [ ] AdMob linked to Play listing after production; UMP consent message
      created in AdMob Privacy & messaging (GDPR + US states as needed).
- [ ] Never click own real ads; verify with test IDs / test device only.

## Play Console
- [ ] Privacy policy published at a public URL (docs/privacy-policy.md) and
      URL entered in Play listing + Data Safety.
- [ ] Data Safety form: use docs/data-safety.md draft. In-app deletion is
      implemented (Settings > Delete Account & Data) + publish
      docs/delete-account.md at DELETE_ACCOUNT_URL and enter it in Play.
- [ ] Content rating: use docs/content-rating.md draft (declare third-party
      YouTube access honestly). Target audience 18+, NOT children/Families.
      Ads declaration = yes, in-app purchases = no.
- [ ] App access: guest mode works without login; still add dedicated
      reviewer test account (email/password) in Play Console, keep it live.
- [ ] Listing: use docs/play-listing.md. Publish privacy/terms/delete pages
      at the exact BuildConfig URLs (or rebuild with real URL properties).
- [ ] targetSdk 36 confirmed in app/build.gradle.kts (Play 2026 requirement).
      Permissions only INTERNET, POST_NOTIFICATIONS (runtime-requested),
      AD_ID. No location/camera/mic/contacts/storage/exact-alarm/FGS.
- [ ] YouTube API key restricted Android app + SHA-1 + API only; quota watch.
      No video download/background play; official embed + channel credit.
- [ ] Store listing must credit YouTube channels, must not claim Skillvexa
      owns courses or issues accredited qualifications.

## Context7
- [ ] After repo push: add `skillvexa-app` to the Context7 GitHub App
      (only-select-repositories), then Library Owners -> Claim library ->
      Add and claim (free). `context7.json` in repo root controls indexing.
      If claiming via public_key instead, paste the modal's url + public_key
      into context7.json exactly as shown, push, then Claim Library.
