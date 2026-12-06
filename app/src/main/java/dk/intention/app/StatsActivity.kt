package dk.intention.app

import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The last 7 days per app: opens, time spent and how often you stopped yourself. */
class StatsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = Store.load(this)
        val stats = Stats.load(this)
        val today = today()
        val days = (6 downTo 0).map { today - it }

        setContent {
            IntentionTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Ugeoversigt",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { finish() }) { Text("Luk") }
                            }
                        }
                        item { Text("De seneste 7 dage. Tid tæller, mens appen er åben i en session. \"Blokeret\" tæller hver gang Intention stoppede en åbning.") }
                        item {
                            val tracked = state.apps.map { it.pkg }.toSet()
                            val week = days.map { d -> stats[d].orEmpty().filterKeys { it in tracked }.values.fold(Stats.Day()) { x, y -> x + y } }
                            val total = week.fold(Stats.Day()) { x, y -> x + y }
                            val todayDay = week.last()
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Denne uge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        WeekNumber("${total.stopped}", "stoppet", Modifier.weight(1f))
                                        WeekNumber("${total.opens}", "åbninger", Modifier.weight(1f))
                                        WeekNumber(durationText(total.seconds), "brugt", Modifier.weight(1f))
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        "I dag: ${todayDay.stopped} stoppet · ${todayDay.opens} åbninger · ${durationText(todayDay.seconds)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        Profile.load(this@StatsActivity)?.let { p -> item { LifeCard(p, stats, days) } }
                        if (state.apps.isEmpty()) {
                            item { Text("Ingen apps endnu.") }
                        }
                        items(items = state.apps, key = { it.pkg }) { app ->
                            val perDay = days.map { d -> stats[d]?.get(app.pkg) ?: Stats.Day() }
                            AppStatsCard(app, days, perDay)
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Intention 1.${Updater.currentVersion(this@StatsActivity)}${if (Updater.isDev) " (dev)" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = ::checkForUpdate) { Text("Søg efter opdatering") }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun AppStatsCard(app: TrackedApp, days: List<Long>, perDay: List<Stats.Day>) {
        val total = perDay.fold(Stats.Day()) { acc, d -> acc + d }
        val maxSeconds = perDay.maxOf { it.seconds }.coerceAtLeast(60)
        val icon = appIcon(this, app.pkg)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Text(app.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("🔥 ${app.streak()}", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "${total.opens} ${if (total.opens == 1) "åbning" else "åbninger"} · " +
                        "${durationText(total.seconds)} · ${total.stopped}× blokeret",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Minutes per day as bars
                Row(
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    days.zip(perDay).forEach { (day, d) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                when {
                                    d.seconds == 0 -> ""
                                    d.seconds < 60 -> "<1"
                                    else -> "${d.seconds / 60}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                            val fraction = d.seconds.toFloat() / maxSeconds
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((70 * fraction).dp.coerceAtLeast(2.dp))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (d.seconds > 0) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(dayLabel(day), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text("Minutter pr. dag", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    @Composable
    private fun LifeCard(p: Profile.Data, stats: Map<Long, Map<String, Stats.Day>>, days: List<Long>) {
        val screen = days.map { stats[it]?.get(Stats.SCREEN)?.seconds ?: 0 }
        val maxSec = (screen.maxOrNull() ?: 0).coerceAtLeast(p.goalMin * 60)
        val avg = Profile.averageMinutes(this, p)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Skærmtid og dit liv", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    WeekNumber(shortDuration(p.baselineMin), "før", Modifier.weight(1f))
                    WeekNumber(avg?.let { shortDuration(it.toInt()) } ?: "–", "snit nu", Modifier.weight(1f))
                    WeekNumber(shortDuration(p.goalMin), "mål", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(90.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    days.zip(screen).forEach { (day, sec) ->
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val over = sec / 60 > p.goalMin
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((60f * sec / maxSec).dp.coerceAtLeast(2.dp))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            sec == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                            over -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(dayLabel(day), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(Profile.lifeLine(this@StatsActivity, p), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Før: ${yearsText(Profile.yearsOnScreen(p.age, p.baselineMin.toDouble()))} af resten af dit liv på skærmen. " +
                        "Ud fra ${Profile.LIFE_EXPECTANCY} års levealder.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(
                    onClick = { startActivity(android.content.Intent(this@StatsActivity, OnboardingActivity::class.java)) },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("Ret dine svar") }
            }
        }
    }

    @Composable
    private fun WeekNumber(value: String, label: String, modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { Updater.latestVersion() }
            val msg = when {
                latest == null -> "Kunne ikke tjekke for opdatering"
                latest > Updater.currentVersion(this@StatsActivity) -> "Ny version klar – se forsiden"
                else -> "Du har den nyeste version"
            }
            Toast.makeText(this@StatsActivity, msg, Toast.LENGTH_SHORT).show()
            if (latest != null && latest > Updater.currentVersion(this@StatsActivity)) finish()
        }
    }

    private fun dayLabel(day: Long): String =
        LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("da")).trimEnd('.')
            .replaceFirstChar { it.uppercase() }
}
