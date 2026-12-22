package com.skillvexa.app

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.delay

/**
 * Skillvexa AdMob — 5 ad unit types (Fayyaz, 2026-12-20):
 *  1. BANNER       (adaptive banner)        Home + other pages + Enrolled
 *  2. SQUARE       (medium rectangle 300x250) Home + Enrolled
 *  3. NATIVE       (native advanced)        Enrolled list (multiple ads)
 *  4. INTERSTITIAL (video complete -> ad -> next video; 10-15s typical)
 *  5. REWARDED     (course 100% complete -> ad -> final quiz; ~30s typical)
 *
 * Real unit IDs come from CI secrets / gradle properties via BuildConfig
 * (ADMOB_BANNER_ID, ADMOB_SQUARE_ID, ADMOB_NATIVE_ID,
 *  ADMOB_INTERSTITIAL_ID, ADMOB_REWARDED_ID; app id via ADMOB_APP_ID
 *  manifest placeholder). When a real ID is blank — and always in DEBUG
 * builds — Google's official TEST ad unit IDs are used, so no fake/real
 * ID is ever hardcoded and own ads are never clicked in testing.
 * Ad length is decided by Google/the advertiser, not the app.
 */
object AdUnits {
    // Google official sample/test IDs (developers.google.com/admob/android/test-ads)
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/6300978111"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private const val TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110"
    private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"

    // Current AdMob units for Skillvexa (app ~3316887189), verified in
    // AdMob console 2026-12-22. Public IDs. These are production
    // defaults: CI secrets still hold the OLD unit IDs below, which do
    // not exist in AdMob anymore, so old/blank secret values are
    // replaced with the current units. A different non-blank secret
    // (future unit change) still wins.
    private const val PUB = "ca-app-pub-7211548122441212"
    private const val CUR_BANNER = "$PUB/3189697292"
    private const val CUR_INTERSTITIAL = "$PUB/2048429741"
    private const val CUR_REWARDED = "$PUB/7903267428"
    private const val CUR_APP_OPEN = "$PUB/6340827514"
    private const val CUR_NATIVE = "$PUB/9479779135"
    private val OLD_IDS = setOf(
        "$PUB/8778289395", "$PUB/4909170452", "$PUB/5817084130",
        "$PUB/4681939746", "$PUB/8429613069"
    )

    private fun pick(real: String, current: String, test: String) = when {
        BuildConfig.DEBUG -> test
        real.isBlank() || real in OLD_IDS -> current
        else -> real
    }

    val banner get() = pick(BuildConfig.ADMOB_BANNER_ID, CUR_BANNER, TEST_BANNER)
    // No separate square unit exists in AdMob; square (300x250) uses
    // the banner unit.
    val square get() = pick(BuildConfig.ADMOB_SQUARE_ID, CUR_BANNER, TEST_BANNER)
    val native get() = pick(BuildConfig.ADMOB_NATIVE_ID, CUR_NATIVE, TEST_NATIVE)
    val interstitial get() = pick(BuildConfig.ADMOB_INTERSTITIAL_ID, CUR_INTERSTITIAL, TEST_INTERSTITIAL)
    val rewarded get() = pick(BuildConfig.ADMOB_REWARDED_ID, CUR_REWARDED, TEST_REWARDED)
    val appOpen get() = pick(BuildConfig.ADMOB_APP_OPEN_ID, CUR_APP_OPEN, TEST_APP_OPEN)
}

object Ads {
    private var initialized = false
    /** True only after MobileAds.initialize completes. Ad views must not
     *  call loadAd before this (early loads fail silently / no-fill and
     *  never recover). Compose reads this state and loads when it flips. */
    var sdkReady by mutableStateOf(false)
        private set
    private val readyCallbacks = mutableListOf<() -> Unit>()
    /** Run [cb] now if SDK ready, else queue it for init completion. */
    fun whenReady(cb: () -> Unit) {
        if (sdkReady) cb() else readyCallbacks.add(cb)
    }
    /** Retry delays for failed loads: 5s, 15s, 30s, 30s, 30s (max ~5). */
    val RETRY_DELAYS_MS = longArrayOf(5_000, 15_000, 30_000, 30_000, 30_000)
    val mainHandler = Handler(Looper.getMainLooper())

    /** UMP consent first (EEA/UK), then Mobile Ads init. Safe to call once. */
    fun init(activity: Activity) {
        if (initialized) return
        initialized = true
        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.DEBUG) setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity).build()
            )
        }.build()
        val consentInfo: ConsentInformation =
            UserMessagingPlatform.getConsentInformation(activity)
        consentInfo.requestConsentInfoUpdate(activity, params, {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                if (consentInfo.canRequestAds()) startSdk(activity)
            }
            if (consentInfo.canRequestAds()) startSdk(activity)
        }, {
            // Consent update failed: still init; SDK serves non-personalized/limited ads.
            startSdk(activity)
        })
        if (consentInfo.canRequestAds()) startSdk(activity)
        // Safety net: if the consent update hangs, re-check after 4s so the
        // SDK still starts wherever consent allows ads (e.g. non-EEA).
        mainHandler.postDelayed({
            if (consentInfo.canRequestAds()) startSdk(activity)
        }, 4_000)
    }

    /** UMP privacy options (GDPR/US states) — Settings entry point. */
    fun showPrivacyOptions(activity: Activity) {
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
        } catch (e: Exception) { }
    }

    private var sdkStarted = false
    private fun startSdk(context: Context) {
        if (sdkStarted) return
        sdkStarted = true
        MobileAds.initialize(context.applicationContext) {
            sdkReady = true
            val cbs = readyCallbacks.toList(); readyCallbacks.clear()
            cbs.forEach { it() }
            InterstitialAds.preload(context.applicationContext)
            RewardedAds.preload(context.applicationContext)
            AppOpenAds.loadAndShowOnLaunch(context)
        }
    }
}

/** Adaptive banner. Placed in normal layout flow, never over the player. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) =
    AdViewBox(AdUnits.banner, AdSize.BANNER, "banner", modifier)

/** Square box ad: medium rectangle 300x250 (1:1-style box on Home). */
@Composable
fun SquareAd(modifier: Modifier = Modifier) =
    AdViewBox(AdUnits.square, AdSize.MEDIUM_RECTANGLE, "square", modifier)

/**
 * Banner/square AdView that loads ONLY after MobileAds.initialize
 * completes (Ads.sdkReady) and retries onAdFailedToLoad with backoff
 * 5s/15s/30s (max 5 retries). Previously loadAd ran in remember{}
 * before SDK init finished, so first loads failed and never retried.
 * v1.7: no-fill collapses the reserved height to 0 (retries continue
 * in the background); a filled retry expands it again.
 */
@Composable
private fun AdViewBox(unitId: String, size: AdSize, type: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val ready = Ads.sdkReady
    var attempt by remember { mutableStateOf(0) }
    // v1.7: reserve space only while the first load is in flight or an ad
    // is actually loaded. On no-fill the box collapses to 0 height (no
    // big blank white area on Home top/footer or any sticky banner),
    // retries keep running in the background, and it expands again as
    // soon as a retry fills.
    var loaded by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val adView = remember {
        AdView(ctx).apply {
            adUnitId = unitId
            setAdSize(size)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }
    // Listener wraps Analytics listener + retry scheduling.
    DisposableEffect(adView) {
        val analytics = Analytics.adListener(type)
        adView.adListener = object : AdListener() {
            override fun onAdImpression() = analytics.onAdImpression()
            override fun onAdClicked() = analytics.onAdClicked()
            override fun onAdLoaded() { loaded = true; failed = false }
            override fun onAdFailedToLoad(error: LoadAdError) {
                loaded = false; failed = true
                if (attempt < Ads.RETRY_DELAYS_MS.size) {
                    val delay = Ads.RETRY_DELAYS_MS[attempt]
                    Ads.mainHandler.postDelayed({ attempt++ }, delay)
                }
            }
        }
        onDispose { adView.destroy() }
    }
    LaunchedEffect(ready, attempt) {
        // Expand before every retry: AdMob will not fill/render an AdView
        // clipped to 0 height, so collapsing on no-fill made retries
        // fail forever and banners never appeared.
        if (attempt > 0) failed = false
        if (ready) adView.loadAd(AdRequest.Builder().build())
    }
    // If nothing has filled within 10s (SDK/consent delay or slow
    // no-fill), collapse the reserved space too; a later fill expands it.
    LaunchedEffect(Unit) {
        delay(10_000)
        if (!loaded) failed = true
    }
    // Collapsed (0 height, clipped) after a no-fill failure until a
    // retry loads; the AdView stays in the hierarchy at its real size
    // inside the clipped box so background retries can still fill.
    val collapsed = failed && !loaded
    val boxModifier = when {
        collapsed -> modifier.fillMaxWidth().height(0.dp).clipToBounds()
        size == AdSize.BANNER -> modifier.fillMaxWidth().height(54.dp).padding(vertical = 2.dp)
        else -> modifier.fillMaxWidth().padding(vertical = 4.dp)
    }
    Box(boxModifier, contentAlignment = Alignment.Center) {
        AndroidView(factory = { adView },
            modifier = if (size == AdSize.BANNER) Modifier.fillMaxWidth().height(50.dp)
                       else Modifier.fillMaxWidth().height(250.dp))
    }
}

/**
 * Native ad with clear "Ad" label, headline, body, media, icon and CTA,
 * registered with NativeAdView as AdMob policy requires.
 */
@Composable
fun NativeAdBox(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }
    val ready = Ads.sdkReady
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(ready, attempt) {
        if (!ready || nativeAd != null) return@LaunchedEffect
        AdLoader.Builder(ctx, AdUnits.native)
            .forNativeAd { ad -> nativeAd = ad }
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    nativeAd = null
                    if (attempt < Ads.RETRY_DELAYS_MS.size) {
                        val delay = Ads.RETRY_DELAYS_MS[attempt]
                        Ads.mainHandler.postDelayed({ attempt++ }, delay)
                    }
                }
                override fun onAdImpression() { Analytics.adEvent("native", "impression") }
                override fun onAdClicked() { Analytics.adEvent("native", "click") }
            })
            .build()
            .loadAd(AdRequest.Builder().build())
    }
    DisposableEffect(Unit) { onDispose { nativeAd?.destroy() } }
    val ad = nativeAd ?: return
    Box(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        AndroidView(factory = { context ->
            val adView = NativeAdView(context)
            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 16, 24, 16)
                setBackgroundColor(AndroidColor.parseColor("#F8FAFC"))
            }
            val label = TextView(context).apply {
                text = "Ad"; textSize = 11f; setTextColor(AndroidColor.parseColor("#635BEB"))
            }
            val headline = TextView(context).apply {
                text = ad.headline; textSize = 16f
                setTextColor(AndroidColor.parseColor("#172554"))
            }
            val body = TextView(context).apply {
                text = ad.body ?: ""; textSize = 13f
                setTextColor(AndroidColor.parseColor("#111827"))
            }
            val media = MediaView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 360
                )
            }
            val icon = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(96, 96)
                ad.icon?.drawable?.let { setImageDrawable(it) }
            }
            val cta = Button(context).apply {
                text = ad.callToAction ?: "Open"
                gravity = Gravity.CENTER
            }
            root.addView(label); root.addView(headline); root.addView(body)
            root.addView(media); root.addView(icon); root.addView(cta)
            adView.addView(root)
            adView.headlineView = headline
            adView.bodyView = body
            adView.mediaView = media
            adView.iconView = icon
            adView.callToActionView = cta
            adView.setNativeAd(ad)
            adView
        }, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Interstitial after a completed video, before the next video opens.
 * Frequency cap: at most 1 interstitial per 3 minutes (policy/user
 * protection — short videos back-to-back do not each force an ad).
 * onDone always runs: after ad close, on load/show failure, or when capped.
 */
object InterstitialAds {
    private var ad: InterstitialAd? = null
    private var loading = false
    private var lastShownAt = 0L
    private var retries = 0
    private const val CAP_MS = 3 * 60 * 1000L

    fun preload(context: Context) {
        if (ad != null || loading) return
        if (!Ads.sdkReady) { Ads.whenReady { preload(context) }; return }
        loading = true
        InterstitialAd.load(context, AdUnits.interstitial, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded; loading = false; retries = 0
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    ad = null; loading = false
                    if (retries < Ads.RETRY_DELAYS_MS.size) {
                        val delay = Ads.RETRY_DELAYS_MS[retries++]
                        Ads.mainHandler.postDelayed({ preload(context) }, delay)
                    }
                }
            })
    }

    /** Ad before a video starts (lesson tap / Watch button). Same cap. */
    fun showBeforeVideo(activity: Activity, onDone: () -> Unit) = show(activity, onDone)

    fun showAfterVideo(activity: Activity, onDone: () -> Unit) = show(activity, onDone)

    private fun show(activity: Activity, onDone: () -> Unit) {
        var done = false
        fun finish() { if (!done) { done = true; onDone() } }
        val now = System.currentTimeMillis()
        val current = ad
        if (current == null || now - lastShownAt < CAP_MS) {
            preload(activity.applicationContext)
            finish()
            return
        }
        ad = null
        lastShownAt = now
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdImpression() { Analytics.adEvent("interstitial", "impression") }
            override fun onAdClicked() { Analytics.adEvent("interstitial", "click") }
            override fun onAdDismissedFullScreenContent() {
                preload(activity.applicationContext); finish()
            }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                preload(activity.applicationContext); finish()
            }
        }
        current.show(activity)
    }
}

/**
 * Rewarded ad when a course reaches 100%, before the final quiz opens.
 * onDone always runs (reward earned, ad closed early, or load failure),
 * so the learner is never blocked from the quiz.
 */
object RewardedAds {
    private var ad: RewardedAd? = null
    private var loading = false
    private var retries = 0

    fun preload(context: Context) {
        if (ad != null || loading) return
        if (!Ads.sdkReady) { Ads.whenReady { preload(context) }; return }
        loading = true
        RewardedAd.load(context, AdUnits.rewarded, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(loaded: RewardedAd) {
                    ad = loaded; loading = false; retries = 0
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    ad = null; loading = false
                    if (retries < Ads.RETRY_DELAYS_MS.size) {
                        val delay = Ads.RETRY_DELAYS_MS[retries++]
                        Ads.mainHandler.postDelayed({ preload(context) }, delay)
                    }
                }
            })
    }

    fun showCourseComplete(activity: Activity, onDone: () -> Unit) {
        val current = ad
        if (current == null) {
            preload(activity.applicationContext)
            onDone()
            return
        }
        ad = null
        var done = false
        fun finish() { if (!done) { done = true; preload(activity.applicationContext); onDone() } }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdImpression() { Analytics.adEvent("rewarded", "impression") }
            override fun onAdClicked() { Analytics.adEvent("rewarded", "click") }
            override fun onAdDismissedFullScreenContent() = finish()
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) = finish()
        }
        current.show(activity) { /* reward earned; quiz opens on dismiss via finish() */ }
    }
}


/**
 * App Open ad: loads after SDK init and shows once on app launch
 * (cold start) if it fills quickly; never blocks the app if no fill.
 */
object AppOpenAds {
    private var shownThisLaunch = false
    private var loading = false

    fun loadAndShowOnLaunch(context: Context) {
        if (shownThisLaunch || loading) return
        val activity = context as? Activity ?: return
        loading = true
        AppOpenAd.load(context, AdUnits.appOpen, AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    loading = false
                    if (shownThisLaunch || activity.isFinishing) return
                    shownThisLaunch = true
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdImpression() { Analytics.adEvent("app_open", "impression") }
                        override fun onAdClicked() { Analytics.adEvent("app_open", "click") }
                    }
                    try { ad.show(activity) } catch (e: Exception) { }
                }
                override fun onAdFailedToLoad(error: LoadAdError) { loading = false }
            })
    }
}

/** Small label helper so ad areas are never confused with course content. */
@Composable
fun AdLabel() {
    Text("Advertisement", color = Color.Gray, fontSize = 10.sp)
}
