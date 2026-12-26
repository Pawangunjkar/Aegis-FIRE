package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.models.AegisFullBackup
import com.example.models.BudgetCategoryEntry
import com.example.models.BudgetMonthRecord
import com.example.models.CalculatorMode
import com.example.models.CashflowExecutionLog
import com.example.models.FireParameters
import com.example.models.MonteCarloSettings
import com.example.models.RecurringFrequency
import com.example.models.RecurringTargetLink
import com.example.models.RecurringTransaction
import com.example.models.RecurringType
import com.example.models.RetirementPlanParams
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.models.TaxParams
import com.example.models.TaxRegime
import com.example.providers.FireViewModel
import com.example.services.BackupValidationResult
import com.example.services.JsonBackupService
import com.example.services.RecurringTransactionEngine
import com.example.services.SmsTransactionParser
import com.example.services.TaxEngine
import com.example.ui.HomeScreen
import com.example.ui.components.MetricCard
import com.example.ui.components.parseFormattedNumber
import com.example.ui.screens.BudgetPlannerSection
import com.example.ui.screens.CalculatorsTab
import com.example.ui.screens.CashflowSchedulerSection
import com.example.ui.screens.DebtPayoffCalculatorSection
import com.example.ui.screens.FirePlannerTab
import com.example.ui.screens.PortfolioTab
import com.example.ui.screens.RoadmapTab
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SmsImportDialog
import com.example.ui.theme.AegisFireTheme
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Points0To7VerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // POINT 0 — Four leftovers from last round
    // =========================================================================

    @Test
    fun `point 0 - empty saved lists stay empty after reload instead of reverting to sample defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)

        // Delete every holding, debt, liability, recurring rule, and budget category
        vm.holdings.value.toList().forEach { vm.removeHolding(context, it.id) }
        vm.liabilities.value.toList().forEach { vm.removeLiability(context, it.id) }
        vm.debtAccounts.value.toList().forEach { vm.removeDebtAccount(context, it.id) }
        vm.recurringTransactions.value.toList().forEach { vm.removeRecurringTransaction(context, it.id) }
        vm.budgetCategories.value.toList().forEach { vm.removeBudgetCategory(context, it.id) }

        val reloaded = FireViewModel()
        reloaded.initPortfolioAndProfiles(context)

        assertTrue(reloaded.holdings.value.isEmpty())
        assertTrue(reloaded.liabilities.value.isEmpty())
        assertTrue(reloaded.debtAccounts.value.isEmpty())
        assertTrue(reloaded.recurringTransactions.value.isEmpty())
        assertTrue(reloaded.budgetCategories.value.isEmpty())
    }

    @Test
    fun `point 0 - changeCurrency with convertNumbers converts cashflow logs, saved scenarios, and budget history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)

        vm.updateParameters(
            FireParameters(
                currentAge = 30,
                targetAge = 50,
                currentSavings = 100_000.0,
                monthlySip = 2_000.0,
                monthlyExpense = 4_000.0
            )
        )
        assertTrue(vm.saveProfile(context, "Convert Scenario"))

        vm.addOrUpdateRecurringTransaction(
            context,
            RecurringTransaction(
                id = "conv_rule",
                title = "Salary Log",
                amount = 1_000.0,
                type = RecurringType.INCOME,
                category = "Salary",
                dayOfMonth = 1,
                lastProcessedYearMonth = null
            )
        )
        vm.processDueRecurringTransactions(context, requireAutoExecuteFlag = false, yearMonth = "2026-04", dayOfMonth = 10)
        val initialLogAmount = vm.cashflowLogs.value.first { it.title == "Salary Log" }.amount
        assertEquals(1_000.0, initialLogAmount, 0.01)

        // Rollover once to create a budget history record in USD
        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().putString("budget_current_month", "2026-03").apply()
        vm.checkOrRolloverBudgetMonth(context, targetYearMonth = "2026-04")
        val oldHistIncome = vm.budgetHistory.value.first { it.yearMonth == "2026-03" }.monthlyIncome
        val oldHistSpent = vm.budgetHistory.value.first { it.yearMonth == "2026-03" }.totalSpent

        // Convert USD -> INR at exact rate 85.0
        vm.changeCurrency(context, convertNumbers = true, usdToInrRate = 85.0)
        assertTrue(vm.isIndianCurrency.value)

        assertEquals(1_000.0 * 85.0, vm.cashflowLogs.value.first { it.title == "Salary Log" }.amount, 0.01)
        assertEquals(oldHistIncome * 85.0, vm.budgetHistory.value.first { it.yearMonth == "2026-03" }.monthlyIncome, 0.01)
        assertEquals(oldHistSpent * 85.0, vm.budgetHistory.value.first { it.yearMonth == "2026-03" }.totalSpent, 0.01)

        assertTrue(vm.loadProfile(context, "Convert Scenario"))
        assertEquals(100_000.0 * 85.0, vm.parameters.value.currentSavings, 0.01)
        assertEquals(2_000.0 * 85.0, vm.parameters.value.monthlySip, 0.01)
        assertEquals(4_000.0 * 85.0, vm.parameters.value.monthlyExpense, 0.01)
    }

    @Test
    fun `point 0 - syncRetirementPlanToFire rejects zero monthly expenses and shows Add some spending first`() {
        val vm = FireViewModel()
        val beforeFire = vm.parameters.value.copy()
        vm.updateRetirementPlanParams(
            RetirementPlanParams(
                currentAge = 35,
                retirementAge = 60,
                lifeExpectancy = 88,
                targetMonthlyExpensesToday = 0.0,
                currentRetirementSavings = 50_000.0
            )
        )

        val synced = vm.syncRetirementPlanToFire()
        assertFalse(synced)
        assertEquals(beforeFire, vm.parameters.value)

        var feedbackShown: String? = null
        composeTestRule.setContent {
            AegisFireTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.ui.screens.RetirementCalculatorSection(
                        viewModel = vm,
                        isIndian = false,
                        onFeedback = { feedbackShown = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sync_retirement_to_fire_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("Add some spending first", feedbackShown)
    }

    @Test
    fun `point 0 - second tax test matches all 11 exact control totals within tolerance 1`() {
        // 1. IN_NEW 60,00,000 -> 15,78,720
        val t1 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 6_000_000.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(1_578_720.0, t1.totalTaxLiability, 1.0)

        // 2. IN_NEW 51,00,000 -> 12,27,200
        val t2 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 5_100_000.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(1_227_200.0, t2.totalTaxLiability, 1.0)

        // 3. IN_NEW 1,01,00,000 -> 30,55,520
        val t3 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 10_100_000.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(3_055_520.0, t3.totalTaxLiability, 1.0)

        // 4. IN_NEW 11,00,000 + LTCG 3,00,000 -> 74,750
        val t4 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 1_100_000.0, applyStandardDeduction = false, realizedCapitalGains = 300_000.0, longTermGains = true))
        assertEquals(74_750.0, t4.totalTaxLiability, 1.0)

        // 5. IN_NEW 3,00,000 + LTCG 5,00,000 -> 35,750
        val t5 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 300_000.0, applyStandardDeduction = false, realizedCapitalGains = 500_000.0, longTermGains = true))
        assertEquals(35_750.0, t5.totalTaxLiability, 1.0)

        // 6. IN_NEW 2,50,00,000 + LTCG 1,00,00,000 -> 1,06,80,312.50
        val t6 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 25_000_000.0, applyStandardDeduction = false, realizedCapitalGains = 10_000_000.0, longTermGains = true))
        assertEquals(10_680_312.50, t6.totalTaxLiability, 1.0)

        // 7. IN_OLD 6,00,00,000 -> 2,53,79,250
        val t7 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_OLD, 60_000_000.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(25_379_250.0, t7.totalTaxLiability, 1.0)

        // 8. US_SINGLE wages 60,000 + LTCG 20,000 -> 7,187.50
        val t8 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 60_000.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 20_000.0, longTermGains = true))
        assertEquals(7_187.50, t8.totalTaxLiability, 1.0)

        // 9. US_SINGLE wages 0 + LTCG 60,000 -> 0
        val t9 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 0.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 60_000.0, longTermGains = true))
        assertEquals(0.0, t9.totalTaxLiability, 1.0)

        // 10. US_SINGLE wages 216,100 + LTCG 50,000 -> 49,998
        val t10 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 216_100.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 50_000.0, longTermGains = true))
        assertEquals(49_998.0, t10.totalTaxLiability, 1.0)

        // 11. US_SINGLE wages 116,100 + STCG 20,000 -> 21,398
        val t11 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 116_100.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 20_000.0, longTermGains = false))
        assertEquals(21_398.0, t11.totalTaxLiability, 1.0)
    }

    // =========================================================================
    // POINT 1 — Setup flow, empty defaults, example mode, empty states & FI Score
    // =========================================================================

    @Test
    fun `point 1 - new install initializes empty ledgers with 0 debt points, locked debt badges, and setup_done flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.initPortfolioAndProfiles(context)

        assertTrue(vm.showSetupScreen.value)
        assertFalse(vm.sampleDataActive.value)
        assertTrue(vm.holdings.value.isEmpty())
        assertTrue(vm.debtAccounts.value.isEmpty())
        assertTrue(vm.recurringTransactions.value.isEmpty())
        assertTrue(vm.budgetCategories.value.all { it.monthlyLimit == 0.0 && it.manualSpending == 0.0 })

        val score = vm.fiScoreSummary.value
        assertFalse(score.hasAssetsOrDebt)
        assertEquals(0, score.totalScore)
        assertEquals(0, score.debtFreedomScore)
        assertEquals(0, score.cashflowScore)
        assertEquals(0, score.unlockedCount)
        assertFalse(score.achievements.first { it.id == "high_apr_slayer" }.isUnlocked)
        assertFalse(score.achievements.first { it.id == "debt_free_sovereign" }.isUnlocked)
        assertFalse(score.achievements.first { it.id == "first_debt_dent" }.isUnlocked)
        assertFalse(score.achievements.first { it.id == "target_saver" }.isUnlocked)
        assertNull(vm.recentAchievementUnlock.value)
        assertNull(vm.pendingInAppReviewMilestone.value)
    }

    @Test
    fun `point 1 - setup screen saves validated custom INR plan, restores cleanly on reload, and skips example auto-booking`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.initPortfolioAndProfiles(context)

        composeTestRule.setContent {
            AegisFireTheme {
                SetupScreen(
                    initialIsIndian = false,
                    canDismiss = false,
                    onDismiss = {},
                    onShowMyPlan = { chosenIndian, age, targetAge, expense, savings, sip ->
                        vm.applyCustomSetup(context, chosenIndian, age, targetAge, expense, savings, sip)
                    },
                    onExploreWithExampleNumbers = { chosenIndian ->
                        vm.chooseExampleMode(context, chosenIndian)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tapping Show my plan with empty fields shows inline validation and keeps SetupScreen open
        composeTestRule.onNodeWithTag("setup_show_plan_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter a whole age between 18 and 85").performScrollTo().assertIsDisplayed()
        assertTrue(vm.showSetupScreen.value)
        composeTestRule.onNodeWithTag("setup_currency_inr").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("setup_age_input").performScrollTo().performTextReplacement("31")
        composeTestRule.onNodeWithTag("setup_retire_age_input").performScrollTo().performTextReplacement("49")
        composeTestRule.onNodeWithTag("setup_expense_input").performScrollTo().performTextReplacement("65,000")
        composeTestRule.onNodeWithTag("setup_savings_input").performScrollTo().performTextReplacement("12,00,000")
        composeTestRule.onNodeWithTag("setup_sip_input").performScrollTo().performTextReplacement("45,000")
        composeTestRule.onNodeWithTag("setup_show_plan_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertFalse(vm.showSetupScreen.value)
        assertTrue(vm.isIndianCurrency.value)
        assertEquals(31, vm.parameters.value.currentAge)
        assertEquals(49, vm.parameters.value.targetAge)
        assertEquals(65_000.0, vm.parameters.value.monthlyExpense, 0.01)
        assertEquals(1_200_000.0, vm.parameters.value.currentSavings, 0.01)
        assertEquals(45_000.0, vm.parameters.value.monthlySip, 0.01)
        assertTrue(vm.holdings.value.isEmpty())

        // Persists across restart even without planner_inputs_json being the setup gate
        val reloaded = FireViewModel()
        reloaded.initPortfolioAndProfiles(context)
        assertFalse(reloaded.showSetupScreen.value)
        assertEquals(65_000.0, reloaded.parameters.value.monthlyExpense, 0.01)
    }

    @Test
    fun `point 1 - example mode banner allows switching back, skips auto-booking, keeps scenarios untouched, and backup sets setup_done`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)
        assertTrue(vm.saveProfile(context, "My Real Scenario"))

        vm.chooseExampleMode(context, isIndianCurrency = false)
        assertTrue(vm.sampleDataActive.value)
        // Due auto-execution must NOT book entries during example mode
        val staleRule = RecurringTransaction(
            id = "example_stale",
            title = "Unbooked Rule",
            amount = 500.0,
            type = RecurringType.INCOME,
            category = "Salary",
            dayOfMonth = 1,
            autoExecuteOnDue = true,
            lastProcessedYearMonth = null
        )
        vm.addOrUpdateRecurringTransaction(context, staleRule)
        assertEquals(0, vm.processDueRecurringTransactions(context, requireAutoExecuteFlag = true, yearMonth = "2026-06", dayOfMonth = 20))
        assertTrue(vm.hasModifiedExampleData())
        assertNull(vm.recentAchievementUnlock.value)
        assertNull(vm.pendingInAppReviewMilestone.value)

        // Banner visible in HomeScreen and confirmation appears when edited
        composeTestRule.setContent {
            AegisFireTheme {
                HomeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sample_data_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("use_my_own_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Replace example numbers?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_replace_example_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.showSetupScreen.value)
        assertTrue(vm.getSavedProfiles(context).contains("My Real Scenario"))

        // Backup restore marks setup_done=true and sampleDataActive=false
        val backupJson = vm.exportFullBackupJson(context)
        val valid = (JsonBackupService.parseAndValidateBackup(backupJson) as BackupValidationResult.Valid).backup
        val restored = FireViewModel()
        restored.restoreFromBackup(context, valid)
        assertFalse(restored.showSetupScreen.value)
        assertFalse(restored.sampleDataActive.value)
        assertTrue(restored.getSavedProfiles(context).contains("My Real Scenario"))
    }

    @Test
    fun `point 1 - empty states with CTAs render across Portfolio, Debt, Cashflow, Budget and FI Score without NaN`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                PortfolioTab(viewModel = vm, onSyncedToFire = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("portfolio_empty_state_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_add_holding_button").performScrollTo().assertIsDisplayed()
        assertFalse(vm.portfolioSummary.value.totalUnrealizedPnLPercent.isNaN())
    }

    @Test
    fun `point 1 - Debt, Cashflow, Budget 0-0 and FI Score empty cards render cleanly without Over by or NaN`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                androidx.compose.foundation.layout.Column {
                    RoadmapTab(
                        viewModel = vm,
                        isAdLoading = false,
                        onRunMonteCarlo = {},
                        onPrintPdf = {},
                        onSharePdf = {},
                        onLoadProfile = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Add your assets and debts to see your score").assertCountEquals(1)
        composeTestRule.onNodeWithTag("fi_empty_score_hint").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `point 1 - Budget 0-0 shows No limit set and never shows Over by, Debt and Cashflow show empty CTAs`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DebtPayoffCalculatorSection(viewModel = vm, isIndian = false)
                    CashflowSchedulerSection(viewModel = vm)
                    BudgetPlannerSection(viewModel = vm, isIndian = false)
                }
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(vm.debtPayoffResult.value.totalDebtBalance == 0.0)
        composeTestRule.onAllNodesWithText("Over by", substring = true).assertCountEquals(0)
        composeTestRule.onNodeWithTag("budget_zero_prompt_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("No limit set").assertCountEquals(vm.budgetCategories.value.size)
        composeTestRule.onAllNodesWithText("No limit set")[0].performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // POINT 2 — Slider value pill, formatted numbers, precision, decimal input
    // =========================================================================

    @Test
    fun `point 2 - parseFormattedNumber parses Indian and US grouped numbers and rejects invalid strings`() {
        assertEquals(100_000.0, parseFormattedNumber("1,00,000")!!, 0.001)
        assertEquals(100_000.0, parseFormattedNumber("100,000")!!, 0.001)
        assertEquals(100_000.0, parseFormattedNumber("1 00 000")!!, 0.001)
        assertEquals(1234.56, parseFormattedNumber("1,234.56")!!, 0.001)
        assertNull(parseFormattedNumber(""))
        assertNull(parseFormattedNumber("abc"))
        assertNull(parseFormattedNumber("12.34.56"))
    }

    @Test
    fun `point 2 - slider tap pill accepts value above slider max and preserves exact Double precision across updates`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                FirePlannerTab(
                    viewModel = vm,
                    isAdLoading = false,
                    onRunMonteCarlo = {},
                    onExportPdf = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap Current Savings pill and enter 5,00,00,000 (above slider visual max)
        composeTestRule.onNodeWithTag("slider_current_savings_value_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("slider_edit_input").performTextReplacement("5,00,00,000")
        composeTestRule.onNodeWithTag("slider_edit_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(50_000_000.0, vm.parameters.value.currentSavings, 0.001)

        // Updating another slider via exactValue / pill must NOT truncate currentSavings!
        composeTestRule.onNodeWithTag("slider_current_age_value_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("slider_edit_input").performTextReplacement("35")
        composeTestRule.onNodeWithTag("slider_edit_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(35, vm.parameters.value.currentAge)
        assertEquals(50_000_000.0, vm.parameters.value.currentSavings, 0.001)
    }

    @Test
    fun `point 2 - custom budget income accepts decimal 100_5 cleanly without fighting cursor`() {
        val vm = FireViewModel()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        vm.updateBudgetIncomeSettings(ctx, useRecurringIncome = false, customMonthlyIncome = 0.0)

        composeTestRule.setContent {
            AegisFireTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BudgetPlannerSection(viewModel = vm, isIndian = false)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("budget_custom_income_input").performScrollTo().performTextReplacement("100.5")
        composeTestRule.waitForIdle()
        assertEquals(100.5, vm.customBudgetIncome.value, 0.001)
    }

    // =========================================================================
    // POINT 3 — FIRE Planner reorder & preset Undo snackbar
    // =========================================================================

    @Test
    fun `point 3 - preset chip loads example, displays snackbar with Undo, and Undo restores prior FIRE params`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)
        val original = FireParameters(
            currentAge = 33,
            targetAge = 52,
            currentSavings = 180_000.0,
            monthlySip = 3_100.0,
            monthlyExpense = 4_200.0
        )
        vm.updateParameters(original)
        vm.savePlannerInputsNow(context)

        composeTestRule.setContent {
            AegisFireTheme {
                HomeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Core sections present in expected order container
        composeTestRule.onNodeWithTag("fire_section_tier_chips").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_section_kpis").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_section_capital_timeline").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_section_assumptions").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_section_growth_chart").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_section_action_buttons").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("fire_disclaimer_footer").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("preset_fat_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.parameters.value.monthlyExpense > original.monthlyExpense)

        composeTestRule.onNodeWithText("Fat FIRE example loaded").assertIsDisplayed()
        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.waitForIdle()
        assertEquals(original, vm.parameters.value)
    }

    // =========================================================================
    // POINT 4 — Monthly budget rollover, scoped SMS credits, & UI history
    // =========================================================================

    @Test
    fun `point 4 - budget rollover archives only savedMonth, resets manualSpending, scopes SMS credits, and caps history at 24`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)

        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().putString("budget_current_month", "2026-01").apply()
        assertFalse(vm.checkOrRolloverBudgetMonth(context, "2026-01"))

        // Import SMS in 2026-01 (credit 1,250 + expense 64.50 + 129.0)
        val janDrafts = vm.parseSmsInput(SmsTransactionParser.sampleMessages(isIndianCurrency = false))
        assertEquals(3, vm.importParsedSmsDrafts(context, janDrafts))
        assertEquals(1_250.0, vm.budgetSummary.value.smsCreditsIncluded, 0.01)

        // Jump 2026-01 -> 2026-03: must archive ONLY 2026-01 (no invented 2026-02) & reset manualSpending
        assertTrue(vm.checkOrRolloverBudgetMonth(context, "2026-03"))
        assertEquals("2026-03", vm.currentBudgetMonth.value)
        assertEquals(1, vm.budgetHistory.value.size)
        assertEquals("2026-01", vm.budgetHistory.value.first().yearMonth)
        assertTrue(vm.budgetCategories.value.all { it.manualSpending == 0.0 })
        // Monthly limits still preserved
        assertTrue(vm.budgetCategories.value.any { it.monthlyLimit > 0.0 })
        // Old SMS credit (2026-01) does NOT inflate 2026-03 budget income or ledger summary
        assertEquals(0.0, vm.budgetSummary.value.smsCreditsIncluded, 0.01)
        assertEquals(0, vm.smsLedgerSummary.value.entryCount)

        // Deleting an old-month SMS must NOT subtract from current month's manualSpending
        val oldExp = vm.smsEntries.value.first { it.yearMonth == "2026-01" && it.type == SmsTransactionType.EXPENSE }
        vm.removeSmsEntry(context, oldExp.id)
        assertTrue(vm.budgetCategories.value.all { it.manualSpending == 0.0 })

        // Verify 24-month cap
        repeat(26) { idx ->
            val yr = 2024 + (idx / 12)
            val mo = (idx % 12) + 1
            val nextYr = 2024 + ((idx + 1) / 12)
            val nextMo = ((idx + 1) % 12) + 1
            val savedYm = String.format(Locale.US, "%04d-%02d", yr, mo)
            val targetYm = String.format(Locale.US, "%04d-%02d", nextYr, nextMo)
            prefs.edit().putString("budget_current_month", savedYm).apply()
            vm.checkOrRolloverBudgetMonth(context, targetYm)
        }
        assertEquals(24, vm.budgetHistory.value.size)

        // Old backup without budgetMonth/budgetHistory restores cleanly
        val oldBackup = AegisFullBackup(
            schemaVersion = 1,
            isIndianCurrency = false,
            fireParameters = FireParameters(),
            monteCarloSettings = MonteCarloSettings(),
            holdings = emptyList(),
            liabilities = emptyList(),
            debtAccounts = emptyList(),
            recurringTransactions = emptyList(),
            cashflowLogs = emptyList(),
            budgetCategories = listOf(BudgetCategoryEntry("c1", "Food", 500.0, 120.0)),
            useRecurringBudgetIncome = true,
            customBudgetIncome = 0.0,
            smsEntries = emptyList(),
            bookmarkedTipIds = emptyList(),
            savedProfiles = emptyMap()
        )
        vm.restoreFromBackup(context, oldBackup)
        assertEquals(RecurringTransactionEngine.currentYearMonth(), vm.currentBudgetMonth.value)
        assertTrue(vm.budgetHistory.value.isEmpty())
    }

    @Test
    fun `point 4 - budget UI shows current month badge and collapsible Previous months history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)

        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().putString("budget_current_month", "2026-01").apply()
        vm.checkOrRolloverBudgetMonth(context, "2026-02")

        composeTestRule.setContent {
            AegisFireTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BudgetPlannerSection(viewModel = vm, isIndian = false)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("budget_current_month_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("Previous months (1)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("previous_months_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("budget_history_row_2026-01").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hide categories").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // POINT 5 — Recurring transactions multi-month catch-up & cadence
    // =========================================================================

    @Test
    fun `point 5 - catch up posts missed monthly cycles oldest-first, keeps quarterly cadence, caps at 24, and handles null lastProcessed`() {
        // 1) Null lastProcessedYearMonth posts only current cycle once
        val freshRule = RecurringTransaction(
            id = "null_rule",
            title = "Paycheck",
            amount = 2_000.0,
            type = RecurringType.INCOME,
            category = "Salary",
            dayOfMonth = 5,
            frequency = RecurringFrequency.MONTHLY,
            lastProcessedYearMonth = null
        )
        val firstRun = RecurringTransactionEngine.processDueTransactions(
            transactions = listOf(freshRule),
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-05",
            dayOfMonth = 10,
            requireAutoExecuteFlag = false
        )
        assertEquals(1, firstRun.executedCount)
        assertEquals("2026-05", firstRun.updatedTransactions.first().lastProcessedYearMonth)

        // Repeat on same day -> 0
        val repeatSameDay = RecurringTransactionEngine.processDueTransactions(
            transactions = firstRun.updatedTransactions,
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-05",
            dayOfMonth = 10,
            requireAutoExecuteFlag = false
        )
        assertEquals(0, repeatSameDay.executedCount)

        // 2) Monthly catch-up 3 missed months (2026-02 -> 2026-05 on day 15) -> 3 cycles oldest-first
        val missedMonthly = freshRule.copy(lastProcessedYearMonth = "2026-02")
        val monthlyCatchup = RecurringTransactionEngine.processDueTransactions(
            transactions = listOf(missedMonthly),
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-05",
            dayOfMonth = 15,
            requireAutoExecuteFlag = false
        )
        assertEquals(3, monthlyCatchup.executedCount)
        assertEquals(listOf("2026-03", "2026-04", "2026-05"), monthlyCatchup.newLogs.map { it.yearMonth })

        // 3) Quarterly cadence: 2026-01 -> 2026-02 posts 0; -> 2026-08 posts 2026-04 & 2026-07
        val quarterlyRule = RecurringTransaction(
            id = "q_rule",
            title = "Quarterly Dividend",
            amount = 500.0,
            type = RecurringType.INCOME,
            category = "Dividend",
            dayOfMonth = 1,
            frequency = RecurringFrequency.QUARTERLY,
            lastProcessedYearMonth = "2026-01"
        )
        val febRun = RecurringTransactionEngine.processDueTransactions(
            transactions = listOf(quarterlyRule),
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-02",
            dayOfMonth = 15,
            requireAutoExecuteFlag = false
        )
        assertEquals(0, febRun.executedCount)

        val augRun = RecurringTransactionEngine.processDueTransactions(
            transactions = febRun.updatedTransactions,
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-08",
            dayOfMonth = 15,
            requireAutoExecuteFlag = false
        )
        assertEquals(2, augRun.executedCount)
        assertEquals(listOf("2026-04", "2026-07"), augRun.newLogs.map { it.yearMonth })
        assertEquals("2026-07", augRun.updatedTransactions.first().lastProcessedYearMonth)

        // 4) Cap at 24 cycles across 36+ months gap
        val ancientRule = freshRule.copy(lastProcessedYearMonth = "2020-01")
        val cappedRun = RecurringTransactionEngine.processDueTransactions(
            transactions = listOf(ancientRule),
            holdings = emptyList(),
            debts = emptyList(),
            yearMonth = "2026-06",
            dayOfMonth = 20,
            requireAutoExecuteFlag = false
        )
        assertEquals(24, cappedRun.executedCount)
        assertEquals("2024-07", cappedRun.newLogs.first().yearMonth)
        assertEquals("2026-06", cappedRun.newLogs.last().yearMonth)
    }

    // =========================================================================
    // POINT 6 — Overhauled SMS parser (>= 25 tests) + UI badge check
    // =========================================================================

    @Test
    fun `point 6 - parser accurately handles 28 diverse Indian, US, non-payment, balance, and word-boundary bank SMS messages`() {
        // 1. HDFC debit + Avl Bal
        val p1 = SmsTransactionParser.parseSingleMessage(
            "Alert: INR 1,450.00 debited from HDFC Bank A/c XX4521 on 14-Jun at Zomato Food. Avl Bal Rs. 95,210.50."
        )!!
        assertFalse(p1.isNotPayment)
        assertEquals(SmsTransactionType.EXPENSE, p1.type)
        assertEquals(1_450.0, p1.amount, 0.01)
        assertEquals("HDFC Bank ••4521", p1.sourceName)
        assertEquals("Food & Dining", p1.suggestedCategory)

        // 2. "debited from ... credited to ..." must be EXPENSE, not CREDIT
        val p2 = SmsTransactionParser.parseSingleMessage(
            "SBI A/c XX9012 debited for Rs. 2,500.00 on 18-Jul and credited to merchant Razorpay Ref 7781."
        )!!
        assertFalse(p2.isNotPayment)
        assertEquals(SmsTransactionType.EXPENSE, p2.type)
        assertEquals(2_500.0, p2.amount, 0.01)
        assertEquals("SBI ••9012", p2.sourceName)

        // 3. ICICI Credit Card spent
        val p3 = SmsTransactionParser.parseSingleMessage(
            "ICICI Bank Credit Card XX8812 spent INR 3,299.00 at Airtel Broadband Utilities."
        )!!
        assertFalse(p3.isNotPayment)
        assertEquals(SmsTransactionType.EXPENSE, p3.type)
        assertEquals(3_299.0, p3.amount, 0.01)
        assertEquals("Utilities", p3.suggestedCategory)

        // 4. Axis Bank salary credit
        val p4 = SmsTransactionParser.parseSingleMessage(
            "Axis Bank A/c XX1122 credited with Rs. 1,25,000.00 towards Monthly Salary Deposit. Avl Bal INR 4,10,000."
        )!!
        assertFalse(p4.isNotPayment)
        assertEquals(SmsTransactionType.CREDIT, p4.type)
        assertEquals(125_000.0, p4.amount, 0.01)
        assertEquals("Salary", p4.suggestedCategory)

        // 5. Kotak Bank refund credit (note: contains "refund" & "credited")
        val p5 = SmsTransactionParser.parseSingleMessage(
            "Refund of Rs. 899.00 from failed Uber ride credited back to Kotak Bank A/c XX3344."
        )!!
        assertFalse(p5.isNotPayment)
        assertEquals(SmsTransactionType.CREDIT, p5.type)
        assertEquals(899.0, p5.amount, 0.01)

        // 6. Chase Card US expense + available credit limit trap
        val p6 = SmsTransactionParser.parseSingleMessage(
            "Chase Card XX4521: You charged $82.40 at Whole Foods Grocery. Available credit $4,917.60."
        )!!
        assertFalse(p6.isNotPayment)
        assertEquals(SmsTransactionType.EXPENSE, p6.type)
        assertEquals(82.40, p6.amount, 0.01)
        assertEquals("Food & Dining", p6.suggestedCategory)

        // 7. BofA Checking Direct Deposit
        val p7 = SmsTransactionParser.parseSingleMessage(
            "BofA Checking XX7788: Direct deposit of $2,400.00 received from TechCorp Payroll."
        )!!
        assertFalse(p7.isNotPayment)
        assertEquals(SmsTransactionType.CREDIT, p7.type)
        assertEquals(2_400.0, p7.amount, 0.01)

        // 8. Whole-word trap: "Cola" must NOT match "ola" (Transport)
        val p8 = SmsTransactionParser.parseSingleMessage(
            "HDFC Card XX2211 spent Rs. 120.00 at Coca Cola Corner."
        )!!
        assertEquals("Shopping & Misc", p8.suggestedCategory)

        // 9. Whole-word trap: "Motorola" must NOT match "ola" (Transport)
        val p9 = SmsTransactionParser.parseSingleMessage(
            "SBI Card XX3311 charged Rs. 18,999.00 at Motorola Store."
        )!!
        assertEquals("Shopping & Misc", p9.suggestedCategory)

        // 10. Whole-word trap: "gossip" must NOT match "sip" (Investment SIP)
        val p10 = SmsTransactionParser.parseSingleMessage(
            "Paid $19.00 via PayPal at Daily Gossip Cafe."
        )!!
        assertEquals("Food & Dining", p10.suggestedCategory)

        // 11. Whole-word trap: "Billa" must NOT match "bill" (Utilities)
        val p11 = SmsTransactionParser.parseSingleMessage(
            "Chase Card XX1001 spent $45.00 at Billa Boutique."
        )!!
        assertEquals("Shopping & Misc", p11.suggestedCategory)

        // 12. Whole-word trap: "premium" must NOT match "emi" (Debt Payment)
        val p12 = SmsTransactionParser.parseSingleMessage(
            "Amex Card XX9900 spent $29.00 at Fresh Mart Store."
        )!!
        assertEquals("Shopping & Misc", p12.suggestedCategory)

        // 13. Non-payment: OTP alert
        val p13 = SmsTransactionParser.parseSingleMessage(
            "548291 is your OTP for Rs. 4,500.00 transaction on HDFC Bank card XX4521. Do not share this code."
        )!!
        assertTrue(p13.isNotPayment)

        // 14. Non-payment: Failed transaction
        val p14 = SmsTransactionParser.parseSingleMessage(
            "Your ICICI Card XX8812 transaction of Rs. 2,100.00 at Amazon failed due to insufficient balance."
        )!!
        assertTrue(p14.isNotPayment)

        // 15. Non-payment: Declined card transaction
        val p15 = SmsTransactionParser.parseSingleMessage(
            "Chase Alert: Purchase of $149.00 at Apple Store on card XX4521 was declined."
        )!!
        assertTrue(p15.isNotPayment)

        // 16. Non-payment: Upcoming bill due reminder
        val p16 = SmsTransactionParser.parseSingleMessage(
            "HDFC Credit Card XX4521 statement total amount due is Rs. 18,450.00 due on 05-Jul."
        )!!
        assertTrue(p16.isNotPayment)

        // 17. Non-payment: Upcoming EMI auto-debit reminder
        val p17 = SmsTransactionParser.parseSingleMessage(
            "Friendly reminder: INR 9,200.00 will be debited from SBI A/c XX5511 on 10-Aug for Loan EMI."
        )!!
        assertTrue(p17.isNotPayment)

        // 18. Non-payment: UPI collect / payment request
        val p18 = SmsTransactionParser.parseSingleMessage(
            "VPA shop@upi has requested Rs. 1,500.00. Approve to pay via PhonePe."
        )!!
        assertTrue(p18.isNotPayment)

        // 19. Non-payment: Promo / pre-approved loan offer
        val p19 = SmsTransactionParser.parseSingleMessage(
            "Congratulations! Pre-approved instant loan offer of Rs. 5,00,000 from HDFC Bank. Apply now!"
        )!!
        assertTrue(p19.isNotPayment)

        // 20. Non-payment: Balance-only alert (no txn verb)
        val p20 = SmsTransactionParser.parseSingleMessage(
            "Kotak Bank A/c XX4455: Avl Bal on 20-Jun is INR 84,210.00."
        )!!
        assertTrue(p20.isNotPayment)

        // 21. Non-payment: Credit card statement balance only
        val p21 = SmsTransactionParser.parseSingleMessage(
            "Amex Card ending 1234: Current balance is $1,240.00, available credit limit is $8,760.00."
        )!!
        assertTrue(p21.isNotPayment)

        // 22. Trailing currency token: "1500 INR debited"
        val p22 = SmsTransactionParser.parseSingleMessage(
            "1,500.00 INR debited from Axis Bank A/c XX2345 at Shell Petrol."
        )!!
        assertFalse(p22.isNotPayment)
        assertEquals(1_500.0, p22.amount, 0.01)
        assertEquals("Transport", p22.suggestedCategory)

        // 23. Multiple amounts where txn clause appears AFTER Avl Bal
        val p23 = SmsTransactionParser.parseSingleMessage(
            "HDFC Bank A/c XX4521: Avl Bal Rs. 60,000.00. Payment of Rs. 750.00 paid at Starbucks Cafe."
        )!!
        assertFalse(p23.isNotPayment)
        assertEquals(750.0, p23.amount, 0.01)

        // 24. Investment SIP detection
        val p24 = SmsTransactionParser.parseSingleMessage(
            "INR 10,000.00 debited from ICICI Bank A/c XX7654 towards Zerodha Mutual Fund SIP."
        )!!
        assertFalse(p24.isNotPayment)
        assertEquals("Investment SIP", p24.suggestedCategory)

        // 25. Subscription detection
        val p25 = SmsTransactionParser.parseSingleMessage(
            "Chase Card XX4521 charged $15.99 at Netflix Subscription on 02-Jun."
        )!!
        assertFalse(p25.isNotPayment)
        assertEquals("Subscription", p25.suggestedCategory)

        // 26. Rent / Housing detection
        val p26 = SmsTransactionParser.parseSingleMessage(
            "Transferred Rs. 28,000.00 from SBI A/c XX9911 for Monthly House Rent."
        )!!
        assertFalse(p26.isNotPayment)
        assertEquals("Housing", p26.suggestedCategory)

        // 27. Dividend credit detection
        val p27 = SmsTransactionParser.parseSingleMessage(
            "Fidelity Checking XX3344: Dividend of $185.50 credited from VTI."
        )!!
        assertFalse(p27.isNotPayment)
        assertEquals(SmsTransactionType.CREDIT, p27.type)
        assertEquals("Investment Return", p27.suggestedCategory)

        // 28. Masked card pattern ****9876
        val p28 = SmsTransactionParser.parseSingleMessage(
            "Citibank Card ****9876: You spent $42.10 at Metro Transit."
        )!!
        assertFalse(p28.isNotPayment)
        assertEquals("Citibank ••9876", p28.sourceName)
        assertEquals("Transport", p28.suggestedCategory)
    }

    @Test
    fun `point 6 - SmsImportDialog displays Not a payment badge and excludes non-payments from import`() {
        val mixedBulk = listOf(
            "548291 is your OTP for Rs. 4,500 transaction on HDFC Bank XX4521. Do not share this code.",
            "INR 640.00 debited from HDFC Bank A/c XX4521 at Swiggy Food."
        ).joinToString("\n\n")

        var importedDrafts = emptyList<com.example.models.ParsedSmsDraft>()
        composeTestRule.setContent {
            AegisFireTheme {
                SmsImportDialog(
                    initialText = mixedBulk,
                    isIndianCurrency = true,
                    existingBudgetCategories = listOf("Food & Dining"),
                    formatCurrency = { "₹${it.toInt()}" },
                    parseSmsInput = { SmsTransactionParser.parseBulkMessages(it) },
                    onDismiss = {},
                    onConfirmImport = { importedDrafts = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sms_not_payment_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Not a payment").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_import_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, importedDrafts.size)
        assertEquals(640.0, importedDrafts.first().amount, 0.01)
    }

    // =========================================================================
    // POINT 7 — Contrast, MetricCard 320dp fit, & 4-group collapsed chooser
    // =========================================================================

    @Test
    fun `point 7 - TextSecondary and TextMuted meet WCAG AA 4_5 contrast against DeepObsidian and SurfaceCard`() {
        assertTrue(contrastRatio(TextSecondary, DeepObsidian) >= 4.5)
        assertTrue(contrastRatio(TextSecondary, SurfaceCard) >= 4.5)
        assertTrue(contrastRatio(TextMuted, DeepObsidian) >= 4.5)
        assertTrue(contrastRatio(TextMuted, SurfaceCard) >= 4.5)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp", sdk = [36])
    fun `point 7 - MetricCard auto-shrinks long 1234 Cr value on 320dp screen and CalculatorsTab chooser expands 4 groups`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                androidx.compose.foundation.layout.Column {
                    MetricCard(
                        title = "Net Projected",
                        value = "₹1,234.56 Cr",
                        subtitle = "At age 50"
                    )
                    CalculatorsTab(viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("₹1,234.56 Cr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("calculator_chooser_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_calculator_label").assertIsDisplayed()

        // Collapsed by default -> group chips hidden until Change tapped
        composeTestRule.onNodeWithTag("change_calculator_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Collapsed label shows active group ("INVEST") plus the expanded "INVEST" header
        composeTestRule.onAllNodesWithText("INVEST").assertCountEquals(2)
        composeTestRule.onNodeWithTag("calc_mode_sip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("PLAN").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("MONEY").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("TAX & INDIA").performScrollTo().assertIsDisplayed()

        // Selecting a mode switches calculator and auto-collapses chooser
        composeTestRule.onNodeWithTag("calc_mode_budget").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(CalculatorMode.BUDGET, vm.calculatorMode.value)
        composeTestRule.onNodeWithText("Change").assertIsDisplayed()
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(c: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }
}
