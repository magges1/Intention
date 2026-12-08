package dk.intention.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** "Din uge": the week's win on top, screen time per day against the goal, your life, and each app. */
class StatsActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(Lang.wrap(newBase))


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if (intent.getBooleanExtra("checkUpdate", false)) checkForUpdate()

        val state = Store.load(this)
        val stats = Stats.load(this)
        val profile = Profile.load(this)
        val today = today()
        val days = (6 downTo 0).map { today - it }
        val tracked = state.apps.map { it.pkg }.toSet()

        val appDays = days.map { d -> stats[d].orEmpty().filterKeys { it in tracked }.values.fold(Stats.Day()) { x, y -> x + y } }
        val week = appDays.fold(Stats.Day()) { x, y -> x + y }
        val byDay = ScreenTime.minutesByDay(this, days)
        val perApp = UsageHistory.perAppPerDay(this, days.first())
        val excluded = ScreenExclusions.get(this)
        val screen = days.map { byDay[it] ?: 0 }
        val measured = screen.dropLast(1).filter { it > 0 } // whole days only
        val avgScreen = if (measured.isEmpty()) null else measured.average().toInt()
        val avgSinceStart = profile?.let { Profile.averageMinutes(this, it) }?.toInt()
        val savedMin = profile?.let { p ->
            days.zip(screen)
                .filter { (d, m) -> m > 0 && d >= p.startDay && d < today }
                .sumOf { (_, m) -> p.baselineMin - m }
                .takeIf { days.any { d -> d >= p.startDay && d < today } }
        }

        setContent {
            IntentionTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                  Box {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item { WeekHero(week, savedMin, avgScreen) }

                        if (profile != null) {
                            item { Box(Modifier.padding(horizontal = 16.dp)) { ScreenChart(days, screen, profile.goalMin, perApp, excluded) } }
                        }

                        if (state.apps.isNotEmpty()) {
                            item {
                                Text(
                                    "APPS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 24.dp, top = 4.dp),
                                )
                            }
                        }
                        items(items = state.apps, key = { it.pkg }) { app ->
                            val perDay = days.map { d -> stats[d]?.get(app.pkg) ?: Stats.Day() }
                            Box(Modifier.padding(horizontal = 16.dp)) { AppCard(app, days, perDay) }
                        }

                        item {
                            Column(modifier = Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) {
                                Text(
                                    t(R.string.stats_footnote),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Intention 1.${Updater.currentVersion(this@StatsActivity)}${if (Updater.isDev) " (dev)" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!isPlayBuild) TextButton(onClick = ::checkForUpdate) { Text(t(R.string.search_update)) }
                                }
                            }
                        }
                    }
                    StatusBarScrim()
                  }
                }
            }
        }
    }

    // ------------------------------------------------------------------ hero

    @Composable
    private fun WeekHero(week: Stats.Day, savedMin: Int?, avgScreen: Int?) {
        val soft = Color.White.copy(alpha = 0.75f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(HeroGradient)
                .statusBarsPadding()
                .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { finish() }) { Text("←", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                    Text(t(R.string.your_week), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Spacer(modifier = Modifier.height(14.dp))
                    // Wins first: time back if we know it, otherwise opens stopped.
                    if (savedMin != null && savedMin > 0) {
                        Text(shortDuration(savedMin), color = Color.White, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text(t(R.string.got_back_week), color = soft, style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text("${week.stopped}", color = Color.White, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text(
                            tp(R.plurals.opens_stopped_week, week.stopped),
                            color = soft,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile("${week.stopped}", t(R.string.stopped), Modifier.weight(1f))
                        Tile("${week.opens}", t(R.string.opened), Modifier.weight(1f))
                        Tile(avgScreen?.let { shortDuration(it) } ?: "–", t(R.string.avg_per_day), Modifier.weight(1f))
                    }
                }
            }
        }
    }

    @Composable
    private fun Tile(value: String, label: String, modifier: Modifier = Modifier) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(12.dp),
        ) {
            Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }

    // ------------------------------------------------------------------ cards

    @Composable
    private fun NiceCard(content: @Composable () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = cardColor()),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp)) { content() }
        }
    }

    @Composable
    private fun CardTitle(title: String, trailing: String? = null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (trailing != null) {
                Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    /**
     * Screen time per day as bars with a dashed goal line. Tap a day to unfold which apps
     * the time went to; tap an app to stop counting it (e.g. Maps).
     */
    @Composable
    private fun ScreenChart(
        days: List<Long>,
        minutes: List<Int>,
        goalMin: Int,
        perApp: Map<Long, Map<String, Long>>?,
        excluded: Set<String>,
    ) {
        val primary = MaterialTheme.colorScheme.primary
        val over = MaterialTheme.colorScheme.error
        val track = MaterialTheme.colorScheme.surfaceVariant
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val max = (minutes.maxOrNull() ?: 0).coerceAtLeast((goalMin * 1.4).toInt())
        val empty = minutes.all { it == 0 }
        var selected by remember { mutableStateOf(days.last()) }
        var showAll by remember { mutableStateOf(false) }
        var confirm by remember { mutableStateOf<String?>(null) }

        NiceCard {
            CardTitle(t(R.string.screen_per_day), trailing = t(R.string.goal_lower, shortDuration(goalMin)))
            Spacer(modifier = Modifier.height(16.dp))
            if (empty) {
                Text(
                    t(R.string.chart_empty),
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                return@NiceCard
            }
            Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * (1f - goalMin.toFloat() / max)
                    drawLine(
                        color = muted.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    days.zip(minutes).forEach { (d, m) ->
                        val isSel = d == selected
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selected = d; showAll = false },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            if (m > 0) {
                                Text(
                                    compact(m),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) MaterialTheme.colorScheme.onSurface else muted,
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            val base = when {
                                m == 0 -> track
                                m > goalMin -> over
                                else -> primary
                            }
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height((110f * m / max).dp.coerceAtLeast(4.dp))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel || m == 0) base else base.copy(alpha = 0.45f)),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            DayLabels(days, selected)

            // ---- unfolded: what the selected day went to
            Spacer(modifier = Modifier.height(18.dp))
            if (perApp == null) {
                Text(t(R.string.see_apps_title), fontWeight = FontWeight.SemiBold)
                Text(
                    t(R.string.needs_usage),
                    color = muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { Disclosure.usage(this@StatsActivity) { UsageHistory.openSettings(this@StatsActivity) } }, contentPadding = PaddingValues(0.dp)) {
                    Text(t(R.string.give_access))
                }
                return@NiceCard
            }
            val dayApps = perApp[selected].orEmpty()
                .filterKeys { it !in excluded }
                .mapValues { (it.value / 60_000).toInt() }
                .filterValues { it >= 1 }
                .entries.sortedByDescending { it.value }
            val dayTotal = dayApps.sumOf { it.value }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(longDay(selected), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(shortDuration(dayTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (dayApps.isEmpty()) {
                Text(t(R.string.no_screen_recorded), color = muted, style = MaterialTheme.typography.bodyMedium)
            }
            val topMax = (dayApps.firstOrNull()?.value ?: 1).coerceAtLeast(1)
            (if (showAll) dayApps else dayApps.take(6)).forEach { (pkg, m) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { confirm = pkg }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = remember(pkg) { appIcon(this@StatsActivity, pkg) }
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)))
                    } else {
                        Spacer(modifier = Modifier.size(26.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(appLabel(this@StatsActivity, pkg), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((m.toFloat() / topMax).coerceIn(0.03f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(primary),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        shortDuration(m),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp),
                    )
                }
            }
            if (dayApps.size > 6) {
                TextButton(onClick = { showAll = !showAll }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (showAll) t(R.string.show_fewer) else t(R.string.show_all_n, dayApps.size))
                }
            }
            Text(
                t(R.string.chart_hint),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )

            // ---- apps not counted
            if (excluded.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(t(R.string.not_counted_caps), style = MaterialTheme.typography.labelMedium, color = muted)
                excluded.forEach { pkg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                ScreenExclusions.set(this@StatsActivity, pkg, false)
                                recreate()
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(appLabel(this@StatsActivity, pkg), modifier = Modifier.weight(1f))
                        Text(t(R.string.count_again), color = primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        confirm?.let { pkg ->
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(t(R.string.dont_count_q, appLabel(this@StatsActivity, pkg))) },
                text = {
                    Text(
                        t(R.string.dont_count_body),
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ScreenExclusions.set(this@StatsActivity, pkg, true)
                        confirm = null
                        recreate()
                    }) { Text(t(R.string.dont_count)) }
                },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text(t(R.string.cancel)) } },
            )
        }
    }

    private fun longDay(day: Long): String {
        val d = LocalDate.ofEpochDay(day)
        val name = if (day == today()) t(R.string.today)
        else d.dayOfWeek.getDisplayName(TextStyle.FULL, Lang.locale()).replaceFirstChar { it.uppercase(Lang.locale()) }
        val date = java.time.format.DateTimeFormatter.ofPattern(t(R.string.fmt_day_month), Lang.locale()).format(d)
        return "$name $date"
    }

    @Composable
    private fun DayLabels(days: List<Long>, selected: Long = today()) {
        val sel = selected
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    dayLabel(d),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (d == sel) FontWeight.Bold else FontWeight.Normal,
                    color = if (d == sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    @Composable
    private fun Number(value: String, label: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
        Column(modifier = modifier) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    private fun AppCard(app: TrackedApp, days: List<Long>, perDay: List<Stats.Day>) {
        val total = perDay.fold(Stats.Day()) { acc, d -> acc + d }
        val maxCount = (perDay.maxOfOrNull { it.stopped + it.opens } ?: 0).coerceAtLeast(1)
        val icon = appIcon(this, app.pkg)
        val primary = MaterialTheme.colorScheme.primary
        val track = MaterialTheme.colorScheme.surfaceVariant

        NiceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Text(app.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (app.streak() > 0) {
                    Text(
                        "🔥 ${app.streak()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Number("${total.stopped}", t(R.string.stopped), Modifier.weight(1f), highlight = true)
                Number("${total.opens}", t(R.string.opened), Modifier.weight(1f))
                Number(durationText(total.seconds), "brugt", Modifier.weight(1f))
            }
            // One line instead of bars: the day you were most tempted
            val peak = days.zip(perDay).maxByOrNull { it.second.stopped }
            if (peak != null && peak.second.stopped > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    t(
                        R.string.most_tempted,
                        longDay(peak.first),
                        tp(R.plurals.times_stopped, peak.second.stopped, peak.second.stopped),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun compact(min: Int): String = when {
        min < 60 -> "${min}m"
        min % 60 == 0 -> "${min / 60}${t(R.string.unit_h)}"
        else -> "${min / 60}${t(R.string.unit_h)}${min % 60}"
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { Updater.latestVersion() }
            val current = Updater.currentVersion(this@StatsActivity)
            val msg = when {
                latest == null -> t(R.string.update_check_failed)
                latest > current -> t(R.string.ready_new_version)
                else -> t(R.string.latest_version)
            }
            Toast.makeText(this@StatsActivity, msg, Toast.LENGTH_SHORT).show()
            if (latest != null && latest > current) finish()
        }
    }

    private fun dayLabel(day: Long): String =
        LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Lang.locale()).trimEnd('.')
            .take(3).replaceFirstChar { it.uppercase(Lang.locale()) }
}
