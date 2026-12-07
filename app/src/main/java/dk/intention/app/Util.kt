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

/** "11:12 · man. 7. dec." */
internal fun timeAndDate(t: Long): String =
    SimpleDateFormat("HH:mm · EEE d. MMM", Locale("da")).format(Date(t))

internal fun periodText(hours: Int): String = when (hours) {
    24 -> "pr. dag"
    1 -> "pr. time"
    else -> "pr. $hours timer"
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
