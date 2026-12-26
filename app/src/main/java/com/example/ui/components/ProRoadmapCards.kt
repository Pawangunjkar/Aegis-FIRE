package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.MonteCarloSettings
import com.example.providers.FireViewModel
import com.example.services.BackupValidationResult
import com.example.services.JsonBackupService
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AdvancedMonteCarloCard(
    settings: MonteCarloSettings,
    isProUnlocked: Boolean,
    onSettingsChanged: (MonteCarloSettings) -> Unit,
    onOpenProUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AmberGold.copy(alpha = if (isProUnlocked) 0.35f else 0.16f), RoundedCornerShape(14.dp))
            .testTag("advanced_monte_carlo_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isProUnlocked) Icons.Rounded.Tune else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "MONTE CARLO ENGINE (${if (isProUnlocked) "PRO" else "FREE DEFAULT"})",
                        color = AmberGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                if (!isProUnlocked) {
                    TextButton(
                        onClick = onOpenProUpgrade,
                        modifier = Modifier.testTag("advanced_mc_unlock_button")
                    ) {
                        Text("Unlock Pro", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isProUnlocked) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1000, 5000).forEach { count ->
                        val selected = settings.iterations == count
                        FilterChip(
                            selected = selected,
                            onClick = { onSettingsChanged(settings.copy(iterations = count)) },
                            label = {
                                Text(
                                    text = if (count == 5000) "5,000 Paths" else "1,000 Paths",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldGreen,
                                selectedLabelColor = DeepObsidian,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mc_iterations_${count}_chip")
                        )
                    }
                }
                SliderInput(
                    label = "Return Volatility (σ)",
                    formattedValue = com.example.services.Formatters.formatRatePercent(settings.returnVolatility),
                    value = (settings.returnVolatility * 100).toFloat(),
                    min = 5f,
                    max = 30f,
                    valueColor = CyanAccent,
                    testTag = "mc_return_vol_slider",
                    exactValue = settings.returnVolatility * 100.0,
                    onExactValue = { onSettingsChanged(settings.copy(returnVolatility = (it / 100.0).coerceIn(0.01, 0.50))) }
                ) {
                    onSettingsChanged(settings.copy(returnVolatility = (it.roundToInt() / 100.0)))
                }
                SliderInput(
                    label = "Inflation Volatility",
                    formattedValue = com.example.services.Formatters.formatRatePercent(settings.inflationVolatility),
                    value = (settings.inflationVolatility * 100).toFloat(),
                    min = 0f,
                    max = 6f,
                    valueColor = AmberGold,
                    testTag = "mc_inflation_vol_slider",
                    exactValue = settings.inflationVolatility * 100.0,
                    onExactValue = { onSettingsChanged(settings.copy(inflationVolatility = (it / 100.0).coerceIn(0.0, 0.15))) }
                ) {
                    onSettingsChanged(settings.copy(inflationVolatility = (it.roundToInt() / 100.0)))
                }
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Free tier runs 1,000 paths at 15% return volatility. Upgrade to Pro for 5,000 paths, custom return volatility, and inflation volatility.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun JsonBackupRestoreCard(
    viewModel: FireViewModel,
    onFeedback: (String) -> Unit,
    onOpenProUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val proState by viewModel.proState.collectAsState()
    var pendingRestore by remember { mutableStateOf<BackupValidationResult.Valid?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = viewModel.exportFullBackupJson(context)
            val ok = JsonBackupService.writeBackupToUri(context, uri, json)
            onFeedback(if (ok) "JSON backup saved locally" else "Unable to save JSON backup")
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = JsonBackupService.readBackupFromUri(context, uri)
            if (raw == null) {
                onFeedback("Could not read selected backup file")
            } else {
                when (val result = JsonBackupService.parseAndValidateBackup(raw)) {
                    is BackupValidationResult.Valid -> pendingRestore = result
                    is BackupValidationResult.Invalid -> onFeedback(result.errorMessage)
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AmberGold.copy(alpha = if (proState.isProUnlocked) 0.3f else 0.14f), RoundedCornerShape(16.dp))
            .testTag("json_backup_restore_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FULL JSON BACKUP & RESTORE (PRO)",
                    color = AmberGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                if (!proState.isProUnlocked) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Pro feature", tint = AmberGold, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Save parameters, portfolio, debts, budgets, recurring rules, and saved scenarios to a single offline JSON file via the system picker.",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (proState.isProUnlocked) {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            createBackupLauncher.launch("aegis_fire_backup_$stamp.json")
                        } else {
                            onOpenProUpgrade()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (proState.isProUnlocked) EmeraldGreen else SurfaceElevated),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_json_backup_button")
                ) {
                    Icon(
                        Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = if (proState.isProUnlocked) DeepObsidian else AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "EXPORT JSON",
                        color = if (proState.isProUnlocked) DeepObsidian else AmberGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (proState.isProUnlocked) {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        } else {
                            onOpenProUpgrade()
                        }
                    },
                    border = BorderStroke(1.dp, if (proState.isProUnlocked) CyanAccent else AmberGold.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("restore_json_backup_button")
                ) {
                    Icon(
                        Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = if (proState.isProUnlocked) CyanAccent else AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "RESTORE",
                        color = if (proState.isProUnlocked) CyanAccent else AmberGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    val confirmTarget = pendingRestore
    if (confirmTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = SurfaceElevated,
            title = {
                Text("Restore Backup?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This will replace your current on-device Aegis FIRE plans and ledger with the validated backup:",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = confirmTarget.summaryText,
                        color = EmeraldGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceCard, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                    Text(
                        text = "Proceeding overwrites current parameters, holdings, debts, budgets, recurring rules, and saved scenarios.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreFromBackup(context, confirmTarget.backup)
                        pendingRestore = null
                        onFeedback("Backup restored successfully")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_json_restore_button")
                ) {
                    Text("Restore Data", color = DeepObsidian, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
