package dk.intention.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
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

    private val tick = object : Runnable {
        override fun run() {
            check(currentPkg)
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // The notification shade and the keyboard don't mean the user left the app.
        if (pkg == "com.android.systemui" || pkg == keyboardPackage()) return
        currentPkg = pkg
        check(pkg)
    }

    private fun keyboardPackage(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')

    private fun check(pkg: String?) {
        if (pkg == null || pkg == packageName) return
        val state = Store.load(this)
        val app = state.apps.firstOrNull { it.pkg == pkg } ?: return
        val now = System.currentTimeMillis()
        if (Blocker.status(state, app, now) is Blocker.Status.Active) return

        // Don't fire twice for the same launch.
        if (pkg == lastBlockPkg && now - lastBlockAt < 1_500) return
        lastBlockPkg = pkg
        lastBlockAt = now

        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_PKG, pkg)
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
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
