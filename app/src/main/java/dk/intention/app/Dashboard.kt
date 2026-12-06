package dk.intention.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the dashboard shows and can do. */
internal class DashboardModel(
    val blockerOn: Boolean,
    val batteryOk: Boolean,
    val state: AppState,
    val today: Stats.Day,
    val weekSeconds: List<Int>,
    val currentVersion: Int,
    val newVersion: Int?,
    val justUpdated: Boolean,
)

internal class DashboardActions(
    val onEnableBlocker: () -> Unit,
    val onOpenAppInfo: () -> Unit,
    val onFixBattery: () -> Unit,
    val onOpen: (TrackedApp) -> Unit,
    val onSaveApp: (TrackedApp) -> Unit,
    val onRemoveApp: (TrackedApp) -> Unit,
    val onAddBlock: () -> Unit,
    val onRemoveBlock: (BlockWindow) -> Unit,
    val loadApps: () -> List<Pair<String, String>>,
    val iconFor: (String) -> ImageBitmap?,
    val onDownloadUpdate: () -> Unit,
    val onCheckUpdate: () -> Unit,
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

    val side = Modifier.padding(horizontal = 16.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Hero(m, now) }

        // ---- things that need attention
        if (m.justUpdated) item { Box(side) { UpdatedCard(m.currentVersion, a.onOpenPlayProtect, a.onDismissUpdated) } }
        m.newVersion?.let { v -> item { Box(side) { UpdateCard(v, a.onOpenPlayProtect, a.onDownloadUpdate) } } }
        if (!m.blockerOn) item { Box(side) { BlockerCard(a.onEnableBlocker, a.onOpenAppInfo) } }
        if (!m.batteryOk) item { Box(side) { BatteryCard(a.onFixBattery) } }
        Blocker.activeBlock(state, now)?.let { b ->
            item { Box(side) { NowBlockedBanner(b) } }
        }

        // ---- apps
        item {
            SectionHeader("Dine apps", action = "+ Tilføj", onAction = { picking = true }, modifier = side)
        }
        if (state.apps.isEmpty()) {
            item { Box(side) { EmptyApps(onAdd = { picking = true }) } }
        }
        items(items = state.apps, key = { it.pkg }) { app ->
            Box(side) {
                AppTile(
                    app = app,
                    status = Blocker.status(state, app, now),
                    now = now,
                    icon = a.iconFor(app.pkg),
                    onOpen = { a.onOpen(app) },
                    onEdit = { editing = app },
                    onRemove = { confirmRemove = app },
                )
            }
        }

        // ---- block periods
        item {
            SectionHeader("Blokeringsperioder", action = "+ Tilføj", onAction = a.onAddBlock, modifier = side)
        }
        item {
            BlockChips(
                blocks = state.blocks,
                now = now,
                onRemove = { confirmRemoveBlock = it },
                modifier = side,
            )
        }

        // ---- week
        if (state.apps.isNotEmpty()) {
            item { Box(side) { WeekCard(m.weekSeconds, a.onOpenStats) } }
        }

        // ---- footer
        item {
            Row(modifier = side.fillMaxWidth().navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Intention 1.${m.currentVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = a.onCheckUpdate) { Text("Søg efter opdatering") }
            }
        }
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
        EditAppDialog(
            initial = app,
            isNew = state.apps.none { it.pkg == app.pkg },
            onDismiss = { editing = null },
            onSave = {
                a.onSaveApp(it)
                editing = null
            },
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

// ------------------------------------------------------------------ hero

@Composable
private fun Hero(m: DashboardModel, now: Long) {
    val bestStreak = m.state.apps.maxOfOrNull { it.streak() } ?: 0
    val date = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("EEEE d. MMMM", Locale("da")))
        .replaceFirstChar { it.uppercase() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(HeroGradient)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Intention", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(date, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                }
                StatusPill(m.blockerOn)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text("Brugt i dag", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelLarge)
            Text(
                bigDuration(m.today.seconds),
                color = Color.White,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroStat("Åbninger", "${m.today.opens}", Modifier.weight(1f))
                HeroStat("Blokeret", "${m.today.stopped}", Modifier.weight(1f))
                HeroStat("Bedste streak", "🔥 $bestStreak", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusPill(on: Boolean) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (on) Color(0xFF4ADE80) else Color(0xFFFFB020)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (on) "Aktiv" else "Slået fra", color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

private fun bigDuration(seconds: Int): String {
    val min = seconds / 60
    return when {
        min < 60 -> "$min min"
        else -> "${min / 60} t ${min % 60} m"
    }
}

// ------------------------------------------------------------------ sections

@Composable
private fun SectionHeader(title: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun SoftCard(
    modifier: Modifier = Modifier,
    container: Color = cardColor(),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val colors = CardDefaults.cardColors(containerColor = container)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, elevation = elevation) { content() }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, elevation = elevation) { content() }
    }
}

@Composable
private fun EmptyApps(onAdd: () -> Unit) {
    SoftCard {
        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📵", style = MaterialTheme.typography.displaySmall)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Vælg de apps, du vil bruge med vilje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Fx Instagram, TikTok eller Facebook.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAdd) { Text("Tilføj første app") }
        }
    }
}

// ------------------------------------------------------------------ app tile

@Composable
private fun AppTile(
    app: TrackedApp,
    status: Blocker.Status,
    now: Long,
    icon: ImageBitmap?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    val (fraction, ringColor, statusText, canOpen) = when (status) {
        is Blocker.Status.Active -> {
            val left = (status.until - now).coerceAtLeast(0)
            Quad(left.toFloat() / (app.sessionMinutes * 60_000f), Good, "Åben · lukker ${hhmm(status.until)}", true)
        }
        is Blocker.Status.Available ->
            Quad(status.left.toFloat() / status.total, primary, "${status.left} af ${status.total} åbninger tilbage", true)
        is Blocker.Status.Exhausted ->
            Quad(0f, error, "Brugt op · næste ${hhmm(status.nextAt)}", false)
        is Blocker.Status.Blocked ->
            Quad(0f, error, "Blokeret til ${hhmm(status.until)}", false)
    }
    val statusColor = when (status) {
        is Blocker.Status.Active -> Good
        is Blocker.Status.Available -> primary
        else -> error
    }
    var menu by remember { mutableStateOf(false) }

    SoftCard(onClick = onEdit) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Ring(fraction = fraction, color = ringColor, modifier = Modifier.size(60.dp)) {
                if (icon != null) {
                    Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StreakChip(app.streak())
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(statusText, color = statusColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                val web = Web.domainsFor(app.pkg).firstOrNull()
                Text(
                    "${app.opensAllowed} × ${app.sessionMinutes} min ${periodText(app.windowHours)}" +
                        (if (web != null) " · 🌐 $web" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Mere")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Rediger") }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Fjern") }, onClick = { menu = false; onRemove() })
                    }
                }
                FilledTonalButton(onClick = onOpen, enabled = canOpen, contentPadding = PaddingValues(horizontal = 16.dp)) {
                    Text("Åbn")
                }
            }
        }
    }
}

private data class Quad(val fraction: Float, val color: Color, val text: String, val canOpen: Boolean)

@Composable
private fun Ring(fraction: Float, color: Color, modifier: Modifier = Modifier, center: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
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

@Composable
private fun StreakChip(days: Int) {
    val active = days > 0
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "🔥 $days",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ------------------------------------------------------------------ block periods

@Composable
private fun BlockChips(blocks: List<BlockWindow>, now: Long, onRemove: (BlockWindow) -> Unit, modifier: Modifier = Modifier) {
    if (blocks.isEmpty()) {
        Text(
            "Ingen endnu. Tilføj fx 21:00–07:00, så alt er lukket om aftenen.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier,
        )
        return
    }
    val minute = Blocker.minuteOfDay(now)
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { b ->
            val active = b.contains(minute)
            val bg = if (active) MaterialTheme.colorScheme.tertiaryContainer else cardColor()
            val fg = if (active) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onRemove(b) }
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${if (active) "🌙" else "🕘"} ${b.label()}", color = fg, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.width(8.dp))
                Text("✕", color = fg.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun NowBlockedBanner(b: BlockWindow) {
    SoftCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🌙", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("Blokeringsperiode", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    "Alt er lukket til ${"%02d:%02d".format(b.endMin / 60, b.endMin % 60)}. Nyd pausen.",
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ week

@Composable
private fun WeekCard(weekSeconds: List<Int>, onOpen: () -> Unit) {
    val total = weekSeconds.sum()
    val max = (weekSeconds.maxOrNull() ?: 0).coerceAtLeast(60)
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    SoftCard(onClick = onOpen) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("📊 Ugeoversigt", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${durationText(total)} de sidste 7 dage",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Se detaljer →", color = primary, style = MaterialTheme.typography.labelLarge)
            }
            Row(
                modifier = Modifier.height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                weekSeconds.forEachIndexed { i, s ->
                    Box(
                        modifier = Modifier
                            .width(9.dp)
                            .height((44f * s / max).dp.coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (s == 0) track else if (i == weekSeconds.lastIndex) primary else primary.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ notices

@Composable
private fun BlockerCard(onEnable: () -> Unit, onAppInfo: () -> Unit) {
    SoftCard(container = MaterialTheme.colorScheme.errorContainer) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Blokeringen er slået fra", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                "Slå Intention til under Tilgængelighed → Downloadede apps.",
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(onClick = onEnable) { Text("Slå til") }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Står der \"Begrænset indstilling\"? Åbn Appinfo → ⋮ → Tillad begrænsede indstillinger, og prøv igen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onAppInfo) { Text("Åbn Appinfo") }
        }
    }
}

@Composable
private fun BatteryCard(onFix: () -> Unit) {
    SoftCard(container = MaterialTheme.colorScheme.secondaryContainer) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "🔋 Tillad baggrundsaktivitet, så telefonen ikke lukker blokeringen.",
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(onClick = onFix) { Text("Tillad") }
        }
    }
}

@Composable
private fun UpdateCard(version: Int, onPlayProtect: () -> Unit, onDownload: () -> Unit) {
    SoftCard(container = MaterialTheme.colorScheme.primaryContainer) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("✨ Ny version klar (1.$version)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.height(8.dp))
            Text("1. Sæt Play Protect på pause: slå \"Scan apps med Play Protect\" fra.", color = MaterialTheme.colorScheme.onPrimaryContainer)
            TextButton(onClick = onPlayProtect) { Text("Åbn Play Protect") }
            Text("2. Hent opdateringen, åbn filen og tryk Installer.", color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.height(6.dp))
            Button(onClick = onDownload) { Text("Hent opdatering") }
            Spacer(modifier = Modifier.height(8.dp))
            Text("3. Slå scanning til igen bagefter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun UpdatedCard(version: Int, onPlayProtect: () -> Unit, onDismiss: () -> Unit) {
    SoftCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                "Intention 1.$version er installeret 🎉 Husk at slå \"Scan apps med Play Protect\" til igen.",
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Row {
                TextButton(onClick = onPlayProtect) { Text("Åbn Play Protect") }
                TextButton(onClick = onDismiss) { Text("Det er gjort") }
            }
        }
    }
}

/** White button used on gradient backgrounds. */
@Composable
internal fun onGradientButtonColors() = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandDeep)

internal val onGradientBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
