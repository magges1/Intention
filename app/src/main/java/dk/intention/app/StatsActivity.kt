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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        val state = Store.load(this)
        val stats = Stats.load(this)
        val profile = Profile.load(this)
        val today = today()
        val days = (6 downTo 0).map { today - it }
        val tracked = state.apps.map { it.pkg }.toSet()

        val appDays = days.map { d -> stats[d].orEmpty().filterKeys { it in tracked }.values.fold(Stats.Day()) { x, y -> x + y } }
        val week = appDays.fold(Stats.Day()) { x, y -> x + y }
        val byDay = ScreenTime.minutesByDay(this, days)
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
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item { WeekHero(week, savedMin, avgScreen) }

                        if (profile != null) {
                            item { Box(Modifier.padding(horizontal = 16.dp)) { ScreenChart(days, screen, profile.goalMin) } }
                            item { Box(Modifier.padding(horizontal = 16.dp)) { LifeCard(profile, avgSinceStart) } }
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
                                    "Skærmtid er den tid, telefonen er låst op. App-tid tæller kun i en åben session. " +
                                        "Stoppet er hver gang Intention fangede en åbning.",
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
                                    TextButton(onClick = ::checkForUpdate) { Text("Søg efter opdatering") }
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
                    Text("Din uge", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Spacer(modifier = Modifier.height(14.dp))
                    // Wins first: time back if we know it, otherwise opens stopped.
                    if (savedMin != null && savedMin > 0) {
                        Text(shortDuration(savedMin), color = Color.White, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text("fået tilbage i denne uge", color = soft, style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text("${week.stopped}", color = Color.White, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (week.stopped == 1) "åbning stoppet i denne uge" else "åbninger stoppet i denne uge",
                            color = soft,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile("${week.stopped}", "stoppet", Modifier.weight(1f))
                        Tile("${week.opens}", "åbnet", Modifier.weight(1f))
                        Tile(avgScreen?.let { shortDuration(it) } ?: "–", "snit/dag", Modifier.weight(1f))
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

    /** Screen time per day as bars, with a dashed line at the goal. */
    @Composable
    private fun ScreenChart(days: List<Long>, minutes: List<Int>, goalMin: Int) {
        val primary = MaterialTheme.colorScheme.primary
        val over = MaterialTheme.colorScheme.error
        val track = MaterialTheme.colorScheme.surfaceVariant
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val max = (minutes.maxOrNull() ?: 0).coerceAtLeast((goalMin * 1.4).toInt())
        val empty = minutes.all { it == 0 }

        NiceCard {
            CardTitle("Skærmtid pr. dag", trailing = "mål ${shortDuration(goalMin)}")
            Spacer(modifier = Modifier.height(16.dp))
            if (empty) {
                Text(
                    "Skærmtiden måles fra i dag. Søjlerne fyldes op i løbet af ugen.",
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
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
                        minutes.forEach { m ->
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (m > 0) {
                                    Text(
                                        compact(m),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height((110f * m / max).dp.coerceAtLeast(4.dp))
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                m == 0 -> track
                                                m > goalMin -> over
                                                else -> primary
                                            }
                                        ),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                DayLabels(days)
            }
        }
    }

    @Composable
    private fun DayLabels(days: List<Long>) {
        val t = today()
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    dayLabel(d),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (d == t) FontWeight.Bold else FontWeight.Normal,
                    color = if (d == t) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    @Composable
    private fun LifeCard(p: Profile.Data, avgNow: Int?) {
        val primary = MaterialTheme.colorScheme.primary
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val goalYears = Profile.yearsBack(p, p.goalMin.toDouble())
        val nowYears = avgNow?.let { Profile.yearsBack(p, it.toDouble()) }
        val progress = nowYears?.let { (it / goalYears).toFloat().coerceIn(0f, 1f) } ?: 0f
        val daysPerYear = avgNow?.let { ((p.baselineMin - it) * 365.0 / (60 * 24)).roundToInt() }

        NiceCard {
            CardTitle("Dit liv", trailing = "mål: ${yearsText(goalYears)}")
            Spacer(modifier = Modifier.height(14.dp))

            // The headline: years back at the current pace
            when {
                nowYears == null -> {
                    Text(yearsText(goalYears), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = primary)
                    Text("kan du få tilbage, hvis du rammer dit mål", color = muted)
                }
                nowYears > 0.05 -> {
                    Text("+${yearsText(nowYears)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = primary)
                    Text("af dit liv tilbage med dit nuværende tempo", color = muted)
                }
                else -> {
                    Text("±0 år", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text("du ligger på din gamle vane – i morgen er en ny chance", color = muted)
                }
            }

            // Progress towards the goal
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                color = if (progress >= 1f) Good else primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                if (nowYears == null) "Din fremgang vises fra i morgen"
                else if (progress >= 1f) "Du har nået dit mål 🎉"
                else "${(progress * 100).roundToInt()} % af vejen mod dit mål",
                style = MaterialTheme.typography.labelMedium,
                color = muted,
            )

            // Before / now / goal as bars
            Spacer(modifier = Modifier.height(18.dp))
            val max = maxOf(p.baselineMin, avgNow ?: 0)
            HabitBar("Før", p.baselineMin, max, MaterialTheme.colorScheme.error.copy(alpha = 0.75f))
            HabitBar("Nu", avgNow, max, primary)
            HabitBar("Mål", p.goalMin, max, Good)

            if (daysPerYear != null && daysPerYear > 0) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🌿", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            "$daysPerYear dage om året",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "frigjort med dit nuværende tempo – ${weeksText(daysPerYear)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Før: ${yearsText(Profile.yearsOnScreen(p.age, p.baselineMin.toDouble()))} af resten af dit liv på skærmen.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            TextButton(
                onClick = { startActivity(android.content.Intent(this@StatsActivity, OnboardingActivity::class.java)) },
                contentPadding = PaddingValues(0.dp),
            ) { Text("Ret dine svar") }
        }
    }

    private fun weeksText(days: Int): String = when {
        days >= 14 -> "det svarer til ${days / 7} ugers ferie"
        days >= 7 -> "det svarer til en uges ferie"
        else -> "det svarer til en lang weekend eller to"
    }

    @Composable
    private fun HabitBar(label: String, minutes: Int?, max: Int, color: Color) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(40.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (minutes != null && max > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((minutes.toFloat() / max).coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(7.dp))
                            .background(color),
                    )
                }
            }
            Text(
                minutes?.let { shortDuration(it) } ?: "måles…",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                modifier = Modifier.width(76.dp),
            )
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
                Number("${total.stopped}", "stoppet", Modifier.weight(1f), highlight = true)
                Number("${total.opens}", "åbnet", Modifier.weight(1f))
                Number(durationText(total.seconds), "brugt", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(14.dp))
            // Per day: opened (light) stacked on stopped (strong)
            Row(
                modifier = Modifier.fillMaxWidth().height(44.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                perDay.forEach { d ->
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val unit = 40f / maxCount
                        if (d.opens > 0) {
                            Box(
                                modifier = Modifier.width(14.dp).height((unit * d.opens).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(primary.copy(alpha = 0.35f)),
                            )
                        }
                        Box(
                            modifier = Modifier.width(14.dp).height((unit * d.stopped).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (d.stopped == 0) track else primary),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            DayLabels(days)
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun compact(min: Int): String = when {
        min < 60 -> "${min}m"
        min % 60 == 0 -> "${min / 60}t"
        else -> "${min / 60}t${min % 60}"
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { Updater.latestVersion() }
            val current = Updater.currentVersion(this@StatsActivity)
            val msg = when {
                latest == null -> "Kunne ikke tjekke for opdatering"
                latest > current -> "Ny version klar – se forsiden"
                else -> "Du har den nyeste version"
            }
            Toast.makeText(this@StatsActivity, msg, Toast.LENGTH_SHORT).show()
            if (latest != null && latest > current) finish()
        }
    }

    private fun dayLabel(day: Long): String =
        LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("da")).trimEnd('.')
            .take(3).replaceFirstChar { it.uppercase() }
}
