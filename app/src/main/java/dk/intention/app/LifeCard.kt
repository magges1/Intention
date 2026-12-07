package dk.intention.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** "Dit liv": years back at the current pace, progress to the goal, before/now/goal, and the baseline. */
@Composable
internal fun LifeCard(p: Profile.Data, avgNow: Int?, onEdit: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val goalYears = Profile.yearsBack(p, p.goalMin.toDouble())
    val nowYears = avgNow?.let { Profile.yearsBack(p, it.toDouble()) }
    val progress = nowYears?.let { (it / goalYears).toFloat().coerceIn(0f, 1f) } ?: 0f
    val daysPerYear = avgNow?.let { ((p.baselineMin - it) * 365.0 / (60 * 24)).roundToInt() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) { Column(modifier = Modifier.padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dit liv", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("mål: ${yearsText(goalYears)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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

        // Baseline: what the old habit costs
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("📱", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    "BASELINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    "${yearsText(Profile.yearsOnScreen(p.age, p.baselineMin.toDouble()))} af dit liv bag mobilskærmen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        TextButton(
            onClick = onEdit,
            contentPadding = PaddingValues(0.dp),
        ) { Text("Ret dine svar") }
    } }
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
