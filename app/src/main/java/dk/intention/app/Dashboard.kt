package dk.intention.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.fillMaxHeight

/** Everything the home screen shows and can do. */
internal class DashboardModel(
    val blockerOn: Boolean,
    val batteryOk: Boolean,
    val state: AppState,
    val today: Stats.Day,
    val profile: Profile.Data?,
    val screenTodaySeconds: Int,
    val lifeLine: String?,
    val avgNow: Int?,
    val premium: Boolean,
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
    val onEditProfile: () -> Unit,
    val onOpenPaywall: () -> Unit,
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

    Box {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ---- dashboard on top (tap for the week view)
        item { Hero(m, onClick = a.onOpenStats, onEdit = a.onEditProfile) }

        val side = Modifier.padding(horizontal = 16.dp)

        // ---- only when something needs attention
        if (!m.premium && m.profile != null) item { Box(side) { Notice { PaywallNotice(a.onOpenPaywall) } } }
        if (!m.blockerOn) item { Box(side) { Notice { BlockerNotice(a.onEnableBlocker, a.onOpenAppInfo) } } }
        if (!m.batteryOk) item { Box(side) { Notice { BatteryNotice(a.onFixBattery) } } }
        m.newVersion?.let { v -> item { Box(side) { Notice { UpdateNotice(v, a.onOpenPlayProtect, a.onDownloadUpdate) } } } }
        if (m.justUpdated) item { Box(side) { Notice { UpdatedNotice(a.onOpenPlayProtect, a.onDismissUpdated) } } }

        // ---- apps, in their own box
        item {
            Section(
                title = "Dine apps",
                hint = "Tryk på en app for at ændre den",
                action = "+ Tilføj",
                onAction = { picking = true },
                modifier = side,
            ) {
                if (state.apps.isEmpty()) {
                    Text(
                        "Vælg de apps, du vil bruge med vilje.",
                        color = muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                state.apps.forEach { app ->
                    AppRow(
                        app = app,
                        status = Blocker.status(state, app, now),
                        now = now,
                        icon = a.iconFor(app.pkg),
                        onClick = { editing = app },
                    )
                }
            }
        }

        // ---- screen-free time, in its own box
        item {
            val minute = Blocker.minuteOfDay(now)
            Section(
                title = "Skærmfri tid",
                hint = "Alle apps er lukket hver dag i disse tidsrum",
                action = "+ Tilføj",
                onAction = a.onAddBlock,
                modifier = side,
            ) {
                if (state.blocks.isEmpty()) {
                    Text(
                        "Tilføj fx 21:00–07:00, så aftenen er din egen.",
                        color = muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                state.blocks.forEach { b ->
                    val active = b.contains(minute)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { confirmRemoveBlock = b }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (active) "🌙" else "🕘", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(b.label(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (active) Text("i gang", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
    }
    StatusBarScrim()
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

// ------------------------------------------------------------------ hero dashboard

@Composable
private fun Hero(m: DashboardModel, onClick: () -> Unit, onEdit: () -> Unit) {
    val bestStreak = m.state.apps.maxOfOrNull { it.streak() } ?: 0
    val date = java.time.LocalDate.now()
        .format(java.time.format.DateTimeFormatter.ofPattern("EEEE d. MMMM", java.util.Locale("da")))
        .replaceFirstChar { it.uppercase() }
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.75f)
    val p = m.profile

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(HeroGradient)
            .clickable(onClick = onClick)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Intention", color = white, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (Updater.isDev) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "DEV",
                                color = BrandDeep,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFFFD166))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(date, color = soft, style = MaterialTheme.typography.bodyMedium)
                }
                StatusPill(m.blockerOn)
            }
            Spacer(modifier = Modifier.height(22.dp))

            if (p != null) {
                // ---- Dit liv: one stacked bar = your baseline years, green = taken back, line = goal
                val goalYears = Profile.yearsBack(p, p.goalMin.toDouble())
                val nowYears = m.avgNow?.let { Profile.yearsBack(p, it.toDouble()) }
                val baseYears = Profile.yearsOnScreen(p.age, p.baselineMin.toDouble())
                val back = (nowYears ?: 0.0).coerceIn(0.0, baseYears)
                val goalFrac = (goalYears / baseYears).toFloat().coerceIn(0f, 1f)
                val green = Color(0xFF4ADE80)
                val daysPerYear = m.avgNow?.let { ((p.baselineMin - it) * 365.0 / (60 * 24)).roundToInt() }

                // ---- DIT LIV: the bar explains itself
                Text("DIT LIV", color = soft, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (nowYears == null) "–" else yearsText(back),
                            color = green,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (nowYears == null) "taget tilbage · fra i morgen" else "taget tilbage",
                            color = soft,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(yearsText(baseYears), color = white, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("bag skærmen før", color = soft, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    val w = maxWidth
                    val gx = w * goalFrac
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 4.dp)
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        if (back > 0.0) {
                            Box(modifier = Modifier.fillMaxHeight().weight(back.toFloat()).background(green))
                        }
                        if (baseYears - back > 0.0) {
                            Box(modifier = Modifier.fillMaxHeight().weight((baseYears - back).toFloat()).background(Color.White.copy(alpha = 0.30f)))
                        }
                    }
                    // goal marker through the bar, label underneath
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (gx - 2.dp).coerceIn(0.dp, w - 4.dp))
                            .width(4.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(white),
                    )
                    Text(
                        "Mål ${yearsText(goalYears)}",
                        color = white,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (gx - 36.dp).coerceIn(0.dp, w - 90.dp)),
                    )
                }

                // ---- PR. DAG: the four lines
                Spacer(modifier = Modifier.height(18.dp))
                Text("PR. DAG", color = soft, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                val todayMin = m.screenTodaySeconds / 60
                val max = maxOf(p.baselineMin, m.avgNow ?: 0, todayMin)
                HeroBar("Før", p.baselineMin, max, Color(0xFFFFB4A8))
                HeroBar("Nu", m.avgNow, max, white)
                HeroBar("Mål", p.goalMin, max, green)
                HeroBar("I dag", todayMin, max, if (todayMin > p.goalMin) Color(0xFFFFB4A8) else Color.White.copy(alpha = 0.6f))

                // ---- bottom line
                if (daysPerYear != null && daysPerYear > 0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        "🌿 $daysPerYear dage frigjort om året",
                        color = white,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            } else {
                Text("Skærmtid i dag", color = soft, style = MaterialTheme.typography.labelLarge)
                Text(shortDuration(m.screenTodaySeconds / 60), color = white, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (p != null) {
                Text(
                    "Ret dine svar",
                    color = soft,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEdit)
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun HeroBar(label: String, minutes: Int?, max: Int, color: Color) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.15f)),
        ) {
            if (minutes != null && max > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((minutes.toFloat() / max).coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(color),
                )
            }
        }
        Text(
            minutes?.let { shortDuration(it) } ?: "måles…",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(72.dp),
        )
    }
}

@Composable
private fun StatusPill(on: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (on) Color(0xFF4ADE80) else Color(0xFFFFB020)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (on) "Aktiv" else "Slået fra", color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.White) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(12.dp),
    ) {
        Text(value, color = valueColor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}

/** A titled box that keeps one kind of thing together. */
@Composable
private fun Section(
    title: String,
    hint: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onAction) { Text(action, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(modifier = Modifier.padding(end = 8.dp)) { content() }
        }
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
        is Blocker.Status.Exhausted -> Triple(0f, primary, "Lukket til ${timeAndDate(status.nextAt)}")
        is Blocker.Status.Blocked -> Triple(0f, primary, "Lukket til ${timeAndDate(status.until)}")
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
private fun PaywallNotice(onOpen: () -> Unit) {
    Text("Intention er sat på pause", fontWeight = FontWeight.Bold)
    Text(
        "Start din gratis prøveperiode for at blokere apps igen.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(10.dp))
    Button(onClick = onOpen) { Text("Start 7 dage gratis") }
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
