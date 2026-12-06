package dk.intention.app

/** Maps apps to their websites, and knows where browsers keep their address bar. */
object Web {
    private val appDomains: Map<String, List<String>> = mapOf(
        "com.instagram.android" to listOf("instagram.com"),
        "com.facebook.katana" to listOf("facebook.com", "fb.com", "fb.watch"),
        "com.facebook.lite" to listOf("facebook.com", "fb.com"),
        "com.facebook.orca" to listOf("messenger.com"),
        "com.zhiliaoapp.musically" to listOf("tiktok.com"),
        "com.ss.android.ugc.trill" to listOf("tiktok.com"),
        "com.twitter.android" to listOf("x.com", "twitter.com"),
        "com.google.android.youtube" to listOf("youtube.com", "youtu.be"),
        "com.snapchat.android" to listOf("snapchat.com"),
        "com.reddit.frontpage" to listOf("reddit.com"),
        "com.linkedin.android" to listOf("linkedin.com"),
        "com.pinterest" to listOf("pinterest.com", "pin.it"),
        "tv.twitch.android.app" to listOf("twitch.tv"),
        "com.netflix.mediaclient" to listOf("netflix.com"),
        "com.instagram.barcelona" to listOf("threads.net", "threads.com"),
        "com.bereal.ft" to listOf("bere.al"),
    )

    private val urlBars: Map<String, List<String>> = run {
        val chromium = listOf("url_bar")
        mapOf(
            "com.android.chrome" to chromium,
            "com.chrome.beta" to chromium,
            "com.chrome.dev" to chromium,
            "com.chrome.canary" to chromium,
            "com.brave.browser" to chromium,
            "com.microsoft.emmx" to chromium,
            "com.vivaldi.browser" to chromium,
            "com.kiwibrowser.browser" to chromium,
            "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text"),
            "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view"),
            "org.mozilla.firefox_beta" to listOf("mozac_browser_toolbar_url_view"),
            "org.mozilla.focus" to listOf("mozac_browser_toolbar_url_view", "display_url"),
            "com.opera.browser" to listOf("url_field"),
            "com.opera.mini.native" to listOf("url_field"),
            "com.duckduckgo.mobile.android" to listOf("omnibarTextInput"),
        ).mapValues { (pkg, ids) -> ids.map { "$pkg:id/$it" } }
    }

    fun domainsFor(pkg: String): List<String> = appDomains[pkg].orEmpty()

    fun isBrowser(pkg: String): Boolean = pkg in urlBars

    fun urlBarIds(browser: String): List<String> = urlBars[browser].orEmpty()

    /** "https://m.instagram.com/reel/x" -> "m.instagram.com" */
    private fun host(url: String): String =
        url.trim().lowercase()
            .substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')

    /** The tracked app whose website is shown in [url], if any. */
    fun appForUrl(url: String, apps: List<TrackedApp>): TrackedApp? {
        val h = host(url)
        if (h.isEmpty() || h.contains(' ')) return null
        return apps.firstOrNull { app ->
            domainsFor(app.pkg).any { d -> h == d || h.endsWith(".$d") }
        }
    }
}
