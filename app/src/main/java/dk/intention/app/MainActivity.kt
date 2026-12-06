package dk.intention.app

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var shizukuState by mutableStateOf(Sh.State.NOT_RUNNING)
    private var appState by mutableStateOf(AppState())
    private val iconCache = mutableMapOf<String, ImageBitmap?>()

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { refresh() } }
    private val binderReceived = Shizuku.OnBinderReceivedListener { runOnUiThread { refresh() } }
    private val binderDead = Shizuku.OnBinderDeadListener { runOnUiThread { refresh() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appState = Store.load(this)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainScreen(
                        shizuku = shizukuState,
                        state = appState,
                        onShizukuAction = ::shizukuAction,
                        onOpen = ::openApp,
                        onSaveApp = ::saveApp,
                        onRemoveApp = ::removeApp,
                        onAddBlock = ::addBlock,
                        onRemoveBlock = ::removeBlock,
                        loadApps = ::launchableApps,
                        iconFor = ::iconFor,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        super.onDestroy()
    }

    private fun refresh() {
        shizukuState = Sh.state()
        appState = Store.load(this)
        if (shizukuState == Sh.State.READY) {
            lifecycleScope.launch {
                withContext(Dispatchers.IO) { Blocker.reconcile(applicationContext) }
                appState = Store.load(this@MainActivity)
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun shizukuAction() {
        when (shizukuState) {
            Sh.State.NO_PERMISSION -> Shizuku.requestPermission(1)
            Sh.State.NOT_RUNNING -> {
                val launch = packageManager.getLaunchIntentForPackage(Sh.SHIZUKU_PKG)
                startActivity(launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            }
            Sh.State.READY -> refresh()
        }
    }

    private fun openApp(app: TrackedApp) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { Blocker.open(applicationContext, app.pkg) }
            appState = Store.load(this@MainActivity)
            when (result) {
                Blocker.OpenResult.Ok -> {
                    val launch = packageManager.getLaunchIntentForPackage(app.pkg)
                    if (launch != null) startActivity(launch) else toast("Kan ikke starte ${app.label}")
                }
                Blocker.OpenResult.NoShizuku -> toast("Shizuku kører ikke – start den først")
                Blocker.OpenResult.Blocked -> toast("${app.label} er blokeret lige nu")
                Blocker.OpenResult.Exhausted -> toast("Ingen åbninger tilbage")
                is Blocker.OpenResult.Failed -> toast(result.message)
            }
        }
    }

    private fun saveApp(app: TrackedApp) {
        appState = Store.update(this) { s ->
            val exists = s.apps.any { it.pkg == app.pkg }
            s.copy(apps = if (exists) s.apps.map { if (it.pkg == app.pkg) app else it } else s.apps + app)
        }
        refresh() // suspends a newly added app right away
    }

    private fun removeApp(app: TrackedApp) {
        if (shizukuState != Sh.State.READY) {
            toast("Start Shizuku først, så ${app.label} kan frigives")
            return
        }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Sh.setSuspended(app.pkg, false) }
            if (!ok) {
                toast("Kunne ikke frigive ${app.label}")
                return@launch
            }
            appState = Store.update(this@MainActivity) { s ->
                s.copy(
                    apps = s.apps.filter { it.pkg != app.pkg },
                    opens = s.opens - app.pkg,
                    sessions = s.sessions - app.pkg,
                )
            }
        }
    }

    private fun addBlock() {
        TimePickerDialog(this, { _, h1, m1 ->
            TimePickerDialog(this, { _, h2, m2 ->
                appState = Store.update(this) { s ->
                    s.copy(blocks = s.blocks + BlockWindow(h1 * 60 + m1, h2 * 60 + m2))
                }
                refresh()
            }, 9, 0, true).apply { setTitle("Slut") }.show()
        }, 6, 0, true).apply { setTitle("Start") }.show()
    }

    private fun removeBlock(block: BlockWindow) {
        appState = Store.update(this) { s -> s.copy(blocks = s.blocks - block) }
        refresh()
    }

    private fun launchableApps(): List<Pair<String, String>> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName && it.first != Sh.SHIZUKU_PKG }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    private fun iconFor(pkg: String): ImageBitmap? = iconCache.getOrPut(pkg) {
        try {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

// ------------------------------------------------------------------ UI

private val HOUR_OPTIONS = listOf(1, 2, 3, 4, 6, 8, 12, 24)
private val MINUTE_OPTIONS = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120)

private fun hhmm(t: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

private fun periodText(hours: Int): String = when (hours) {
    24 -> "pr. døgn"
    1 -> "pr. time"
    else -> "pr. $hours timer"
}

private fun step(options: List<Int>, current: Int, dir: Int): Int {
    val idx = options.indexOfFirst { it >= current }.let { if (it == -1) options.lastIndex else it }
    return options[(idx + dir).coerceIn(0, options.lastIndex)]
}

@Composable
private fun MainScreen(
    shizuku: Sh.State,
    state: AppState,
    onShizukuAction: () -> Unit,
    onOpen: (TrackedApp) -> Unit,
    onSaveApp: (TrackedApp) -> Unit,
    onRemoveApp: (TrackedApp) -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (BlockWindow) -> Unit,
    loadApps: () -> List<Pair<String, String>>,
    iconFor: (String) -> ImageBitmap?,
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Intention", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item { ShizukuCard(shizuku, onShizukuAction) }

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

        item { Text("Blokeringsperioder", style = MaterialTheme.typography.titleLarge) }
        item {
            Text(
                "I disse perioder kan ingen af apps'ene åbnes – fx morgen og aften.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(state.blocks) { block ->
            BlockRow(block, active = block.contains(Blocker.minuteOfDay(now)), onRemove = { onRemoveBlock(block) })
        }
        item {
            OutlinedButton(onClick = onAddBlock, modifier = Modifier.fillMaxWidth()) {
                Text("+ Tilføj periode")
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

    editing?.let { app ->
        EditAppDialog(
            initial = app,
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
            text = { Text("Appen bliver frigivet og kan åbnes frit igen.") },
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
private fun ShizukuCard(state: Sh.State, onAction: () -> Unit) {
    val (text, button) = when (state) {
        Sh.State.READY -> Pair<String, String?>("Shizuku kører – blokeringen er aktiv.", null)
        Sh.State.NO_PERMISSION -> Pair<String, String?>("Shizuku kører, men Intention har ikke fået adgang endnu.", "Giv adgang")
        Sh.State.NOT_RUNNING -> Pair<String, String?>(
            "Shizuku kører ikke. Dine apps forbliver låst, men kan ikke åbnes, før du starter Shizuku.",
            "Åbn Shizuku",
        )
    }
    val color = if (state == Sh.State.READY) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.errorContainer
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text)
            if (button != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onAction) { Text(button) }
            }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vælg app") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(items = apps, key = { it.first }) { entry ->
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
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Luk") } },
    )
}

@Composable
private fun EditAppDialog(initial: TrackedApp, onDismiss: () -> Unit, onSave: (TrackedApp) -> Unit) {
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
