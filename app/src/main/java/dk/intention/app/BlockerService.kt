package dk.intention.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.widget.Toast
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Watches which app is in front. When a tracked app appears without an active session
 * (or during a block period), it covers it with [BlockActivity]. A 5-second check also
 * ends sessions that run out while the app is open.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var currentPkg: String? = null
    private var lastBlockPkg: String? = null
    private var lastBlockAt = 0L

    // Time tracking: milliseconds in the foreground app not yet saved
    private var fgSince = System.currentTimeMillis()
    private val pendingMs = HashMap<String, Long>()
    private var lastFlush = System.currentTimeMillis()

    // Total screen time (screen on and unlocked)
    private var screenSince = System.currentTimeMillis()
    private var pendingScreenMs = 0L

    // Session end time we already warned about, per app
    private val warned = HashMap<String, Long>()

    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            accountTime(now)
            accountScreen(now)
            check(currentPkg)
            warnBeforeEnd(now)
            if (now - lastFlush >= 30_000) flush(now)
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Recap.schedule(this)
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val type = event.eventType
        val pkg = event.packageName?.toString() ?: return
        val browser = Web.isBrowser(pkg)
        val now = System.currentTimeMillis()

        when (type) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> Unit
            // Inside a browser the page can change without a new window: re-read the address bar now and then.
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (!browser || now - lastUrlCheck < 500) return
            }
            else -> return
        }
        // The notification shade and the keyboard don't mean the user left the app.
        if (pkg == "com.android.systemui" || pkg == keyboardPackage()) return

        accountTime(now)
        currentPkg = if (browser) resolveBrowser(pkg, now) else pkg
        currentBrowser = if (browser) pkg else null
        check(currentPkg)
    }

    /** The browser in front, when [currentPkg] was resolved from a website. */
    private var currentBrowser: String? = null

    private var lastUrlCheck = 0L
    private var lastBrowser: String? = null

    /**
     * If the browser shows the website of a tracked app (e.g. instagram.com), treat it as that app,
     * so the same limits and sessions apply.
     */
    private fun resolveBrowser(browser: String, now: Long): String {
        lastUrlCheck = now
        val url = readUrl(browser)
        if (url == null) {
            // Address bar hidden (e.g. while scrolling): keep what we knew for this browser.
            return if (lastBrowser == browser) currentPkg ?: browser else browser
        }
        lastBrowser = browser
        val app = Web.appForUrl(url, Store.load(this).apps)
        return app?.pkg ?: browser
    }

    private fun readUrl(browser: String): String? = try {
        val root = rootInActiveWindow
        if (root == null || root.packageName?.toString() != browser) {
            null
        } else {
            Web.urlBarIds(browser).firstNotNullOfOrNull { id ->
                val node = root.findAccessibilityNodeInfosByViewId(id).firstOrNull()
                when {
                    node == null -> null
                    // The user is typing (and the browser may auto-complete "instagram.com"): not a visit yet.
                    node.isFocused -> ""
                    else -> node.text?.toString()?.takeIf { it.isNotBlank() }
                }
            }
        }
    } catch (e: Exception) {
        null
    }

    /** Adds time only while a tracked app is on screen in an active session (not while it's blocked). */
    private fun accountTime(now: Long) {
        val p = currentPkg
        val elapsed = now - fgSince
        fgSince = now
        if (p == null || p == packageName || elapsed <= 0) return
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        if (!interactive) return
        val state = Store.load(this)
        val app = state.apps.firstOrNull { it.pkg == p } ?: return
        if (Blocker.status(state, app, now) is Blocker.Status.Active) {
            pendingMs[p] = (pendingMs[p] ?: 0L) + elapsed.coerceAtMost(10_000)
        }
    }

    private fun accountScreen(now: Long) {
        val elapsed = now - screenSince
        screenSince = now
        if (elapsed <= 0) return
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: false
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: true
        val counted = currentPkg?.let { it !in ScreenExclusions.get(this) } ?: true
        if (interactive && !locked && counted) pendingScreenMs += elapsed.coerceAtMost(10_000)
    }

    private fun flush(now: Long) {
        lastFlush = now
        val screenSeconds = (pendingScreenMs / 1000).toInt()
        if (screenSeconds > 0) {
            Stats.add(this, Stats.SCREEN, seconds = screenSeconds)
            pendingScreenMs -= screenSeconds * 1000L
        }
        if (pendingMs.isNotEmpty()) {
            val tracked = Store.load(this).apps.map { it.pkg }.toSet()
            pendingMs.forEach { (p, ms) ->
                val seconds = (ms / 1000).toInt()
                if (p in tracked && seconds > 0) Stats.add(this, p, seconds = seconds)
            }
            pendingMs.clear()
        }
        IntentionWidget.update(this)
    }

    private fun warnBeforeEnd(now: Long) {
        val p = currentPkg ?: return
        val state = Store.load(this)
        val app = state.apps.firstOrNull { it.pkg == p } ?: return
        val status = Blocker.status(state, app, now) as? Blocker.Status.Active ?: return
        val left = status.until - now
        if (left in 1..60_000 && warned[p] != status.until) {
            warned[p] = status.until
            Toast.makeText(this, t(R.string.closes_in_minute, app.label), Toast.LENGTH_LONG).show()
        }
    }

    private fun keyboardPackage(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')

    private fun check(pkg: String?) {
        if (pkg == null || pkg == packageName) return
        if (!Premium.isActive(this)) return
        val state = Store.load(this)
        val app = state.apps.firstOrNull { it.pkg == pkg } ?: return
        val now = System.currentTimeMillis()
        if (Blocker.status(state, app, now) is Blocker.Status.Active) return

        // Don't fire twice for the same launch.
        if (pkg == lastBlockPkg && now - lastBlockAt < 1_500) return
        lastBlockPkg = pkg
        lastBlockAt = now
        Stats.add(this, pkg, stopped = 1)

        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_PKG, pkg)
                .putExtra(BlockActivity.EXTRA_BROWSER, if (pkg == currentPkg) currentBrowser else null)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
        )
    }

    override fun onInterrupt() = Unit

    /** Called when the user switches the blocker off under Accessibility. */
    override fun onUnbind(intent: Intent?): Boolean {
        val t = today()
        Store.update(this) { s -> s.copy(apps = s.apps.map { it.broken(t) }) }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        flush(System.currentTimeMillis())
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
