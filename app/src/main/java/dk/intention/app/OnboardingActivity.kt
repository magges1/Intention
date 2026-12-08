package dk.intention.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** First-run intro: age, screen time now, the years it costs, the goal, and the years you get back. */
class OnboardingActivity : ComponentActivity() {

    /** Screen time read from the phone's own history, once allowed. */
    private var fetched by mutableStateOf<UsageHistory.Result?>(null)
    private var waitingForAccess = false

    override fun onResume() {
        super.onResume()
        if (waitingForAccess && UsageHistory.hasAccess(this)) {
            waitingForAccess = false
            fetch()
        }
    }

    private fun fetch() {
        val r = UsageHistory.averageDaily(this)
        if (r == null) {
            android.widget.Toast.makeText(this, "Telefonen har ingen historik endnu – brug skyderen", android.widget.Toast.LENGTH_LONG).show()
        }
        fetched = r
    }

    private fun requestFetch() {
        if (UsageHistory.hasAccess(this)) {
            fetch()
        } else {
            waitingForAccess = true
            Disclosure.usage(this) {
                android.widget.Toast.makeText(this, "Find Intention og slå \"Tillad brugsadgang\" til", android.widget.Toast.LENGTH_LONG).show()
                UsageHistory.openSettings(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val existing = Profile.load(this)

        setContent {
            IntentionTheme {
                Box(modifier = Modifier.fillMaxSize().background(HeroGradient)) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        Intro(
                            startAge = existing?.age ?: 30,
                            startBaseline = existing?.baselineMin ?: 240,
                            startGoal = existing?.goalMin,
                            fetched = fetched,
                            onFetch = ::requestFetch,
                            onDone = { age, baseline, goal ->
                                Profile.save(this@OnboardingActivity, Profile.Data(age, baseline, goal, existing?.startDay ?: today()))
                                if (Premium.required && !Premium.isActive(this@OnboardingActivity)) {
                                    startActivity(android.content.Intent(this@OnboardingActivity, PaywallActivity::class.java))
                                }
                                finish()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Intro(
    startAge: Int,
    startBaseline: Int,
    startGoal: Int?,
    fetched: UsageHistory.Result?,
    onFetch: () -> Unit,
    onDone: (Int, Int, Int) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var age by rememberSaveable { mutableIntStateOf(startAge) }
    var baseline by rememberSaveable { mutableIntStateOf(startBaseline) }
    var goal by rememberSaveable { mutableIntStateOf(startGoal ?: roundTo15(startBaseline / 2)) }

    // When the phone's history arrives, use it as the baseline.
    LaunchedEffect(fetched) {
        fetched?.let {
            baseline = roundTo15(it.minutesPerDay).coerceIn(15, 720)
            goal = roundTo15(baseline / 2).coerceAtMost(baseline)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
    ) {
        Text("${step + 1} / 6", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.6f))

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(targetState = step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "step") { s ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (s) {
                        0 -> {
                            Title("Hvor meget af dit liv går til skærmen?")
                            Body("Fire hurtige spørgsmål. Så regner vi det ud.")
                        }
                        1 -> {
                            Title("Hvor gammel er du?")
                            Big("$age år")
                            WhiteSlider(age.toFloat(), 12f..90f, steps = 77) { age = it.roundToInt() }
                        }
                        2 -> {
                            Title("Hvor meget tid bruger du på telefonen om dagen?")
                            if (fetched != null) {
                                Body("Dit snit de sidste ${fetched.days} dage, fra telefonens egen statistik. Juster gerne.")
                            } else {
                                Body("Hent dit faktiske snit fra telefonen – eller giv et ærligt skøn.")
                                OutlinedButton(
                                    onClick = onFetch,
                                    border = onGradientBorder,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                ) { Text("📱 Hent fra telefonen") }
                            }
                            Big(shortDuration(baseline))
                            WhiteSlider(baseline.toFloat(), 15f..720f, steps = 46) {
                                baseline = roundTo15(it.roundToInt())
                                if (goal > baseline) goal = baseline
                            }
                        }
                        3 -> {
                            val years = Profile.yearsOnScreen(age, baseline.toDouble())
                            Body(if (fetched != null) "Med dit snit på ${shortDuration(baseline)} om dagen svarer det i resten af dit liv til" else "I resten af dit liv svarer det til")
                            Big(yearsText(years))
                            Body("foran en skærm. Det er ${Profile.percentOfAwake(baseline.toDouble())} % af den tid, du er vågen.")
                        }
                        4 -> {
                            Title("Hvor meget vil du ned på?")
                            Big(shortDuration(goal))
                            WhiteSlider(goal.toFloat(), 15f..baseline.toFloat().coerceAtLeast(30f), steps = ((baseline - 15) / 15 - 1).coerceAtLeast(0)) {
                                goal = roundTo15(it.roundToInt()).coerceAtMost(baseline)
                            }
                            Body("Fra ${shortDuration(baseline)} om dagen.")
                        }
                        else -> {
                            val back = Profile.yearsBack(Profile.Data(age, baseline, goal, today()), goal.toDouble())
                            Body("Rammer du dit mål, får du")
                            Big(yearsText(back))
                            Body("af dit liv tilbage. Vi følger med på forsiden.")
                        }
                    }
                }
            }
        }

        Button(
            onClick = { if (step < 5) step++ else onDone(age, baseline, goal) },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = onGradientButtonColors(),
        ) {
            Text(
                when (step) {
                    0 -> "Start"
                    3 -> "Hvad nu?"
                    5 -> "Kom i gang"
                    else -> "Næste"
                },
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        TextButton(
            onClick = { if (step > 0) step-- },
            enabled = step > 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (step > 0) "Tilbage" else "", color = Color.White.copy(alpha = 0.8f))
        }
    }
}

private fun roundTo15(min: Int): Int = ((min + 7) / 15 * 15).coerceAtLeast(15)

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
}

@Composable
private fun Big(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.displayLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Start,
    )
}

@Composable
private fun WhiteSlider(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, onChange: (Float) -> Unit) {
    Slider(
        value = value.coerceIn(range),
        onValueChange = onChange,
        valueRange = range,
        steps = steps,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
    )
}
