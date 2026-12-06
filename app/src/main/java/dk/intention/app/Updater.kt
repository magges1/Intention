package dk.intention.app

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import java.net.HttpURLConnection
import java.net.URL

/** Compares the installed version with the newest GitHub release. */
object Updater {
    val isDev: Boolean get() = BuildConfig.CHANNEL != "prod"

    /** Dev builds follow the "dev" release, prod builds the "latest" release. */
    private val BASE = "https://github.com/magges1/Intention/releases/download/" + if (isDev) "dev" else "latest"
    val APK_URL = "$BASE/Intention.apk"
    private val VERSION_URL = "$BASE/version.txt"

    fun currentVersion(ctx: Context): Int =
        PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0)).toInt()

    /** Newest published build number, or null if it couldn't be fetched. Call off the main thread. */
    fun latestVersion(): Int? = try {
        val conn = URL(VERSION_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.instanceFollowRedirects = true
        conn.useCaches = false
        try {
            conn.inputStream.bufferedReader().use { it.readText().trim().toIntOrNull() }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }
}
