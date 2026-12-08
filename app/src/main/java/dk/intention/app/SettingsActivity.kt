package dk.intention.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class SettingsActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Lang.wrap(newBase))

    /** Bumped on resume so permission states refresh after visiting system settings. */
    private var refresh by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        refresh++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { IntentionTheme { Screen() } }
    }

    @Composable
    private fun Screen() {
        @Suppress("UNUSED_VARIABLE") val tick = refresh
        var langDialog by remember { mutableStateOf(false) }
        var recapOn by remember { mutableStateOf(Recap.enabled(this)) }
        val current = Lang.tag(this)
        val currentName = Lang.options.firstOrNull { it.first == current }?.second?.takeIf { it.isNotEmpty() }
            ?: t(R.string.system_default)

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // Header in the brand gradient, like the rest of the app
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(HeroGradient)
                        .statusBarsPadding()
                        .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { finish() }) { Text("←", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                        Text(t(R.string.settings), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Group {
                        Item(t(R.string.language), currentName) { langDialog = true }
                        HorizontalDivider()
                        Item(t(R.string.your_answers), t(R.string.your_answers_hint)) {
                            startActivity(Intent(this@SettingsActivity, OnboardingActivity::class.java))
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { recapOn = !recapOn; Recap.setEnabled(this@SettingsActivity, recapOn) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t(R.string.evening_recap), style = MaterialTheme.typography.bodyLarge)
                                Text(t(R.string.evening_recap_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = recapOn, onCheckedChange = { recapOn = it; Recap.setEnabled(this@SettingsActivity, it) })
                        }
                    }

                    Header(t(R.string.permissions))
                    Group {
                        Item(t(R.string.perm_a11y), onOff(blockerEnabled())) {
                            Disclosure.accessibility(this@SettingsActivity) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        }
                        HorizontalDivider()
                        Item(t(R.string.perm_usage), onOff(UsageHistory.hasAccess(this@SettingsActivity))) {
                            Disclosure.usage(this@SettingsActivity) { UsageHistory.openSettings(this@SettingsActivity) }
                        }
                        HorizontalDivider()
                        Item(t(R.string.perm_notif), onOff(notificationsOn())) {
                            startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            )
                        }
                    }

                    if (Premium.required) {
                        Header(t(R.string.subscription))
                        Group {
                            Item(t(R.string.manage_sub), null) {
                                open("https://play.google.com/store/account/subscriptions?package=$packageName")
                            }
                        }
                    }

                    Header(t(R.string.about))
                    Group {
                        Item(t(R.string.privacy), null) {
                            open("https://github.com/magges1/Intention/blob/main/PRIVACY.md")
                        }
                        if (!isPlayBuild) {
                            HorizontalDivider()
                            Item(t(R.string.search_update), null) {
                                startActivity(Intent(this@SettingsActivity, StatsActivity::class.java).putExtra("checkUpdate", true))
                            }
                        }
                        HorizontalDivider()
                        Item(t(R.string.version_x, Updater.currentVersion(this@SettingsActivity)), null, onClick = null)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        if (langDialog) {
            AlertDialog(
                onDismissRequest = { langDialog = false },
                title = { Text(t(R.string.language)) },
                text = {
                    Column {
                        Lang.options.forEach { (tag, name) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        langDialog = false
                                        if (tag != current) Lang.set(this@SettingsActivity, tag)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = tag == current, onClick = null, modifier = Modifier.padding(12.dp))
                                Text(name.ifEmpty { t(R.string.system_default) })
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { langDialog = false }) { Text(t(R.string.cancel)) } },
            )
        }
    }

    @Composable
    private fun Header(text: String) {
        Text(
            text.uppercase(Lang.locale()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }

    @Composable
    private fun Group(content: @Composable () -> Unit) {
        Surface(shape = RoundedCornerShape(20.dp), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }

    @Composable
    private fun Item(title: String, value: String?, onClick: (() -> Unit)?) {
        val base = Modifier.fillMaxWidth()
        Row(
            modifier = (if (onClick != null) base.clickable(onClick = onClick) else base)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (value != null) {
                    Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onClick != null) Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    private fun onOff(on: Boolean) = if (on) t(R.string.state_on) else t(R.string.state_off)

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
        }
    }

    private fun blockerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun notificationsOn(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}
