package dk.intention.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.ArrayRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/** Starts the language setup before anything else runs. */
class IntentApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.init(this)
    }
}

/**
 * The app's language: the phone's language by default, or one chosen in Settings.
 * Everything gets its texts through [t], [tp] and [ta], so all screens, notifications
 * and the blocking service speak the same language.
 */
object Lang {
    /** Language tag to native name. "" = follow the phone. */
    val options = listOf(
        "" to "",
        "en" to "English",
        "da" to "Dansk",
        "de" to "Deutsch",
        "fr" to "Français",
        "es" to "Español",
        "pt" to "Português",
        "sv" to "Svenska",
        "nb" to "Norsk",
    )

    private lateinit var app: Context
    private var localized: Context? = null

    fun init(c: Context) {
        app = c.applicationContext
        localized = null
    }

    fun tag(c: Context = app): String =
        c.getSharedPreferences("lang", Context.MODE_PRIVATE).getString("tag", "") ?: ""

    /** The locale texts and dates use right now. */
    fun locale(): Locale {
        val t = tag()
        return if (t.isEmpty()) Resources.getSystem().configuration.locales[0] else Locale.forLanguageTag(t)
    }

    /** A context whose resources are in the chosen language (unchanged when following the phone). */
    fun wrap(base: Context): Context {
        val t = base.getSharedPreferences("lang", Context.MODE_PRIVATE).getString("tag", "") ?: ""
        if (t.isEmpty()) return base
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(t))
        return base.createConfigurationContext(cfg)
    }

    /** Context for looking up texts outside activities (service, notifications, widget). */
    val ctx: Context
        get() = localized ?: wrap(app).also { localized = it }

    /** Saves the choice and restarts the app's screens in the new language. */
    fun set(activity: Activity, newTag: String) {
        app.getSharedPreferences("lang", Context.MODE_PRIVATE).edit().putString("tag", newTag).commit()
        localized = null
        activity.startActivity(
            Intent(activity, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        IntentionWidget.update(app)
    }
}

/** Text in the app's language. Without arguments the text is used as-is (no formatting). */
fun t(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) Lang.ctx.getString(id) else Lang.ctx.getString(id, *args)

/** Plural text, e.g. tp(R.plurals.days_n, 3, 3) = "3 days". */
fun tp(@PluralsRes id: Int, n: Int, vararg args: Any): String =
    if (args.isEmpty()) Lang.ctx.resources.getQuantityString(id, n) else Lang.ctx.resources.getQuantityString(id, n, *args)

/** A list of texts (used for varied notification wording). */
fun ta(@ArrayRes id: Int): List<String> = Lang.ctx.resources.getStringArray(id).toList()
