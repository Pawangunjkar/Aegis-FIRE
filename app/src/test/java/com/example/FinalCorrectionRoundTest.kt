package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.models.AegisFullBackup
import com.example.models.AssetHolding
import com.example.models.AssetType
import com.example.models.BudgetCategoryEntry
import com.example.models.FireParameters
import com.example.models.MonteCarloSettings
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.providers.FireViewModel
import com.example.services.InvestmentEngine
import com.example.services.RecurringTransactionEngine
import com.example.services.SmsTransactionParser
import com.example.ui.components.FiScoreGamificationSection
import com.example.ui.components.SliderInput
import com.example.ui.screens.PortfolioTab
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SmsImportDialog
import com.example.ui.theme.AegisFireTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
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
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinalCorrectionRoundTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val smsAdapter = moshi.adapter<List<SmsTransactionEntry>>(
        Types.newParameterizedType(List::class.java, SmsTransactionEntry::class.java)
    )

    // =========================================================================
    // POINT 1 — Sentence-by-sentence payment detection & safety footers
    // =========================================================================

    @Test
    fun `point 1 - real completed payments with safety footers and side notes are not rejected`() {
        val messagesWithSideNotes = listOf(
            "Rs. 1,250.00 debited from HDFC Bank A/c XX4521 at Swiggy on 12-Jul. Never share OTP/PIN with anyone.",
            "INR 3,400 spent on ICICI Credit Card XX8812 at Amazon. Not you? Call 1800-123-4567 to get your card blocked.",
            "Your EMI of Rs. 12,500 towards HDFC Home Loan has been debited from A/c XX4521. Next EMI is due on 05-Aug.",
            "Paid $48.20 at Whole Foods using Chase Card XX1234. Total due Rs 0. Congratulations! You earned 12 points.",
            "Rs. 600.00 credited to SBI A/c XX9988 from Refund Desk. We never ask for your passcode or verification code."
        )

        messagesWithSideNotes.forEach { sms ->
            val parsed = SmsTransactionParser.parseSingleMessage(sms)
            assertNotNull("Expected parsed draft for: $sms", parsed)
            assertFalse("Real payment wrongly marked Not a payment: $sms -> ${parsed!!.merchant}", parsed.isNotPayment)
            assertTrue("Expected positive amount for: $sms", parsed.amount > 0.0)
        }

        // Abbreviations & decimals must not split prematurely
        val abbrevSms = "Rs. 799.50 debited from A/c No. XX4521 Ref. No. 987654 Trxn. at Star Bazaar. Avl. Bal Rs. 24,100.25. Never share OTP/PIN."
        val parsedAbbrev = SmsTransactionParser.parseSingleMessage(abbrevSms)!!
        assertFalse(parsedAbbrev.isNotPayment)
        assertEquals(799.50, parsedAbbrev.amount, 0.01)
        assertEquals("Star Bazaar", parsedAbbrev.merchant)
    }

    @Test
    fun `point 1 - cross-sentence failed transaction still marks Declined Failed Attempt while non-payments reject`() {
        val crossSentenceFail = SmsTransactionParser.parseSingleMessage(
            "Rs. 2,100.00 debited from HDFC Bank A/c XX4521 at Flipkart. This transaction failed and will not be processed."
        )!!
        assertTrue(crossSentenceFail.isNotPayment)
        assertEquals("Declined / Failed Attempt", crossSentenceFail.merchant)

        val pureDecline = SmsTransactionParser.parseSingleMessage(
            "Chase Alert: Purchase of $85.00 at Best Buy has been declined."
        )!!
        assertTrue(pureDecline.isNotPayment)
        assertEquals("Declined / Failed Attempt", pureDecline.merchant)

        val pureOtp = SmsTransactionParser.parseSingleMessage(
            "Your OTP is 491203 for Rs. 3,000 transaction at Flipkart. Never share OTP/PIN."
        )!!
        assertTrue(pureOtp.isNotPayment)
    }

    // =========================================================================
    // POINT 2 — Currency-less amount after debited/credited by/for/with
    // =========================================================================

    @Test
    fun `point 2 - SBI currency-less debited by and credited by amounts parse without capturing account or ref digits`() {
        val sbiDebit = SmsTransactionParser.parseSingleMessage(
            "Dear SBI User, your A/c X1234-debited by 250.0 on date 01Jan26 trf to RAHUL SHARMA Refno 612345678901."
        )!!
        assertFalse(sbiDebit.isNotPayment)
        assertEquals(SmsTransactionType.EXPENSE, sbiDebit.type)
        assertEquals(250.0, sbiDebit.amount, 0.001)
        assertEquals("SBI ••1234", sbiDebit.sourceName)
        assertEquals("RAHUL SHARMA", sbiDebit.merchant)

        val sbiCredit = SmsTransactionParser.parseSingleMessage(
            "Dear SBI User, your A/c X5678 is credited by 1200.50 on 03Feb26 by IMPS from TECHCORP PAYROLL Ref No 9876543210."
        )!!
        assertFalse(sbiCredit.isNotPayment)
        assertEquals(SmsTransactionType.CREDIT, sbiCredit.type)
        assertEquals(1200.50, sbiCredit.amount, 0.001)
        assertEquals("TECHCORP PAYROLL", sbiCredit.merchant)

        // With a balance sentence also containing Rs., currency-less txn amount must beat balance amount
        val sbiWithBal = SmsTransactionParser.parseSingleMessage(
            "Dear SBI User, your A/c X1234 debited by 250.0 on 01Jan26 trf to Zomato. Avl Bal Rs. 15,000.00."
        )!!
        assertFalse(sbiWithBal.isNotPayment)
        assertEquals(250.0, sbiWithBal.amount, 0.001)
        assertEquals("Zomato", sbiWithBal.merchant)
    }

    // =========================================================================
    // POINT 3 — 18-message merchant extraction table + Card bill payment
    // =========================================================================

    private data class SmsExpectedCase(
        val sms: String,
        val expectedNotPayment: Boolean,
        val expectedType: SmsTransactionType?,
        val expectedAmount: Double?,
        val expectedMerchant: String?,
        val expectedCategory: String? = null,
        val expectedCardBillPayment: Boolean = false
    )

    @Test
    fun `point 3 - 18-message table verifies merchant extraction, sentence detection, SBI fallback, and card bill payment`() {
        val cases = listOf(
            SmsExpectedCase(
                sms = "INR 1,450.00 debited from HDFC Bank A/c XX4521 on 14-Jun at Zomato Food. Avl Bal Rs. 95,210.50. Never share OTP/PIN.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 1450.0,
                expectedMerchant = "Zomato Food"
            ),
            SmsExpectedCase(
                sms = "ICICI Bank Acct XX123 debited for Rs 500.00 on 15-Jun-26; SWIGGY credited. UPI:1234567890.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 500.0,
                expectedMerchant = "SWIGGY"
            ),
            SmsExpectedCase(
                sms = "Dear SBI User, your A/c X1234-debited by 250.0 on date 01Jan26 trf to PRIYA VERMA Refno 612345678901.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 250.0,
                expectedMerchant = "PRIYA VERMA"
            ),
            SmsExpectedCase(
                sms = "Dear SBI User, your A/c X9988 credited by 1200.50 on 05Feb26 from ANKIT MEHTA Ref No 77889900.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.CREDIT,
                expectedAmount = 1200.50,
                expectedMerchant = "ANKIT MEHTA"
            ),
            SmsExpectedCase(
                sms = "Rs. 399.00 paid to swiggy@ybl via UPI on 18-Jul from HDFC Bank A/c XX4521.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 399.0,
                expectedMerchant = "swiggy@ybl"
            ),
            SmsExpectedCase(
                sms = "Chase Card XX4521: You spent $64.50 at Trader Joe's on Nov 23. Get your card blocked if unauthorized.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 64.50,
                expectedMerchant = "Trader Joe's"
            ),
            SmsExpectedCase(
                sms = "Rs. 5,000.00 debited from HDFC Bank A/c XX1234 on 01-Jul-26 towards HDFC ERGO.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 5000.0,
                expectedMerchant = "HDFC ERGO"
            ),
            SmsExpectedCase(
                sms = "Your EMI of Rs. 12,500.00 towards Bajaj Finance has been debited from A/c XX1234. Next EMI is due on 05-Aug.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 12500.0,
                expectedMerchant = "Bajaj Finance",
                expectedCategory = "Debt Payment"
            ),
            SmsExpectedCase(
                sms = "Salary of Rs. 85,000.00 credited to HDFC Bank A/c XX1234 by NEFT from ACME TECH PVT LTD on 31-May.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.CREDIT,
                expectedAmount = 85000.0,
                expectedMerchant = "ACME TECH PVT LTD",
                expectedCategory = "Salary"
            ),
            SmsExpectedCase(
                sms = "Rs. 2,500.00 credited to Axis Bank A/c XX5511 by IMPS from ROHAN KAPOOR Ref 55443322.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.CREDIT,
                expectedAmount = 2500.0,
                expectedMerchant = "ROHAN KAPOOR"
            ),
            SmsExpectedCase(
                sms = "Payment of Rs 4,300 received on your HDFC Credit Card XX1234. Total due Rs 0. Thank you.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.CREDIT,
                expectedAmount = 4300.0,
                expectedMerchant = "Credit Deposit",
                expectedCategory = "Debt Payment",
                expectedCardBillPayment = true
            ),
            SmsExpectedCase(
                sms = "Amex ending 8812 charged $129.00 at ConEd Utilities via AutoPay. Congratulations! You earned 12 points.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 129.0,
                expectedMerchant = "ConEd Utilities"
            ),
            SmsExpectedCase(
                sms = "You made a $14.99 transaction at Apple.com on 02-Jun using Apple Card XX4411.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 14.99,
                expectedMerchant = "Apple.com",
                expectedCategory = "Subscription"
            ),
            SmsExpectedCase(
                sms = "Rs. 950.00 debited from Kotak Bank A/c XX2211 with Razorpay on 14-Aug. We never ask for your passcode.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 950.0,
                expectedMerchant = "Razorpay"
            ),
            SmsExpectedCase(
                sms = "Rs. 1,200.00 spent on SBI Card XX7788 on 12-Jul-26.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.EXPENSE,
                expectedAmount = 1200.0,
                expectedMerchant = "Card / UPI Spend"
            ),
            SmsExpectedCase(
                sms = "Direct Deposit: $1,250.00 credited to Chase Checking XX4521 by UPI from Acme Corp Payroll.",
                expectedNotPayment = false,
                expectedType = SmsTransactionType.CREDIT,
                expectedAmount = 1250.0,
                expectedMerchant = "Acme Corp Payroll"
            ),
            SmsExpectedCase(
                sms = "819204 is your OTP for Rs. 4,500.00 transaction on HDFC Bank Card XX1234. Never share OTP/PIN.",
                expectedNotPayment = true,
                expectedType = null,
                expectedAmount = null,
                expectedMerchant = null
            ),
            SmsExpectedCase(
                sms = "HDFC Bank Alert: Rs. 3,200.00 debited at Amazon. Transaction failed and could not be completed.",
                expectedNotPayment = true,
                expectedType = null,
                expectedAmount = null,
                expectedMerchant = null
            )
        )

        assertEquals(18, cases.size)
        cases.forEachIndexed { idx, expected ->
            val actual = SmsTransactionParser.parseSingleMessage(expected.sms)
            assertNotNull("Message ${idx + 1} should parse cleanly", actual)
            assertEquals("Message ${idx + 1} isNotPayment mismatch", expected.expectedNotPayment, actual!!.isNotPayment)
            if (!expected.expectedNotPayment) {
                assertEquals("Message ${idx + 1} type mismatch", expected.expectedType, actual.type)
                assertEquals("Message ${idx + 1} amount mismatch", expected.expectedAmount!!, actual.amount, 0.01)
                assertTrue(
                    "Message ${idx + 1} merchant mismatch: expected '${expected.expectedMerchant}' got '${actual.merchant}'",
                    actual.merchant.equals(expected.expectedMerchant, ignoreCase = true)
                )
                expected.expectedCategory?.let { cat ->
                    assertEquals("Message ${idx + 1} category mismatch", cat, actual.suggestedCategory)
                }
                assertEquals(
                    "Message ${idx + 1} card bill flag mismatch",
                    expected.expectedCardBillPayment,
                    actual.isCardBillPayment
                )
            }
        }
    }

    @Test
    fun `point 3 - card bill payment starts unticked with badge and importing it never raises budget income`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = true, markSampleMode = false)
        vm.updateBudgetIncomeSettings(context, useRecurringIncome = false, customMonthlyIncome = 50_000.0)
        val initialIncome = vm.budgetSummary.value.monthlyIncome
        assertEquals(50_000.0, initialIncome, 0.01)

        val cardBillMsg = "Payment of Rs 4,300 received on your HDFC Credit Card XX1234. Total due Rs 0. Thank you."
        val normalSpend = "INR 640.00 debited from HDFC Bank A/c XX4521 at Swiggy Food."

        var importedDrafts = emptyList<com.example.models.ParsedSmsDraft>()
        composeTestRule.setContent {
            AegisFireTheme {
                SmsImportDialog(
                    initialText = "$cardBillMsg\n\n$normalSpend",
                    isIndianCurrency = true,
                    existingBudgetCategories = listOf("Food & Dining", "Debt Payment"),
                    formatCurrency = { "₹${it.toInt()}" },
                    parseSmsInput = { SmsTransactionParser.parseBulkMessages(it) },
                    onDismiss = {},
                    onConfirmImport = { importedDrafts = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Badge is displayed and only the non-bill spend is ticked by default
        composeTestRule.onNodeWithTag("sms_card_bill_payment_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sms_import_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, importedDrafts.size)
        assertEquals(640.0, importedDrafts.first().amount, 0.01)

        // Even if the user ticks and imports the card bill payment directly, monthlyIncome must NOT rise
        val cardDraft = SmsTransactionParser.parseSingleMessage(cardBillMsg)!!
        assertEquals("Debt Payment", cardDraft.suggestedCategory)
        val count = vm.importParsedSmsDrafts(context, listOf(cardDraft))
        assertEquals(1, count)
        assertEquals(50_000.0, vm.budgetSummary.value.monthlyIncome, 0.01)
    }

    // =========================================================================
    // POINT 4 — Empty yearMonth backfill on load & backup restore
    // =========================================================================

    @Test
    fun `point 4 - empty yearMonth on saved and restored SMS entries backfills from importedAtMillis and persists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val marchMillis = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val legacyEntry = SmsTransactionEntry(
            id = "legacy_sms_1",
            rawMessage = "Rs. 500 debited",
            fingerprint = "fp_legacy_1",
            type = SmsTransactionType.EXPENSE,
            amount = 500.0,
            sourceName = "HDFC Bank ••1234",
            merchant = "Swiggy",
            category = "Food & Dining",
            importedAtMillis = marchMillis,
            yearMonth = ""
        )
        prefs.edit()
            .putBoolean("setup_done", true)
            .putString("sms_transaction_entries_json", smsAdapter.toJson(listOf(legacyEntry)))
            .commit()

        val vm = FireViewModel()
        vm.initPortfolioAndProfiles(context)
        assertEquals("2026-03", vm.smsEntries.value.first().yearMonth)
        assertEquals("", vm.smsEntries.value.first().rawMessage)

        // Verify persisted back into prefs
        val persistedAfterInit = smsAdapter.fromJson(prefs.getString("sms_transaction_entries_json", null)!!)!!
        assertEquals("2026-03", persistedAfterInit.first().yearMonth)

        // Verify backup restore also backfills blank yearMonth and persists
        val mayMillis = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 8, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val backupEntry = legacyEntry.copy(
            id = "backup_sms_1",
            fingerprint = "fp_backup_1",
            importedAtMillis = mayMillis,
            yearMonth = ""
        )
        val backup = AegisFullBackup(
            schemaVersion = 2,
            isIndianCurrency = true,
            fireParameters = FireParameters(),
            monteCarloSettings = MonteCarloSettings(),
            holdings = emptyList(),
            liabilities = emptyList(),
            debtAccounts = emptyList(),
            recurringTransactions = emptyList(),
            cashflowLogs = emptyList(),
            budgetCategories = listOf(BudgetCategoryEntry("c1", "Food", 500.0, 0.0)),
            useRecurringBudgetIncome = true,
            customBudgetIncome = 0.0,
            smsEntries = listOf(backupEntry),
            bookmarkedTipIds = emptyList(),
            savedProfiles = emptyMap()
        )
        vm.restoreFromBackup(context, backup)
        assertEquals("2026-05", vm.smsEntries.value.first().yearMonth)
        val persistedAfterRestore = smsAdapter.fromJson(prefs.getString("sms_transaction_entries_json", null)!!)!!
        assertEquals("2026-05", persistedAfterRestore.first().yearMonth)
    }

    // =========================================================================
    // POINT 5 — No -₹0 and neutral color for 0 profit
    // =========================================================================

    @Test
    fun `point 5 - negative zero netWorth and currency strings format cleanly without minus zero or plus sign`() {
        val emptyPortfolio = InvestmentEngine.calculatePortfolio(emptyList(), liabilities = emptyList())
        assertEquals(0.0, emptyPortfolio.netWorth, 0.0)
        assertTrue(1.0 / emptyPortfolio.netWorth > 0.0) // positive zero, not -0.0

        val vm = FireViewModel()
        assertEquals("$0", vm.formatCurrency(-0.0, forceIndian = false))
        assertEquals("$0", vm.formatCurrency(-0.25, forceIndian = false))
        assertEquals("₹0", vm.formatCurrency(-0.0, forceIndian = true))
        assertEquals("₹0", vm.formatCurrency(-0.25, forceIndian = true))
        assertEquals("$0", vm.formatShortCurrency(-0.0, forceIndian = false))
        assertEquals("₹0", vm.formatShortCurrency(-0.0, forceIndian = true))

        // Zero-profit holding & empty PortfolioTab show "₹0 (0.0%)" with no "+" or "-"
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        vm.initPortfolioAndProfiles(ctx)
        vm.changeCurrency(ctx, convertNumbers = false) // switch to INR since initial is USD
        assertTrue(vm.isIndianCurrency.value)
        vm.addOrUpdateHolding(
            ctx,
            AssetHolding(
                id = "h_zero",
                name = "Index Fund",
                symbol = "NIFTY",
                assetType = AssetType.MUTUAL_FUND,
                currentValue = 10_000.0,
                monthlyContribution = 1_000.0,
                expectedReturn = 0.11,
                taxRate = 0.125,
                investedCost = 10_000.0
            )
        )

        composeTestRule.setContent {
            AegisFireTheme {
                PortfolioTab(viewModel = vm, onSyncedToFire = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("₹0 (0.0%)").assertCountEquals(2)
        composeTestRule.onAllNodesWithText("-₹0", substring = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("+₹0", substring = true).assertCountEquals(0)
    }

    // =========================================================================
    // POINT 6 — Score without data must be 0 and show hint once
    // =========================================================================

    @Test
    fun `point 6 - empty FI score is 0 with 0 of 10 unlocked, no target_saver unlock, and hint rendered once`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.initPortfolioAndProfiles(context)

        val summary = vm.fiScoreSummary.value
        assertEquals(0, summary.totalScore)
        assertEquals(0, summary.unlockedCount)
        assertFalse(summary.achievements.first { it.id == "target_saver" }.isUnlocked)
        assertNull(vm.recentAchievementUnlock.value)

        composeTestRule.setContent {
            AegisFireTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FiScoreGamificationSection(scoreSummary = summary)
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fi_score_value").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fi_unlocked_count").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("0 / 10 Unlocked").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Add your assets and debts to see your score").assertCountEquals(1)
    }

    // =========================================================================
    // POINT 7 — Dialog money limits, Setup wording, & clock-rewind budget guard
    // =========================================================================

    @Test
    fun `point 7 - slider money dialog captions, SetupScreen wording, and clock-rewind budget rollover guard`() {
        // 7b & 7c UI check
        composeTestRule.setContent {
            AegisFireTheme {
                Column {
                    SliderInput(
                        label = "INR Amount",
                        formattedValue = "₹50,000",
                        value = 50_000f,
                        min = 0f,
                        max = 1_000_000f,
                        isMoney = true,
                        testTag = "test_inr_slider",
                        onValueChange = {}
                    )
                    SliderInput(
                        label = "USD Amount",
                        formattedValue = "$50,000",
                        value = 50_000f,
                        min = 0f,
                        max = 1_000_000f,
                        isMoney = true,
                        testTag = "test_usd_slider",
                        onValueChange = {}
                    )
                    SetupScreen(
                        initialIsIndian = true,
                        onShowMyPlan = { _, _, _, _, _, _ -> },
                        onExploreWithExampleNumbers = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 7c: SetupScreen updated text
        composeTestRule.onNodeWithText(
            "Your numbers are saved on this device. Enter your starting numbers or explore with sample figures first."
        ).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Everything stays offline on your device", substring = true)
            .assertCountEquals(0)

        // 7b INR caption
        composeTestRule.onNodeWithTag("test_inr_slider_value_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter an amount from ₹0 to ₹1,000 Cr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slider_edit_cancel_button").performClick()
        composeTestRule.waitForIdle()

        // 7b USD caption
        composeTestRule.onNodeWithTag("test_usd_slider_value_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter an amount from $0 to $1,000M").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slider_edit_cancel_button").performClick()
        composeTestRule.waitForIdle()

        // 7d Clock-rewind rollover guard
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = FireViewModel()
        vm.loadExampleDataForTest(context = context, isIndian = false, markSampleMode = false)
        val prefs = context.getSharedPreferences("AegisPortfolio", Context.MODE_PRIVATE)
        prefs.edit().putString("budget_current_month", "2026-05").apply()
        assertFalse(vm.checkOrRolloverBudgetMonth(context, "2026-05"))

        val category = vm.budgetCategories.value.first()
        vm.adjustBudgetManualSpending(context, category.id, 325.0)
        val spentBeforeRewind = vm.budgetCategories.value.first { it.id == category.id }.manualSpending
        val historyBeforeRewind = vm.budgetHistory.value.size

        // Clock moves back to 2026-04: must NOT roll over or wipe spending!
        val rolledOverOnRewind = vm.checkOrRolloverBudgetMonth(context, "2026-04")
        assertFalse(rolledOverOnRewind)
        assertEquals("2026-05", vm.currentBudgetMonth.value)
        assertEquals(spentBeforeRewind, vm.budgetCategories.value.first { it.id == category.id }.manualSpending, 0.01)
        assertEquals(historyBeforeRewind, vm.budgetHistory.value.size)

        // Forward to 2026-06 DOES roll over
        assertTrue(vm.checkOrRolloverBudgetMonth(context, "2026-06"))
        assertEquals("2026-06", vm.currentBudgetMonth.value)
        assertEquals(0.0, vm.budgetCategories.value.first { it.id == category.id }.manualSpending, 0.01)
        assertEquals(historyBeforeRewind + 1, vm.budgetHistory.value.size)
    }
}
