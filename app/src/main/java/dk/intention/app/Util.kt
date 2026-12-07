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

/**
 * Clear explanations shown before Intention sends the user to grant a sensitive permission
 * (required by Google Play for accessibility and usage access).
 */
internal object Disclosure {
    private fun show(activity: android.app.Activity, title: String, message: String, onAccept: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Accepter og fortsæt") { _, _ -> onAccept() }
            .setNegativeButton("Ikke nu", null)
            .show()
    }

    fun accessibility(activity: android.app.Activity, onAccept: () -> Unit) = show(
        activity,
        "Intention bruger tilgængelighed",
        "For at kunne stoppe de apps, du selv har valgt, bruger Intention Androids tilgængelighedstjeneste til at se, " +
            "hvilken app der er åben – og i browsere kun adressen på siden (fx instagram.com).\n\n" +
            "Det bruges udelukkende til at vise Intention-skærmen, når du åbner en app eller side, du har begrænset. " +
            "Intention læser ikke andet indhold på skærmen, og intet sendes fra din telefon.\n\n" +
            "Du kan slå det fra igen under Indstillinger → Tilgængelighed.",
        onAccept,
    )

    fun usage(activity: android.app.Activity, onAccept: () -> Unit) = show(
        activity,
        "Intention bruger din brugsstatistik",
        "Intention læser telefonens brugsstatistik – hvilke apps der har været åbne og hvor længe – " +
            "for at vise din skærmtid, dit gennemsnit og hvad tiden går til.\n\n" +
            "Data bliver på din telefon og sendes ingen steder hen. " +
            "Du kan fjerne adgangen igen under Indstillinger → Brugsadgang.",
        onAccept,
    )
}

/** True for the Google Play build: Play handles updates. */
internal val isPlayBuild: Boolean get() = BuildConfig.STORE == "play"
