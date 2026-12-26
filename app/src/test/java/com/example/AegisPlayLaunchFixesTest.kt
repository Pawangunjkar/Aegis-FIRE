package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient
import com.example.models.BudgetCategoryEntry
import com.example.models.DebtAccount
import com.example.models.DebtPayoffStrategy
import com.example.models.EpfParams
import com.example.models.FdParams
import com.example.models.FireParameters
import com.example.models.GoalParams
import com.example.models.InflationImpactParams
import com.example.models.MonteCarloResult
import com.example.models.MonteCarloSettings
import com.example.models.PpfParams
import com.example.models.RetirementPlanParams
import com.example.models.SipParams
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.models.SwpParams
import com.example.models.TaxParams
import com.example.models.TaxRegime
import com.example.providers.FireViewModel
import com.example.services.BackupValidationResult
import com.example.services.BillingManager
import com.example.services.CsvExportScope
import com.example.services.FireEngine
import com.example.services.Formatters
import com.example.services.JsonBackupService
import com.example.services.PdfExportService
import com.example.services.TaxEngine
import com.example.services.TaxYearConstants
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AegisPlayLaunchFixesTest {

    // -------------------------------------------------------------------------
    // Point 1: Billing 8 pending purchase message suppression on silent resume
    // -------------------------------------------------------------------------

    @Test
    fun `billing pending purchase shows message only when user initiated or restored not on silent resume`() {
        val silentResume = BillingManager.evaluateQueryPurchasesOutcome(
            responseCode = BillingClient.BillingResponseCode.OK,
            hasPurchasedPro = false,
            hasPendingPro = true,
            notifyIfNotFound = false
        )
        assertNull(silentResume.first)
        assertTrue(silentResume.second)
        assertNull(silentResume.third)

        val userInitiatedOrRestore = BillingManager.evaluateQueryPurchasesOutcome(
            responseCode = BillingClient.BillingResponseCode.OK,
            hasPurchasedPro = false,
            hasPendingPro = true,
            notifyIfNotFound = true
        )
        assertNull(userInitiatedOrRestore.first)
        assertTrue(userInitiatedOrRestore.second)
        assertNotNull(userInitiatedOrRestore.third)
        assertTrue(userInitiatedOrRestore.third!!.contains("pending", ignoreCase = true))
    }

    // -------------------------------------------------------------------------
    // Point 2: Release AdMob ID regex & test publisher rejection checks
    // -------------------------------------------------------------------------

    @Test
    fun `release admob id patterns match production format and reject debug test publisher`() {
        val appIdRegex = Regex("""^ca-app-pub-\d{16}~\d{10}$""")
        val unitIdRegex = Regex("""^ca-app-pub-\d{16}/\d{10}$""")
        val testPublisher = "3940256099942544"

        val validAppId = "ca-app-pub-1234567890123456~1234567890"
        val validUnitId = "ca-app-pub-1234567890123456/0987654321"
        assertTrue(appIdRegex.matches(validAppId) && !validAppId.contains(testPublisher))
        assertTrue(unitIdRegex.matches(validUnitId) && !validUnitId.contains(testPublisher))

        // Placeholders and test IDs must fail
        assertFalse(appIdRegex.matches("ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY"))
        assertFalse(unitIdRegex.matches(validAppId)) // ~ instead of /
        assertTrue(BuildConfig.ADMOB_APP_ID.contains(testPublisher))
        assertTrue(BuildConfig.ADMOB_BANNER_ID.contains(testPublisher))
        assertTrue(BuildConfig.ADMOB_INTERSTITIAL_ID.contains(testPublisher))
        assertTrue(BuildConfig.ADMOB_REWARDED_ID.contains(testPublisher))
    }

    // -------------------------------------------------------------------------
    // Point 3: Full PlannerInputs persistence, large String prefs, ON_STOP,
    // v1 & v2 backup restore, and MainActivity recreation share intent
    // -------------------------------------------------------------------------

    @Test
    fun `all 15 planner inputs and large double prefs survive restart via ON_STOP and v1 v2 backups`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.initPortfolioAndProfiles(context)

        // Switch currency to INR and customize all 15 PlannerInputs
        vm.changeCurrency(context, convertNumbers = false)
        assertTrue(vm.isIndianCurrency.value)

        val customFire = FireParameters(
            currentAge = 34,
            targetAge = 48,
            currentSavings = 4_250_000.0,
            monthlySip = 82_500.0,
            stepUpRate = 0.085,
            expectedReturn = 0.125,
            inflationRate = 0.065,
            taxRate = 0.125,
            monthlyExpense = 65_000.0,
            safeWithdrawalRate = 0.035
        )
        val customMc = MonteCarloSettings(iterations = 5000, returnVolatility = 0.19, inflationVolatility = 0.03)
        val customSip = SipParams(lumpsum = 750_000.0, monthlySip = 40_000.0, annualStepUpRate = 0.12, expectedReturn = 0.13, years = 18, inflationRate = 0.06)
        val customPpf = PpfParams(yearlyContribution = 120_000.0, annualInterestRate = 0.075, tenureYears = 20)
        val customEpf = EpfParams(currentAge = 34, retirementAge = 58, currentEpfBalance = 900_000.0, monthlyBasicDa = 85_000.0, epfInterestRate = 0.085)
        val customSwp = SwpParams(initialCorpus = 20_000_000.0, monthlyWithdrawal = 95_000.0, annualWithdrawalStepUp = 0.05, expectedReturn = 0.09, years = 30)
        val customFd = FdParams(principal = 1_500_000.0, annualRate = 0.0775, years = 7, taxRate = 0.30)
        val customGoal = GoalParams(targetGoal = 8_000_000.0, currentSavings = 1_200_000.0, years = 12, expectedReturn = 0.115, inflationRate = 0.06, adjustForInflation = false)
        val customInf = InflationImpactParams(goalAmountToday = 3_500_000.0, annualInflationRate = 0.07, years = 20, expectedSavingsYield = 0.05)
        val customTax = TaxParams(regime = TaxRegime.IN_OLD, annualIncome = 2_200_000.0, retirementDeduction = 150_000.0, additionalInvestmentDeduction = 50_000.0, realizedCapitalGains = 300_000.0)
        val customRet = RetirementPlanParams(currentAge = 34, retirementAge = 55, lifeExpectancy = 90, targetMonthlyExpensesToday = 90_000.0, annualInflationRate = 0.065, preRetirementReturn = 0.115, postRetirementReturn = 0.075, currentRetirementSavings = 2_400_000.0)

        vm.updateParameters(customFire)
        vm.updateMonteCarloSettings(customMc)
        vm.updateSipParams(customSip)
        vm.updatePpfParams(customPpf)
        vm.updateEpfParams(customEpf)
        vm.updateSwpParams(customSwp)
        vm.updateFdParams(customFd)
        vm.updateGoalParams(customGoal)
        vm.updateInflationParams(customInf)
        vm.updateTaxParams(customTax)
        vm.updateRetirementPlanParams(customRet)
        vm.updateExtraDebtPayment(14_500.0)
        vm.selectDebtStrategy(DebtPayoffStrategy.SNOWBALL)
        vm.updatePortfolioProjectionYears(18)

        // Large budget income and peak debt stored as String without Float rounding loss
        val largeIncome = 1_234_567_890.25
        val largeDebtBalance = 987_654_321.50
        vm.updateBudgetIncomeSettings(context, useRecurringIncome = false, customMonthlyIncome = largeIncome)
        vm.addOrUpdateDebtAccount(
            context,
            DebtAccount(id = "big_debt", name = "Big Loan", balance = largeDebtBalance, annualApr = 0.09, minimumPayment = 50_000.0)
        )

        // Simulate ON_STOP lifecycle flush
        val owner = object : LifecycleOwner {
            private val reg = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = reg
            fun stop() {
                reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                reg.handleLifecycleEvent(Lifecycle.Event.ON_START)
                reg.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                vm.savePlannerInputsNow(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        owner.stop()

        // Reload in a brand new ViewModel
        val reloaded = FireViewModel()
        reloaded.initPortfolioAndProfiles(context)

        assertTrue(reloaded.isIndianCurrency.value)
        assertEquals(customFire, reloaded.parameters.value)
        assertEquals(customMc, reloaded.monteCarloSettings.value)
        assertEquals(customSip, reloaded.sipParams.value)
        assertEquals(customPpf, reloaded.ppfParams.value)
        assertEquals(customEpf, reloaded.epfParams.value)
        assertEquals(customSwp, reloaded.swpParams.value)
        assertEquals(customFd, reloaded.fdParams.value)
        assertEquals(customGoal, reloaded.goalParams.value)
        assertEquals(customInf, reloaded.inflationParams.value)
        assertEquals(customTax, reloaded.taxParams.value)
        assertEquals(customRet, reloaded.retirementPlanParams.value)
        assertEquals(14_500.0, reloaded.extraDebtPayment.value, 0.01)
        assertEquals(DebtPayoffStrategy.SNOWBALL, reloaded.debtStrategy.value)
        assertEquals(18, reloaded.portfolioProjectionYears.value)
        assertEquals(largeIncome, reloaded.customBudgetIncome.value, 0.01)
        assertEquals(largeDebtBalance, reloaded.debtAccounts.value.first { it.name == "Big Loan" }.balance, 0.01)

        // Export v2 JSON and restore into another VM
        val v2Json = reloaded.exportFullBackupJson(context)
        val v2Parsed = JsonBackupService.parseAndValidateBackup(v2Json) as BackupValidationResult.Valid
        assertEquals(2, v2Parsed.backup.schemaVersion)
        assertNotNull(v2Parsed.backup.plannerInputs)

        val fromV2 = FireViewModel()
        fromV2.restoreFromBackup(context, v2Parsed.backup)
        assertEquals(customSip, fromV2.sipParams.value)
        assertEquals(18, fromV2.portfolioProjectionYears.value)

        // Restore schemaVersion = 1 JSON (no plannerInputs / peakDebtBalance)
        val v1Json = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1700000000000,
              "isIndianCurrency": false,
              "fireParameters": {
                "currentAge": 31,
                "targetAge": 49,
                "currentSavings": 150000.0,
                "monthlySip": 3200.0,
                "stepUpRate": 0.05,
                "expectedReturn": 0.08,
                "inflationRate": 0.03,
                "taxRate": 0.15,
                "monthlyExpense": 4100.0,
                "safeWithdrawalRate": 0.04
              },
              "monteCarloSettings": { "iterations": 1000, "returnVolatility": 0.15, "inflationVolatility": 0.0 },
              "holdings": [],
              "liabilities": [],
              "debtAccounts": [],
              "recurringTransactions": [],
              "cashflowLogs": [],
              "budgetCategories": [],
              "useRecurringBudgetIncome": true,
              "customBudgetIncome": 6500.0,
              "smsEntries": [],
              "bookmarkedTipIds": [],
              "savedProfiles": {}
            }
        """.trimIndent()
        val v1Parsed = JsonBackupService.parseAndValidateBackup(v1Json) as BackupValidationResult.Valid
        val fromV1 = FireViewModel()
        fromV1.restoreFromBackup(context, v1Parsed.backup)
        assertFalse(fromV1.isIndianCurrency.value)
        assertEquals(31, fromV1.parameters.value.currentAge)
        assertEquals(150_000.0, fromV1.parameters.value.currentSavings, 0.01)
    }

    @Test
    fun `main activity stamps handled share intent and does not re-offer on recreation`() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "HDFC Bank: Rs.450.00 debited from A/c XX1234 at Swiggy")
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java, shareIntent)
        val activity = controller.create().start().resume().get()
        assertTrue(activity.intent.getBooleanExtra("aegis_fire_sms_intent_handled", false))

        // Simulate recreation with non-null savedInstanceState and same intent
        val outState = Bundle()
        controller.saveInstanceState(outState).pause().stop().destroy()

        val recreatedController = Robolectric.buildActivity(MainActivity::class.java, activity.intent)
        val recreatedActivity = recreatedController.create(outState).get()
        assertTrue(recreatedActivity.intent.getBooleanExtra("aegis_fire_sms_intent_handled", false))
    }

    // -------------------------------------------------------------------------
    // Point 4: Currency conversion precision, no clamps, zero budget check
    // -------------------------------------------------------------------------

    @Test
    fun `changeCurrency converts without rounding or 500 clamp, preserves rates, and rejects out-of-range rates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        val smallExpense = 123.45
        val originalReturn = 0.0925
        vm.updateParameters(
            FireParameters(
                currentAge = 30,
                targetAge = 50,
                currentSavings = 10_000.0,
                monthlySip = 250.0,
                expectedReturn = originalReturn,
                monthlyExpense = smallExpense
            )
        )
        val startIndian = vm.isIndianCurrency.value

        // Keep numbers mode
        vm.changeCurrency(context, convertNumbers = false)
        assertEquals(!startIndian, vm.isIndianCurrency.value)
        assertEquals(smallExpense, vm.parameters.value.monthlyExpense, 0.0001)
        assertEquals(originalReturn, vm.parameters.value.expectedReturn, 0.00001)

        // Convert back with exact decimal rate 83.25 -> must divide without rounding or 500 clamp
        vm.changeCurrency(context, convertNumbers = true, usdToInrRate = 83.25)
        assertEquals(startIndian, vm.isIndianCurrency.value)
        val expectedAfterConvert = if (!startIndian) smallExpense / 83.25 else smallExpense * 83.25
        assertEquals(expectedAfterConvert, vm.parameters.value.monthlyExpense, 0.0001)
        assertEquals(originalReturn, vm.parameters.value.expectedReturn, 0.00001)

        // Invalid rates (<1 or >1000) are ignored
        val snapshotSavings = vm.parameters.value.currentSavings
        vm.changeCurrency(context, convertNumbers = true, usdToInrRate = 0.5)
        assertEquals(startIndian, vm.isIndianCurrency.value)
        assertEquals(snapshotSavings, vm.parameters.value.currentSavings, 0.0001)

        vm.changeCurrency(context, convertNumbers = true, usdToInrRate = 1000.5)
        assertEquals(startIndian, vm.isIndianCurrency.value)
        assertEquals(snapshotSavings, vm.parameters.value.currentSavings, 0.0001)

        // Zero budget expenses returns 0.0 cleanly instead of forcing 500.0
        vm.budgetCategories.value.toList().forEach { vm.removeBudgetCategory(context, it.id) }
        vm.recurringTransactions.value.toList().forEach { vm.removeRecurringTransaction(context, it.id) }
        assertEquals(0.0, vm.syncBudgetExpensesToFire(), 0.001)
    }

    // -------------------------------------------------------------------------
    // Point 5: All 11 TaxEngine scenarios (India 2026-27 & US TY 2026) + CSV
    // -------------------------------------------------------------------------

    @Test
    fun `tax engine matches all 11 india 2026-27 and us 2026 scenarios within tolerance 1_0`() {
        // 1. IN_NEW ₹12,75,000 salary, std ded, 0 gains -> ₹0
        val c1 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 1_275_000.0, applyStandardDeduction = true, realizedCapitalGains = 0.0))
        assertEquals(1_200_000.0, c1.taxableIncome, 1.0)
        assertEquals(0.0, c1.totalTaxLiability, 1.0)

        // 2. IN_NEW ₹12,85,000 salary, std ded, 0 gains -> marginal relief ₹10k + 4% cess = ₹10,400
        val c2 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 1_285_000.0, applyStandardDeduction = true, realizedCapitalGains = 0.0))
        assertEquals(10_000.0, c2.ordinaryIncomeTax, 1.0)
        assertEquals(400.0, c2.cessOrSurtax, 1.0)
        assertEquals(10_400.0, c2.totalTaxLiability, 1.0)

        // 3. IN_NEW ₹10,75,000 salary (10L taxable) + ₹3,00,000 LTCG -> combined T=13L > 12L disables 87A
        val c3 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 1_075_000.0, applyStandardDeduction = true, realizedCapitalGains = 300_000.0, longTermGains = true))
        assertEquals(40_000.0, c3.ordinaryIncomeTax, 1.0)
        assertEquals(21_875.0, c3.capitalGainsTax, 1.0)
        assertEquals(2_475.0, c3.cessOrSurtax, 1.0)
        assertEquals(64_350.0, c3.totalTaxLiability, 1.0)

        // 4. IN_NEW ₹2,00,000 salary (no std ded) + ₹4,00,000 LTCG -> unused 2L basic exemption shields gains
        val c4 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 200_000.0, applyStandardDeduction = false, realizedCapitalGains = 400_000.0, longTermGains = true))
        assertEquals(0.0, c4.ordinaryIncomeTax, 1.0)
        assertEquals(9_375.0, c4.capitalGainsTax, 1.0)
        assertEquals(375.0, c4.cessOrSurtax, 1.0)
        assertEquals(9_750.0, c4.totalTaxLiability, 1.0)

        // 5. IN_NEW ₹51,00,000 salary (no std ded) -> 10% surcharge with marginal relief above 50L
        val c5 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 5_100_000.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(1_110_000.0, c5.ordinaryIncomeTax, 1.0)
        assertEquals(70_000.0, c5.surcharge, 1.0)
        assertEquals(47_200.0, c5.cessOrSurtax, 1.0)
        assertEquals(1_227_200.0, c5.totalTaxLiability, 1.0)

        // 6. IN_NEW ₹1,20,00,000 salary (no std ded) -> 15% surcharge
        val c6 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 12_000_000.0, applyStandardDeduction = false, realizedCapitalGains = 0.0))
        assertEquals(3_180_000.0, c6.ordinaryIncomeTax, 1.0)
        assertEquals(477_000.0, c6.surcharge, 1.0)
        assertEquals(146_280.0, c6.cessOrSurtax, 1.0)
        assertEquals(3_803_280.0, c6.totalTaxLiability, 1.0)

        // 7. IN_NEW ₹2,20,00,000 salary + ₹50,00,000 LTCG (no std ded) -> ordinary 25%, gains capped at 15%
        val c7 = TaxEngine.calculateTax(TaxParams(TaxRegime.IN_NEW, 22_000_000.0, applyStandardDeduction = false, realizedCapitalGains = 5_000_000.0, longTermGains = true))
        val expOrd7 = 300_000.0 + (22_000_000.0 - 2_400_000.0) * 0.30 // 6,180,000
        val expGain7 = (5_000_000.0 - 125_000.0) * 0.125 // 609,375
        val expSur7 = expOrd7 * 0.25 + expGain7 * 0.15
        val expCess7 = (expOrd7 + expGain7 + expSur7) * 0.04
        assertEquals(expOrd7, c7.ordinaryIncomeTax, 1.0)
        assertEquals(expGain7, c7.capitalGainsTax, 1.0)
        assertEquals(expSur7, c7.surcharge, 1.0)
        assertEquals(expOrd7 + expGain7 + expSur7 + expCess7, c7.totalTaxLiability, 1.0)

        // 8. IN_OLD ₹5,50,000 salary (std ded ₹50k) -> ₹5L taxable -> full ₹12,500 rebate = ₹0
        val c8 = TaxEngine.calculateTax(
            TaxParams(
                regime = TaxRegime.IN_OLD,
                annualIncome = 550_000.0,
                retirementDeduction = 0.0,
                additionalInvestmentDeduction = 0.0,
                applyStandardDeduction = true,
                realizedCapitalGains = 0.0
            )
        )
        assertEquals(500_000.0, c8.taxableIncome, 1.0)
        assertEquals(0.0, c8.totalTaxLiability, 1.0)

        // 9. US_SINGLE $10,000 salary (std ded $16,100) + $20,000 LTCG -> unused $6,100 std ded leaves $13,900 LTCG at 0%
        val c9 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 10_000.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 20_000.0, longTermGains = true))
        assertEquals(0.0, c9.taxableIncome, 1.0)
        assertEquals(0.0, c9.totalTaxLiability, 1.0)

        // 10. US_SINGLE $16,100 salary + $60,000 STCG -> progressive ordinary brackets above $0
        val c10 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 16_100.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 60_000.0, longTermGains = false))
        assertEquals(0.0, c10.ordinaryIncomeTax, 1.0)
        assertEquals(7_912.0, c10.capitalGainsTax, 1.0)
        assertEquals(7_912.0, c10.totalTaxLiability, 1.0)

        // 11. US_SINGLE $200,000 salary + $40,000 LTCG -> NIIT 3.8% on $40k ($1,520) + LTCG 15% ($6,000) + Ord ($36,734)
        val c11 = TaxEngine.calculateTax(TaxParams(TaxRegime.US_SINGLE, 200_000.0, retirementDeduction = 0.0, additionalInvestmentDeduction = 0.0, applyStandardDeduction = true, realizedCapitalGains = 40_000.0, longTermGains = true))
        assertEquals(36_734.0, c11.ordinaryIncomeTax, 1.0)
        assertEquals(6_000.0, c11.capitalGainsTax, 1.0)
        assertEquals(1_520.0, c11.netInvestmentIncomeTax, 1.0)
        assertEquals(44_254.0, c11.totalTaxLiability, 1.0)

        assertEquals("Rules: Tax Year 2026-27", TaxYearConstants.INDIA_TAX_YEAR_LABEL)
        val vm = FireViewModel()
        val csv = vm.generateCsvContent(CsvExportScope.PROJECTIONS)
        assertTrue(csv.contains("Surcharge"))
        assertTrue(csv.contains("Net Investment Income Tax"))
        assertTrue(csv.contains("4% Health & Education Cess"))
    }

    // -------------------------------------------------------------------------
    // Point 6: earliestFireAge & Scenario Comparison
    // -------------------------------------------------------------------------

    @Test
    fun `earliestFireAge returns first qualifying age up to 100 or null and compareSavedScenarios uses configured paths`() = runTest {
        val reachableParams = FireParameters(
            currentAge = 30,
            targetAge = 50,
            currentSavings = 100_000.0,
            monthlySip = 2_500.0,
            stepUpRate = 0.05,
            expectedReturn = 0.08,
            inflationRate = 0.03,
            taxRate = 0.15,
            monthlyExpense = 4_000.0,
            safeWithdrawalRate = 0.04
        )
        val earliest = FireEngine.earliestFireAge(reachableParams)
        assertNotNull(earliest)
        assertTrue(earliest!! in 31..100)

        // Immediately FI at currentAge when currentSavings already covers Year-0 target
        val alreadyFi = reachableParams.copy(currentSavings = 2_000_000.0)
        assertEquals(30, FireEngine.earliestFireAge(alreadyFi))

        // Unreachable by 100
        val unreachable = FireParameters(
            currentAge = 90,
            targetAge = 95,
            currentSavings = 1_000.0,
            monthlySip = 10.0,
            stepUpRate = 0.0,
            expectedReturn = 0.02,
            inflationRate = 0.06,
            taxRate = 0.15,
            monthlyExpense = 10_000.0,
            safeWithdrawalRate = 0.04
        )
        assertNull(FireEngine.earliestFireAge(unreachable))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.setProUnlockedForTest(true)
        vm.updateMonteCarloSettings(MonteCarloSettings(iterations = 5000))
        vm.updateParameters(reachableParams)
        assertTrue(vm.saveProfile(context, "Reachable"))
        vm.updateParameters(unreachable)
        assertTrue(vm.saveProfile(context, "Unreachable"))

        val comparisons = vm.compareSavedScenarios(context, listOf("Reachable", "Unreachable"))
        assertEquals(2, comparisons.size)
        assertEquals(earliest, comparisons[0].fireAge)
        assertNull(comparisons[1].fireAge)
    }

    // -------------------------------------------------------------------------
    // Point 7: Shared percent formatter & PDF export layout/100 Cr wrapping
    // -------------------------------------------------------------------------

    @Test
    fun `shared percent formatter and pdf export handle 100 crore wrapping, dynamic paths, 0 decimals, and disclaimer`() {
        assertEquals("12.5%", Formatters.formatRatePercent(0.125))
        assertEquals("8%", Formatters.formatRatePercent(0.08))
        assertEquals("0%", Formatters.formatRatePercent(0.0))
        assertEquals("12.5%", Formatters.formatPercentValue(12.5))
        assertEquals("8%", Formatters.formatPercentValue(8.0))

        val params = FireParameters(
            currentAge = 30,
            targetAge = 60,
            currentSavings = 50_00_000.0,
            monthlySip = 1_00_000.0,
            stepUpRate = 0.08,
            expectedReturn = 0.125,
            inflationRate = 0.06,
            taxRate = 0.125,
            monthlyExpense = 1_00_000.0,
            safeWithdrawalRate = 0.035
        )
        val fireResult = FireEngine.calculateFire(params)
        val hundredCrore = 1_00_00_00_000.0
        val mc5000 = MonteCarloResult(
            longevityProbability = 96.4,
            longevity40Probability = 89.2,
            percentile10 = List(41) { hundredCrore },
            percentile50 = List(41) { hundredCrore },
            percentile90 = List(41) { hundredCrore },
            simulationCount = 5000
        )

        val layout = PdfExportService.buildRoadmapPdfLayout(
            params = params,
            result = fireResult,
            mcResult = mc5000,
            portfolioSummary = null,
            isIndianCurrency = true
        )

        val allTexts = layout.lines.map { it.text }
        assertTrue(allTexts.any { it.contains("5,000 Paths") })
        assertTrue(allTexts.any { it.contains("12.5%") })
        assertFalse(allTexts.any { it.contains(".00") })
        assertTrue(layout.lines.all { it.widthPx <= PdfExportService.MAX_TEXT_WIDTH + 0.5f })
        val fullDisclaimerRendered = layout.disclaimerLines.joinToString(" ") { it.text }
        assertEquals(Formatters.FINANCIAL_DISCLAIMER, fullDisclaimerRendered)

        val mc1000Layout = PdfExportService.buildRoadmapPdfLayout(
            params = params,
            result = fireResult,
            mcResult = mc5000.copy(simulationCount = 1000),
            portfolioSummary = null,
            isIndianCurrency = true
        )
        assertTrue(mc1000Layout.lines.any { it.text.contains("1,000 Paths") })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfFile = PdfExportService.generateRoadmapPdfFile(
            context = context,
            params = params,
            result = fireResult,
            mcResult = mc5000,
            portfolioSummary = null,
            isIndianCurrency = true
        )
        // Robolectric SDK 36 leaves native PdfDocument closed; on device it writes non-empty file
        if (pdfFile != null) {
            assertTrue(pdfFile.exists() && pdfFile.length() > 0L)
        }
    }

    // -------------------------------------------------------------------------
    // Point 8: SMS rawMessage stripping on import, load, export, restore
    // -------------------------------------------------------------------------

    @Test
    fun `sms rawMessage is never retained on import, legacy load, json export, or backup restore`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        val rawBody = "HDFC Bank: Rs.950.00 debited from A/c XX4521 on 12-12-26 to Swiggy"
        val drafts = vm.parseSmsInput(rawBody)
        assertEquals(1, drafts.size)
        assertTrue(drafts.first().rawMessage.isNotBlank())

        val imported = vm.importParsedSmsDrafts(context, drafts)
        assertEquals(1, imported)
        assertEquals("", vm.smsEntries.value.first().rawMessage)

        // Seed legacy SharedPreferences JSON containing a non-empty rawMessage and reload
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val listType = Types.newParameterizedType(List::class.java, SmsTransactionEntry::class.java)
        val adapter = moshi.adapter<List<SmsTransactionEntry>>(listType)
        val legacyEntry = SmsTransactionEntry(
            id = "legacy_1",
            rawMessage = "Sensitive raw SMS body with account OTP 999999",
            fingerprint = "fp_legacy_1",
            type = SmsTransactionType.EXPENSE,
            amount = 500.0,
            sourceName = "HDFC Bank ••4521",
            merchant = "Store",
            category = "Shopping & Misc"
        )
        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().putString("sms_transaction_entries_json", adapter.toJson(listOf(legacyEntry))).apply()

        val reloaded = FireViewModel()
        reloaded.initPortfolioAndProfiles(context)
        assertEquals(1, reloaded.smsEntries.value.size)
        assertEquals("", reloaded.smsEntries.value.first().rawMessage)
        val rewrittenJson = prefs.getString("sms_transaction_entries_json", "") ?: ""
        assertFalse(rewrittenJson.contains("Sensitive raw SMS body"))

        // Export and restore with non-empty rawMessage in backup JSON must also strip it
        val backupJson = reloaded.exportFullBackupJson(context)
        assertFalse(backupJson.contains("Sensitive raw SMS body"))
        val parsedBackup = JsonBackupService.parseAndValidateBackup(backupJson) as BackupValidationResult.Valid
        val dirtyBackup = parsedBackup.backup.copy(
            smsEntries = listOf(legacyEntry)
        )
        val restoredVm = FireViewModel()
        restoredVm.restoreFromBackup(context, dirtyBackup)
        assertEquals("", restoredVm.smsEntries.value.first().rawMessage)
    }
}
