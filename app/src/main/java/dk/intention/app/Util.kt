package dk.intention.app

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun hhmm(t: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

/** "11:12 · Mon Dec 7" in the app's language. */
internal fun timeAndDate(time: Long): String =
    SimpleDateFormat(t(R.string.fmt_time_date), Lang.locale()).format(Date(time))

internal fun periodText(hours: Int): String = when (hours) {
    24 -> t(R.string.per_day)
    1 -> t(R.string.per_hour)
    else -> t(R.string.per_hours, hours)
}

private val iconCache = HashMap<String, ImageBitmap?>()

internal fun appIcon(ctx: Context, pkg: String): ImageBitmap? = synchronized(iconCache) {
    iconCache.getOrPut(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

internal fun goHome(ctx: Context) {
    ctx.startActivity(
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

internal fun launchApp(ctx: Context, pkg: String): Boolean {
    val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(intent)
    return true
}

/** Opens Play Protect's settings (where app scanning can be paused). Falls back to the Play Store. */
internal fun openPlayProtect(ctx: Context) {
    val attempts = listOf(
        Intent().setClassName("com.google.android.gms", "com.google.android.gms.security.settings.VerifyAppsSettingsActivity"),
        Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS"),
        ctx.packageManager.getLaunchIntentForPackage("com.android.vending"),
    )
    for (intent in attempts) {
        if (intent == null) continue
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: Exception) {
            // try the next one
        }
    }
}

private val labelCache = HashMap<String, String>()

internal fun appLabel(ctx: Context, pkg: String): String = synchronized(labelCache) {
    labelCache.getOrPut(pkg) {
        try {
            ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
    }
}

/**
 * Clear explanations shown before Intention sends the user to grant a sensitive permission
 * (required by Google Play for accessibility and usage access).
 */
internal object Disclosure {
    private fun show(activity: android.app.Activity, title: String, message: String, onAccept: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(t(R.string.accept_continue)) { _, _ -> onAccept() }
            .setNegativeButton(t(R.string.not_now), null)
            .show()
    }

    fun accessibility(activity: android.app.Activity, onAccept: () -> Unit) =
        show(activity, t(R.string.disc_a11y_title), t(R.string.disc_a11y_body), onAccept)

    fun usage(activity: android.app.Activity, onAccept: () -> Unit) =
        show(activity, t(R.string.disc_usage_title), t(R.string.disc_usage_body), onAccept)
}

/** True for the Google Play build: Play handles updates. */
internal val isPlayBuild: Boolean get() = BuildConfig.STORE == "play"
