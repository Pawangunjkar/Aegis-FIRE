package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.SavedScenarioComparisonItem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun ScenarioComparisonDialog(
    items: List<SavedScenarioComparisonItem>,
    isLoading: Boolean,
    formatShort: (Double) -> String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Compare, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                Text(
                    text = "Compare FIRE Scenarios",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = EmeraldGreen, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Simulating scenarios...", color = TextSecondary, fontSize = 13.sp)
                }
            } else if (items.isEmpty()) {
                Text(
                    text = "Save at least 2 scenarios to compare FIRE age, corpus needed, savings rate, and Monte Carlo survival side by side.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .testTag("scenario_comparison_dialog")
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .width(168.dp)
                                    .background(SurfaceCard, RoundedCornerShape(14.dp))
                                    .border(1.dp, AmberGold.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.name,
                                    color = EmeraldGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                ComparisonStat("FIRE Age", item.fireAge?.let { "$it yrs" } ?: "Not before 100", CyanAccent)
                                ComparisonStat("Corpus Needed", formatShort(item.targetFireNumber), TextPrimary)
                                ComparisonStat("Net Projected", formatShort(item.netProjected), EmeraldGreen)
                                ComparisonStat(
                                    "Savings Rate",
                                    "${String.format(Locale.US, "%.1f", item.savingsRatePercent)}%",
                                    TextSecondary
                                )
                                ComparisonStat(
                                    "MC 30-Yr Survival",
                                    "${String.format(Locale.US, "%.1f", item.monteCarloSuccessPercent)}%",
                                    if (item.monteCarloSuccessPercent >= 80.0) EmeraldGreen else AmberGold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Showing up to ${items.size} saved scenarios side-by-side.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = EmeraldGreen, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ComparisonStat(label: String, value: String, valueColor: Color) {
    Column {
        Text(label.uppercase(), color = TextMuted, fontSize = 11.sp, letterSpacing = 0.7.sp)
        Text(value, color = valueColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
