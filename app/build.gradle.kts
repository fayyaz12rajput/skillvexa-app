plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Applied only when Fayyaz adds app/google-services.json (Firebase project).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
    apply(plugin = "com.google.firebase.firebase-perf")
}

android {
    namespace = "com.skillvexa.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.skillvexa.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 18
        versionName = "2.7"
        // YouTube Data API v3 key via -PYOUTUBE_API_KEY=... (CI secret). Empty = seed courses only.
        buildConfigField("String", "YOUTUBE_API_KEY", "\"${project.findProperty("YOUTUBE_API_KEY") ?: ""}\"")
        // Google Sign-In web client id via -PGOOGLE_WEB_CLIENT_ID=... (from Firebase console).
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${project.findProperty("GOOGLE_WEB_CLIENT_ID") ?: ""}\"")
        // AI Tutor secure backend proxy URL via -PAI_ENDPOINT=https://... (no AI key in app).
        buildConfigField("String", "AI_ENDPOINT", "\"${project.findProperty("AI_ENDPOINT") ?: ""}\"")
        // Public legal pages (Play requires privacy policy URL; publish docs/ pages first).
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"${project.findProperty("PRIVACY_POLICY_URL") ?: "https://fayyaz12rajput.github.io/skillvexa-app/privacy-policy.html"}\"")
        buildConfigField("String", "TERMS_URL", "\"${project.findProperty("TERMS_URL") ?: "https://fayyaz12rajput.github.io/skillvexa-app/terms.html"}\"")
        buildConfigField("String", "DELETE_ACCOUNT_URL", "\"${project.findProperty("DELETE_ACCOUNT_URL") ?: "https://fayyaz12rajput.github.io/skillvexa-app/delete-account.html"}\"")
        // AdMob 5 unit IDs via CI secrets/properties; blank or DEBUG -> Google TEST IDs in Ads.kt.
        buildConfigField("String", "ADMOB_BANNER_ID", "\"${project.findProperty("ADMOB_BANNER_ID") ?: ""}\"")
        buildConfigField("String", "ADMOB_SQUARE_ID", "\"${project.findProperty("ADMOB_SQUARE_ID") ?: ""}\"")
        buildConfigField("String", "ADMOB_NATIVE_ID", "\"${project.findProperty("ADMOB_NATIVE_ID") ?: ""}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${project.findProperty("ADMOB_INTERSTITIAL_ID") ?: ""}\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"${project.findProperty("ADMOB_REWARDED_ID") ?: ""}\"")
        buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"${project.findProperty("ADMOB_APP_OPEN_ID") ?: ""}\"")
        // AdMob app id for manifest; blank -> Google TEST app id.
        manifestPlaceholders["ADMOB_APP_ID"] =
            (project.findProperty("ADMOB_APP_ID") as? String)?.takeIf { it.isNotBlank() }
                ?: "ca-app-pub-7211548122441212~3316887189"
    }
    val releaseStoreFile = (project.findProperty("RELEASE_STORE_FILE") as? String)
        ?: if (file("../release.keystore").exists()) "../release.keystore" else null
    if (releaseStoreFile != null) signingConfigs { create("release") {
        storeFile = file(releaseStoreFile)
        storePassword = project.findProperty("RELEASE_STORE_PASSWORD") as? String
        keyAlias = project.findProperty("RELEASE_KEY_ALIAS") as? String
        keyPassword = project.findProperty("RELEASE_KEY_PASSWORD") as? String
    } }
    buildTypes { release {
        isMinifyEnabled = false
        if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3:1.3.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-analytics-ktx")
    implementation("com.google.firebase:firebase-crashlytics-ktx")
    implementation("com.google.firebase:firebase-perf-ktx")
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    implementation("com.google.android.gms:play-services-tasks:18.1.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
