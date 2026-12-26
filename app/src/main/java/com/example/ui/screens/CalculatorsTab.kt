package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.CalculatorMode
import com.example.models.CompoundingFrequency
import com.example.providers.FireViewModel
import com.example.services.CsvExportScope
import com.example.ui.components.CsvExportCard
import com.example.ui.components.DualSeriesChart
import com.example.ui.components.LegendDot
import com.example.ui.components.MetricCard
import com.example.ui.components.SliderInput
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.RoseCrimson
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private data class CalculatorGroup(
    val title: String,
    val modes: List<CalculatorMode>
)

private val CALCULATOR_GROUPS = listOf(
    CalculatorGroup(
        title = "Invest",
        modes = listOf(CalculatorMode.SIP, CalculatorMode.STEP_UP_SIP, CalculatorMode.SWP, CalculatorMode.FD_BONDS)
    ),
    CalculatorGroup(
        title = "Plan",
        modes = listOf(CalculatorMode.GOAL, CalculatorMode.RETIREMENT, CalculatorMode.INFLATION)
    ),
    CalculatorGroup(
        title = "Money",
        modes = listOf(CalculatorMode.BUDGET, CalculatorMode.CASHFLOW, CalculatorMode.DEBT_PAYOFF)
    ),
    CalculatorGroup(
        title = "Tax & India",
        modes = listOf(CalculatorMode.TAX, CalculatorMode.PPF, CalculatorMode.EPF)
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorsTab(
    viewModel: FireViewModel,
    onExportFeedback: (String) -> Unit = {},
    onOpenProUpgrade: () -> Unit = {}
) {
    val mode by viewModel.calculatorMode.collectAsState()
    val isIndian by viewModel.isIndianCurrency.collectAsState()
    var isChooserExpanded by rememberSaveable { mutableStateOf(false) }

    val activeGroupTitle = CALCULATOR_GROUPS.firstOrNull { mode in it.modes }?.title ?: "Tools"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text("SAVINGS & INVESTMENT SUITE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(modifier = Modifier.height(8.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .testTag("calculator_chooser_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeGroupTitle.uppercase(),
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = mode.label,
                            color = EmeraldGreen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("active_calculator_label")
                        )
                    }
                    OutlinedButton(
                        onClick = { isChooserExpanded = !isChooserExpanded },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("change_calculator_button")
                    ) {
                        Text(
                            text = if (isChooserExpanded) "Done" else "Change",
                            color = CyanAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (isChooserExpanded) {
                    Spacer(modifier = Modifier.height(10.dp))
                    CALCULATOR_GROUPS.forEachIndexed { idx, group ->
                        if (idx > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = group.title.uppercase(),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            group.modes.forEach { calcMode ->
                                val selected = mode == calcMode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        viewModel.selectCalculatorMode(calcMode)
                                        isChooserExpanded = false
                                    },
                                    label = { Text(calcMode.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldGreen,
                                        selectedLabelColor = DeepObsidian,
                                        containerColor = SurfaceElevated,
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = Color.White.copy(alpha = 0.1f)
                                    ),
                                    modifier = Modifier.testTag("calc_mode_${calcMode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (mode) {
            CalculatorMode.SIP -> SipCalculatorSection(viewModel, isIndian)
            CalculatorMode.STEP_UP_SIP -> StepUpSipCalculatorSection(viewModel, isIndian)
            CalculatorMode.PPF -> PpfCalculatorSection(viewModel)
            CalculatorMode.EPF -> EpfCalculatorSection(viewModel)
            CalculatorMode.SWP -> SwpCalculatorSection(viewModel, isIndian)
            CalculatorMode.FD_BONDS -> FdCalculatorSection(viewModel, isIndian)
            CalculatorMode.GOAL -> GoalCalculatorSection(viewModel, isIndian)
            CalculatorMode.INFLATION -> InflationCalculatorSection(viewModel, isIndian)
            CalculatorMode.DEBT_PAYOFF -> DebtPayoffCalculatorSection(viewModel, isIndian, onExportFeedback, onOpenProUpgrade)
            CalculatorMode.TAX -> TaxCalculatorSection(viewModel, onExportFeedback)
            CalculatorMode.RETIREMENT -> RetirementCalculatorSection(viewModel, isIndian, onExportFeedback)
            CalculatorMode.CASHFLOW -> CashflowSchedulerSection(viewModel, onExportFeedback)
            CalculatorMode.BUDGET -> BudgetPlannerSection(viewModel, isIndian, onExportFeedback)
        }

        Spacer(modifier = Modifier.height(14.dp))

        CsvExportCard(
            title = "Export Savings Projections (CSV)",
            subtitle = "Save SIP, SWP, FD, Goals, Inflation, Debt, Tax, Retirement, Cashflow & Budget plans.",
            scope = CsvExportScope.PROJECTIONS,
            viewModel = viewModel,
            saveButtonTag = "export_projections_csv_button",
            shareButtonTag = "share_projections_csv_button",
            onExportFeedback = onExportFeedback
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SipCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.sipParams.collectAsState()
    val result by viewModel.sipResult.collectAsState()

    val maxLumpsum = if (isIndian) 1_00_00_000f else 500_000f
    val maxSip = if (isIndian) 3_00_000f else 15_000f
    val maxTypedMoney = if (isIndian) 10_000_000_000.0 else 1_000_000_000.0

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "Maturity Value",
            value = viewModel.formatShortCurrency(result.maturityValue),
            subtitle = "Real value ${viewModel.formatShortCurrency(result.inflationAdjustedValue)}",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Wealth Gain",
            value = viewModel.formatShortCurrency(result.wealthGain),
            subtitle = "Invested ${viewModel.formatShortCurrency(result.totalInvested)}",
            color = CyanAccent,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(14.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("SIP Compounding Curve", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot("Value", EmeraldGreen)
            LegendDot("Invested", CyanAccent)
        }
    }
    Spacer(Modifier.height(8.dp))
    DualSeriesChart(
        primaryValues = result.timeline.map { it.maturityValue },
        secondaryValues = result.timeline.map { it.totalInvested },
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
                label = "Monthly SIP",
                formattedValue = viewModel.formatShortCurrency(params.monthlySip),
                value = params.monthlySip.toFloat(),
                min = 0f,
                max = maxSip,
                testTag = "sip_monthly_slider",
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
                label = "Initial Lumpsum",
                formattedValue = viewModel.formatShortCurrency(params.lumpsum),
                value = params.lumpsum.toFloat(),
                min = 0f,
                max = maxLumpsum,
                testTag = "sip_lumpsum_slider",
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
                label = "Annual Step-Up",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.annualStepUpRate),
                value = (params.annualStepUpRate * 100).toFloat(),
                min = 0f,
                max = 25f,
                valueColor = CyanAccent,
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
                label = "Expected Return",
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
                label = "Duration",
                formattedValue = "${params.years} yrs",
                value = params.years.toFloat(),
                min = 1f,
                max = 40f,
                wholeNumberOnly = true,
                exactValue = params.years.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(years = typed.roundToInt().coerceIn(1, 40)))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(years = it.roundToInt()))
            }
            SliderInput(
                label = "Inflation Rate",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.inflationRate),
                value = (params.inflationRate * 100).toFloat(),
                min = 0f,
                max = 12f,
                valueColor = AmberGold,
                exactValue = params.inflationRate * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.sipParams.value
                    viewModel.updateSipParams(cur.copy(inflationRate = typed / 100.0))
                }
            ) {
                val cur = viewModel.sipParams.value
                viewModel.updateSipParams(cur.copy(inflationRate = it / 100.0))
            }
        }
    }
}

@Composable
private fun SwpCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.swpParams.collectAsState()
    val result by viewModel.swpResult.collectAsState()

    val maxCorpus = if (isIndian) 10_00_00_000f else 5_000_000f
    val maxWithdrawal = if (isIndian) 5_00_000f else 25_000f
    val maxTypedMoney = if (isIndian) 10_000_000_000.0 else 1_000_000_000.0

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "Total Withdrawn",
            value = viewModel.formatShortCurrency(result.totalWithdrawn),
            subtitle = "${result.monthsLasted / 12}y ${result.monthsLasted % 12}m income",
            color = CyanAccent,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Final Balance",
            value = viewModel.formatShortCurrency(result.finalBalance),
            subtitle = result.depletedYear?.let { "Depletes in Yr $it" } ?: "Sustainable corpus",
            color = if (result.depletedYear == null) EmeraldGreen else RoseCrimson,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(14.dp))
    Text("SWP Corpus Trajectory", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    DualSeriesChart(
        primaryValues = result.yearlyBalances,
        secondaryValues = null,
        primaryColor = if (result.depletedYear == null) CyanAccent else AmberGold,
        secondaryColor = Color.Transparent,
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
                label = "Initial Corpus",
                formattedValue = viewModel.formatShortCurrency(params.initialCorpus),
                value = params.initialCorpus.toFloat(),
                min = if (isIndian) 1_00_000f else 10_000f,
                max = maxCorpus,
                testTag = "swp_corpus_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.initialCorpus,
                onExactValue = { typed ->
                    val cur = viewModel.swpParams.value
                    viewModel.updateSwpParams(cur.copy(initialCorpus = typed))
                }
            ) {
                val cur = viewModel.swpParams.value
                viewModel.updateSwpParams(cur.copy(initialCorpus = it.toDouble()))
            }
            SliderInput(
                label = "Monthly Withdrawal",
                formattedValue = viewModel.formatShortCurrency(params.monthlyWithdrawal),
                value = params.monthlyWithdrawal.toFloat(),
                min = if (isIndian) 5_000f else 200f,
                max = maxWithdrawal,
                valueColor = AmberGold,
                testTag = "swp_withdrawal_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.monthlyWithdrawal,
                onExactValue = { typed ->
                    val cur = viewModel.swpParams.value
                    viewModel.updateSwpParams(cur.copy(monthlyWithdrawal = typed))
                }
            ) {
                val cur = viewModel.swpParams.value
                viewModel.updateSwpParams(cur.copy(monthlyWithdrawal = it.toDouble()))
            }
            SliderInput(
                label = "Annual Withdrawal Step-Up",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.annualWithdrawalStepUp),
                value = (params.annualWithdrawalStepUp * 100).toFloat(),
                min = 0f,
                max = 12f,
                valueColor = RoseCrimson,
                exactValue = params.annualWithdrawalStepUp * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.swpParams.value
                    viewModel.updateSwpParams(cur.copy(annualWithdrawalStepUp = typed / 100.0))
                }
            ) {
                val cur = viewModel.swpParams.value
                viewModel.updateSwpParams(cur.copy(annualWithdrawalStepUp = it / 100.0))
            }
            SliderInput(
                label = "Expected Return",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.expectedReturn),
                value = (params.expectedReturn * 100).toFloat(),
                min = 1f,
                max = 18f,
                valueColor = EmeraldGreen,
                exactValue = params.expectedReturn * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.swpParams.value
                    viewModel.updateSwpParams(cur.copy(expectedReturn = typed / 100.0))
                }
            ) {
                val cur = viewModel.swpParams.value
                viewModel.updateSwpParams(cur.copy(expectedReturn = it / 100.0))
            }
            SliderInput(
                label = "Payout Horizon",
                formattedValue = "${params.years} yrs",
                value = params.years.toFloat(),
                min = 5f,
                max = 45f,
                wholeNumberOnly = true,
                exactValue = params.years.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.swpParams.value
                    viewModel.updateSwpParams(cur.copy(years = typed.roundToInt().coerceIn(5, 45)))
                }
            ) {
                val cur = viewModel.swpParams.value
                viewModel.updateSwpParams(cur.copy(years = it.roundToInt()))
            }
        }
    }
}

@Composable
private fun FdCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.fdParams.collectAsState()
    val result by viewModel.fdResult.collectAsState()

    val maxPrincipal = if (isIndian) 2_00_00_000f else 1_000_000f
    val maxTypedMoney = if (isIndian) 10_000_000_000.0 else 1_000_000_000.0

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "Post-Tax Maturity",
            value = viewModel.formatShortCurrency(result.postTaxMaturity),
            subtitle = "Gross ${viewModel.formatShortCurrency(result.grossMaturity)}",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Post-Tax Yield",
            value = "${String.format(Locale.US, "%.2f", result.effectivePostTaxYield * 100)}%",
            subtitle = "Tax deducted ${viewModel.formatShortCurrency(result.taxDeducted)}",
            color = AmberGold,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(12.dp))

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Gross Interest Earned", color = TextSecondary, fontSize = 13.sp)
                Text(viewModel.formatShortCurrency(result.grossInterest), color = CyanAccent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Net Interest After Tax", color = TextSecondary, fontSize = 13.sp)
                Text(viewModel.formatShortCurrency(result.grossInterest - result.taxDeducted), color = EmeraldGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    Text("COMPOUNDING FREQUENCY", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompoundingFrequency.entries.forEach { freq ->
            val selected = params.compounding == freq
            FilterChip(
                selected = selected,
                onClick = { viewModel.updateFdParams(params.copy(compounding = freq)) },
                label = { Text(freq.label, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyanAccent,
                    selectedLabelColor = DeepObsidian,
                    containerColor = SurfaceCard,
                    labelColor = TextSecondary
                )
            )
        }
    }

    Spacer(Modifier.height(10.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SliderInput(
                label = "Deposit / Bond Principal",
                formattedValue = viewModel.formatShortCurrency(params.principal),
                value = params.principal.toFloat(),
                min = if (isIndian) 10_000f else 1_000f,
                max = maxPrincipal,
                testTag = "fd_principal_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.principal,
                onExactValue = { typed ->
                    val cur = viewModel.fdParams.value
                    viewModel.updateFdParams(cur.copy(principal = typed))
                }
            ) {
                val cur = viewModel.fdParams.value
                viewModel.updateFdParams(cur.copy(principal = it.toDouble()))
            }
            SliderInput(
                label = "Annual Interest / Coupon",
                formattedValue = "${String.format(Locale.US, "%.2f", params.annualRate * 100)}%",
                value = (params.annualRate * 100).toFloat(),
                min = 2f,
                max = 14f,
                valueColor = EmeraldGreen,
                exactValue = params.annualRate * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.fdParams.value
                    viewModel.updateFdParams(cur.copy(annualRate = typed / 100.0))
                }
            ) {
                val cur = viewModel.fdParams.value
                val quarterStep = (it * 4f).roundToInt() / 400.0
                viewModel.updateFdParams(cur.copy(annualRate = quarterStep))
            }
            SliderInput(
                label = "Tenure",
                formattedValue = "${params.years} yrs",
                value = params.years.toFloat(),
                min = 1f,
                max = 30f,
                wholeNumberOnly = true,
                exactValue = params.years.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.fdParams.value
                    viewModel.updateFdParams(cur.copy(years = typed.roundToInt().coerceIn(1, 30)))
                }
            ) {
                val cur = viewModel.fdParams.value
                viewModel.updateFdParams(cur.copy(years = it.roundToInt()))
            }
            SliderInput(
                label = "Tax Slab / TDS",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.taxRate),
                value = (params.taxRate * 100).toFloat(),
                min = 0f,
                max = 40f,
                valueColor = RoseCrimson,
                exactValue = params.taxRate * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.fdParams.value
                    viewModel.updateFdParams(cur.copy(taxRate = typed / 100.0))
                }
            ) {
                val cur = viewModel.fdParams.value
                viewModel.updateFdParams(cur.copy(taxRate = it / 100.0))
            }
        }
    }
}

@Composable
private fun GoalCalculatorSection(viewModel: FireViewModel, isIndian: Boolean) {
    val params by viewModel.goalParams.collectAsState()
    val result by viewModel.goalResult.collectAsState()

    val maxGoal = if (isIndian) 5_00_00_000f else 2_500_000f
    val maxCurrent = if (isIndian) 2_00_00_000f else 1_000_000f
    val maxTypedMoney = if (isIndian) 10_000_000_000.0 else 1_000_000_000.0

    Row(modifier = Modifier.fillMaxWidth()) {
        MetricCard(
            title = "Required Monthly SIP",
            value = viewModel.formatShortCurrency(result.requiredMonthlySipFlat),
            subtitle = "Flat SIP each month",
            color = EmeraldGreen,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "With 10% Step-Up",
            value = viewModel.formatShortCurrency(result.requiredMonthlySipStepUp10),
            subtitle = "Starting SIP today",
            color = CyanAccent,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(12.dp))

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Adjust Goal for Inflation", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Future target: ${viewModel.formatShortCurrency(result.inflationAdjustedGoal)}",
                        color = AmberGold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Switch(
                    checked = params.adjustForInflation,
                    onCheckedChange = { viewModel.updateGoalParams(params.copy(adjustForInflation = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = DeepObsidian, checkedTrackColor = EmeraldGreen)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Existing Savings Future Value", color = TextSecondary, fontSize = 12.sp)
                Text(viewModel.formatShortCurrency(result.futureValueOfCurrentSavings), color = CyanAccent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Remaining Shortfall to Fund", color = TextSecondary, fontSize = 12.sp)
                Text(viewModel.formatShortCurrency(result.shortfallToCover), color = TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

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
                label = "Target Savings Goal",
                formattedValue = viewModel.formatShortCurrency(params.targetGoal),
                value = params.targetGoal.toFloat(),
                min = if (isIndian) 1_00_000f else 5_000f,
                max = maxGoal,
                testTag = "goal_target_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.targetGoal,
                onExactValue = { typed ->
                    val cur = viewModel.goalParams.value
                    viewModel.updateGoalParams(cur.copy(targetGoal = typed))
                }
            ) {
                val cur = viewModel.goalParams.value
                viewModel.updateGoalParams(cur.copy(targetGoal = it.toDouble()))
            }
            SliderInput(
                label = "Current Earmarked Savings",
                formattedValue = viewModel.formatShortCurrency(params.currentSavings),
                value = params.currentSavings.toFloat(),
                min = 0f,
                max = maxCurrent,
                testTag = "goal_current_slider",
                isMoney = true,
                maxTypedValue = maxTypedMoney,
                exactValue = params.currentSavings,
                onExactValue = { typed ->
                    val cur = viewModel.goalParams.value
                    viewModel.updateGoalParams(cur.copy(currentSavings = typed))
                }
            ) {
                val cur = viewModel.goalParams.value
                viewModel.updateGoalParams(cur.copy(currentSavings = it.toDouble()))
            }
            SliderInput(
                label = "Time Horizon",
                formattedValue = "${params.years} yrs",
                value = params.years.toFloat(),
                min = 1f,
                max = 35f,
                wholeNumberOnly = true,
                exactValue = params.years.toDouble(),
                onExactValue = { typed ->
                    val cur = viewModel.goalParams.value
                    viewModel.updateGoalParams(cur.copy(years = typed.roundToInt().coerceIn(1, 35)))
                }
            ) {
                val cur = viewModel.goalParams.value
                viewModel.updateGoalParams(cur.copy(years = it.roundToInt()))
            }
            SliderInput(
                label = "Expected Return",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.expectedReturn),
                value = (params.expectedReturn * 100).toFloat(),
                min = 1f,
                max = 20f,
                valueColor = EmeraldGreen,
                exactValue = params.expectedReturn * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.goalParams.value
                    viewModel.updateGoalParams(cur.copy(expectedReturn = typed / 100.0))
                }
            ) {
                val cur = viewModel.goalParams.value
                viewModel.updateGoalParams(cur.copy(expectedReturn = it / 100.0))
            }
            SliderInput(
                label = "Inflation Rate",
                formattedValue = com.example.services.Formatters.formatRatePercent(params.inflationRate),
                value = (params.inflationRate * 100).toFloat(),
                min = 0f,
                max = 12f,
                valueColor = AmberGold,
                exactValue = params.inflationRate * 100.0,
                onExactValue = { typed ->
                    val cur = viewModel.goalParams.value
                    viewModel.updateGoalParams(cur.copy(inflationRate = typed / 100.0))
                }
            ) {
                val cur = viewModel.goalParams.value
                viewModel.updateGoalParams(cur.copy(inflationRate = it / 100.0))
            }
        }
    }
}
