package com.zulfiqaresports.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulfiqaresports.app.ui.components.StatusPill
import com.zulfiqaresports.app.ui.components.SurfaceCard
import com.zulfiqaresports.app.ui.records.RecordWorkflowViewModel
import com.zulfiqaresports.app.ui.theme.ZfqColors

@Composable
fun ScoringRulesScreen(
    viewModel: RecordWorkflowViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.scoringSettings.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var kills by rememberSaveable { mutableStateOf("50") }
    var damage by rememberSaveable { mutableStateOf("30") }
    var survival by rememberSaveable { mutableStateOf("20") }
    var initialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settings) {
        settings?.let {
            if (!initialized) {
                kills = it.killsWeight.toString()
                damage = it.damageWeight.toString()
                survival = it.survivalWeight.toString()
                initialized = true
            }
        }
    }
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            snackbar.showSnackbar(message!!)
            viewModel.clearMessage()
        }
    }

    val total = (kills.toIntOrNull() ?: 0) + (damage.toIntOrNull() ?: 0) + (survival.toIntOrNull() ?: 0)
    val valuesValid = listOf(kills, damage, survival).all { text -> text.toIntOrNull()?.let { it in 0..100 } == true }
    val valid = valuesValid && total == 100

    Scaffold(
        containerColor = ZfqColors.Background,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape)) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = ZfqColors.Text)
                }
                Column {
                    Text("Scoring Rules", color = ZfqColors.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Default weights for new records", color = ZfqColors.Muted, fontSize = 10.sp)
                }
            }
            StatusPill("WEIGHT TOTAL MUST EQUAL 100")
            SurfaceCard {
                Text("PERFORMANCE WEIGHTS", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                WeightField("Kills weight (%)", kills, { kills = it })
                WeightField("Damage weight (%)", damage, { damage = it })
                WeightField("Survival weight (%)", survival, { survival = it })
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("TOTAL", color = ZfqColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("$total / 100", color = if (valid) ZfqColors.Green else ZfqColors.Red, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { viewModel.saveDefaultScoringWeights(kills.toInt(), damage.toInt(), survival.toInt()) },
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZfqColors.Red, contentColor = ZfqColors.Text)
                ) {
                    Text("SAVE DEFAULT WEIGHTS", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }
            SurfaceCard {
                Text("HOW THE SCORE WORKS", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Har metric ko us record ke complete players ke highest metric se compare kiya jata hai. Metric points = player value ÷ record maximum × us metric ka weight. Teeno metric points mil kar 100-point score banate hain.",
                    color = ZfqColors.Muted, fontSize = 11.sp, lineHeight = 17.sp
                )
                Text(
                    "Example: Agar Kills weight 50 hai aur player ke 8 kills hain jabke record maximum 10 hai, to Kills se 40 points milenge.",
                    color = ZfqColors.Text, fontSize = 10.sp, lineHeight = 15.sp
                )
            }
            SurfaceCard {
                Text("IMPORTANT", color = ZfqColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Yeh settings sirf naye records par apply hongi. Purane records apne saved scoring weights rakhenge. BOOYAH sirf result mein show hoga; score ya winner decide nahi karega. Jab tak 48/48 player stats complete na hon, ranking provisional rahegi.",
                    color = ZfqColors.Muted, fontSize = 10.sp, lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun WeightField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ZfqColors.Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value,
            onValueChange = { text -> if (text.length <= 3 && text.all(Char::isDigit)) onValueChange(text) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ZfqColors.Text,
                unfocusedTextColor = ZfqColors.Text,
                focusedBorderColor = ZfqColors.Red,
                unfocusedBorderColor = ZfqColors.Border,
                focusedLabelColor = ZfqColors.Gold,
                cursorColor = ZfqColors.Red
            )
        )
    }
}
