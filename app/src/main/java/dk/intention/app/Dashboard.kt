package dk.intention.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Everything the home screen shows and can do. */
internal class DashboardModel(
    val blockerOn: Boolean,
    val batteryOk: Boolean,
    val state: AppState,
    val today: Stats.Day,
    val profile: Profile.Data?,
    val screenTodaySeconds: Int,
    val lifeLine: String?,
    val newVersion: Int?,
    val justUpdated: Boolean,
)

internal class DashboardActions(
    val onEnableBlocker: () -> Unit,
    val onOpenAppInfo: () -> Unit,
    val onFixBattery: () -> Unit,
    val onSaveApp: (TrackedApp) -> Unit,
    val onRemoveApp: (TrackedApp) -> Unit,
    val onAddBlock: () -> Unit,
    val onRemoveBlock: (BlockWindow) -> Unit,
    val loadApps: () -> List<Pair<String, String>>,
    val iconFor: (String) -> ImageBitmap?,
    val onDownloadUpdate: () -> Unit,
    val onOpenPlayProtect: () -> Unit,
    val onDismissUpdated: () -> Unit,
    val onOpenStats: () -> Unit,
    val onTick: () -> Unit,
)

@Composable
internal fun Dashboard(m: DashboardModel, a: DashboardActions) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            tick = System.currentTimeMillis()
            a.onTick()
        }
    }
    val now = maxOf(tick, System.currentTimeMillis())
    val state = m.state

    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TrackedApp?>(null) }
    var confirmRemove by remember { mutableStateOf<TrackedApp?>(null) }
    var confirmRemoveBlock by remember { mutableStateOf<BlockWindow?>(null) }

    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // ---- title + the day's win
        item {
            // Tap the header for the detailed week view.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = a.onOpenStats)
                    .padding(vertical = 4.dp),
            ) {
                Text("Intention", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                val stopped = m.today.stopped
                Text(
                    if (stopped > 0) "$stopped ${if (stopped == 1) "åbning" else "åbninger"} stoppet i dag  ›"
                    else "Se din uge  ›",
                    color = muted,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        item { Spacer(modifier = Modifier.height(14.dp)) }

        // ---- screen time vs goal, and the years you're getting back
        m.profile?.let { p ->
            item { ScreenTimeBlock(p, m.screenTodaySeconds, m.lifeLine, a.onOpenStats) }
            item { Spacer(modifier = Modifier.height(18.dp)) }
        }

        // ---- only when something needs attention
        if (!m.blockerOn) item { Notice { BlockerNotice(a.onEnableBlocker, a.onOpenAppInfo) } }
        if (!m.batteryOk) item { Notice { BatteryNotice(a.onFixBattery) } }
        m.newVersion?.let { v -> item { Notice { UpdateNotice(v, a.onOpenPlayProtect, a.onDownloadUpdate) } } }
        if (m.justUpdated) item { Notice { UpdatedNotice(a.onOpenPlayProtect, a.onDismissUpdated) } }

        // ---- apps
        if (state.apps.isEmpty()) {
            item {
                Text(
                    "Vælg de apps, du vil bruge med vilje.",
                    color = muted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        items(items = state.apps, key = { it.pkg }) { app ->
            AppRow(
                app = app,
                status = Blocker.status(state, app, now),
                now = now,
                icon = a.iconFor(app.pkg),
                onClick = { editing = app },
            )
        }
        item { QuietAction("+ Tilføj app") { picking = true } }

        // ---- block periods
        item { Label("Lukket hver dag", Modifier.padding(top = 28.dp)) }
        val minute = Blocker.minuteOfDay(now)
        items(state.blocks) { b ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { confirmRemoveBlock = b }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(b.label(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (b.contains(minute)) Text("nu", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        item { QuietAction("+ Tilføj periode", a.onAddBlock) }

        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
    }

    // ---- dialogs
    if (picking) {
        val apps = remember { a.loadApps() }
        PickAppDialog(
            apps = apps.filter { p -> state.apps.none { it.pkg == p.first } },
            iconFor = a.iconFor,
            onDismiss = { picking = false },
            onPick = { pkg, label ->
                picking = false
                editing = TrackedApp(pkg, label)
            },
        )
    }
    editing?.let { app ->
        val isNew = state.apps.none { it.pkg == app.pkg }
        EditAppDialog(
            initial = app,
            isNew = isNew,
            onDismiss = { editing = null },
            onSave = {
                a.onSaveApp(it)
                editing = null
            },
            onRemove = if (isNew) null else ({
                editing = null
                confirmRemove = app
            }),
        )
    }
    confirmRemove?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("Fjern ${app.label}?") },
            text = { Text("Appen kan derefter åbnes frit igen, og dens streak forsvinder.") },
            confirmButton = {
                TextButton(onClick = {
                    a.onRemoveApp(app)
                    confirmRemove = null
                }) { Text("Fjern") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Annuller") } },
        )
    }
    confirmRemoveBlock?.let { block ->
        AlertDialog(
            onDismissRequest = { confirmRemoveBlock = null },
            title = { Text("Slet ${block.label()}?") },
            text = { Text("Det lemper dine intentioner, så alle streaks starter forfra.") },
            confirmButton = {
                TextButton(onClick = {
                    a.onRemoveBlock(block)
                    confirmRemoveBlock = null
                }) { Text("Slet") }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveBlock = null }) { Text("Annuller") } },
        )
    }
}

// ------------------------------------------------------------------ pieces

@Composable
private fun ScreenTimeBlock(p: Profile.Data, todaySeconds: Int, lifeLine: String?, onClick: () -> Unit) {
    val minutes = todaySeconds / 60
    val over = minutes > p.goalMin
    val progress = (minutes.toFloat() / p.goalMin).coerceIn(0f, 1f)
    val barColor = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Label("Skærmtid i dag")
        Row(verticalAlignment = Alignment.Bottom) {
            Text(shortDuration(minutes), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "af ${shortDuration(p.goalMin)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
        )
        if (lifeLine != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(lifeLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun QuietAction(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    )
}

@Composable
private fun AppRow(app: TrackedApp, status: Blocker.Status, now: Long, icon: ImageBitmap?, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (fraction, ring, text) = when (status) {
        is Blocker.Status.Active -> Triple(
            (status.until - now).coerceAtLeast(0) / (app.sessionMinutes * 60_000f),
            Good,
            "Åben til ${hhmm(status.until)}",
        )
        is Blocker.Status.Available -> Triple(
            status.left.toFloat() / status.total,
            primary,
            "${status.left} af ${status.total} tilbage",
        )
        is Blocker.Status.Exhausted -> Triple(0f, primary, "Næste kl. ${hhmm(status.nextAt)}")
        is Blocker.Status.Blocked -> Triple(0f, primary, "Lukket til ${hhmm(status.until)}")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ring(fraction = fraction, color = ring, modifier = Modifier.size(48.dp)) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)))
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(text, color = if (status is Blocker.Status.Active) Good else muted, style = MaterialTheme.typography.bodyMedium)
        }
        val streak = app.streak()
        if (streak > 0) {
            Text("🔥 $streak", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Ring(fraction: Float, color: Color, modifier: Modifier = Modifier, center: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(color, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        center()
    }
}

// ------------------------------------------------------------------ notices (only shown when needed)

@Composable
private fun Notice(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun BlockerNotice(onEnable: () -> Unit, onAppInfo: () -> Unit) {
    Text("Blokeringen er slået fra", fontWeight = FontWeight.Bold)
    Text("Slå Intention til under Tilgængelighed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(10.dp))
    Button(onClick = onEnable) { Text("Slå til") }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        "Står der \"Begrænset indstilling\"? Appinfo → ⋮ → Tillad begrænsede indstillinger.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onAppInfo, contentPadding = PaddingValues(0.dp)) { Text("Åbn Appinfo") }
}

@Composable
private fun BatteryNotice(onFix: () -> Unit) {
    Text("Tillad baggrundsaktivitet, så telefonen ikke lukker blokeringen.")
    Spacer(modifier = Modifier.height(10.dp))
    Button(onClick = onFix) { Text("Tillad") }
}

@Composable
private fun UpdateNotice(version: Int, onPlayProtect: () -> Unit, onDownload: () -> Unit) {
    Text("Ny version (1.$version)", fontWeight = FontWeight.Bold)
    Text(
        "Sæt \"Scan apps med Play Protect\" på pause, hent og installer, og slå det til igen.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = onDownload) { Text("Hent") }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(onClick = onPlayProtect) { Text("Play Protect") }
    }
}

@Composable
private fun UpdatedNotice(onPlayProtect: () -> Unit, onDismiss: () -> Unit) {
    Text("Opdateret. Husk at slå Play Protect-scanning til igen.")
    Row {
        TextButton(onClick = onPlayProtect, contentPadding = PaddingValues(0.dp)) { Text("Play Protect") }
        Spacer(modifier = Modifier.width(16.dp))
        TextButton(onClick = onDismiss, contentPadding = PaddingValues(0.dp)) { Text("Det er gjort") }
    }
}

/** White button used on gradient backgrounds (block screen). */
@Composable
internal fun onGradientButtonColors() = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandDeep)

internal val onGradientBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
