package dk.intention.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** "Start 7 dage gratis": yearly (highlighted) or monthly subscription via Google Play. */
class PaywallActivity : ComponentActivity() {

    private var plans by mutableStateOf<List<Plan>>(emptyList())
    private var selected by mutableStateOf("yearly")

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        Billing.onPurchased = {
            Toast.makeText(this, "Velkommen! Dine 7 gratis dage er i gang 🎉", Toast.LENGTH_LONG).show()
            finish()
        }
        lifecycleScope.launch { plans = Billing.plans(this@PaywallActivity) }

        val profile = Profile.load(this)
        setContent {
            IntentionTheme {
                Box(modifier = Modifier.fillMaxSize().background(HeroGradient)) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        Paywall(profile)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        Billing.onPurchased = null
        super.onDestroy()
    }

    private fun start() {
        if (plans.isEmpty() || !Billing.launch(this, selected)) {
            Toast.makeText(this, "Køb er ikke klar endnu – prøv igen om lidt", Toast.LENGTH_SHORT).show()
        }
    }

    private fun restore() {
        lifecycleScope.launch {
            val active = Billing.refresh(this@PaywallActivity)
            if (active == true) {
                Toast.makeText(this@PaywallActivity, "Dit abonnement er gendannet", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this@PaywallActivity, "Intet aktivt abonnement fundet", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun priceOf(id: String, fallback: String) = plans.firstOrNull { it.basePlanId == id }?.price ?: fallback

    @Composable
    private fun Paywall(profile: Profile.Data?) {
        val soft = Color.White.copy(alpha = 0.8f)
        val yearly = priceOf("yearly", "149 kr.")
        val monthly = priceOf("monthly", "25 kr.")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { finish() }) { Text("✕", color = soft, style = MaterialTheme.typography.titleLarge) }
            }
            Text("Tag dit liv tilbage", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (profile != null) {
                Text(
                    "Rammer du dit mål, får du ${yearsText(Profile.yearsBack(profile, profile.goalMin.toDouble()))} af dit liv tilbage. " +
                        "Intention hjælper dig hele vejen.",
                    color = soft,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Benefit("Stop de automatiske åbninger – også i browseren")
            Benefit("Skærmfri tid morgen og aften")
            Benefit("Se hvor mange år du tager tilbage")
            Benefit("Aftenens opgørelse og streaks")

            Spacer(modifier = Modifier.height(24.dp))
            PlanCard(
                title = "Årligt",
                price = "$yearly / år",
                note = "Svarer til ca. 12 kr. om måneden",
                badge = "Spar 50 %",
                isSelected = selected == "yearly",
                onClick = { selected = "yearly" },
            )
            Spacer(modifier = Modifier.height(10.dp))
            PlanCard(
                title = "Månedligt",
                price = "$monthly / md.",
                note = "Fleksibelt – opsig når som helst",
                badge = null,
                isSelected = selected == "monthly",
                onClick = { selected = "monthly" },
            )

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = ::start,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = onGradientButtonColors(),
            ) {
                Text("Start 7 dage gratis", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "Gratis i 7 dage, derefter ${if (selected == "yearly") "$yearly om året" else "$monthly om måneden"}. " +
                    "Du kan opsige når som helst i Google Play – også i prøveperioden, uden at betale noget.",
                color = soft,
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = ::restore) { Text("Gendan køb", color = soft) }
        }
    }

    @Composable
    private fun Benefit(text: String) {
        Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✓", fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }

    @Composable
    private fun PlanCard(title: String, price: String, note: String, badge: String?, isSelected: Boolean, onClick: () -> Unit) {
        val shape = RoundedCornerShape(18.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color.White.copy(alpha = if (isSelected) 0.22f else 0.10f))
                .border(BorderStroke(if (isSelected) 2.dp else 1.dp, Color.White.copy(alpha = if (isSelected) 1f else 0.3f)), shape)
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (isSelected) "◉" else "○", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            badge,
                            color = BrandDeep,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF4ADE80))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(note, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
            }
            Text(price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
