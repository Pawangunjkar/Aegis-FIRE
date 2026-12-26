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
import androidx.compose.runtime.LaunchedEffect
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
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StepUpSipCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.sipParams.collectAsState()
    val comparison by viewModel.stepUpComparisonResult.collectAsState()

    val maxLumpsum = if (isIndian) 1_00_00_000f else 500_000f
    val maxSip = if (isIndian) 3_00_000f else 15_000f
    val maxTypedMoney = if (isIndian) 10_000_000_000.0 else 1_000_000_000.0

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
            SliderInput(
                label = "Starting Monthly SIP",
                formattedValue = viewModel.formatShortCurrency(params.monthlySip),
                value = params.monthlySip.toFloat(),
                min = 0f,
                max = maxSip,
                testTag = "step_up_sip_monthly_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.monthlySip,
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(monthlySip = typed))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(monthlySip = it.toDouble()))
            }
            SliderInput(
                label = "Annual Step-Up Rate",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.annualStepUpRate),
                value = (params.annualStepUpRate * 100).toFloat(),
                min = 1f,
                max = 25f,
                valueColor = AmberGold,
                testTag = "step_up_sip_rate_slider",
                exactValue = params.annualStepUpRate * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(annualStepUpRate = typed / 100.0))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(annualStepUpRate = it / 100.0))
            }
            SliderInput(
                label = "Initial Lumpsum",
                formattedValue = viewModel.formatShortCurrency(params.lumpsum),
                value = params.lumpsum.toFloat(),
                min = 0f,
                max = maxLumpsum,
                testTag = "step_up_sip_lumpsum_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.lumpsum,
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(lumpsum = typed))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(lumpsum = it.toDouble()))
            }
            SliderInput(
                label = "Expected Annual Return",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.expectedReturn),
                value = (params.expectedReturn * 100).toFloat(),
                min = 1f,
                max = 22f,
                valueColor = EmeraldGreen,
                exactValue = params.expectedReturn * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(expectedReturn = typed / 100.0))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(expectedReturn = it / 100.0))
            }
            SliderInput(
                label = "Horizon",
                formattedValue = "${params.years} yrs",
                value = params.years.toFloat(),
                min = 1f,
                max = 35f,
                wholeNumberOnly = true,
                exactValue = params.years.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(years = typed.roundToInt().coerceIn(1, 35)))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(years = it.roundToInt()))
            }
        }
    }
}

@Composable
fun PpfCalculatorSection(viewModel: FireViewModel) {
    val params by viewModel.ppfParams.collectAsState()
    val result by viewModel.ppfResult.collectAsState()
    val fmtInr: (Double) -> String = { viewModel.formatShortCurrency(it, forceIndian = true) }

    var rateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", params.annualInterestRate * 100.0))
    }

    LaunchedEffect(params.annualInterestRate) {
        val currentParsed = rateText.toDoubleOrNull()
        val expectedPct = params.annualInterestRate * 100.0
        if (currentParsed == null || abs(currentParsed - expectedPct) > 0.005) {
            rateText = String.format(Locale.US, "%.2f", expectedPct)
        }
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
            SliderInput(
                label = "Annual Deposit (₹500 – ₹1.5L)",
                formattedValue = fmtInr(params.yearlyContribution),
                value = params.yearlyContribution.toFloat(),
                min = 500f,
                max = 150_000f,
                valueColor = EmeraldGreen,
                testTag = "ppf_deposit_slider",
                maxTypedValue = 150_000.0,
                exactValue = params.yearlyContribution,
                onExactValue = { typed ->
                    val cur = viewModel.ppfParams.value
                    viewModel.updatePpfParams(cur.copy(yearlyContribution = typed))
                }
            ) {
                val cur = viewModel.ppfParams.value
                viewModel.updatePpfParams(cur.copy(yearlyContribution = it.toDouble()))
            }
            SliderInput(
                label = "Tenure (15 Yr Lock-in + Extensions)",
                formattedValue = "${params.tenureYears} yrs",
                value = params.tenureYears.toFloat(),
                min = 15f,
                max = 35f,
                valueColor = CyanAccent,
                wholeNumberOnly = true,
                exactValue = params.tenureYears.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.ppfParams.value
                    viewModel.updatePpfParams(cur.copy(tenureYears = typed.roundToInt().coerceIn(15, 35)))
                }
            ) {
                val cur = viewModel.ppfParams.value
                viewModel.updatePpfParams(cur.copy(tenureYears = it.roundToInt()))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = rateText,
                onValueChange = { raw ->
                    val sanitized = raw.filter { it.isDigit() || it == '.' }
                    if (sanitized.count { it == '.' } <= 1) {
                        rateText = sanitized
                        sanitized.toDoubleOrNull()?.let { pct ->
                            val cur = viewModel.ppfParams.value
                            viewModel.updatePpfParams(cur.copy(annualInterestRate = (pct / 100.0).coerceIn(0.0, 0.15)))
                        }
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
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun EpfCalculatorSection(viewModel: FireViewModel) {
    val params by viewModel.epfParams.collectAsState()
    val result by viewModel.epfResult.collectAsState()
    val fmtInr: (Double) -> String = { viewModel.formatShortCurrency(it, forceIndian = true) }

    var epfRateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", params.epfInterestRate * 100.0))
    }

    LaunchedEffect(params.epfInterestRate) {
        val currentParsed = epfRateText.toDoubleOrNull()
        val expectedPct = params.epfInterestRate * 100.0
        if (currentParsed == null || abs(currentParsed - expectedPct) > 0.005) {
            epfRateText = String.format(Locale.US, "%.2f", expectedPct)
        }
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
            SliderInput(
                label = "Current EPF Balance",
                formattedValue = fmtInr(params.currentEpfBalance),
                value = params.currentEpfBalance.toFloat(),
                min = 0f,
                max = 5_000_000f,
                testTag = "epf_balance_slider",
                isMoney = true,
                maxTypedValue = 10_000_000_000.0,
                exactValue = params.currentEpfBalance,
                onExactValue = { typed ->
                    val cur = viewModel.epfParams.value
                    viewModel.updateEpfParams(cur.copy(currentEpfBalance = typed))
                }
            ) {
                val cur = viewModel.epfParams.value
                viewModel.updateEpfParams(cur.copy(currentEpfBalance = it.toDouble()))
            }
            SliderInput(
                label = "Monthly Basic + DA",
                formattedValue = fmtInr(params.monthlyBasicDa),
                value = params.monthlyBasicDa.toFloat(),
                min = 10_000f,
                max = 300_000f,
                valueColor = CyanAccent,
                testTag = "epf_salary_slider",
                isMoney = true,
                maxTypedValue = 10_000_000_000.0,
                exactValue = params.monthlyBasicDa,
                onExactValue = { typed ->
                    val cur = viewModel.epfParams.value
                    viewModel.updateEpfParams(cur.copy(monthlyBasicDa = typed))
                }
            ) {
                val cur = viewModel.epfParams.value
                viewModel.updateEpfParams(cur.copy(monthlyBasicDa = it.toDouble()))
            }
            SliderInput(
                label = "Current Age",
                formattedValue = "${params.currentAge} yrs",
                value = params.currentAge.toFloat(),
                min = 20f,
                max = 55f,
                wholeNumberOnly = true,
                exactValue = params.currentAge.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.epfParams.value
                    val safeAge = typed.roundToInt().coerceIn(20, 55)
                    viewModel.updateEpfParams(cur.copy(currentAge = safeAge, retirementAge = maxOf(safeAge + 1, cur.retirementAge)))
                }
            ) {
                val cur = viewModel.epfParams.value
                val safeAge = it.roundToInt()
                viewModel.updateEpfParams(cur.copy(currentAge = safeAge, retirementAge = maxOf(safeAge + 1, cur.retirementAge)))
            }
            SliderInput(
                label = "Retirement Age",
                formattedValue = "${params.retirementAge} yrs",
                value = params.retirementAge.toFloat(),
                min = (params.currentAge + 1).toFloat(),
                max = 65f,
                wholeNumberOnly = true,
                exactValue = params.retirementAge.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.epfParams.value
                    viewModel.updateEpfParams(cur.copy(retirementAge = typed.roundToInt().coerceIn(cur.currentAge + 1, 65)))
                }
            ) {
                val cur = viewModel.epfParams.value
                viewModel.updateEpfParams(cur.copy(retirementAge = it.roundToInt()))
            }
            SliderInput(
                label = "Annual Salary Increment",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.annualSalaryIncrement),
                value = (params.annualSalaryIncrement * 100).toFloat(),
                min = 0f,
                max = 18f,
                valueColor = EmeraldGreen,
                exactValue = params.annualSalaryIncrement * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.epfParams.value
                    viewModel.updateEpfParams(cur.copy(annualSalaryIncrement = typed / 100.0))
                }
            ) {
                val cur = viewModel.epfParams.value
                viewModel.updateEpfParams(cur.copy(annualSalaryIncrement = it / 100.0))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = epfRateText,
                onValueChange = { raw ->
                    val sanitized = raw.filter { it.isDigit() || it == '.' }
                    if (sanitized.count { it == '.' } <= 1) {
                        epfRateText = sanitized
                        sanitized.toDoubleOrNull()?.let { pct ->
                            val cur = viewModel.epfParams.value
                            viewModel.updateEpfParams(cur.copy(epfInterestRate = (pct / 100.0).coerceIn(0.0, 0.15)))
                        }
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
                fontSize = 12.sp
            )
        }
    }
}
