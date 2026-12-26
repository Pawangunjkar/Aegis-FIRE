package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.providers.FireViewModel
import com.example.ui.components.DualSeriesChart
import com.example.ui.components.LegendDot
import com.example.ui.components.MetricCard
import com.example.ui.components.SliderInput
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StepUpSipCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.sipParams.collectAsState()
    val comparison by viewModel.stepUpComparisonResult.collectAsState()

    val maxLumpsum = if (isIndian) 1_00_00_000f else 500_000f
    val maxSip = if (isIndian) 3_00_000f else 15_000f

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "Step-Up Maturity",
            value = viewModel.formatShortCurrency(comparison.stepUpResult.maturityValue),
            subtitle = "+${com.example.services.Formatters.formatRatePercent(params.annualStepUpRate)}/yr step-up",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Extra Wealth vs Flat",
            value = viewModel.formatShortCurrency(comparison.extraCorpusGenerated),
            subtitle = "${String.format(Locale.US, "%.2f", comparison.multiplierVsFlat)}x flat SIP",
            color = AmberGold,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(12.dp))

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldGreen.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Step-Up Corpus (${com.example.services.Formatters.formatRatePercent(params.annualStepUpRate)}/yr)", color = TextSecondary, fontSize = 12.sp)
                Text(
                    viewModel.formatShortCurrency(comparison.stepUpResult.maturityValue),
                    color = EmeraldGreen,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Flat 0% Step-Up Corpus", color = TextSecondary, fontSize = 12.sp)
                Text(
                    viewModel.formatShortCurrency(comparison.flatResult.maturityValue),
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Step-Up vs Flat SIP Trajectory", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot("Step-Up", EmeraldGreen)
            LegendDot("Flat SIP", CyanAccent)
        }
    }
    Spacer(Modifier.height(8.dp))
    DualSeriesChart(
        primaryValues = comparison.stepUpResult.timeline.map { it.maturityValue },
        secondaryValues = comparison.flatResult.timeline.map { it.maturityValue },
        primaryColor = EmeraldGreen,
        secondaryColor = CyanAccent,
        xStartLabel = "Yr 0",
        xEndLabel = "Yr ${params.years}",
        formatShort = viewModel::formatShortCurrency
    )

    Spacer(Modifier.height(14.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SliderInput("Starting Monthly SIP", viewModel.formatShortCurrency(params.monthlySip), params.monthlySip.toFloat(), 0f, maxSip) {
                viewModel.updateSipParams(params.copy(monthlySip = it.toDouble()))
            }
            SliderInput(
                "Annual Step-Up Rate",
                com.example.services.Formatters.formatRatePercent(params.annualStepUpRate),
                (params.annualStepUpRate * 100).toFloat(),
                1f,
                25f,
                AmberGold,
                testTag = "step_up_sip_rate_slider"
            ) {
                viewModel.updateSipParams(params.copy(annualStepUpRate = it / 100.0))
            }
            SliderInput("Initial Lumpsum", viewModel.formatShortCurrency(params.lumpsum), params.lumpsum.toFloat(), 0f, maxLumpsum) {
                viewModel.updateSipParams(params.copy(lumpsum = it.toDouble()))
            }
            SliderInput("Expected Annual Return", com.example.services.Formatters.formatRatePercent(params.expectedReturn), (params.expectedReturn * 100).toFloat(), 1f, 22f, EmeraldGreen) {
                viewModel.updateSipParams(params.copy(expectedReturn = it / 100.0))
            }
            SliderInput("Horizon", "${params.years} yrs", params.years.toFloat(), 1f, 35f) {
                viewModel.updateSipParams(params.copy(years = it.roundToInt()))
            }
        }
    }
}

@Composable
fun PpfCalculatorSection(viewModel: FireViewModel) {
    val params by viewModel.ppfParams.collectAsState()
    val result by viewModel.ppfResult.collectAsState()
    val fmtInr: (Double) -> String = { viewModel.formatShortCurrency(it, forceIndian = true) }

    var rateText by remember(params.annualInterestRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", params.annualInterestRate * 100.0))
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "PPF Maturity (EEE)",
            value = fmtInr(result.maturityValue),
            subtitle = "${params.tenureYears}-Yr Tax-Free Corpus",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Total Interest",
            value = fmtInr(result.totalInterest),
            subtitle = "Invested ${fmtInr(result.totalInvested)}",
            color = CyanAccent,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(14.dp))
    DualSeriesChart(
        primaryValues = result.timeline.map { it.closingBalance },
        secondaryValues = result.timeline.map { it.totalInvested },
        primaryColor = EmeraldGreen,
        secondaryColor = CyanAccent,
        xStartLabel = "Yr 0",
        xEndLabel = "Yr ${params.tenureYears}",
        formatShort = fmtInr
    )

    Spacer(Modifier.height(14.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SliderInput("Annual Deposit (₹500 – ₹1.5L)", fmtInr(params.yearlyContribution), params.yearlyContribution.toFloat(), 500f, 150_000f, EmeraldGreen) {
                viewModel.updatePpfParams(params.copy(yearlyContribution = it.toDouble()))
            }
            SliderInput("Tenure (15 Yr Lock-in + Extensions)", "${params.tenureYears} yrs", params.tenureYears.toFloat(), 15f, 35f, CyanAccent) {
                viewModel.updatePpfParams(params.copy(tenureYears = it.roundToInt()))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = rateText,
                onValueChange = { raw ->
                    rateText = raw
                    raw.toDoubleOrNull()?.let { pct ->
                        viewModel.updatePpfParams(params.copy(annualInterestRate = (pct / 100.0).coerceIn(0.0, 0.15)))
                    }
                },
                label = { Text("PPF Interest Rate (% p.a. — editable)", fontSize = 12.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ppf_rate_input")
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Current Govt-notified PPF rate defaults to 7.10% p.a. (compounded annually, tax-exempt at all stages).",
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun EpfCalculatorSection(viewModel: FireViewModel) {
    val params by viewModel.epfParams.collectAsState()
    val result by viewModel.epfResult.collectAsState()
    val fmtInr: (Double) -> String = { viewModel.formatShortCurrency(it, forceIndian = true) }

    var epfRateText by remember(params.epfInterestRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", params.epfInterestRate * 100.0))
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "EPF Corpus at ${params.retirementAge}",
            value = fmtInr(result.maturityCorpus),
            subtitle = "${result.yearsToRetirement} yrs compounding",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Interest Earned",
            value = fmtInr(result.totalInterestEarned),
            subtitle = "Emp ${fmtInr(result.totalEmployeeContribution)} • Empr ${fmtInr(result.totalEmployerContribution)}",
            color = AmberGold,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(14.dp))
    DualSeriesChart(
        primaryValues = result.timeline.map { it.closingBalance },
        secondaryValues = result.timeline.map { it.totalContributed },
        primaryColor = EmeraldGreen,
        secondaryColor = CyanAccent,
        xStartLabel = "Age ${params.currentAge}",
        xEndLabel = "Age ${params.retirementAge}",
        formatShort = fmtInr
    )

    Spacer(Modifier.height(14.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SliderInput("Current EPF Balance", fmtInr(params.currentEpfBalance), params.currentEpfBalance.toFloat(), 0f, 5_000_000f) {
                viewModel.updateEpfParams(params.copy(currentEpfBalance = it.toDouble()))
            }
            SliderInput("Monthly Basic + DA", fmtInr(params.monthlyBasicDa), params.monthlyBasicDa.toFloat(), 10_000f, 300_000f, CyanAccent) {
                viewModel.updateEpfParams(params.copy(monthlyBasicDa = it.toDouble()))
            }
            SliderInput("Current Age", "${params.currentAge} yrs", params.currentAge.toFloat(), 20f, 55f) {
                val safeAge = it.roundToInt()
                viewModel.updateEpfParams(params.copy(currentAge = safeAge, retirementAge = maxOf(safeAge + 1, params.retirementAge)))
            }
            SliderInput("Retirement Age", "${params.retirementAge} yrs", params.retirementAge.toFloat(), (params.currentAge + 1).toFloat(), 65f) {
                viewModel.updateEpfParams(params.copy(retirementAge = it.roundToInt()))
            }
            SliderInput("Annual Salary Increment", com.example.services.Formatters.formatRatePercent(params.annualSalaryIncrement), (params.annualSalaryIncrement * 100).toFloat(), 0f, 18f, EmeraldGreen) {
                viewModel.updateEpfParams(params.copy(annualSalaryIncrement = it / 100.0))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = epfRateText,
                onValueChange = { raw ->
                    epfRateText = raw
                    raw.toDoubleOrNull()?.let { pct ->
                        viewModel.updateEpfParams(params.copy(epfInterestRate = (pct / 100.0).coerceIn(0.0, 0.15)))
                    }
                },
                label = { Text("EPF Interest Rate (% p.a. — editable)", fontSize = 12.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("epf_rate_input")
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Includes 12% employee + 3.67% employer EPF share (EPS capped separately) at editable 8.25% default rate.",
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }
}
