package dk.intention.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Full-screen "intention" prompt shown over a tracked app. */
class BlockActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(Lang.wrap(newBase))


    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_BROWSER = "browser"
    }

    private var pkg by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(EXTRA_PKG)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = close()
        })

        setContent {
            IntentionTheme {
                Box(modifier = Modifier.fillMaxSize().background(HeroGradient)) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        val p = pkg
                        if (p != null) BlockScreen(p, onOpen = { openApp(p) }, onClose = ::close)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pkg = intent.getStringExtra(EXTRA_PKG)
    }

    private fun close() {
        val browser = intent.getStringExtra(EXTRA_BROWSER)
        if (browser == null || !leaveSite(browser)) goHome(this)
        finish()
    }

    /** Move the browser away from the blocked site, so the browser itself stays usable. */
    private fun leaveSite(browser: String): Boolean = try {
        startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))
                .setPackage(browser)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (e: Exception) {
        false
    }

    private fun openApp(p: String) {
        when (val result = Blocker.open(applicationContext, p)) {
            Blocker.OpenResult.Ok -> {
                launchApp(this, p)
                finish()
            }
            Blocker.OpenResult.Blocked -> Toast.makeText(this, t(R.string.blocked_now), Toast.LENGTH_SHORT).show()
            Blocker.OpenResult.Exhausted -> Toast.makeText(this, t(R.string.no_opens_left), Toast.LENGTH_SHORT).show()
            is Blocker.OpenResult.Failed -> Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
        }
    }

    @Composable
    private fun BlockScreen(pkg: String, onOpen: () -> Unit, onClose: () -> Unit) {
        var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(10_000)
                tick = System.currentTimeMillis()
            }
        }
        val now = maxOf(tick, System.currentTimeMillis())
        val state = remember(pkg, tick) { Store.load(this@BlockActivity) }
        val app = state.apps.firstOrNull { it.pkg == pkg }
        val icon = remember(pkg) { appIcon(this@BlockActivity, pkg) }

        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(72.dp))
                Spacer(modifier = Modifier.height(16.dp))
            }
            Text(
                app?.label ?: pkg,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            if (app != null && app.streak() > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(t(R.string.streak_hold, tp(R.plurals.days_n, app.streak(), app.streak())))
            }
            Spacer(modifier = Modifier.height(24.dp))

            if (app == null) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp), colors = onGradientButtonColors()) { Text(t(R.string.close)) }
                return@Column
            }

            when (val status = Blocker.status(state, app, now)) {
                is Blocker.Status.Available -> {
                    Text(
                        t(R.string.use_opening, t(R.string.left_of, status.left, status.total) + " " + periodText(app.windowHours)),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(52.dp), colors = onGradientButtonColors()) {
                        Text(t(R.string.open_for, app.sessionMinutes))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp), border = onGradientBorder, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text(t(R.string.no_thanks)) }
                }
                is Blocker.Status.Exhausted -> {
                    Text(
                        t(R.string.none_left_until, timeAndDate(status.nextAt)),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp), colors = onGradientButtonColors()) { Text(t(R.string.close)) }
                }
                is Blocker.Status.Blocked -> {
                    Text(
                        t(R.string.screen_free_until, timeAndDate(status.until)),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp), colors = onGradientButtonColors()) { Text(t(R.string.close)) }
                }
                is Blocker.Status.Active -> {
                    Text(
                        t(R.string.open_until, hhmm(status.until)) + ".",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(52.dp), colors = onGradientButtonColors()) { Text(t(R.string.continue_)) }
                }
            }
        }
    }
}
