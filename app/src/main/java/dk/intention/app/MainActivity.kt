package dk.intention.app

import android.annotation.SuppressLint
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(Lang.wrap(newBase))


    private var blockerOn by mutableStateOf(false)
    private var batteryOk by mutableStateOf(true)
    private var appState by mutableStateOf(AppState())
    private var newVersion by mutableStateOf<Int?>(null)
    private var currentVersion = 0
    private var justUpdated by mutableStateOf(false)
    private var todayStats by mutableStateOf(Stats.Day())
    private var profile by mutableStateOf<Profile.Data?>(null)
    private var screenToday by mutableStateOf(0)
    private var lifeLine by mutableStateOf<String?>(null)
    private var avgNow by mutableStateOf<Int?>(null)
    private var premium by mutableStateOf(true)
    private var weekSeconds by mutableStateOf(List(7) { 0 })

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentVersion = Updater.currentVersion(this)
        val meta = getSharedPreferences("meta", MODE_PRIVATE)
        justUpdated = !isPlayBuild && meta.getInt("lastVersion", 0) < currentVersion
        meta.edit().putInt("lastVersion", currentVersion).apply()
        refresh()
        if (Profile.load(this) == null) startActivity(Intent(this, OnboardingActivity::class.java))
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            IntentionTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Dashboard(
                        DashboardModel(
                            blockerOn = blockerOn,
                            batteryOk = batteryOk,
                            state = appState,
                            today = todayStats,
                            profile = profile,
                            screenTodaySeconds = screenToday,
                            lifeLine = lifeLine,
                            avgNow = avgNow,
                            premium = premium,
                            newVersion = newVersion,
                            justUpdated = justUpdated,
                        ),
                        DashboardActions(
                            onEnableBlocker = ::openAccessibilitySettings,
                            onOpenAppInfo = ::openAppInfo,
                            onFixBattery = ::requestBatteryExemption,
                            onSaveApp = ::saveApp,
                            onRemoveApp = ::removeApp,
                            onAddBlock = ::addBlock,
                            onRemoveBlock = ::removeBlock,
                            loadApps = ::launchableApps,
                            iconFor = { appIcon(this, it) },
                            onDownloadUpdate = ::downloadUpdate,
                            onOpenPlayProtect = { openPlayProtect(this) },
                            onDismissUpdated = { justUpdated = false },
                            onOpenStats = { startActivity(Intent(this, StatsActivity::class.java)) },
                            onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                            onOpenPaywall = { startActivity(Intent(this, PaywallActivity::class.java)) },
                            onTick = ::refreshData,
                        ),
                    )
                }
            }
        }
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Ask once for permission to send the evening recap (Android 13+). */
    private fun askForNotificationsOnce() {
        if (android.os.Build.VERSION.SDK_INT < 33 || Profile.load(this) == null) return
        val meta = getSharedPreferences("meta", MODE_PRIVATE)
        if (meta.getBoolean("askedNotifications", false)) return
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        meta.edit().putBoolean("askedNotifications", true).apply()
        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onResume() {
        super.onResume()
        Recap.schedule(this)
        askForNotificationsOnce()
        premium = Premium.isActive(this)
        if (Premium.required) {
            lifecycleScope.launch {
                Billing.refresh(this@MainActivity)
                premium = Premium.isActive(this@MainActivity)
            }
        }
        refresh()
        checkForUpdate(manual = false)
    }

    private fun refresh() {
        blockerOn = isBlockerEnabled()
        // Some phones (OnePlus/OPPO "Allow background usage") never report the exemption,
        // so the card also goes away once the user has opened the battery settings from it.
        batteryOk = getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) ?: true ||
            getSharedPreferences("ui", MODE_PRIVATE).getBoolean("battery_handled", false)
        refreshData()
        // Average over whole days since the start (reads the phone's history, so only on resume)
        avgNow = Profile.load(this)?.let { Profile.averageMinutes(this, it) }?.toInt()
        IntentionWidget.update(this)
    }

    /** App state and today's / this week's numbers for the dashboard. */
    private fun refreshData() {
        appState = Store.load(this)
        val tracked = appState.apps.map { it.pkg }.toSet()
        val stats = Stats.load(this)
        val t = today()
        fun dayTotal(d: Long) = stats[d].orEmpty().filterKeys { it in tracked }.values.fold(Stats.Day()) { acc, x -> acc + x }
        todayStats = dayTotal(t)
        screenToday = ScreenTime.today(this) * 60
        profile = Profile.load(this)
        lifeLine = profile?.let { Profile.lifeLine(this, it) }
        weekSeconds = (6 downTo 0).map { dayTotal(t - it).seconds }
    }

    private fun checkForUpdate(manual: Boolean) {
        if (isPlayBuild) return // Google Play updates the app
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { Updater.latestVersion() }
            when {
                latest == null -> if (manual) toast(t(R.string.update_check_failed))
                latest > currentVersion -> newVersion = latest
                else -> {
                    newVersion = null
                    if (manual) toast(t(R.string.latest_version))
                }
            }
        }
    }

    private fun downloadUpdate() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.APK_URL)))
        toast(t(R.string.open_file_install))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun isBlockerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun openAccessibilitySettings() {
        Disclosure.accessibility(this) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("battery_handled", true).apply()
        if (isPlayBuild) {
            // Play build: open the battery settings list instead of asking directly.
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: Exception) {
                openAppInfo()
            }
            return
        }
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            openAppInfo()
        }
    }

    private fun openApp(app: TrackedApp) {
        when (val result = Blocker.open(applicationContext, app.pkg)) {
            Blocker.OpenResult.Ok -> if (!launchApp(this, app.pkg)) toast(t(R.string.cant_start, app.label))
            Blocker.OpenResult.Blocked -> toast(t(R.string.x_blocked_now, app.label))
            Blocker.OpenResult.Exhausted -> toast(t(R.string.no_opens_left))
            is Blocker.OpenResult.Failed -> toast(result.message)
        }
        refreshData()
    }

    private fun saveApp(app: TrackedApp) {
        var reset = false
        appState = Store.update(this) { s ->
            val old = s.apps.firstOrNull { it.pkg == app.pkg }
            if (old == null) {
                s.copy(apps = s.apps + app)
            } else {
                val updated = if (app.isLooserThan(old)) app.broken().also { reset = true } else app
                s.copy(apps = s.apps.map { if (it.pkg == app.pkg) updated else it })
            }
        }
        if (reset) toast(t(R.string.limit_loosened))
    }

    private fun removeApp(app: TrackedApp) {
        appState = Store.update(this) { s ->
            s.copy(
                apps = s.apps.filter { it.pkg != app.pkg },
                opens = s.opens - app.pkg,
                sessions = s.sessions - app.pkg,
            )
        }
    }

    private fun addBlock() {
        TimePickerDialog(this, { _, h1, m1 ->
            TimePickerDialog(this, { _, h2, m2 ->
                appState = Store.update(this) { s ->
                    s.copy(blocks = s.blocks + BlockWindow(h1 * 60 + m1, h2 * 60 + m2))
                }
            }, 9, 0, true).apply { setTitle(t(R.string.end)) }.show()
        }, 6, 0, true).apply { setTitle(t(R.string.start)) }.show()
    }

    private fun removeBlock(block: BlockWindow) {
        val day = today()
        appState = Store.update(this) { s -> s.copy(blocks = s.blocks - block, apps = s.apps.map { it.broken(day) }) }
        toast(t(R.string.period_deleted))
    }

    private fun launchableApps(): List<Pair<String, String>> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }
}

// ------------------------------------------------------------------ UI

internal val HOUR_OPTIONS = listOf(1, 2, 3, 4, 6, 8, 12, 24)
internal val MINUTE_OPTIONS = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120)

internal fun step(options: List<Int>, current: Int, dir: Int): Int {
    val idx = options.indexOfFirst { it >= current }.let { if (it == -1) options.lastIndex else it }
    return options[(idx + dir).coerceIn(0, options.lastIndex)]
}

@Composable
internal fun PickAppDialog(
    apps: List<Pair<String, String>>,
    iconFor: (String) -> ImageBitmap?,
    onDismiss: () -> Unit,
    onPick: (String, String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = apps.filter {
        query.isBlank() || it.second.contains(query.trim(), ignoreCase = true) ||
            it.first.contains(query.trim(), ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(R.string.choose_app)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(t(R.string.search_app)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(t(R.string.no_apps_match, query), modifier = Modifier.padding(vertical = 12.dp))
                }
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(items = filtered, key = { it.first }) { entry ->
                        val pkg = entry.first
                        val label = entry.second
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(pkg, label) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val icon = remember(pkg) { iconFor(pkg) }
                            if (icon != null) {
                                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Text(label)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(R.string.close)) } },
    )
}

@Composable
internal fun EditAppDialog(
    initial: TrackedApp,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (TrackedApp) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var opens by remember { mutableIntStateOf(initial.opensAllowed) }
    var hours by remember { mutableIntStateOf(initial.windowHours) }
    var minutes by remember { mutableIntStateOf(initial.sessionMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(initial.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(
                    label = t(R.string.num_opens),
                    value = "$opens",
                    onMinus = { opens = (opens - 1).coerceAtLeast(1) },
                    onPlus = { opens = (opens + 1).coerceAtMost(20) },
                )
                Stepper(
                    label = t(R.string.period),
                    value = periodText(hours),
                    onMinus = { hours = step(HOUR_OPTIONS, hours, -1) },
                    onPlus = { hours = step(HOUR_OPTIONS, hours, 1) },
                )
                Stepper(
                    label = t(R.string.duration_per_open),
                    value = t(R.string.minutes_n, minutes),
                    onMinus = { minutes = step(MINUTE_OPTIONS, minutes, -1) },
                    onPlus = { minutes = step(MINUTE_OPTIONS, minutes, 1) },
                )
                Web.domainsFor(initial.pkg).firstOrNull()?.let { site ->
                    Text(
                        t(R.string.also_site, site),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val draft = initial.copy(opensAllowed = opens, windowHours = hours, sessionMinutes = minutes)
                if (!isNew && draft.isLooserThan(initial) && initial.streak() > 0) {
                    Text(
                        t(R.string.loosen_warning, initial.streak()),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(initial.copy(opensAllowed = opens, windowHours = hours, sessionMinutes = minutes))
            }) { Text(t(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onRemove != null) {
                    TextButton(onClick = onRemove) { Text(t(R.string.remove), color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text(t(R.string.cancel)) }
            }
        },
    )
}

@Composable
internal fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onMinus) { Text("–") }
            Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}
