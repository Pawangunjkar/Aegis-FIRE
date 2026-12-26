package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.models.DebtPayoffStrategy
import com.example.models.FireParameters
import com.example.models.SavedScenarioComparisonItem
import com.example.models.TaxRegime
import com.example.providers.FireViewModel
import com.example.ui.HomeScreen
import com.example.ui.components.ProUpgradeDialog
import com.example.ui.components.ScenarioComparisonDialog
import com.example.ui.screens.CalculatorsTab
import com.example.ui.screens.FirePlannerTab
import com.example.ui.screens.PortfolioTab
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.RoadmapTab
import com.example.ui.theme.AegisFireTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalculatorAndPortfolioUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `calculators tab switches across SIP, SWP, FD and Goal modes`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MATURITY VALUE").assertIsDisplayed()

        composeTestRule.onNodeWithTag("calc_mode_swp").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("TOTAL WITHDRAWN").assertIsDisplayed()

        composeTestRule.onNodeWithTag("calc_mode_fd_bonds").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("POST-TAX MATURITY").assertIsDisplayed()

        composeTestRule.onNodeWithTag("calc_mode_goal").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("REQUIRED MONTHLY SIP").assertIsDisplayed()

        composeTestRule.onNodeWithTag("calc_mode_inflation").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("FUTURE GOAL COST").assertIsDisplayed()
        composeTestRule.onNodeWithText("PURCHASING POWER LEFT").assertIsDisplayed()

        composeTestRule.onNodeWithTag("inflation_rate_input").performScrollTo().performTextReplacement("10.0")
        composeTestRule.waitForIdle()
        assertEquals(0.10, vm.inflationParams.value.annualInflationRate, 0.001)

        composeTestRule.onNodeWithTag("export_projections_csv_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_projections_csv_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `debt payoff calculator toggles Avalanche vs Snowball and adds debt account`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_debt_payoff").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("DEBT-FREE IN").assertIsDisplayed()
        composeTestRule.onNodeWithText("INTEREST SAVED").assertIsDisplayed()

        composeTestRule.onNodeWithTag("strategy_snowball").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(DebtPayoffStrategy.SNOWBALL, vm.debtStrategy.value)

        composeTestRule.onNodeWithTag("strategy_avalanche").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(DebtPayoffStrategy.AVALANCHE, vm.debtStrategy.value)

        val initialDebts = vm.debtAccounts.value.size
        val initialDebtBalance = vm.debtPayoffResult.value.totalDebtBalance
        composeTestRule.onNodeWithTag("add_debt_account_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("debt_name_input").performTextReplacement("Store Card")
        composeTestRule.onNodeWithTag("debt_balance_input").performTextReplacement("3000")
        composeTestRule.onNodeWithTag("debt_apr_input").performTextReplacement("24.0")
        composeTestRule.onNodeWithTag("debt_min_payment_input").performTextReplacement("90")
        composeTestRule.onNodeWithTag("save_debt_account_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialDebts + 1, vm.debtAccounts.value.size)
        assertEquals(initialDebtBalance + 3_000.0, vm.debtPayoffResult.value.totalDebtBalance, 0.01)
    }

    @Test
    fun `tax estimator switches regimes, renders bracket breakdown, and syncs effective rate to FIRE`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_tax").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("EST. ANNUAL TAX").assertIsDisplayed()
        composeTestRule.onNodeWithText("EFFECTIVE TAX RATE").assertIsDisplayed()
        composeTestRule.onNodeWithText("DEDUCTION TAX SAVED").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tax_regime_us_joint").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(TaxRegime.US_JOINT, vm.taxParams.value.regime)

        composeTestRule.onNodeWithTag("tax_regime_in_old").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(TaxRegime.IN_OLD, vm.taxParams.value.regime)

        composeTestRule.onNodeWithText("PROGRESSIVE BRACKET BREAKDOWN").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("sync_tax_rate_to_fire_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(vm.taxResult.value.effectiveTaxRate, vm.parameters.value.taxRate, 0.001)
    }

    @Test
    fun `retirement planner calculates required corpus from ages, expenses, and inflation and syncs to FIRE`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_retirement").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("REQUIRED CORPUS").assertIsDisplayed()
        composeTestRule.onNodeWithText("MONTHLY EXPENSE THEN").assertIsDisplayed()
        composeTestRule.onNodeWithText("REQUIRED MONTHLY SIP").assertIsDisplayed()

        val initialCorpus = vm.retirementPlanResult.value.requiredCorpusAtRetirement

        composeTestRule.onNodeWithTag("retirement_age_input").performScrollTo().performTextReplacement("58")
        composeTestRule.onNodeWithTag("retirement_life_expectancy_input").performScrollTo().performTextReplacement("90")
        composeTestRule.onNodeWithTag("retirement_monthly_expense_input").performScrollTo().performTextReplacement("5000")
        composeTestRule.onNodeWithTag("retirement_inflation_input").performScrollTo().performTextReplacement("6.0")
        composeTestRule.waitForIdle()

        assertEquals(58, vm.retirementPlanParams.value.retirementAge)
        assertEquals(90, vm.retirementPlanParams.value.lifeExpectancy)
        assertEquals(5_000.0, vm.retirementPlanParams.value.targetMonthlyExpensesToday, 0.01)
        assertEquals(0.06, vm.retirementPlanParams.value.annualInflationRate, 0.001)
        assertEquals(32, vm.retirementPlanResult.value.yearsInRetirement)
        assertEquals(true, vm.retirementPlanResult.value.requiredCorpusAtRetirement > initialCorpus)

        composeTestRule.onNodeWithTag("sync_retirement_to_fire_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(58, vm.parameters.value.targetAge)
        assertEquals(5_000.0, vm.parameters.value.monthlyExpense, 0.01)
        assertEquals(0.06, vm.parameters.value.inflationRate, 0.001)
    }

    @Test
    fun `cashflow scheduler adds recurring rule, processes due entries, and syncs to portfolio and debt`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_cashflow").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MONTHLY INCOME").assertIsDisplayed()
        composeTestRule.onNodeWithText("MONTHLY EXPENSES").assertIsDisplayed()
        composeTestRule.onNodeWithText("NET MONTHLY SURPLUS").assertIsDisplayed()

        val initialCount = vm.recurringTransactions.value.size
        val initialIncome = vm.cashflowSummary.value.totalMonthlyIncome

        composeTestRule.onNodeWithTag("add_recurring_rule_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurring_title_input").performTextReplacement("Side Consulting")
        composeTestRule.onNodeWithTag("recurring_amount_input").performTextReplacement("1200")
        composeTestRule.onNodeWithTag("recurring_day_input").performTextReplacement("1")
        composeTestRule.onNodeWithTag("save_recurring_rule_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialCount + 1, vm.recurringTransactions.value.size)
        assertEquals(initialIncome + 1_200.0, vm.cashflowSummary.value.totalMonthlyIncome, 0.01)

        composeTestRule.onNodeWithTag("process_due_transactions_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, vm.cashflowLogs.value.size)

        composeTestRule.onNodeWithTag("sync_cashflow_debt_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(vm.cashflowSummary.value.monthlyDebtAutoRepayment, vm.extraDebtPayment.value, 0.01)
    }

    @Test
    fun `budget planner displays recurring integration, adds categorized spending and saving target, and syncs to FIRE`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_budget").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MONTHLY BUDGETED").assertIsDisplayed()
        composeTestRule.onNodeWithText("ACTUAL + RECURRING").assertIsDisplayed()
        composeTestRule.onNodeWithText("CATEGORY SAVINGS").assertIsDisplayed()
        composeTestRule.onNodeWithText("UNALLOCATED SURPLUS").assertIsDisplayed()

        val initialCount = vm.budgetCategories.value.size
        val initialSavingTargets = vm.budgetSummary.value.totalCategorySavingTargets

        composeTestRule.onNodeWithTag("add_budget_category_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budget_category_name_input").performTextReplacement("Transport")
        composeTestRule.onNodeWithTag("budget_limit_input").performTextReplacement("500")
        composeTestRule.onNodeWithTag("budget_spent_input").performTextReplacement("200")
        composeTestRule.onNodeWithTag("budget_saving_target_input").performTextReplacement("150")
        composeTestRule.onNodeWithTag("save_budget_category_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialCount + 1, vm.budgetCategories.value.size)
        assertEquals(initialSavingTargets + 150.0, vm.budgetSummary.value.totalCategorySavingTargets, 0.01)
        val transport = vm.budgetSummary.value.categories.first { it.entry.name == "Transport" }
        assertEquals(300.0, transport.projectedCategorySavings, 0.01)

        composeTestRule.onNodeWithTag("sync_budget_to_fire_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        val expectedLivingSpend = vm.budgetSummary.value.categories
            .filterNot { it.entry.name.equals("Investment SIP", ignoreCase = true) }
            .sumOf { it.effectiveSpent }
        assertEquals(expectedLivingSpend, vm.parameters.value.monthlyExpense, 0.01)
    }

    @Test
    fun `pro upgrade dialog leads with Pro features, omits email, and unlocks pro portfolio analytics`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                val proState = vm.proState.collectAsState().value
                PortfolioTab(viewModel = vm, onSyncedToFire = {})
                if (!proState.isProUnlocked) {
                    ProUpgradeDialog(
                        proState = proState,
                        onPurchaseClick = { vm.setProUnlockedForTest(true) },
                        onRestoreClick = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Upgrade to Aegis Pro").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unlimited Scenarios & Side-by-Side Compare").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("No Ads — Forever").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("purchase_pro_confirm_button").assertIsDisplayed().assert(hasText("Unlock Pro"))
        composeTestRule.onNodeWithText("pawangunjkar@gmail.com", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("restore_pro_purchase_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("purchase_pro_confirm_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pro_portfolio_analytics_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("PRO PORTFOLIO ANALYTICS").assertIsDisplayed()
    }

    @Test
    fun `portfolio tab renders net worth, allows adding asset and liability, and syncs to FIRE`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                PortfolioTab(viewModel = vm, onSyncedToFire = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("TOTAL NET WORTH").assertIsDisplayed()
        composeTestRule.onNodeWithTag("net_worth_value").assertIsDisplayed()
        composeTestRule.onNodeWithText("ASSET CLASS ALLOCATION").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sync_portfolio_to_fire_button").performScrollTo().assertIsDisplayed()

        val initialCount = vm.holdings.value.size
        val initialNetWorth = vm.portfolioSummary.value.netWorth

        // Open Add Asset dialog and add 10 shares @ $200 market price ($2,000)
        composeTestRule.onNodeWithTag("add_holding_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("holding_name_input").performTextReplacement("Nvidia Corp")
        composeTestRule.onNodeWithTag("holding_symbol_input").performTextReplacement("NVDA")
        composeTestRule.onNodeWithTag("holding_quantity_input").performTextReplacement("10")
        composeTestRule.onNodeWithTag("holding_buy_price_input").performTextReplacement("150")
        composeTestRule.onNodeWithTag("holding_market_price_input").performTextReplacement("200")
        composeTestRule.onNodeWithTag("save_holding_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialCount + 1, vm.holdings.value.size)
        assertEquals(initialNetWorth + 2_000.0, vm.portfolioSummary.value.netWorth, 0.01)

        // Open Add Debt dialog and add $5,000 liability
        composeTestRule.onNodeWithTag("add_liability_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("liability_balance_input").performTextReplacement("5000")
        composeTestRule.onNodeWithTag("save_liability_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(5_000.0, vm.portfolioSummary.value.totalLiabilities, 0.01)
        assertEquals(initialNetWorth + 2_000.0 - 5_000.0, vm.portfolioSummary.value.netWorth, 0.01)

        composeTestRule.onNodeWithTag("export_portfolio_csv_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_portfolio_csv_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `roadmap tab displays financial independence score, filters achievements, and unlocks milestones on debt reduction`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fi_score_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fi_score_value").assertIsDisplayed()
        composeTestRule.onNodeWithText("FINANCIAL INDEPENDENCE SCORE").assertIsDisplayed()

        // Filter by Debt Crush achievements
        composeTestRule.onNodeWithTag("fi_filter_debt").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("High-APR Slayer").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("100% Debt-Free").performScrollTo().assertIsDisplayed()

        val initialUnlocked = vm.fiScoreSummary.value.unlockedCount
        // Pay off all debts and verify unlocked count increases and UI updates
        vm.debtAccounts.value.toList().forEach { vm.removeDebtAccount(context, it.id) }
        composeTestRule.waitForIdle()

        val updatedUnlocked = vm.fiScoreSummary.value.unlockedCount
        assertEquals(true, updatedUnlocked > initialUnlocked)
        composeTestRule.onNodeWithText("$updatedUnlocked / ${vm.fiScoreSummary.value.totalAchievements} Unlocked").assertIsDisplayed()

        // Verify Author & Developer Card on RoadmapTab
        composeTestRule.onNodeWithTag("about_author_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Pawan Gunjkar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("pawangunjkar@gmail.com").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_author_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_privacy_policy_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, vm.showPrivacyPolicy.value)
        vm.closePrivacyPolicy()
    }

    @Test
    fun `fire planner dashboard displays daily financial quote card, cycles tips offline, and opens author dialog`() {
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
        composeTestRule.onNodeWithTag("daily_tip_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("DAILY FINANCIAL WISDOM").assertIsDisplayed()

        val firstTipId = vm.dailyTip.value.id
        composeTestRule.onNodeWithTag("daily_tip_next_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, vm.dailyTip.value.id != firstTipId)

        composeTestRule.onNodeWithTag("daily_tip_bookmark_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, vm.bookmarkedTipIds.value.contains(vm.dailyTip.value.id))
        composeTestRule.onNodeWithText("Saved to favorites").assertIsDisplayed()

        composeTestRule.onNodeWithTag("author_footer_badge").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Aegis FIRE • Developer").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pawan Gunjkar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("pawangunjkar@gmail.com").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_privacy_policy_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, vm.showPrivacyPolicy.value)
    }

    @Test
    fun `privacy policy screen accurately discloses device storage, AdMob SDK, Pro purchases, effective date, and ad choices`() {
        var backCalled = false
        var privacyOptionsOpened = false
        composeTestRule.setContent {
            AegisFireTheme {
                PrivacyPolicyScreen(
                    onBack = { backCalled = true },
                    isPrivacyOptionsRequired = true,
                    onOpenPrivacyOptions = { privacyOptionsOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("privacy_policy_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("On-Device Financial Planning & Ad Disclosures").assertIsDisplayed()
        composeTestRule.onNodeWithText("Effective Date:", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("1. Financial Data Stays on Your Device").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("2. Advertising in the Free Version (Google AdMob)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admob_partner_sites_link").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("3. In-App Purchases & Aegis Pro").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("privacy_screen_ad_choices_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, privacyOptionsOpened)

        composeTestRule.onNodeWithText("Author: Pawan Gunjkar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Email: pawangunjkar@gmail.com").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("privacy_contact_email_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("privacy_policy_back_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, backCalled)
    }

    @Test
    fun `budget planner opens SMS import dialog, parses sample alerts, and displays source breakdown`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_budget").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sms_ledger_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_sms_import_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Import Bank & UPI SMS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_load_sample_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("DETECTED TRANSACTIONS (3)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_import_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(3, vm.smsEntries.value.size)
        assertEquals(1_250.0, vm.budgetSummary.value.smsCreditsIncluded, 0.01)
        composeTestRule.onNodeWithText("SOURCE BREAKDOWN (2)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `india calculators render Step-Up SIP, PPF editable rate, EPF, and Tax rules badge with disclaimer`() {
        val vm = FireViewModel()
        composeTestRule.setContent {
            AegisFireTheme {
                CalculatorsTab(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("calc_mode_step_up_sip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("STEP-UP MATURITY").assertIsDisplayed()

        composeTestRule.onNodeWithTag("calc_mode_ppf").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PPF MATURITY (EEE)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ppf_rate_input").performScrollTo().performTextReplacement("7.50")
        composeTestRule.waitForIdle()
        assertEquals(0.075, vm.ppfParams.value.annualInterestRate, 0.0005)

        composeTestRule.onNodeWithText("SAVINGS & INVESTMENT SUITE").performScrollTo()
        composeTestRule.onNodeWithTag("calc_mode_epf").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("epf_rate_input").performScrollTo().performTextReplacement("8.50")
        composeTestRule.waitForIdle()
        assertEquals(0.085, vm.epfParams.value.epfInterestRate, 0.0005)

        composeTestRule.onNodeWithText("SAVINGS & INVESTMENT SUITE").performScrollTo()
        composeTestRule.onNodeWithTag("calc_mode_tax").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tax_year_rules_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tax_regime_in_new").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Rules: Tax Year 2026-27").assertIsDisplayed()
        composeTestRule.onNodeWithTag("old_vs_new_comparison_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tax_disclaimer_footer").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `fire planner renders disclaimer footer and one-time disclaimer dialog dismisses`() {
        val vm = FireViewModel()
        var dismissed = false
        composeTestRule.setContent {
            AegisFireTheme {
                FirePlannerTab(
                    viewModel = vm,
                    isAdLoading = false,
                    onRunMonteCarlo = {},
                    onExportPdf = {}
                )
                com.example.ui.components.FinancialDisclaimerDialog(onDismiss = { dismissed = true })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dismiss_disclaimer_dialog_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, dismissed)
        composeTestRule.onNodeWithTag("fire_disclaimer_footer").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `change currency dialog supports keep numbers and validated conversion rate`() {
        val vm = FireViewModel()
        val initialIndian = vm.isIndianCurrency.value
        val initialSavings = vm.parameters.value.currentSavings

        composeTestRule.setContent {
            AegisFireTheme {
                HomeScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Clicking currency toggle opens Change currency dialog
        composeTestRule.onNodeWithTag("currency_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Change currency").assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep my numbers, change only the currency sign").assertIsDisplayed()
        composeTestRule.onNodeWithText("Convert my numbers").assertIsDisplayed()

        // Default selection is "Keep my numbers, change only the currency sign"
        composeTestRule.onNodeWithTag("currency_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(!initialIndian, vm.isIndianCurrency.value)
        assertEquals(initialSavings, vm.parameters.value.currentSavings, 0.01)

        // Open again, pick Convert my numbers with invalid rate -> Apply disabled until valid 1..1000
        composeTestRule.onNodeWithTag("currency_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("currency_option_convert").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("currency_confirm_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("currency_exchange_rate_input").performTextReplacement("85.5")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("currency_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(initialIndian, vm.isIndianCurrency.value)
        val expectedConverted = if (initialIndian) initialSavings * 85.5 else initialSavings / 85.5
        assertEquals(expectedConverted, vm.parameters.value.currentSavings, 0.01)
    }

    @Test
    fun `fire planner shows Earliest FIRE age or Not before 100 and comparison dialog handles null age`() {
        val vm = FireViewModel()
        vm.updateParameters(
            FireParameters(
                currentAge = 30,
                targetAge = 50,
                currentSavings = 100_000.0,
                monthlySip = 2_000.0,
                stepUpRate = 0.05,
                expectedReturn = 0.08,
                inflationRate = 0.03,
                taxRate = 0.15,
                monthlyExpense = 4_000.0,
                safeWithdrawalRate = 0.04
            )
        )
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
        composeTestRule.onNodeWithText("Earliest FIRE age:", substring = true).assertIsDisplayed()

        // Unreachable scenario -> Not before 100
        vm.updateParameters(
            FireParameters(
                currentAge = 95,
                targetAge = 98,
                currentSavings = 100.0,
                monthlySip = 0.0,
                stepUpRate = 0.0,
                expectedReturn = 0.02,
                inflationRate = 0.06,
                taxRate = 0.15,
                monthlyExpense = 10_000.0,
                safeWithdrawalRate = 0.04
            )
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Not before 100").assertIsDisplayed()
    }

    @Test
    fun `scenario comparison dialog renders reachable fire age and Not before 100 for null`() {
        val items = listOf(
            SavedScenarioComparisonItem(
                name = "Fast Track",
                params = FireParameters(),
                targetFireNumber = 1_500_000.0,
                netProjected = 2_000_000.0,
                fireAge = 46,
                savingsRatePercent = 40.0,
                monteCarloSuccessPercent = 92.5
            ),
            SavedScenarioComparisonItem(
                name = "Unreachable",
                params = FireParameters(),
                targetFireNumber = 5_000_000.0,
                netProjected = 100_000.0,
                fireAge = null,
                savingsRatePercent = 5.0,
                monteCarloSuccessPercent = 12.0
            )
        )
        composeTestRule.setContent {
            AegisFireTheme {
                ScenarioComparisonDialog(
                    items = items,
                    isLoading = false,
                    formatShort = { "$${it.toInt()}" },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("46 yrs").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not before 100").assertIsDisplayed()
    }

    @Test
    fun `privacy policy discloses discarding SMS body and optional Google account encrypted backup`() {
        composeTestRule.setContent {
            AegisFireTheme {
                PrivacyPolicyScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("does not keep the SMS message text after import", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("encrypted copy of your app data in your own Google account", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
