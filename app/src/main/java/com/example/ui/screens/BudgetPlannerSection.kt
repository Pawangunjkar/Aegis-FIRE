package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.BudgetCategoryEntry
import com.example.models.BudgetCategoryStatus
import com.example.models.BudgetMonthRecord
import com.example.models.SmsLedgerSummary
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.providers.FireViewModel
import com.example.ui.components.MetricCard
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
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BudgetPlannerSection(
    viewModel: FireViewModel,
    isIndian: Boolean,
    onFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val summary by viewModel.budgetSummary.collectAsState()
    val useRecurringIncome by viewModel.useRecurringBudgetIncome.collectAsState()
    val customIncome by viewModel.customBudgetIncome.collectAsState()
    val recurringTransactions by viewModel.recurringTransactions.collectAsState()
    val smsEntries by viewModel.smsEntries.collectAsState()
    val smsLedgerSummary by viewModel.smsLedgerSummary.collectAsState()
    val incomingSharedSmsText by viewModel.incomingSharedSmsText.collectAsState()
    val currentBudgetMonth by viewModel.currentBudgetMonth.collectAsState()
    val budgetHistory by viewModel.budgetHistory.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<BudgetCategoryEntry?>(null) }
    var showSmsImportDialog by remember { mutableStateOf(false) }
    var prefillSmsText by remember { mutableStateOf("") }
    var showAllSmsEntries by remember { mutableStateOf(false) }
    var showPreviousMonths by remember { mutableStateOf(false) }
    var expandedHistoryMonth by remember { mutableStateOf<String?>(null) }
    var customIncomeText by remember {
        mutableStateOf(formatBudgetIncomeDecimal(customIncome))
    }

    LaunchedEffect(customIncome) {
        val parsed = customIncomeText.toDoubleOrNull()
        val matchesParsed = parsed != null && abs(parsed - customIncome) < 0.005
        if (!matchesParsed && !(customIncome == 0.0 && customIncomeText.isEmpty())) {
            customIncomeText = formatBudgetIncomeDecimal(customIncome)
        }
    }

    LaunchedEffect(incomingSharedSmsText) {
        val shared = incomingSharedSmsText
        if (!shared.isNullOrBlank()) {
            prefillSmsText = shared
            showSmsImportDialog = true
            viewModel.consumeSharedSmsText()
        }
    }

    val quickStep = if (isIndian) 1_000.0 else 50.0

    // Current Budget Month Header
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MONTHLY BUDGET",
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .background(CyanAccent.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                .border(1.dp, CyanAccent.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("budget_current_month_label")
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(14.dp))
            Text(
                text = formatYearMonthLabel(currentBudgetMonth),
                color = CyanAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    // 2x2 KPI Overview
    Row(modifier = Modifier.fillMaxWidth()) {
        val incomeSubtitle = if (summary.smsCreditsIncluded > 0.0) {
            "Income ${viewModel.formatShortCurrency(summary.monthlyIncome)} (+${viewModel.formatShortCurrency(summary.smsCreditsIncluded)} SMS)"
        } else {
            "Income ${viewModel.formatShortCurrency(summary.monthlyIncome)}"
        }
        MetricCard(
            title = "Monthly Budgeted",
            value = viewModel.formatShortCurrency(summary.totalBudgetedLimit),
            subtitle = incomeSubtitle,
            color = CyanAccent,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Actual + Recurring",
            value = viewModel.formatShortCurrency(summary.totalEffectiveSpending),
            subtitle = "Auto ${viewModel.formatShortCurrency(summary.totalRecurringExpenses)} • Var ${viewModel.formatShortCurrency(summary.totalManualSpending)}",
            color = if (summary.overBudgetCount > 0) RoseCrimson else AmberGold,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(12.dp))

    Row(modifier = Modifier.fillMaxWidth()) {
        val targetMet = summary.totalProjectedCategorySavings >= summary.totalCategorySavingTargets
        MetricCard(
            title = "Category Savings",
            value = viewModel.formatShortCurrency(summary.totalProjectedCategorySavings),
            subtitle = "Target ${viewModel.formatShortCurrency(summary.totalCategorySavingTargets)}",
            color = if (targetMet) EmeraldGreen else AmberGold,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        MetricCard(
            title = "Unallocated Surplus",
            value = viewModel.formatShortCurrency(summary.unallocatedIncome),
            subtitle = "Savings Rate ${String.format(Locale.US, "%.1f", summary.savingsRatePercent)}%",
            color = if (summary.unallocatedIncome >= 0.0) EmeraldGreen else RoseCrimson,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(12.dp))

    // Income Integration & Allocation Health Card
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("INCOME & RECURRING SYNC", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (useRecurringIncome) {
                            "Auto-pulled from active Cashflow income rules"
                        } else {
                            "Using manual monthly budget income"
                        },
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Switch(
                    checked = useRecurringIncome,
                    onCheckedChange = { checked ->
                        viewModel.updateBudgetIncomeSettings(
                            context = context,
                            useRecurringIncome = checked,
                            customMonthlyIncome = customIncome
                        )
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = DeepObsidian, checkedTrackColor = EmeraldGreen),
                    modifier = Modifier.testTag("budget_income_mode_switch")
                )
            }

            if (!useRecurringIncome) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = customIncomeText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) {
                            customIncomeText = clean
                            val parsed = clean.toDoubleOrNull()
                            if (parsed != null) {
                                viewModel.updateBudgetIncomeSettings(context, useRecurringIncome = false, customMonthlyIncome = parsed)
                            }
                        }
                    },
                    label = { Text("Custom Monthly Take-Home Income") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = CyanAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedLabelColor = CyanAccent,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_custom_income_input")
                )
            }

            Spacer(Modifier.height(10.dp))
            BudgetAllocationStackedBar(
                income = summary.monthlyIncome,
                recurring = summary.totalRecurringExpenses,
                manual = summary.totalManualSpending
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Recurring: ${viewModel.formatShortCurrency(summary.totalRecurringExpenses)}", color = CyanAccent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text("Variable: ${viewModel.formatShortCurrency(summary.totalManualSpending)}", color = AmberGold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text(
                    text = if (summary.overBudgetCount == 0) "All On Track" else "${summary.overBudgetCount} Over Limit",
                    color = if (summary.overBudgetCount == 0) EmeraldGreen else RoseCrimson,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_budget_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = DeepObsidian, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Category", color = DeepObsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = {
                        val synced = viewModel.syncBudgetExpensesToFire()
                        if (synced <= 0.0) {
                            onFeedback("Add some spending first")
                        } else {
                            onFeedback("Synced living expenses (${viewModel.formatShortCurrency(synced)}/mo) to FIRE Planner")
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sync_budget_to_fire_button")
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync to FIRE", color = CyanAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    SmsBankAlertLedgerCard(
        smsEntries = smsEntries,
        ledgerSummary = smsLedgerSummary,
        currentBudgetMonth = currentBudgetMonth,
        showAllEntries = showAllSmsEntries,
        onToggleShowAll = { showAllSmsEntries = !showAllSmsEntries },
        formatCurrency = viewModel::formatCurrency,
        formatShort = viewModel::formatShortCurrency,
        onOpenImport = {
            prefillSmsText = ""
            showSmsImportDialog = true
        },
        onRemoveEntry = { entry ->
            viewModel.removeSmsEntry(context, entry.id)
            onFeedback("Reverted SMS ${entry.type.label.lowercase()}: ${entry.merchant}")
        }
    )

    if (budgetHistory.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        PreviousBudgetMonthsCard(
            history = budgetHistory,
            isExpanded = showPreviousMonths,
            expandedMonthKey = expandedHistoryMonth,
            formatCurrency = viewModel::formatCurrency,
            formatShort = viewModel::formatShortCurrency,
            onToggleExpanded = { showPreviousMonths = !showPreviousMonths },
            onToggleMonth = { ym ->
                expandedHistoryMonth = if (expandedHistoryMonth == ym) null else ym
            }
        )
    }

    Spacer(Modifier.height(14.dp))
    Text("CATEGORY BUDGETS & SAVING TARGETS (${summary.categories.size})", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Spacer(Modifier.height(8.dp))

    if (summary.categories.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .testTag("budget_empty_state_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("No Budget Categories Defined", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("Tap Add Category to organize monthly spending caps, track variable expenses, and set saving targets.", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_add_budget_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = DeepObsidian, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Category", color = DeepObsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    } else {
        if (summary.totalBudgetedLimit <= 0.0 && summary.totalEffectiveSpending <= 0.0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .border(1.dp, CyanAccent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .testTag("budget_zero_prompt_card")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Your budget starts fresh for ${formatYearMonthLabel(currentBudgetMonth)}. Tap edit or + / Paste Bank SMS to set your spending caps and log expenses.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
        summary.categories.forEach { status ->
            BudgetCategoryCard(
                status = status,
                quickStep = quickStep,
                formatCurrency = viewModel::formatCurrency,
                formatShort = viewModel::formatShortCurrency,
                onAdjustManual = { delta ->
                    viewModel.adjustBudgetManualSpending(context, status.entry.id, delta)
                },
                onEdit = { editingCategory = status.entry },
                onDelete = { viewModel.removeBudgetCategory(context, status.entry.id) }
            )
        }
    }

    if (showAddDialog || editingCategory != null) {
        BudgetCategoryDialog(
            initial = editingCategory,
            recurringTransactions = recurringTransactions,
            formatCurrency = viewModel::formatCurrency,
            onDismiss = {
                showAddDialog = false
                editingCategory = null
            },
            onSave = { saved ->
                viewModel.addOrUpdateBudgetCategory(context, saved)
                showAddDialog = false
                editingCategory = null
            }
        )
    }

    if (showSmsImportDialog) {
        SmsImportDialog(
            initialText = prefillSmsText,
            isIndianCurrency = isIndian,
            existingBudgetCategories = summary.categories.map { it.entry.name },
            formatCurrency = viewModel::formatCurrency,
            parseSmsInput = viewModel::parseSmsInput,
            onDismiss = {
                showSmsImportDialog = false
                prefillSmsText = ""
            },
            onConfirmImport = { drafts ->
                val count = viewModel.importParsedSmsDrafts(context, drafts)
                showSmsImportDialog = false
                prefillSmsText = ""
                if (count > 0) {
                    onFeedback("Imported $count SMS transaction(s) by source & updated budget")
                } else {
                    onFeedback("No new SMS transactions imported")
                }
            }
        )
    }
}

@Composable
private fun SmsBankAlertLedgerCard(
    smsEntries: List<SmsTransactionEntry>,
    ledgerSummary: SmsLedgerSummary,
    currentBudgetMonth: String,
    showAllEntries: Boolean,
    onToggleShowAll: () -> Unit,
    formatCurrency: (Double) -> String,
    formatShort: (Double) -> String,
    onOpenImport: () -> Unit,
    onRemoveEntry: (SmsTransactionEntry) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyanAccent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .testTag("sms_ledger_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SMS & BANK ALERT AUTO-FILL",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .background(EmeraldGreen.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "OFFLINE • NO READ_SMS",
                        color = EmeraldGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Paste or share bank, card, and UPI alerts from Messages to fulfill monthly expenses, credits, and per-source totals on-device.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenImport,
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_sms_import_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Paste / Import Bank SMS",
                    color = CyanAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            if (ledgerSummary.entryCount > 0) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Credits: +${formatShort(ledgerSummary.totalCredits)}",
                        color = EmeraldGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Expenses: -${formatShort(ledgerSummary.totalExpenses)}",
                        color = RoseCrimson,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${ledgerSummary.entryCount} Alert(s)",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "SOURCE BREAKDOWN (${ledgerSummary.sourceBreakdowns.size})",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(6.dp))

                ledgerSummary.sourceBreakdowns.forEach { src ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(SurfaceElevated, RoundedCornerShape(10.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = src.sourceName,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "${src.transactionCount} tx • Net ${if (src.netFlow >= 0) "+" else "-"}${formatCurrency(kotlin.math.abs(src.netFlow))}",
                                color = if (src.netFlow >= 0) EmeraldGreen else AmberGold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Cr +${formatShort(src.totalCredits)}",
                                color = EmeraldGreen,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Exp -${formatShort(src.totalExpenses)}",
                                color = RoseCrimson,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            if (smsEntries.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                val visibleEntries = if (showAllEntries) smsEntries else smsEntries.take(6)
                Text(
                    text = "IMPORTED SMS ENTRIES (${smsEntries.size})",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(4.dp))

                visibleEntries.forEach { entry ->
                    val isCredit = entry.type == SmsTransactionType.CREDIT
                    val isPreviousMonth = entry.yearMonth.isNotBlank() && entry.yearMonth != currentBudgetMonth
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(SurfaceElevated, RoundedCornerShape(10.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.merchant,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val monthTag = if (isPreviousMonth) " • ${formatYearMonthLabel(entry.yearMonth, short = true)}" else ""
                            Text(
                                text = "${entry.sourceName} • ${entry.category}$monthTag",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "${if (isCredit) "+" else "-"}${formatCurrency(entry.amount)}",
                            color = if (isCredit) EmeraldGreen else RoseCrimson,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        IconButton(
                            onClick = { onRemoveEntry(entry) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_sms_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Revert SMS ${entry.merchant}",
                                tint = RoseCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (smsEntries.size > 6) {
                    TextButton(
                        onClick = onToggleShowAll,
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (showAllEntries) "Show fewer" else "Show all (${smsEntries.size})",
                            color = CyanAccent,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviousBudgetMonthsCard(
    history: List<BudgetMonthRecord>,
    isExpanded: Boolean,
    expandedMonthKey: String?,
    formatCurrency: (Double) -> String,
    formatShort: (Double) -> String,
    onToggleExpanded: () -> Unit,
    onToggleMonth: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .testTag("budget_previous_months_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleExpanded)
                    .testTag("previous_months_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Previous months (${history.size})",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse previous months" else "Expand previous months",
                    tint = TextSecondary
                )
            }

            if (isExpanded) {
                Spacer(Modifier.height(8.dp))
                history.forEach { record ->
                    val monthExpanded = expandedMonthKey == record.yearMonth
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(SurfaceElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                            .clickable { onToggleMonth(record.yearMonth) }
                            .padding(12.dp)
                            .testTag("budget_history_row_${record.yearMonth}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatYearMonthLabel(record.yearMonth),
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${record.categories.size} categories • Income ${formatShort(record.monthlyIncome)}",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${formatShort(record.totalSpent)} / ${formatShort(record.totalLimit)}",
                                    color = if (record.totalLimit > 0.0 && record.totalSpent > record.totalLimit) RoseCrimson else EmeraldGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (monthExpanded) "Hide categories" else "View categories",
                                    color = CyanAccent,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (monthExpanded && record.categories.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            record.categories.forEach { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat.name, color = TextSecondary, fontSize = 12.sp)
                                    Text(
                                        text = "${formatCurrency(cat.spent)} / ${formatCurrency(cat.monthlyLimit)}",
                                        color = if (cat.monthlyLimit > 0.0 && cat.spent > cat.monthlyLimit) RoseCrimson else TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetAllocationStackedBar(
    income: Double,
    recurring: Double,
    manual: Double
) {
    val denom = maxOf(income, recurring + manual, 1.0)
    val recurringFraction = (recurring / denom).toFloat().coerceIn(0f, 1f)
    val manualFraction = (manual / denom).toFloat().coerceIn(0f, 1f - recurringFraction)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        if (recurringFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(recurringFraction.coerceAtLeast(0.001f))
                    .background(CyanAccent)
            )
        }
        if (manualFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(manualFraction.coerceAtLeast(0.001f))
                    .background(AmberGold)
            )
        }
        val remaining = (1f - recurringFraction - manualFraction).coerceAtLeast(0f)
        if (remaining > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(remaining.coerceAtLeast(0.001f))
                    .background(EmeraldGreen.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun BudgetCategoryCard(
    status: BudgetCategoryStatus,
    quickStep: Double,
    formatCurrency: (Double) -> String,
    formatShort: (Double) -> String,
    onAdjustManual: (Double) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val entry = status.entry
    val isVirtual = entry.id == "unmapped_recurring_other"
    val spendColor = when {
        status.isOverBudget -> RoseCrimson
        status.utilizationRatio >= 0.85 -> AmberGold
        else -> EmeraldGreen
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(
                1.dp,
                if (status.isOverBudget) RoseCrimson.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Box(
                            modifier = Modifier
                                .background(
                                    (if (entry.isEssential) CyanAccent else AmberGold).copy(alpha = 0.14f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (entry.isEssential) "ESSENTIAL" else "FLEX",
                                color = if (entry.isEssential) CyanAccent else AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    if (status.matchingRecurringCount > 0) {
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(12.dp))
                            Text(
                                text = "${status.matchingRecurringCount} recurring (${formatShort(status.recurringCommitted)}/mo) + ${formatShort(entry.manualSpending)} var",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Variable spend: ${formatShort(entry.manualSpending)}",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatCurrency(status.effectiveSpent)} / ${formatCurrency(entry.monthlyLimit)}",
                        color = spendColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    val remainingText = when {
                        entry.monthlyLimit <= 0.0 -> "No limit set"
                        status.remainingBudget >= 0.0 -> "${formatShort(status.remainingBudget)} left"
                        else -> "Over by ${formatShort(-status.remainingBudget)}"
                    }
                    Text(
                        text = remainingText,
                        color = if (entry.monthlyLimit <= 0.0 || status.remainingBudget >= 0.0) TextSecondary else RoseCrimson,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Spend Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                val fill = status.utilizationRatio.toFloat().coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fill)
                        .fillMaxHeight()
                        .background(spendColor)
                )
            }

            if (entry.savingTarget > 0.0) {
                Spacer(Modifier.height(8.dp))
                val targetAchieved = status.projectedCategorySavings >= entry.savingTarget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (targetAchieved) Icons.Rounded.CheckCircle else if (status.isOverBudget) Icons.Rounded.WarningAmber else Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = if (targetAchieved) EmeraldGreen else if (status.isOverBudget) RoseCrimson else AmberGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Saving Target: ${formatShort(status.projectedCategorySavings)} / ${formatShort(entry.savingTarget)}",
                            color = if (targetAchieved) EmeraldGreen else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "${(status.savingTargetProgress * 100).roundToInt()}%",
                        color = if (targetAchieved) EmeraldGreen else AmberGold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isVirtual) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { onAdjustManual(-quickStep) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${entry.name} manual spend", tint = TextSecondary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(formatShort(quickStep), color = TextSecondary, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { onAdjustManual(quickStep) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase ${entry.name} manual spend", tint = AmberGold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(formatShort(quickStep), color = AmberGold, fontSize = 11.sp)
                        }
                    }

                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${entry.name}", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${entry.name}", tint = RoseCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun formatBudgetIncomeDecimal(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", amount).trimEnd('0').trimEnd('.')
    }
}

private fun formatYearMonthLabel(yearMonth: String, short: Boolean = false): String {
    if (yearMonth.isBlank()) return ""
    return try {
        val parser = SimpleDateFormat("yyyy-MM", Locale.US)
        val parsed = parser.parse(yearMonth) ?: return yearMonth
        val pattern = if (short) "MMM yyyy" else "MMMM yyyy"
        SimpleDateFormat(pattern, Locale.US).format(parsed)
    } catch (_: Exception) {
        yearMonth
    }
}
