package com.example.services

import com.example.models.AssetHolding
import com.example.models.CashflowExecutionLog
import com.example.models.DebtAccount
import com.example.models.RecurringCashflowSummary
import com.example.models.RecurringTargetLink
import com.example.models.RecurringTransaction
import com.example.models.RecurringType
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class RecurringExecutionOutcome(
    val updatedTransactions: List<RecurringTransaction>,
    val updatedHoldings: List<AssetHolding>,
    val updatedDebts: List<DebtAccount>,
    val newLogs: List<CashflowExecutionLog>,
    val executedCount: Int
)

object RecurringTransactionEngine {

    fun currentYearMonth(calendar: Calendar = Calendar.getInstance()): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun currentDayOfMonth(calendar: Calendar = Calendar.getInstance()): Int {
        return calendar.get(Calendar.DAY_OF_MONTH).coerceIn(1, 31)
    }

    fun yearMonthFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
        }
        return currentYearMonth(cal)
    }

    fun isLaterYearMonth(candidate: String, reference: String): Boolean {
        val candidateMonths = parseTotalMonths(candidate)
        val referenceMonths = parseTotalMonths(reference)
        return if (candidateMonths != null && referenceMonths != null) {
            candidateMonths > referenceMonths
        } else {
            candidate > reference
        }
    }

    private fun parseTotalMonths(yearMonth: String?): Int? {
        if (yearMonth.isNullOrBlank()) return null
        val parts = yearMonth.split("-")
        if (parts.size != 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        return y * 12 + (m - 1)
    }

    private fun formatTotalMonths(totalMonths: Int): String {
        val year = Math.floorDiv(totalMonths, 12)
        val month = Math.floorMod(totalMonths, 12) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    private fun computeDueCycles(
        tx: RecurringTransaction,
        yearMonth: String,
        dayOfMonth: Int
    ): List<String> {
        if (!tx.isActive || tx.amount <= 0.0) return emptyList()
        val currentMonths = parseTotalMonths(yearMonth) ?: return emptyList()
        val ruleDay = tx.dayOfMonth.coerceIn(1, 28)
        val lastMonths = parseTotalMonths(tx.lastProcessedYearMonth)
        if (lastMonths == null) {
            return if (dayOfMonth >= ruleDay) listOf(yearMonth) else emptyList()
        }
        val interval = tx.frequency.monthsInterval.coerceAtLeast(1)
        val due = mutableListOf<String>()
        var nextDueMonths = lastMonths + interval
        while (nextDueMonths <= currentMonths) {
            if (nextDueMonths < currentMonths || dayOfMonth >= ruleDay) {
                due.add(formatTotalMonths(nextDueMonths))
            }
            nextDueMonths += interval
        }
        return if (due.size > MAX_CATCH_UP_CYCLES) {
            due.takeLast(MAX_CATCH_UP_CYCLES)
        } else {
            due
        }
    }

    private const val MAX_CATCH_UP_CYCLES = 24

    fun isDueForCycle(
        tx: RecurringTransaction,
        yearMonth: String,
        dayOfMonth: Int
    ): Boolean {
        if (!tx.isActive || tx.amount <= 0.0) return false
        val ruleDay = tx.dayOfMonth.coerceIn(1, 28)
        val lastMonths = parseTotalMonths(tx.lastProcessedYearMonth)
            ?: return dayOfMonth >= ruleDay
        val currentMonths = parseTotalMonths(yearMonth) ?: return false
        val nextDueMonths = lastMonths + tx.frequency.monthsInterval.coerceAtLeast(1)
        return nextDueMonths < currentMonths || (nextDueMonths == currentMonths && dayOfMonth >= ruleDay)
    }

    fun calculateCashflowSummary(
        transactions: List<RecurringTransaction>,
        yearMonth: String = currentYearMonth(),
        dayOfMonth: Int = currentDayOfMonth()
    ): RecurringCashflowSummary {
        var monthlyIncome = 0.0
        var monthlyExpense = 0.0
        var monthlyPortfolioAuto = 0.0
        var monthlyDebtAuto = 0.0
        var activeCount = 0
        var dueCount = 0
        var nextPendingDay: Int? = null
        var nextPendingTitle: String? = null

        transactions.forEach { tx ->
            if (tx.isActive) {
                activeCount++
                val monthlyEquiv = tx.amount / tx.frequency.monthsInterval.toDouble()
                when (tx.type) {
                    RecurringType.INCOME -> monthlyIncome += monthlyEquiv
                    RecurringType.EXPENSE -> monthlyExpense += monthlyEquiv
                }
                when (tx.targetLink) {
                    RecurringTargetLink.PORTFOLIO_SIP -> monthlyPortfolioAuto += monthlyEquiv
                    RecurringTargetLink.DEBT_PAYMENT -> monthlyDebtAuto += monthlyEquiv
                    RecurringTargetLink.GENERAL -> Unit
                }
                if (isDueForCycle(tx, yearMonth, dayOfMonth)) {
                    dueCount++
                } else if (tx.lastProcessedYearMonth != yearMonth && tx.dayOfMonth > dayOfMonth) {
                    if (nextPendingDay == null || tx.dayOfMonth < nextPendingDay!!) {
                        nextPendingDay = tx.dayOfMonth
                        nextPendingTitle = tx.title
                    }
                }
            }
        }

        val nextSummary = when {
            dueCount > 0 -> "$dueCount automated entry(ies) due now"
            nextPendingDay != null && nextPendingTitle != null -> "Next: $nextPendingTitle (Day $nextPendingDay)"
            activeCount == 0 -> "No active recurring schedules"
            else -> "All scheduled entries settled this month"
        }

        return RecurringCashflowSummary(
            totalMonthlyIncome = monthlyIncome,
            totalMonthlyExpense = monthlyExpense,
            netMonthlyCashflow = monthlyIncome - monthlyExpense,
            monthlyPortfolioAutoContribution = monthlyPortfolioAuto,
            monthlyDebtAutoRepayment = monthlyDebtAuto,
            activeRuleCount = activeCount,
            dueThisMonthCount = dueCount,
            nextDueSummary = nextSummary
        )
    }

    fun processDueTransactions(
        transactions: List<RecurringTransaction>,
        holdings: List<AssetHolding>,
        debts: List<DebtAccount>,
        yearMonth: String = currentYearMonth(),
        dayOfMonth: Int = currentDayOfMonth(),
        requireAutoExecuteFlag: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): RecurringExecutionOutcome {
        val mutableHoldings = holdings.toMutableList()
        val mutableDebts = debts.toMutableList()
        val newLogs = mutableListOf<CashflowExecutionLog>()
        var executedCount = 0

        val updatedTxs = transactions.map { tx ->
            val autoOk = !requireAutoExecuteFlag || tx.autoExecuteOnDue
            val dueCycles = if (autoOk) computeDueCycles(tx, yearMonth, dayOfMonth) else emptyList()
            if (dueCycles.isEmpty()) {
                tx
            } else {
                var lastCycleProcessed = tx.lastProcessedYearMonth
                for (cycleYearMonth in dueCycles) {
                    executedCount++
                    val note = when (tx.targetLink) {
                        RecurringTargetLink.PORTFOLIO_SIP -> {
                            val idx = if (!tx.linkedEntityId.isNullOrBlank()) {
                                mutableHoldings.indexOfFirst { it.id == tx.linkedEntityId }
                            } else {
                                if (mutableHoldings.isNotEmpty()) 0 else -1
                            }
                            if (idx >= 0) {
                                val h = mutableHoldings[idx]
                                val updatedHolding = if (h.quantity > 0.0 && h.currentMarketPrice > 0.0) {
                                    val addedUnits = tx.amount / h.currentMarketPrice
                                    h.copy(
                                        quantity = h.quantity + addedUnits,
                                        currentValue = (h.quantity + addedUnits) * h.currentMarketPrice,
                                        investedCost = h.effectiveCostBasis + tx.amount
                                    )
                                } else {
                                    h.copy(
                                        currentValue = h.currentValue + tx.amount,
                                        investedCost = h.investedCost + tx.amount
                                    )
                                }
                                mutableHoldings[idx] = updatedHolding
                                "Added to ${h.name}"
                            } else {
                                "Recorded portfolio auto-SIP cashflow"
                            }
                        }

                        RecurringTargetLink.DEBT_PAYMENT -> {
                            val idx = if (!tx.linkedEntityId.isNullOrBlank()) {
                                mutableDebts.indexOfFirst { it.id == tx.linkedEntityId && it.balance > 0.0 }
                            } else {
                                mutableDebts.indices
                                    .filter { mutableDebts[it].balance > 0.0 }
                                    .maxByOrNull { mutableDebts[it].annualApr }
                                    ?: -1
                            }
                            if (idx >= 0) {
                                val d = mutableDebts[idx]
                                val applied = minOf(tx.amount, d.balance)
                                mutableDebts[idx] = d.copy(balance = (d.balance - applied).coerceAtLeast(0.0))
                                "Reduced ${d.name} balance"
                            } else {
                                "Recorded extra debt repayment"
                            }
                        }

                        RecurringTargetLink.GENERAL -> {
                            "Automated ${tx.type.label.lowercase(Locale.US)} (${tx.category}) posted"
                        }
                    }

                    newLogs.add(
                        CashflowExecutionLog(
                            id = UUID.randomUUID().toString(),
                            transactionId = tx.id,
                            title = tx.title,
                            amount = tx.amount,
                            type = tx.type,
                            yearMonth = cycleYearMonth,
                            executedAtMillis = nowMillis,
                            summaryNote = note
                        )
                    )
                    lastCycleProcessed = cycleYearMonth
                }
                tx.copy(lastProcessedYearMonth = lastCycleProcessed)
            }
        }

        return RecurringExecutionOutcome(
            updatedTransactions = updatedTxs,
            updatedHoldings = mutableHoldings,
            updatedDebts = mutableDebts,
            newLogs = newLogs,
            executedCount = executedCount
        )
    }
}
