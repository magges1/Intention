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
import androidx.activity.compose.setContent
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

    private var blockerOn by mutableStateOf(false)
    private var batteryOk by mutableStateOf(true)
    private var appState by mutableStateOf(AppState())
    private var newVersion by mutableStateOf<Int?>(null)
    private var currentVersion = 0
    private var justUpdated by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentVersion = Updater.currentVersion(this)
        val meta = getSharedPreferences("meta", MODE_PRIVATE)
        justUpdated = meta.getInt("lastVersion", 0) < currentVersion
        meta.edit().putInt("lastVersion", currentVersion).apply()
        refresh()
        checkForUpdate(manual = false)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainScreen(
                        blockerOn = blockerOn,
                        batteryOk = batteryOk,
                        state = appState,
                        onEnableBlocker = ::openAccessibilitySettings,
                        onOpenAppInfo = ::openAppInfo,
                        onFixBattery = ::requestBatteryExemption,
                        onOpen = ::openApp,
                        onSaveApp = ::saveApp,
                        onRemoveApp = ::removeApp,
                        onAddBlock = ::addBlock,
                        onRemoveBlock = ::removeBlock,
                        loadApps = ::launchableApps,
                        iconFor = { appIcon(this, it) },
                        currentVersion = currentVersion,
                        newVersion = newVersion,
                        onDownloadUpdate = ::downloadUpdate,
                        onCheckUpdate = { checkForUpdate(manual = true) },
                        onOpenPlayProtect = { openPlayProtect(this) },
                        justUpdated = justUpdated,
                        onDismissUpdated = { justUpdated = false },
                        onOpenStats = { startActivity(Intent(this, StatsActivity::class.java)) },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        blockerOn = isBlockerEnabled()
        batteryOk = getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) ?: true
        appState = Store.load(this)
        IntentionWidget.update(this)
    }

    private fun checkForUpdate(manual: Boolean) {
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { Updater.latestVersion() }
            when {
                latest == null -> if (manual) toast("Kunne ikke tjekke for opdatering")
                latest > currentVersion -> newVersion = latest
                else -> {
                    newVersion = null
                    if (manual) toast("Du har den nyeste version")
                }
            }
        }
    }

    private fun downloadUpdate() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.APK_URL)))
        toast("Åbn filen, når den er hentet, og tryk Installer")
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun isBlockerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            openAppInfo()
        }
    }

    private fun openApp(app: TrackedApp) {
        when (val result = Blocker.open(applicationContext, app.pkg)) {
            Blocker.OpenResult.Ok -> if (!launchApp(this, app.pkg)) toast("Kan ikke starte ${app.label}")
            Blocker.OpenResult.Blocked -> toast("${app.label} er blokeret lige nu")
            Blocker.OpenResult.Exhausted -> toast("Ingen åbninger tilbage")
            is Blocker.OpenResult.Failed -> toast(result.message)
        }
        appState = Store.load(this)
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
        if (reset) toast("Grænsen er lempet – streaken starter forfra")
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
            }, 9, 0, true).apply { setTitle("Slut") }.show()
        }, 6, 0, true).apply { setTitle("Start") }.show()
    }

    private fun removeBlock(block: BlockWindow) {
        val t = today()
        appState = Store.update(this) { s -> s.copy(blocks = s.blocks - block, apps = s.apps.map { it.broken(t) }) }
        toast("Perioden er slettet – streaks starter forfra")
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

private val HOUR_OPTIONS = listOf(1, 2, 3, 4, 6, 8, 12, 24)
private val MINUTE_OPTIONS = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120)

private fun step(options: List<Int>, current: Int, dir: Int): Int {
    val idx = options.indexOfFirst { it >= current }.let { if (it == -1) options.lastIndex else it }
    return options[(idx + dir).coerceIn(0, options.lastIndex)]
}

@Composable
private fun MainScreen(
    blockerOn: Boolean,
    batteryOk: Boolean,
    state: AppState,
    onEnableBlocker: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onFixBattery: () -> Unit,
    onOpen: (TrackedApp) -> Unit,
    onSaveApp: (TrackedApp) -> Unit,
    onRemoveApp: (TrackedApp) -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (BlockWindow) -> Unit,
    loadApps: () -> List<Pair<String, String>>,
    iconFor: (String) -> ImageBitmap?,
    currentVersion: Int,
    newVersion: Int?,
    onDownloadUpdate: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenPlayProtect: () -> Unit,
    justUpdated: Boolean,
    onDismissUpdated: () -> Unit,
    onOpenStats: () -> Unit,
) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            tick = System.currentTimeMillis()
        }
    }
    val now = maxOf(tick, System.currentTimeMillis())

    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TrackedApp?>(null) }
    var confirmRemove by remember { mutableStateOf<TrackedApp?>(null) }
    var confirmRemoveBlock by remember { mutableStateOf<BlockWindow?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Intention", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        if (justUpdated) {
            item { UpdatedCard(currentVersion, onOpenPlayProtect, onDismissUpdated) }
        }
        if (newVersion != null) {
            item { UpdateCard(newVersion, onOpenPlayProtect, onDownloadUpdate) }
        }
        item { BlockerCard(blockerOn, onEnableBlocker, onOpenAppInfo) }
        if (!batteryOk) {
            item { BatteryCard(onFixBattery) }
        }

        item { Text("Apps", style = MaterialTheme.typography.titleLarge) }
        if (state.apps.isEmpty()) {
            item { Text("Ingen apps endnu. Tilføj fx Instagram.") }
        }
        items(items = state.apps, key = { it.pkg }) { app ->
            AppCard(
                app = app,
                status = Blocker.status(state, app, now),
                icon = iconFor(app.pkg),
                onOpen = { onOpen(app) },
                onEdit = { editing = app },
                onRemove = { confirmRemove = app },
            )
        }
        item {
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                Text("+ Tilføj app")
            }
        }
        if (state.apps.isNotEmpty()) {
            item {
                Button(onClick = onOpenStats, modifier = Modifier.fillMaxWidth()) { Text("📊 Ugeoversigt") }
            }
        }

        item { Text("Blokeringsperioder", style = MaterialTheme.typography.titleLarge) }
        item {
            Text(
                "I disse perioder kan ingen af apps'ene åbnes – fx morgen og aften.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(state.blocks) { block ->
            BlockRow(block, active = block.contains(Blocker.minuteOfDay(now)), onRemove = { confirmRemoveBlock = block })
        }
        item {
            OutlinedButton(onClick = onAddBlock, modifier = Modifier.fillMaxWidth()) {
                Text("+ Tilføj periode")
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Version 1.$currentVersion", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onCheckUpdate) { Text("Søg efter opdatering") }
            }
        }
    }

    if (picking) {
        val apps = remember { loadApps() }
        PickAppDialog(
            apps = apps.filter { p -> state.apps.none { it.pkg == p.first } },
            iconFor = iconFor,
            onDismiss = { picking = false },
            onPick = { pkg, label ->
                picking = false
                editing = TrackedApp(pkg, label)
            },
        )
    }

    confirmRemoveBlock?.let { block ->
        AlertDialog(
            onDismissRequest = { confirmRemoveBlock = null },
            title = { Text("Slet ${block.label()}?") },
            text = { Text("Det lemper dine intentioner, så alle streaks starter forfra.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveBlock(block)
                    confirmRemoveBlock = null
                }) { Text("Slet") }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveBlock = null }) { Text("Annuller") } },
        )
    }

    editing?.let { app ->
        EditAppDialog(
            initial = app,
            isNew = state.apps.none { it.pkg == app.pkg },
            onDismiss = { editing = null },
            onSave = {
                onSaveApp(it)
                editing = null
            },
        )
    }

    confirmRemove?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("Fjern ${app.label}?") },
            text = { Text("Appen kan derefter åbnes frit igen.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveApp(app)
                    confirmRemove = null
                }) { Text("Fjern") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Annuller") } },
        )
    }
}

@Composable
private fun BlockerCard(on: Boolean, onEnable: () -> Unit, onAppInfo: () -> Unit) {
    val color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (on) {
                Text("Blokeringen er slået til.")
            } else {
                Text(
                    "Blokeringen er slået fra. Slå Intention til under Tilgængelighed → Downloadede apps.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onEnable) { Text("Slå til") }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Står der \"Begrænset indstilling\"? Åbn Appinfo → ⋮ øverst til højre → Tillad begrænsede indstillinger, og prøv igen.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onAppInfo) { Text("Åbn Appinfo") }
            }
        }
    }
}

@Composable
private fun UpdateCard(version: Int, onPlayProtect: () -> Unit, onDownload: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Ny version klar (1.$version)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text("1. Sæt Play Protect på pause: slå \"Scan apps med Play Protect\" fra.")
            TextButton(onClick = onPlayProtect) { Text("Åbn Play Protect") }
            Text("2. Hent opdateringen, åbn filen og tryk Installer.")
            Button(onClick = onDownload) { Text("Hent opdatering") }
            Spacer(modifier = Modifier.height(8.dp))
            Text("3. Slå scanning til igen bagefter.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun UpdatedCard(version: Int, onPlayProtect: () -> Unit, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Intention 1.$version er installeret. Husk at slå \"Scan apps med Play Protect\" til igen.")
            Row {
                TextButton(onClick = onPlayProtect) { Text("Åbn Play Protect") }
                TextButton(onClick = onDismiss) { Text("Det er gjort") }
            }
        }
    }
}

@Composable
private fun BatteryCard(onFix: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Tillad baggrundsaktivitet, så telefonen ikke lukker blokeringen.")
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onFix) { Text("Tillad") }
        }
    }
}

@Composable
private fun AppCard(
    app: TrackedApp,
    status: Blocker.Status,
    icon: ImageBitmap?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val (statusText, canOpen) = when (status) {
        is Blocker.Status.Active -> "Åben – lukker kl. ${hhmm(status.until)}" to true
        is Blocker.Status.Blocked -> "Blokeret til kl. ${hhmm(status.until)}" to false
        is Blocker.Status.Available -> "${status.left}/${status.total} åbninger tilbage" to true
        is Blocker.Status.Exhausted -> "0/${app.opensAllowed} – næste åbning kl. ${hhmm(status.nextAt)}" to false
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (canOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "${app.opensAllowed} × ${app.sessionMinutes} min ${periodText(app.windowHours)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val sites = Web.domainsFor(app.pkg)
                    if (sites.isNotEmpty()) {
                        Text(
                            "🌐 Også ${sites.first()} i browseren",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val streak = app.streak()
                    Text(
                        "🔥 $streak ${if (streak == 1) "dag" else "dage"} i træk · rekord ${app.best()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Button(onClick = onOpen, enabled = canOpen) { Text("Åbn") }
            }
            Row {
                TextButton(onClick = onEdit) { Text("Rediger") }
                TextButton(onClick = onRemove) { Text("Fjern") }
            }
        }
    }
}

@Composable
private fun BlockRow(block: BlockWindow, active: Boolean, onRemove: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = if (active) "${block.label()}  (aktiv nu)" else block.label()
            Text(label, modifier = Modifier.weight(1f))
            TextButton(onClick = onRemove) { Text("Slet") }
        }
    }
}

@Composable
private fun PickAppDialog(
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
        title = { Text("Vælg app") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Søg efter app") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text("Ingen apps matcher \"$query\"", modifier = Modifier.padding(vertical = 12.dp))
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Luk") } },
    )
}

@Composable
private fun EditAppDialog(initial: TrackedApp, isNew: Boolean, onDismiss: () -> Unit, onSave: (TrackedApp) -> Unit) {
    var opens by remember { mutableIntStateOf(initial.opensAllowed) }
    var hours by remember { mutableIntStateOf(initial.windowHours) }
    var minutes by remember { mutableIntStateOf(initial.sessionMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(initial.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(
                    label = "Antal åbninger",
                    value = "$opens",
                    onMinus = { opens = (opens - 1).coerceAtLeast(1) },
                    onPlus = { opens = (opens + 1).coerceAtMost(20) },
                )
                Stepper(
                    label = "Periode",
                    value = periodText(hours),
                    onMinus = { hours = step(HOUR_OPTIONS, hours, -1) },
                    onPlus = { hours = step(HOUR_OPTIONS, hours, 1) },
                )
                Stepper(
                    label = "Varighed pr. åbning",
                    value = "$minutes min",
                    onMinus = { minutes = step(MINUTE_OPTIONS, minutes, -1) },
                    onPlus = { minutes = step(MINUTE_OPTIONS, minutes, 1) },
                )
                val draft = initial.copy(opensAllowed = opens, windowHours = hours, sessionMinutes = minutes)
                if (!isNew && draft.isLooserThan(initial) && initial.streak() > 0) {
                    Text(
                        "Du lemper grænsen – din streak på ${initial.streak()} dage starter forfra.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(initial.copy(opensAllowed = opens, windowHours = hours, sessionMinutes = minutes))
            }) { Text("Gem") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuller") } },
    )
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onMinus) { Text("–") }
            Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}
