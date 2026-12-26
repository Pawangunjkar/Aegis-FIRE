package com.example.providers

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.models.AegisFullBackup
import com.example.models.AppTab
import com.example.models.AssetHolding
import com.example.models.AssetType
import com.example.models.BudgetCategoryEntry
import com.example.models.BudgetCategorySnapshot
import com.example.models.BudgetMonthRecord
import com.example.models.BudgetPlanSummary
import com.example.models.CalculatorMode
import com.example.models.CashflowExecutionLog
import com.example.models.DailyFinancialTip
import com.example.models.DebtAccount
import com.example.models.DebtPayoffResult
import com.example.models.DebtPayoffStrategy
import com.example.models.EpfParams
import com.example.models.EpfResult
import com.example.models.FdParams
import com.example.models.FdResult
import com.example.models.FiAchievement
import com.example.models.FiScoreSummary
import com.example.models.FireParameters
import com.example.models.FireResult
import com.example.models.GoalParams
import com.example.models.GoalResult
import com.example.models.InflationImpactParams
import com.example.models.InflationImpactResult
import com.example.models.LiabilityItem
import com.example.models.MonteCarloResult
import com.example.models.MonteCarloSettings
import com.example.models.ParsedSmsDraft
import com.example.models.PlannerInputs
import com.example.models.PortfolioSummary
import com.example.models.PpfParams
import com.example.models.PpfResult
import com.example.models.ProEntitlementState
import com.example.models.RecurringCashflowSummary
import com.example.models.RecurringFrequency
import com.example.models.RecurringTargetLink
import com.example.models.RecurringTransaction
import com.example.models.RecurringType
import com.example.models.RetirementPlanParams
import com.example.models.RetirementPlanResult
import com.example.models.SavedScenarioComparisonItem
import com.example.models.SipParams
import com.example.models.SipResult
import com.example.models.SmsLedgerSummary
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.models.StepUpComparisonResult
import com.example.models.SwpParams
import com.example.models.SwpResult
import com.example.models.TaxParams
import com.example.models.TaxRegime
import com.example.models.TaxResult
import com.example.services.BillingManager
import com.example.services.BudgetEngine
import com.example.services.CsvExportScope
import com.example.services.CsvExportService
import com.example.services.DailyTipProvider
import com.example.services.DebtPayoffEngine
import com.example.services.FiScoreEngine
import com.example.services.FireEngine
import com.example.services.InvestmentEngine
import com.example.services.JsonBackupService
import com.example.services.RecurringTransactionEngine
import com.example.services.RetirementEngine
import com.example.services.SmsTransactionParser
import com.example.services.TaxEngine
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

class FireViewModel : ViewModel() {

    private val localeIsIndia: Boolean = Locale.getDefault().country.equals("IN", ignoreCase = true)

    private val _selectedTab = MutableStateFlow(AppTab.FIRE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showPrivacyPolicy = MutableStateFlow(false)
    val showPrivacyPolicy: StateFlow<Boolean> = _showPrivacyPolicy.asStateFlow()

    private val _showFirstLaunchDisclaimer = MutableStateFlow(false)
    val showFirstLaunchDisclaimer: StateFlow<Boolean> = _showFirstLaunchDisclaimer.asStateFlow()

    private val _showSetupScreen = MutableStateFlow(false)
    val showSetupScreen: StateFlow<Boolean> = _showSetupScreen.asStateFlow()

    private val _sampleDataActive = MutableStateFlow(false)
    val sampleDataActive: StateFlow<Boolean> = _sampleDataActive.asStateFlow()

    private val _shouldShowSmartPaywall = MutableStateFlow(false)
    val shouldShowSmartPaywall: StateFlow<Boolean> = _shouldShowSmartPaywall.asStateFlow()

    private val _parameters = MutableStateFlow(defaultFireParameters(isIndian = localeIsIndia))
    val parameters: StateFlow<FireParameters> = _parameters.asStateFlow()

    private val _monteCarloSettings = MutableStateFlow(MonteCarloSettings())
    val monteCarloSettings: StateFlow<MonteCarloSettings> = _monteCarloSettings.asStateFlow()

    private val _result = MutableStateFlow<FireResult?>(null)
    val result: StateFlow<FireResult?> = _result.asStateFlow()

    private val _monteCarloResult = MutableStateFlow<MonteCarloResult?>(null)
    val monteCarloResult: StateFlow<MonteCarloResult?> = _monteCarloResult.asStateFlow()

    private val _isIndianCurrency = MutableStateFlow(localeIsIndia)
    val isIndianCurrency: StateFlow<Boolean> = _isIndianCurrency.asStateFlow()

    private val _isSimulating = MutableStateFlow(false)
    val isSimulating: StateFlow<Boolean> = _isSimulating.asStateFlow()

    // Calculator states
    private val _calculatorMode = MutableStateFlow(CalculatorMode.SIP)
    val calculatorMode: StateFlow<CalculatorMode> = _calculatorMode.asStateFlow()

    private val _sipParams = MutableStateFlow(defaultSipParams(isIndian = localeIsIndia))
    val sipParams: StateFlow<SipParams> = _sipParams.asStateFlow()
    private val _sipResult = MutableStateFlow(InvestmentEngine.calculateSip(_sipParams.value))
    val sipResult: StateFlow<SipResult> = _sipResult.asStateFlow()

    private val _stepUpComparisonResult = MutableStateFlow(InvestmentEngine.calculateStepUpComparison(_sipParams.value))
    val stepUpComparisonResult: StateFlow<StepUpComparisonResult> = _stepUpComparisonResult.asStateFlow()

    private val _ppfParams = MutableStateFlow(PpfParams())
    val ppfParams: StateFlow<PpfParams> = _ppfParams.asStateFlow()
    private val _ppfResult = MutableStateFlow(InvestmentEngine.calculatePpf(_ppfParams.value))
    val ppfResult: StateFlow<PpfResult> = _ppfResult.asStateFlow()

    private val _epfParams = MutableStateFlow(EpfParams())
    val epfParams: StateFlow<EpfParams> = _epfParams.asStateFlow()
    private val _epfResult = MutableStateFlow(InvestmentEngine.calculateEpf(_epfParams.value))
    val epfResult: StateFlow<EpfResult> = _epfResult.asStateFlow()

    private val _swpParams = MutableStateFlow(defaultSwpParams(isIndian = localeIsIndia))
    val swpParams: StateFlow<SwpParams> = _swpParams.asStateFlow()
    private val _swpResult = MutableStateFlow(InvestmentEngine.calculateSwp(_swpParams.value))
    val swpResult: StateFlow<SwpResult> = _swpResult.asStateFlow()

    private val _fdParams = MutableStateFlow(defaultFdParams(isIndian = localeIsIndia))
    val fdParams: StateFlow<FdParams> = _fdParams.asStateFlow()
    private val _fdResult = MutableStateFlow(InvestmentEngine.calculateFd(_fdParams.value))
    val fdResult: StateFlow<FdResult> = _fdResult.asStateFlow()

    private val _goalParams = MutableStateFlow(defaultGoalParams(isIndian = localeIsIndia))
    val goalParams: StateFlow<GoalParams> = _goalParams.asStateFlow()
    private val _goalResult = MutableStateFlow(InvestmentEngine.calculateGoal(_goalParams.value))
    val goalResult: StateFlow<GoalResult> = _goalResult.asStateFlow()

    private val _inflationParams = MutableStateFlow(defaultInflationParams(isIndian = localeIsIndia))
    val inflationParams: StateFlow<InflationImpactParams> = _inflationParams.asStateFlow()
    private val _inflationResult = MutableStateFlow(InvestmentEngine.calculateInflationImpact(_inflationParams.value))
    val inflationResult: StateFlow<InflationImpactResult> = _inflationResult.asStateFlow()

    // Debt Payoff state
    private val _debtAccounts = MutableStateFlow<List<DebtAccount>>(emptyList())
    val debtAccounts: StateFlow<List<DebtAccount>> = _debtAccounts.asStateFlow()

    private val _extraDebtPayment = MutableStateFlow(0.0)
    val extraDebtPayment: StateFlow<Double> = _extraDebtPayment.asStateFlow()

    private val _debtStrategy = MutableStateFlow(DebtPayoffStrategy.AVALANCHE)
    val debtStrategy: StateFlow<DebtPayoffStrategy> = _debtStrategy.asStateFlow()

    private val _debtPayoffResult = MutableStateFlow(
        DebtPayoffEngine.calculateDebtPayoff(_debtAccounts.value, _extraDebtPayment.value, _debtStrategy.value)
    )
    val debtPayoffResult: StateFlow<DebtPayoffResult> = _debtPayoffResult.asStateFlow()

    // Tax Liability Estimator state
    private val _taxParams = MutableStateFlow(defaultTaxParams(isIndian = localeIsIndia))
    val taxParams: StateFlow<TaxParams> = _taxParams.asStateFlow()
    private val _taxResult = MutableStateFlow(TaxEngine.calculateTax(_taxParams.value))
    val taxResult: StateFlow<TaxResult> = _taxResult.asStateFlow()

    // Retirement Planning Tool state
    private val _retirementPlanParams = MutableStateFlow(defaultRetirementParams(isIndian = localeIsIndia))
    val retirementPlanParams: StateFlow<RetirementPlanParams> = _retirementPlanParams.asStateFlow()
    private val _retirementPlanResult = MutableStateFlow(
        RetirementEngine.calculateRetirementPlan(_retirementPlanParams.value)
    )
    val retirementPlanResult: StateFlow<RetirementPlanResult> = _retirementPlanResult.asStateFlow()

    // Multi-Asset Portfolio & Net Worth state
    private val _holdings = MutableStateFlow<List<AssetHolding>>(emptyList())
    val holdings: StateFlow<List<AssetHolding>> = _holdings.asStateFlow()

    private val _liabilities = MutableStateFlow<List<LiabilityItem>>(emptyList())
    val liabilities: StateFlow<List<LiabilityItem>> = _liabilities.asStateFlow()

    private val _portfolioProjectionYears = MutableStateFlow(10)
    val portfolioProjectionYears: StateFlow<Int> = _portfolioProjectionYears.asStateFlow()

    private val _portfolioSummary = MutableStateFlow(
        InvestmentEngine.calculatePortfolio(_holdings.value, _portfolioProjectionYears.value, _liabilities.value)
    )
    val portfolioSummary: StateFlow<PortfolioSummary> = _portfolioSummary.asStateFlow()

    // Recurring Transaction Scheduler state
    private val _recurringTransactions = MutableStateFlow<List<RecurringTransaction>>(emptyList())
    val recurringTransactions: StateFlow<List<RecurringTransaction>> = _recurringTransactions.asStateFlow()

    private val _cashflowLogs = MutableStateFlow<List<CashflowExecutionLog>>(emptyList())
    val cashflowLogs: StateFlow<List<CashflowExecutionLog>> = _cashflowLogs.asStateFlow()

    private val _cashflowSummary = MutableStateFlow(
        RecurringTransactionEngine.calculateCashflowSummary(_recurringTransactions.value)
    )
    val cashflowSummary: StateFlow<RecurringCashflowSummary> = _cashflowSummary.asStateFlow()

    // Monthly Budget Planner state
    private val _budgetCategories = MutableStateFlow(emptyBudgetCategories())
    val budgetCategories: StateFlow<List<BudgetCategoryEntry>> = _budgetCategories.asStateFlow()

    private val _useRecurringBudgetIncome = MutableStateFlow(true)
    val useRecurringBudgetIncome: StateFlow<Boolean> = _useRecurringBudgetIncome.asStateFlow()

    private val _customBudgetIncome = MutableStateFlow(0.0)
    val customBudgetIncome: StateFlow<Double> = _customBudgetIncome.asStateFlow()

    private val _budgetSummary = MutableStateFlow(
        BudgetEngine.calculateBudgetSummary(
            categories = _budgetCategories.value,
            recurringTransactions = _recurringTransactions.value,
            useRecurringIncome = _useRecurringBudgetIncome.value,
            customMonthlyIncome = _customBudgetIncome.value
        )
    )
    val budgetSummary: StateFlow<BudgetPlanSummary> = _budgetSummary.asStateFlow()

    // On-device SMS & Bank Alert Auto-Fill Ledger state
    private val _smsEntries = MutableStateFlow<List<SmsTransactionEntry>>(emptyList())
    val smsEntries: StateFlow<List<SmsTransactionEntry>> = _smsEntries.asStateFlow()

    private val _smsLedgerSummary = MutableStateFlow(SmsTransactionParser.summarizeLedger(emptyList()))
    val smsLedgerSummary: StateFlow<SmsLedgerSummary> = _smsLedgerSummary.asStateFlow()

    private val _incomingSharedSmsText = MutableStateFlow<String?>(null)
    val incomingSharedSmsText: StateFlow<String?> = _incomingSharedSmsText.asStateFlow()

    // Financial Independence Score & Gamification state
    private var peakDebtBalance: Double = 0.0
    private val _fiScoreSummary = MutableStateFlow(
        FiScoreEngine.calculateScore(
            portfolioSummary = _portfolioSummary.value,
            debtAccounts = _debtAccounts.value,
            peakDebtBalance = peakDebtBalance,
            fireParams = _parameters.value,
            fireResult = _result.value,
            budgetSummary = _budgetSummary.value,
            recurringTransactions = _recurringTransactions.value,
            extraDebtPayment = _extraDebtPayment.value,
            isIndianCurrency = _isIndianCurrency.value
        )
    )
    val fiScoreSummary: StateFlow<FiScoreSummary> = _fiScoreSummary.asStateFlow()

    private val _currentBudgetMonth = MutableStateFlow(RecurringTransactionEngine.currentYearMonth())
    val currentBudgetMonth: StateFlow<String> = _currentBudgetMonth.asStateFlow()

    private val _budgetHistory = MutableStateFlow<List<BudgetMonthRecord>>(emptyList())
    val budgetHistory: StateFlow<List<BudgetMonthRecord>> = _budgetHistory.asStateFlow()

    private var appContext: Context? = null
    private var savePlannerInputsJob: Job? = null
    private var isHydrating: Boolean = false
    private var hasPromptedFirstMilestoneReview: Boolean = false
    private var exampleBaselineModified: Boolean = false
    private var lastFireParamsBeforePreset: FireParameters? = null
    private val _recentAchievementUnlock = MutableStateFlow<FiAchievement?>(null)
    val recentAchievementUnlock: StateFlow<FiAchievement?> = _recentAchievementUnlock.asStateFlow()

    private val _pendingInAppReviewMilestone = MutableStateFlow<FiAchievement?>(null)
    val pendingInAppReviewMilestone: StateFlow<FiAchievement?> = _pendingInAppReviewMilestone.asStateFlow()

    // Daily Offline Financial Quote & Tip state
    private var dailyTipIndex: Int = DailyTipProvider.dailyIndexForDate()
    private val _dailyTip = MutableStateFlow(DailyTipProvider.tipAtIndex(dailyTipIndex))
    val dailyTip: StateFlow<DailyFinancialTip> = _dailyTip.asStateFlow()

    private val _bookmarkedTipIds = MutableStateFlow<Set<Int>>(emptySet())
    val bookmarkedTipIds: StateFlow<Set<Int>> = _bookmarkedTipIds.asStateFlow()

    // Google Play One-Time Pro Purchase ("aegis_fire_pro") state
    private val _proState = MutableStateFlow(ProEntitlementState())
    val proState: StateFlow<ProEntitlementState> = _proState.asStateFlow()
    private var billingManager: BillingManager? = null

    private val _savedProfileNames = MutableStateFlow<List<String>>(emptyList())
    val savedProfileNames: StateFlow<List<String>> = _savedProfileNames.asStateFlow()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val holdingListType = Types.newParameterizedType(List::class.java, AssetHolding::class.java)
    private val holdingListAdapter = moshi.adapter<List<AssetHolding>>(holdingListType)
    private val liabilityListType = Types.newParameterizedType(List::class.java, LiabilityItem::class.java)
    private val liabilityListAdapter = moshi.adapter<List<LiabilityItem>>(liabilityListType)
    private val debtListType = Types.newParameterizedType(List::class.java, DebtAccount::class.java)
    private val debtListAdapter = moshi.adapter<List<DebtAccount>>(debtListType)
    private val recurringListType = Types.newParameterizedType(List::class.java, RecurringTransaction::class.java)
    private val recurringListAdapter = moshi.adapter<List<RecurringTransaction>>(recurringListType)
    private val logListType = Types.newParameterizedType(List::class.java, CashflowExecutionLog::class.java)
    private val logListAdapter = moshi.adapter<List<CashflowExecutionLog>>(logListType)
    private val budgetListType = Types.newParameterizedType(List::class.java, BudgetCategoryEntry::class.java)
    private val budgetListAdapter = moshi.adapter<List<BudgetCategoryEntry>>(budgetListType)
    private val budgetHistoryListType = Types.newParameterizedType(List::class.java, BudgetMonthRecord::class.java)
    private val budgetHistoryListAdapter = moshi.adapter<List<BudgetMonthRecord>>(budgetHistoryListType)
    private val smsEntryListType = Types.newParameterizedType(List::class.java, SmsTransactionEntry::class.java)
    private val smsEntryListAdapter = moshi.adapter<List<SmsTransactionEntry>>(smsEntryListType)
    private val plannerInputsAdapter = moshi.adapter(PlannerInputs::class.java)

    init {
        recalculateFire(emitUnlockEvent = false)
        recalculateFiScore(emitUnlockEvent = false)
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun openPrivacyPolicy() {
        _showPrivacyPolicy.value = true
    }

    fun closePrivacyPolicy() {
        _showPrivacyPolicy.value = false
    }

    fun selectCalculatorMode(mode: CalculatorMode) {
        _calculatorMode.value = mode
    }

    fun nextDailyTip() {
        dailyTipIndex += 1
        _dailyTip.value = DailyTipProvider.tipAtIndex(dailyTipIndex)
    }

    fun previousDailyTip() {
        dailyTipIndex -= 1
        _dailyTip.value = DailyTipProvider.tipAtIndex(dailyTipIndex)
    }

    fun toggleBookmarkDailyTip(context: Context) {
        val currentId = _dailyTip.value.id
        val currentSet = _bookmarkedTipIds.value.toMutableSet()
        if (!currentSet.add(currentId)) {
            currentSet.remove(currentId)
        }
        _bookmarkedTipIds.value = currentSet
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BOOKMARKED_TIPS, currentSet.joinToString(",")).apply()
    }

    fun updateParameters(params: FireParameters) {
        val safeTargetAge = params.targetAge.coerceAtLeast(params.currentAge + 1)
        _parameters.value = params.copy(targetAge = safeTargetAge)
        recalculateFire()
        scheduleSavePlannerInputs()
    }

    fun updateFireParameters(transform: (FireParameters) -> FireParameters) {
        updateParameters(transform(_parameters.value))
    }

    fun applyFirePreset(name: String) {
        lastFireParamsBeforePreset = _parameters.value
        val isIn = _isIndianCurrency.value
        val preset = when (name) {
            "Lean" -> FireParameters(
                currentAge = 28,
                targetAge = 45,
                currentSavings = if (isIn) 15_00_000.0 else 50_000.0,
                monthlySip = if (isIn) 50_000.0 else 1_800.0,
                stepUpRate = 0.08,
                expectedReturn = if (isIn) 0.11 else 0.08,
                inflationRate = if (isIn) 0.06 else 0.03,
                taxRate = if (isIn) 0.125 else 0.15,
                monthlyExpense = if (isIn) 50_000.0 else 2_800.0,
                safeWithdrawalRate = 0.04
            )
            "Fat" -> FireParameters(
                currentAge = 32,
                targetAge = 50,
                currentSavings = if (isIn) 1_00_00_000.0 else 350_000.0,
                monthlySip = if (isIn) 2_00_000.0 else 5_500.0,
                stepUpRate = 0.10,
                expectedReturn = if (isIn) 0.12 else 0.085,
                inflationRate = if (isIn) 0.06 else 0.03,
                taxRate = if (isIn) 0.125 else 0.18,
                monthlyExpense = if (isIn) 1_75_000.0 else 8_000.0,
                safeWithdrawalRate = 0.035
            )
            else -> FireParameters(
                currentAge = 30,
                targetAge = 50,
                currentSavings = if (isIn) 30_00_000.0 else 100_000.0,
                monthlySip = if (isIn) 75_000.0 else 2_500.0,
                stepUpRate = 0.06,
                expectedReturn = if (isIn) 0.11 else 0.08,
                inflationRate = if (isIn) 0.06 else 0.03,
                taxRate = if (isIn) 0.125 else 0.15,
                monthlyExpense = if (isIn) 80_000.0 else 4_000.0,
                safeWithdrawalRate = 0.04
            )
        }
        updateParameters(preset)
    }

    fun undoFirePreset(): Boolean {
        val previous = lastFireParamsBeforePreset ?: return false
        lastFireParamsBeforePreset = null
        updateParameters(previous)
        return true
    }

    fun changeCurrency(
        context: Context? = null,
        convertNumbers: Boolean,
        usdToInrRate: Double? = null
    ) {
        val switchingToInr = !_isIndianCurrency.value
        val factor = if (convertNumbers) {
            val rate = usdToInrRate ?: return
            if (rate < 1.0 || rate > 1000.0) return
            if (switchingToInr) rate else 1.0 / rate
        } else {
            1.0
        }

        val targetCtx = context?.applicationContext ?: appContext
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = null
        isHydrating = true
        try {
            _isIndianCurrency.value = switchingToInr

            if (convertNumbers) {
                val p = _parameters.value
                _parameters.value = p.copy(
                    currentSavings = (p.currentSavings * factor).coerceAtLeast(0.0),
                    monthlySip = (p.monthlySip * factor).coerceAtLeast(0.0),
                    monthlyExpense = (p.monthlyExpense * factor).coerceAtLeast(0.0)
                )
                _sipParams.value = _sipParams.value.let {
                    it.copy(
                        lumpsum = (it.lumpsum * factor).coerceAtLeast(0.0),
                        monthlySip = (it.monthlySip * factor).coerceAtLeast(0.0)
                    )
                }
                _swpParams.value = _swpParams.value.let {
                    it.copy(
                        initialCorpus = (it.initialCorpus * factor).coerceAtLeast(0.0),
                        monthlyWithdrawal = (it.monthlyWithdrawal * factor).coerceAtLeast(0.0)
                    )
                }
                _fdParams.value = _fdParams.value.let {
                    it.copy(principal = (it.principal * factor).coerceAtLeast(0.0))
                }
                _goalParams.value = _goalParams.value.let {
                    it.copy(
                        targetGoal = (it.targetGoal * factor).coerceAtLeast(0.0),
                        currentSavings = (it.currentSavings * factor).coerceAtLeast(0.0)
                    )
                }
                _inflationParams.value = _inflationParams.value.let {
                    it.copy(goalAmountToday = (it.goalAmountToday * factor).coerceAtLeast(0.0))
                }
                _holdings.value = _holdings.value.map {
                    it.copy(
                        currentValue = (it.currentValue * factor).coerceAtLeast(0.0),
                        monthlyContribution = (it.monthlyContribution * factor).coerceAtLeast(0.0),
                        avgBuyPrice = (it.avgBuyPrice * factor).coerceAtLeast(0.0),
                        currentMarketPrice = (it.currentMarketPrice * factor).coerceAtLeast(0.0),
                        investedCost = (it.investedCost * factor).coerceAtLeast(0.0)
                    )
                }
                _liabilities.value = _liabilities.value.map {
                    it.copy(balance = (it.balance * factor).coerceAtLeast(0.0))
                }
                _debtAccounts.value = _debtAccounts.value.map {
                    it.copy(
                        balance = (it.balance * factor).coerceAtLeast(0.0),
                        minimumPayment = (it.minimumPayment * factor).coerceAtLeast(0.0)
                    )
                }
                _extraDebtPayment.value = (_extraDebtPayment.value * factor).coerceAtLeast(0.0)
                val currentRet = _retirementPlanParams.value
                _retirementPlanParams.value = currentRet.copy(
                    targetMonthlyExpensesToday = (currentRet.targetMonthlyExpensesToday * factor).coerceAtLeast(0.0),
                    currentRetirementSavings = (currentRet.currentRetirementSavings * factor).coerceAtLeast(0.0)
                )
                _recurringTransactions.value = _recurringTransactions.value.map {
                    it.copy(amount = (it.amount * factor).coerceAtLeast(0.0))
                }
                _cashflowLogs.value = _cashflowLogs.value.map {
                    it.copy(amount = (it.amount * factor).coerceAtLeast(0.0))
                }
                _budgetCategories.value = _budgetCategories.value.map {
                    it.copy(
                        monthlyLimit = (it.monthlyLimit * factor).coerceAtLeast(0.0),
                        manualSpending = (it.manualSpending * factor).coerceAtLeast(0.0),
                        savingTarget = (it.savingTarget * factor).coerceAtLeast(0.0)
                    )
                }
                _budgetHistory.value = _budgetHistory.value.map { record ->
                    record.copy(
                        monthlyIncome = (record.monthlyIncome * factor).coerceAtLeast(0.0),
                        totalLimit = (record.totalLimit * factor).coerceAtLeast(0.0),
                        totalSpent = (record.totalSpent * factor).coerceAtLeast(0.0),
                        categories = record.categories.map { cat ->
                            cat.copy(
                                monthlyLimit = (cat.monthlyLimit * factor).coerceAtLeast(0.0),
                                spent = (cat.spent * factor).coerceAtLeast(0.0)
                            )
                        }
                    )
                }
                _customBudgetIncome.value = (_customBudgetIncome.value * factor).coerceAtLeast(0.0)
                _smsEntries.value = _smsEntries.value.map {
                    it.copy(
                        amount = (it.amount * factor).coerceAtLeast(0.0),
                        rawMessage = ""
                    )
                }
                refreshSmsLedgerSummaryForCurrentMonth()
                peakDebtBalance = (peakDebtBalance * factor).coerceAtLeast(0.0)

                if (targetCtx != null) {
                    val profilePrefs = targetCtx.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
                    val fireAdapter = moshi.adapter(FireParameters::class.java)
                    val profileEditor = profilePrefs.edit()
                    profilePrefs.all.keys.forEach { name ->
                        val rawJson = profilePrefs.getString(name, null)
                        if (rawJson != null) {
                            try {
                                fireAdapter.fromJson(rawJson)?.let { saved ->
                                    val converted = saved.copy(
                                        currentSavings = (saved.currentSavings * factor).coerceAtLeast(0.0),
                                        monthlySip = (saved.monthlySip * factor).coerceAtLeast(0.0),
                                        monthlyExpense = (saved.monthlyExpense * factor).coerceAtLeast(0.0)
                                    )
                                    profileEditor.putString(name, fireAdapter.toJson(converted))
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    profileEditor.apply()
                }
            }

            val currentTax = _taxParams.value
            val targetRegime = if (switchingToInr) {
                if (currentTax.regime.isIndian) currentTax.regime else TaxRegime.IN_NEW
            } else {
                if (!currentTax.regime.isIndian) currentTax.regime else TaxRegime.US_SINGLE
            }
            _taxParams.value = if (convertNumbers) {
                currentTax.copy(
                    regime = targetRegime,
                    annualIncome = (currentTax.annualIncome * factor).coerceAtLeast(0.0),
                    retirementDeduction = (currentTax.retirementDeduction * factor).coerceAtLeast(0.0),
                    additionalInvestmentDeduction = (currentTax.additionalInvestmentDeduction * factor).coerceAtLeast(0.0),
                    realizedCapitalGains = (currentTax.realizedCapitalGains * factor).coerceAtLeast(0.0)
                )
            } else {
                currentTax.copy(regime = targetRegime)
            }

            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)

            if (targetCtx != null) {
                appContext = targetCtx
                persistPlannerInputs(targetCtx)
                persistHoldings(targetCtx)
                persistLiabilities(targetCtx)
                persistDebtAccounts(targetCtx)
                persistRecurringTransactions(targetCtx)
                persistCashflowLogs(targetCtx)
                persistBudgetState(targetCtx)
                persistSmsEntries(targetCtx)
                refreshSavedProfiles(targetCtx)
                targetCtx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
                    .apply()
            }
        } finally {
            isHydrating = false
        }
    }

    private fun recalculateFire(emitUnlockEvent: Boolean = true) {
        _result.value = FireEngine.calculateFire(_parameters.value)
        _monteCarloResult.value = null
        recalculateFiScore(emitUnlockEvent = emitUnlockEvent)
    }

    fun updateMonteCarloSettings(settings: MonteCarloSettings) {
        val safeIter = if (settings.iterations >= 5000) 5000 else 1000
        _monteCarloSettings.value = settings.copy(
            iterations = safeIter,
            returnVolatility = settings.returnVolatility.coerceIn(0.05, 0.35),
            inflationVolatility = settings.inflationVolatility.coerceIn(0.0, 0.08)
        )
        scheduleSavePlannerInputs()
    }

    fun runMonteCarlo(context: Context? = null) {
        viewModelScope.launch {
            _isSimulating.value = true
            val currentRes = _result.value
            val startBalance = currentRes?.netAccumulated ?: _parameters.value.currentSavings
            val isPro = _proState.value.isProUnlocked
            val cfg = if (isPro) _monteCarloSettings.value else MonteCarloSettings()
            val res = FireEngine.runMonteCarloSimulation(
                params = _parameters.value,
                startBalance = startBalance,
                iterations = cfg.iterations,
                returnVolatility = cfg.returnVolatility,
                inflationVolatility = cfg.inflationVolatility
            )
            _monteCarloResult.value = res
            _isSimulating.value = false
            if (context != null) {
                recordMonteCarloRun(context)
            }
        }
    }

    // Calculators updaters
    fun updateSipParams(params: SipParams) {
        _sipParams.value = params
        _sipResult.value = InvestmentEngine.calculateSip(params)
        _stepUpComparisonResult.value = InvestmentEngine.calculateStepUpComparison(params)
        scheduleSavePlannerInputs()
    }

    fun updatePpfParams(params: PpfParams) {
        _ppfParams.value = params
        _ppfResult.value = InvestmentEngine.calculatePpf(params)
        scheduleSavePlannerInputs()
    }

    fun updateEpfParams(params: EpfParams) {
        _epfParams.value = params
        _epfResult.value = InvestmentEngine.calculateEpf(params)
        scheduleSavePlannerInputs()
    }

    fun updateSwpParams(params: SwpParams) {
        _swpParams.value = params
        _swpResult.value = InvestmentEngine.calculateSwp(params)
        scheduleSavePlannerInputs()
    }

    fun updateFdParams(params: FdParams) {
        _fdParams.value = params
        _fdResult.value = InvestmentEngine.calculateFd(params)
        scheduleSavePlannerInputs()
    }

    fun updateGoalParams(params: GoalParams) {
        _goalParams.value = params
        _goalResult.value = InvestmentEngine.calculateGoal(params)
        scheduleSavePlannerInputs()
    }

    fun updateInflationParams(params: InflationImpactParams) {
        _inflationParams.value = params
        _inflationResult.value = InvestmentEngine.calculateInflationImpact(params)
        scheduleSavePlannerInputs()
    }

    fun updateTaxParams(params: TaxParams) {
        _taxParams.value = params
        _taxResult.value = TaxEngine.calculateTax(params)
        scheduleSavePlannerInputs()
    }

    fun selectTaxRegime(regime: TaxRegime) {
        val current = _taxParams.value
        if (current.regime == regime) return
        val adjusted = if (current.regime.isIndian != regime.isIndian) {
            if (regime.isIndian) {
                current.copy(
                    regime = regime,
                    annualIncome = 1_800_000.0,
                    retirementDeduction = 150_000.0,
                    additionalInvestmentDeduction = 50_000.0,
                    realizedCapitalGains = 200_000.0
                )
            } else {
                current.copy(
                    regime = regime,
                    annualIncome = 110_000.0,
                    retirementDeduction = 15_000.0,
                    additionalInvestmentDeduction = 4_000.0,
                    realizedCapitalGains = 8_000.0
                )
            }
        } else {
            current.copy(regime = regime)
        }
        updateTaxParams(adjusted)
    }

    fun syncEffectiveTaxRateToFire() {
        val rate = _taxResult.value.effectiveTaxRate.coerceIn(0.0, 0.45)
        updateParameters(_parameters.value.copy(taxRate = rate))
    }

    fun updateRetirementPlanParams(params: RetirementPlanParams) {
        val safeCurrentAge = params.currentAge.coerceIn(18, 85)
        val safeRetirementAge = params.retirementAge.coerceIn(safeCurrentAge + 1, 95)
        val safeLifeExpectancy = params.lifeExpectancy.coerceIn(safeRetirementAge + 1, 110)
        val normalized = params.copy(
            currentAge = safeCurrentAge,
            retirementAge = safeRetirementAge,
            lifeExpectancy = safeLifeExpectancy,
            targetMonthlyExpensesToday = params.targetMonthlyExpensesToday.coerceAtLeast(0.0),
            annualInflationRate = params.annualInflationRate.coerceIn(0.0, 0.30),
            preRetirementReturn = params.preRetirementReturn.coerceIn(0.0, 0.30),
            postRetirementReturn = params.postRetirementReturn.coerceIn(0.0, 0.25),
            currentRetirementSavings = params.currentRetirementSavings.coerceAtLeast(0.0)
        )
        _retirementPlanParams.value = normalized
        _retirementPlanResult.value = RetirementEngine.calculateRetirementPlan(normalized)
        scheduleSavePlannerInputs()
    }

    fun syncRetirementPlanToFire(): Boolean {
        val rp = _retirementPlanParams.value
        if (rp.targetMonthlyExpensesToday <= 0.0) {
            return false
        }
        val res = _retirementPlanResult.value
        val current = _parameters.value
        updateParameters(
            current.copy(
                currentAge = res.currentAge,
                targetAge = res.retirementAge,
                currentSavings = rp.currentRetirementSavings,
                monthlyExpense = rp.targetMonthlyExpensesToday.coerceAtLeast(0.0),
                inflationRate = rp.annualInflationRate,
                expectedReturn = rp.preRetirementReturn.coerceIn(0.01, 0.25),
                monthlySip = res.requiredMonthlySip.coerceAtLeast(0.0)
            )
        )
        return true
    }

    // Portfolio & Net Worth actions
    fun initPortfolioAndProfiles(context: Context) {
        val applicationContext = context.applicationContext
        appContext = applicationContext
        savePlannerInputsJob?.cancel()
        refreshSavedProfiles(applicationContext)
        val prefs = applicationContext.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)

        isHydrating = true
        try {
            val setupDone = prefs.getBoolean(KEY_SETUP_DONE, false)
            _sampleDataActive.value = prefs.getBoolean(KEY_SAMPLE_DATA_ACTIVE, false)
            exampleBaselineModified = prefs.getBoolean(KEY_EXAMPLE_MODIFIED, false)
            _showSetupScreen.value = !setupDone

            // 1. Load PlannerInputs FIRST before holdings/debts/budget so currency & parameters apply everywhere
            val plannerJson = prefs.getString(KEY_PLANNER_INPUTS, null)
            if (plannerJson != null) {
                try {
                    val parsedInputs = plannerInputsAdapter.fromJson(plannerJson)
                    if (parsedInputs != null) {
                        val effectiveIndian = parsedInputs.isIndianCurrency ?: _isIndianCurrency.value
                        _isIndianCurrency.value = effectiveIndian
                        val fireParams = (parsedInputs.fireParameters ?: defaultFireParameters(effectiveIndian)).let {
                            it.copy(targetAge = it.targetAge.coerceAtLeast(it.currentAge + 1))
                        }
                        _parameters.value = fireParams
                        _monteCarloSettings.value = parsedInputs.monteCarloSettings ?: MonteCarloSettings()
                        _sipParams.value = parsedInputs.sipParams ?: defaultSipParams(effectiveIndian)
                        _ppfParams.value = parsedInputs.ppfParams ?: PpfParams()
                        _epfParams.value = parsedInputs.epfParams ?: EpfParams()
                        _swpParams.value = parsedInputs.swpParams ?: defaultSwpParams(effectiveIndian)
                        _fdParams.value = parsedInputs.fdParams ?: defaultFdParams(effectiveIndian)
                        _goalParams.value = parsedInputs.goalParams ?: defaultGoalParams(effectiveIndian)
                        _inflationParams.value = parsedInputs.inflationParams ?: defaultInflationParams(effectiveIndian)
                        _taxParams.value = parsedInputs.taxParams ?: defaultTaxParams(effectiveIndian)
                        _retirementPlanParams.value = parsedInputs.retirementPlanParams ?: defaultRetirementParams(effectiveIndian)
                        _extraDebtPayment.value = (parsedInputs.extraDebtPayment ?: 0.0).coerceAtLeast(0.0)
                        _debtStrategy.value = parsedInputs.debtStrategy ?: DebtPayoffStrategy.AVALANCHE
                        _portfolioProjectionYears.value = (parsedInputs.portfolioProjectionYears ?: 10).coerceIn(1, 40)
                    }
                } catch (_: Exception) {
                }
            }

            val json = prefs.getString(KEY_HOLDINGS, null)
            if (json != null) {
                try {
                    val parsed = holdingListAdapter.fromJson(json)
                    if (parsed != null) {
                        _holdings.value = parsed
                    }
                } catch (_: Exception) {
                }
            }

            val liabilitiesJson = prefs.getString(KEY_LIABILITIES, null)
            if (liabilitiesJson != null) {
                try {
                    val parsedLiabilities = liabilityListAdapter.fromJson(liabilitiesJson)
                    if (parsedLiabilities != null) {
                        _liabilities.value = parsedLiabilities
                    }
                } catch (_: Exception) {
                }
            }

            val debtsJson = prefs.getString(KEY_DEBTS, null)
            if (debtsJson != null) {
                try {
                    val parsedDebts = debtListAdapter.fromJson(debtsJson)
                    if (parsedDebts != null) {
                        _debtAccounts.value = parsedDebts
                    }
                } catch (_: Exception) {
                }
            }

            val recurringJson = prefs.getString(KEY_RECURRING, null)
            if (recurringJson != null) {
                try {
                    val parsedRecurring = recurringListAdapter.fromJson(recurringJson)
                    if (parsedRecurring != null) {
                        _recurringTransactions.value = parsedRecurring
                    }
                } catch (_: Exception) {
                }
            }

            val logsJson = prefs.getString(KEY_CASHFLOW_LOGS, null)
            if (logsJson != null) {
                try {
                    val parsedLogs = logListAdapter.fromJson(logsJson)
                    if (parsedLogs != null) {
                        _cashflowLogs.value = parsedLogs
                    }
                } catch (_: Exception) {
                }
            }

            val budgetJson = prefs.getString(KEY_BUDGET_CATEGORIES, null)
            if (budgetJson != null) {
                try {
                    val parsedBudget = budgetListAdapter.fromJson(budgetJson)
                    if (parsedBudget != null) {
                        _budgetCategories.value = parsedBudget
                    }
                } catch (_: Exception) {
                }
            }

            val historyJson = prefs.getString(KEY_BUDGET_HISTORY, null)
            if (historyJson != null) {
                try {
                    val parsedHistory = budgetHistoryListAdapter.fromJson(historyJson)
                    if (parsedHistory != null) {
                        _budgetHistory.value = parsedHistory.sortedByDescending { it.yearMonth }.take(MAX_BUDGET_HISTORY_MONTHS)
                    }
                } catch (_: Exception) {
                }
            }

            val smsJson = prefs.getString(KEY_SMS_ENTRIES, null)
            if (smsJson != null) {
                try {
                    val parsedSms = smsEntryListAdapter.fromJson(smsJson)
                    if (parsedSms != null) {
                        val needsNormalization = parsedSms.any { it.rawMessage.isNotEmpty() || it.yearMonth.isBlank() }
                        val cleanedSms = parsedSms.map { entry ->
                            val normalizedMonth = entry.yearMonth.ifBlank {
                                RecurringTransactionEngine.yearMonthFromMillis(entry.importedAtMillis)
                            }
                            if (entry.rawMessage.isEmpty() && entry.yearMonth == normalizedMonth) {
                                entry
                            } else {
                                entry.copy(rawMessage = "", yearMonth = normalizedMonth)
                            }
                        }
                        _smsEntries.value = cleanedSms
                        if (needsNormalization) {
                            prefs.edit().putString(KEY_SMS_ENTRIES, smsEntryListAdapter.toJson(cleanedSms)).apply()
                        }
                    }
                } catch (_: Exception) {
                }
            }

            if (prefs.contains(KEY_BUDGET_USE_RECURRING_INCOME)) {
                _useRecurringBudgetIncome.value = prefs.getBoolean(KEY_BUDGET_USE_RECURRING_INCOME, true)
            }
            _customBudgetIncome.value = readDoublePref(prefs, KEY_BUDGET_CUSTOM_INCOME, 0.0).coerceAtLeast(0.0)

            val loadedDebtFloor = maxOf(
                _debtAccounts.value.sumOf { it.balance.coerceAtLeast(0.0) },
                _liabilities.value.sumOf { it.balance.coerceAtLeast(0.0) }
            )
            peakDebtBalance = if (prefs.contains(KEY_PEAK_DEBT_BALANCE)) {
                maxOf(readDoublePref(prefs, KEY_PEAK_DEBT_BALANCE, loadedDebtFloor), loadedDebtFloor)
            } else {
                loadedDebtFloor
            }

            val savedTipIds = prefs.getString(KEY_BOOKMARKED_TIPS, null)
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.toSet()
                ?: emptySet()
            _bookmarkedTipIds.value = savedTipIds

            _showFirstLaunchDisclaimer.value = !prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)
            hasPromptedFirstMilestoneReview = prefs.getBoolean(KEY_IN_APP_REVIEW_PROMPTED, false)
            val cachedPro = prefs.getBoolean(KEY_PRO_UNLOCKED, false)
            if (cachedPro) {
                _proState.value = _proState.value.copy(isProUnlocked = true)
            }

            checkOrRolloverBudgetMonth(applicationContext)
            refreshSmsLedgerSummaryForCurrentMonth()
            initBilling(applicationContext)
            if (!_sampleDataActive.value) {
                processDueRecurringTransactions(context = applicationContext, requireAutoExecuteFlag = true)
            }
            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)
            _recentAchievementUnlock.value = null
            _pendingInAppReviewMilestone.value = null
        } finally {
            isHydrating = false
        }
    }

    fun dismissFirstLaunchDisclaimer(context: Context) {
        _showFirstLaunchDisclaimer.value = false
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply()
    }

    fun dismissSmartPaywall() {
        _shouldShowSmartPaywall.value = false
    }

    fun recordMonteCarloRun(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_MC_RUN_COUNT, 0) + 1
        prefs.edit().putInt(KEY_MC_RUN_COUNT, count).apply()
        if (!_proState.value.isProUnlocked && count >= 3) {
            maybeTriggerDailyPaywall(context)
        }
    }

    fun recordPdfExport(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_PDF_EXPORT_COUNT, 0) + 1
        prefs.edit().putInt(KEY_PDF_EXPORT_COUNT, count).apply()
        if (!_proState.value.isProUnlocked && count >= 2) {
            maybeTriggerDailyPaywall(context)
        }
    }

    internal fun maybeTriggerDailyPaywall(context: Context): Boolean {
        if (_proState.value.isProUnlocked) return false
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val lastShown = prefs.getString(KEY_SMART_PAYWALL_LAST_DATE, null)
        if (lastShown == today) return false
        prefs.edit().putString(KEY_SMART_PAYWALL_LAST_DATE, today).apply()
        _shouldShowSmartPaywall.value = true
        return true
    }

    // Google Play Billing (One-Time "aegis_fire_pro") actions
    fun initBilling(context: Context) {
        if (billingManager != null) {
            billingManager?.queryExistingPurchases(notifyIfNotFound = false)
            return
        }
        val appContext = context.applicationContext
        val manager = BillingManager(
            context = appContext,
            onProductPriceLoaded = { priceLabel, storeReady ->
                _proState.value = _proState.value.copy(
                    formattedPrice = priceLabel,
                    isStoreReady = storeReady
                )
            },
            onEntitlementUpdated = { entitlementDecision, isPending, message ->
                if (entitlementDecision != null) {
                    val prefs = appContext.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
                    prefs.edit().putBoolean(KEY_PRO_UNLOCKED, entitlementDecision).apply()
                }
                _proState.value = _proState.value.copy(
                    isProUnlocked = entitlementDecision ?: _proState.value.isProUnlocked,
                    isPurchasePending = isPending,
                    statusMessage = message
                )
            }
        )
        billingManager = manager
        manager.startConnection()
    }

    fun refreshProOnResume(context: Context) {
        val manager = billingManager
        if (manager == null) {
            initBilling(context)
        } else {
            manager.queryExistingPurchases(notifyIfNotFound = false)
        }
    }

    fun launchProPurchase(activity: Activity) {
        val manager = billingManager
        if (manager == null) {
            initBilling(activity)
        }
        billingManager?.launchProPurchase(activity)
    }

    fun restoreProPurchases() {
        billingManager?.queryExistingPurchases(notifyIfNotFound = true)
    }

    fun clearBillingStatusMessage() {
        _proState.value = _proState.value.copy(statusMessage = null)
    }

    @VisibleForTesting
    fun setProUnlockedForTest(unlocked: Boolean) {
        _proState.value = _proState.value.copy(isProUnlocked = unlocked)
    }

    override fun onCleared() {
        super.onCleared()
        if (savePlannerInputsJob?.isActive == true) {
            savePlannerInputsJob?.cancel()
            appContext?.let { persistPlannerInputs(it) }
        }
        savePlannerInputsJob = null
        billingManager?.destroy()
        billingManager = null
    }

    // Recurring Transaction Scheduler actions
    fun addOrUpdateRecurringTransaction(context: Context, transaction: RecurringTransaction) {
        val idx = _recurringTransactions.value.indexOfFirst { it.id == transaction.id }
        _recurringTransactions.value = if (idx >= 0) {
            _recurringTransactions.value.toMutableList().apply { set(idx, transaction) }
        } else {
            _recurringTransactions.value + transaction.copy(id = UUID.randomUUID().toString())
        }
        markExampleDataModified(context)
        persistRecurringTransactions(context)
        recalculateCashflow()
    }

    fun toggleRecurringTransactionActive(context: Context, transactionId: String) {
        _recurringTransactions.value = _recurringTransactions.value.map {
            if (it.id == transactionId) it.copy(isActive = !it.isActive) else it
        }
        markExampleDataModified(context)
        persistRecurringTransactions(context)
        recalculateCashflow()
    }

    fun removeRecurringTransaction(context: Context, transactionId: String) {
        _recurringTransactions.value = _recurringTransactions.value.filterNot { it.id == transactionId }
        markExampleDataModified(context)
        persistRecurringTransactions(context)
        recalculateCashflow()
    }

    fun processDueRecurringTransactions(
        context: Context,
        requireAutoExecuteFlag: Boolean = false,
        yearMonth: String = RecurringTransactionEngine.currentYearMonth(),
        dayOfMonth: Int = RecurringTransactionEngine.currentDayOfMonth()
    ): Int {
        if (requireAutoExecuteFlag && _sampleDataActive.value) {
            recalculateCashflow(yearMonth, dayOfMonth)
            return 0
        }
        val outcome = RecurringTransactionEngine.processDueTransactions(
            transactions = _recurringTransactions.value,
            holdings = _holdings.value,
            debts = _debtAccounts.value,
            yearMonth = yearMonth,
            dayOfMonth = dayOfMonth,
            requireAutoExecuteFlag = requireAutoExecuteFlag
        )
        if (outcome.executedCount > 0) {
            _recurringTransactions.value = outcome.updatedTransactions
            _holdings.value = outcome.updatedHoldings
            _debtAccounts.value = outcome.updatedDebts
            _cashflowLogs.value = (outcome.newLogs + _cashflowLogs.value).take(30)
            persistRecurringTransactions(context)
            persistHoldings(context)
            persistDebtAccounts(context)
            persistCashflowLogs(context)
            recalculatePortfolio()
            recalculateDebtPayoff()
        }
        recalculateCashflow(yearMonth, dayOfMonth)
        return outcome.executedCount
    }

    fun applyCashflowDebtRepayment() {
        val summary = _cashflowSummary.value
        val targetExtra = if (summary.monthlyDebtAutoRepayment > 0.0) {
            summary.monthlyDebtAutoRepayment
        } else {
            summary.netMonthlyCashflow.coerceAtLeast(0.0)
        }
        updateExtraDebtPayment(targetExtra)
    }

    fun applyCashflowSurplusToDebt() {
        val surplus = _cashflowSummary.value.netMonthlyCashflow.coerceAtLeast(0.0)
        val combined = (_cashflowSummary.value.monthlyDebtAutoRepayment + surplus * 0.5).coerceAtLeast(0.0)
        updateExtraDebtPayment(combined)
    }

    fun applyCashflowToPortfolioSip(context: Context): Double {
        val summary = _cashflowSummary.value
        val autoSip = summary.monthlyPortfolioAutoContribution
        val holdingSipMap = _recurringTransactions.value
            .filter { it.isActive && it.targetLink == RecurringTargetLink.PORTFOLIO_SIP }
            .groupBy { it.linkedEntityId }

        if (holdingSipMap.isNotEmpty() && _holdings.value.isNotEmpty()) {
            val fallbackId = _holdings.value.first().id
            val perHolding = mutableMapOf<String, Double>()
            holdingSipMap.forEach { (entityId, rules) ->
                val targetId = if (!entityId.isNullOrBlank() && _holdings.value.any { it.id == entityId }) entityId else fallbackId
                val monthlySum = rules.sumOf { it.amount / it.frequency.monthsInterval.toDouble() }
                perHolding[targetId] = (perHolding[targetId] ?: 0.0) + monthlySum
            }
            _holdings.value = _holdings.value.map { h ->
                val scheduled = perHolding[h.id]
                if (scheduled != null) h.copy(monthlyContribution = scheduled) else h
            }
            persistHoldings(context)
            recalculatePortfolio()
        }
        return autoSip
    }

    private fun recalculateCashflow(
        yearMonth: String = RecurringTransactionEngine.currentYearMonth(),
        dayOfMonth: Int = RecurringTransactionEngine.currentDayOfMonth()
    ) {
        _cashflowSummary.value = RecurringTransactionEngine.calculateCashflowSummary(
            transactions = _recurringTransactions.value,
            yearMonth = yearMonth,
            dayOfMonth = dayOfMonth
        )
        recalculateBudget()
    }

    // Monthly Budget Planner actions
    fun addOrUpdateBudgetCategory(context: Context, category: BudgetCategoryEntry) {
        val idx = _budgetCategories.value.indexOfFirst { it.id == category.id }
        _budgetCategories.value = if (idx >= 0) {
            _budgetCategories.value.toMutableList().apply { set(idx, category) }
        } else {
            _budgetCategories.value + category.copy(id = UUID.randomUUID().toString())
        }
        markExampleDataModified(context)
        persistBudgetState(context)
        recalculateBudget()
    }

    fun adjustBudgetManualSpending(context: Context, categoryId: String, delta: Double) {
        _budgetCategories.value = _budgetCategories.value.map { entry ->
            if (entry.id == categoryId) {
                entry.copy(manualSpending = (entry.manualSpending + delta).coerceAtLeast(0.0))
            } else {
                entry
            }
        }
        markExampleDataModified(context)
        persistBudgetState(context)
        recalculateBudget()
    }

    fun removeBudgetCategory(context: Context, categoryId: String) {
        _budgetCategories.value = _budgetCategories.value.filterNot { it.id == categoryId }
        markExampleDataModified(context)
        persistBudgetState(context)
        recalculateBudget()
    }

    fun updateBudgetIncomeSettings(
        context: Context,
        useRecurringIncome: Boolean,
        customMonthlyIncome: Double = _customBudgetIncome.value
    ) {
        _useRecurringBudgetIncome.value = useRecurringIncome
        _customBudgetIncome.value = customMonthlyIncome.coerceAtLeast(0.0)
        markExampleDataModified(context)
        persistBudgetState(context)
        recalculateBudget()
    }

    fun syncBudgetExpensesToFire(): Double {
        val summary = _budgetSummary.value
        val livingSpend = summary.categories
            .filterNot { it.entry.name.equals("Investment SIP", ignoreCase = true) }
            .sumOf { it.effectiveSpent }
            .coerceAtLeast(0.0)
        if (livingSpend <= 0.0) {
            return 0.0
        }
        updateParameters(_parameters.value.copy(monthlyExpense = livingSpend))
        return livingSpend
    }

    // On-device SMS & Bank Alert Auto-Fill actions
    fun stageSharedSmsText(text: String) {
        if (text.isNotBlank()) {
            _incomingSharedSmsText.value = text
        }
    }

    fun consumeSharedSmsText() {
        _incomingSharedSmsText.value = null
    }

    fun parseSmsInput(rawText: String): List<ParsedSmsDraft> {
        val existingFingerprints = _smsEntries.value.map { it.fingerprint }.toSet()
        return SmsTransactionParser.parseBulkMessages(rawText, existingFingerprints)
    }

    fun importParsedSmsDrafts(context: Context, drafts: List<ParsedSmsDraft>): Int {
        val seenFingerprints = _smsEntries.value.map { it.fingerprint }.toMutableSet()
        val updatedCategories = _budgetCategories.value.toMutableList()
        val newEntries = mutableListOf<SmsTransactionEntry>()
        val targetMonth = _currentBudgetMonth.value

        drafts.forEach { draft ->
            if (draft.isDuplicate || draft.isNotPayment || draft.amount <= 0.0 || !seenFingerprints.add(draft.fingerprint)) {
                return@forEach
            }
            val cleanCategory = draft.suggestedCategory.trim().ifBlank {
                if (draft.type == SmsTransactionType.CREDIT) "Credit / Income" else "Shopping & Misc"
            }
            val cleanSource = draft.sourceName.trim().ifBlank { "Wallet / Bank" }
            val cleanMerchant = draft.merchant.trim().ifBlank {
                if (draft.type == SmsTransactionType.CREDIT) "Credit Deposit" else "Card / UPI Spend"
            }

            val appliedBudgetCategoryId: String? = if (draft.type == SmsTransactionType.EXPENSE) {
                val existingIndex = updatedCategories.indexOfFirst {
                    it.name.trim().equals(cleanCategory, ignoreCase = true)
                }
                if (existingIndex >= 0) {
                    val existing = updatedCategories[existingIndex]
                    updatedCategories[existingIndex] = existing.copy(
                        manualSpending = (existing.manualSpending + draft.amount).coerceAtLeast(0.0)
                    )
                    existing.id
                } else {
                    val newCatId = UUID.randomUUID().toString()
                    val defaultCap = if (_isIndianCurrency.value) 10_000.0 else 400.0
                    val isEssential = cleanCategory.equals("Housing", ignoreCase = true) ||
                        cleanCategory.equals("Utilities", ignoreCase = true) ||
                        cleanCategory.equals("Food & Dining", ignoreCase = true) ||
                        cleanCategory.equals("Transport", ignoreCase = true) ||
                        cleanCategory.equals("Debt Payment", ignoreCase = true)
                    updatedCategories.add(
                        BudgetCategoryEntry(
                            id = newCatId,
                            name = cleanCategory,
                            monthlyLimit = maxOf(draft.amount * 1.5, defaultCap),
                            manualSpending = draft.amount,
                            savingTarget = 0.0,
                            isEssential = isEssential
                        )
                    )
                    newCatId
                }
            } else {
                null
            }

            newEntries.add(
                SmsTransactionEntry(
                    id = UUID.randomUUID().toString(),
                    rawMessage = "",
                    fingerprint = draft.fingerprint,
                    type = draft.type,
                    amount = draft.amount,
                    sourceName = cleanSource,
                    merchant = cleanMerchant,
                    category = cleanCategory,
                    appliedBudgetCategoryId = appliedBudgetCategoryId,
                    yearMonth = targetMonth
                )
            )
        }

        if (newEntries.isEmpty()) return 0

        _budgetCategories.value = updatedCategories
        _smsEntries.value = newEntries + _smsEntries.value
        markExampleDataModified(context)
        refreshSmsLedgerSummaryForCurrentMonth()
        persistBudgetState(context)
        persistSmsEntries(context)
        recalculateBudget()
        return newEntries.size
    }

    fun removeSmsEntry(context: Context, entryId: String) {
        val target = _smsEntries.value.firstOrNull { it.id == entryId } ?: return
        val isCurrentMonthEntry = target.yearMonth == _currentBudgetMonth.value
        if (isCurrentMonthEntry && target.type == SmsTransactionType.EXPENSE && !target.appliedBudgetCategoryId.isNullOrBlank()) {
            _budgetCategories.value = _budgetCategories.value.map { entry ->
                if (entry.id == target.appliedBudgetCategoryId) {
                    entry.copy(manualSpending = (entry.manualSpending - target.amount).coerceAtLeast(0.0))
                } else {
                    entry
                }
            }
            persistBudgetState(context)
        }
        _smsEntries.value = _smsEntries.value.filterNot { it.id == entryId }
        markExampleDataModified(context)
        refreshSmsLedgerSummaryForCurrentMonth()
        persistSmsEntries(context)
        recalculateBudget()
    }

    private fun refreshSmsLedgerSummaryForCurrentMonth() {
        val activeMonth = _currentBudgetMonth.value
        val scopedEntries = _smsEntries.value.filter { it.yearMonth == activeMonth }
        _smsLedgerSummary.value = SmsTransactionParser.summarizeLedger(scopedEntries)
    }

    fun checkOrRolloverBudgetMonth(
        context: Context,
        targetYearMonth: String = RecurringTransactionEngine.currentYearMonth()
    ): Boolean {
        val ctx = context.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val savedMonth = prefs.getString(KEY_BUDGET_MONTH, null)
        if (savedMonth.isNullOrBlank()) {
            _currentBudgetMonth.value = targetYearMonth
            prefs.edit().putString(KEY_BUDGET_MONTH, targetYearMonth).apply()
            refreshSmsLedgerSummaryForCurrentMonth()
            return false
        }
        if (!RecurringTransactionEngine.isLaterYearMonth(targetYearMonth, savedMonth)) {
            _currentBudgetMonth.value = savedMonth
            refreshSmsLedgerSummaryForCurrentMonth()
            return false
        }

        // Archive only the saved old month; do not invent empty intermediate months
        val oldSmsCredits = _smsEntries.value
            .filter {
                it.type == SmsTransactionType.CREDIT &&
                    it.yearMonth == savedMonth &&
                    !it.category.equals("Debt Payment", ignoreCase = true)
            }
            .sumOf { it.amount }
        val oldSummary = BudgetEngine.calculateBudgetSummary(
            categories = _budgetCategories.value,
            recurringTransactions = _recurringTransactions.value,
            useRecurringIncome = _useRecurringBudgetIncome.value,
            customMonthlyIncome = _customBudgetIncome.value,
            extraCredits = oldSmsCredits
        )
        val snapshotRecord = BudgetMonthRecord(
            yearMonth = savedMonth,
            monthlyIncome = oldSummary.monthlyIncome,
            totalLimit = oldSummary.totalBudgetedLimit,
            totalSpent = oldSummary.totalEffectiveSpending,
            categories = oldSummary.categories.map {
                BudgetCategorySnapshot(
                    name = it.entry.name,
                    monthlyLimit = it.entry.monthlyLimit,
                    spent = it.effectiveSpent
                )
            }
        )
        _budgetHistory.value = (listOf(snapshotRecord) + _budgetHistory.value.filterNot { it.yearMonth == savedMonth })
            .sortedByDescending { it.yearMonth }
            .take(MAX_BUDGET_HISTORY_MONTHS)

        _budgetCategories.value = _budgetCategories.value.map { it.copy(manualSpending = 0.0) }
        _currentBudgetMonth.value = targetYearMonth
        refreshSmsLedgerSummaryForCurrentMonth()
        persistBudgetState(ctx)
        recalculateBudget()
        return true
    }

    fun onAppResumed(context: Context): Int {
        val ctx = context.applicationContext
        checkOrRolloverBudgetMonth(ctx)
        refreshProOnResume(ctx)
        return if (!_sampleDataActive.value) {
            processDueRecurringTransactions(context = ctx, requireAutoExecuteFlag = true)
        } else {
            0
        }
    }

    private fun recalculateBudget() {
        val activeMonth = _currentBudgetMonth.value
        val currentMonthSmsCredits = _smsEntries.value
            .filter {
                it.type == SmsTransactionType.CREDIT &&
                    it.yearMonth == activeMonth &&
                    !it.category.equals("Debt Payment", ignoreCase = true)
            }
            .sumOf { it.amount }
        _budgetSummary.value = BudgetEngine.calculateBudgetSummary(
            categories = _budgetCategories.value,
            recurringTransactions = _recurringTransactions.value,
            useRecurringIncome = _useRecurringBudgetIncome.value,
            customMonthlyIncome = _customBudgetIncome.value,
            extraCredits = currentMonthSmsCredits
        )
        recalculateFiScore()
    }

    fun clearRecentAchievementUnlock() {
        _recentAchievementUnlock.value = null
    }

    fun markInAppReviewPrompted(context: Context) {
        hasPromptedFirstMilestoneReview = true
        _pendingInAppReviewMilestone.value = null
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_IN_APP_REVIEW_PROMPTED, true).apply()
    }

    private fun recalculateFiScore(emitUnlockEvent: Boolean = true) {
        val currentDebt = maxOf(
            _debtAccounts.value.sumOf { it.balance.coerceAtLeast(0.0) },
            _portfolioSummary.value.totalLiabilities.coerceAtLeast(0.0)
        )
        if (currentDebt > peakDebtBalance) {
            peakDebtBalance = currentDebt
        }
        val previousUnlockedIds = _fiScoreSummary.value.achievements
            .filter { it.isUnlocked }
            .map { it.id }
            .toSet()

        val updated = FiScoreEngine.calculateScore(
            portfolioSummary = _portfolioSummary.value,
            debtAccounts = _debtAccounts.value,
            peakDebtBalance = peakDebtBalance,
            fireParams = _parameters.value,
            fireResult = _result.value,
            budgetSummary = _budgetSummary.value,
            recurringTransactions = _recurringTransactions.value,
            extraDebtPayment = _extraDebtPayment.value,
            isIndianCurrency = _isIndianCurrency.value
        )
        _fiScoreSummary.value = updated

        val suppressEvents = isHydrating || _showSetupScreen.value || _sampleDataActive.value || _showFirstLaunchDisclaimer.value
        if (emitUnlockEvent && !suppressEvents) {
            val newlyUnlocked = updated.achievements.firstOrNull {
                it.isUnlocked && !previousUnlockedIds.contains(it.id)
            }
            if (newlyUnlocked != null) {
                _recentAchievementUnlock.value = newlyUnlocked
                if (!hasPromptedFirstMilestoneReview) {
                    _pendingInAppReviewMilestone.value = newlyUnlocked
                }
            }
        }
    }

    private fun currentPlannerInputs(): PlannerInputs = PlannerInputs(
        isIndianCurrency = _isIndianCurrency.value,
        fireParameters = _parameters.value,
        monteCarloSettings = _monteCarloSettings.value,
        sipParams = _sipParams.value,
        ppfParams = _ppfParams.value,
        epfParams = _epfParams.value,
        swpParams = _swpParams.value,
        fdParams = _fdParams.value,
        goalParams = _goalParams.value,
        inflationParams = _inflationParams.value,
        taxParams = _taxParams.value,
        retirementPlanParams = _retirementPlanParams.value,
        extraDebtPayment = _extraDebtPayment.value,
        debtStrategy = _debtStrategy.value,
        portfolioProjectionYears = _portfolioProjectionYears.value
    )

    private fun scheduleSavePlannerInputs() {
        if (isHydrating) return
        val ctx = appContext ?: return
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = viewModelScope.launch {
            delay(400L)
            persistPlannerInputs(ctx)
        }
    }

    fun savePlannerInputsNow(context: Context? = null) {
        val targetCtx = context?.applicationContext ?: appContext ?: return
        appContext = targetCtx
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = null
        persistPlannerInputs(targetCtx)
    }

    private fun persistPlannerInputs(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PLANNER_INPUTS, plannerInputsAdapter.toJson(currentPlannerInputs())).apply()
    }

    private fun readDoublePref(prefs: SharedPreferences, key: String, defaultValue: Double): Double {
        if (!prefs.contains(key)) return defaultValue
        return try {
            prefs.getString(key, null)?.toDoubleOrNull() ?: defaultValue
        } catch (_: ClassCastException) {
            try {
                prefs.getFloat(key, defaultValue.toFloat()).toDouble()
            } catch (_: Exception) {
                defaultValue
            }
        }
    }

    private fun recalculateAllCalculators() {
        _sipResult.value = InvestmentEngine.calculateSip(_sipParams.value)
        _stepUpComparisonResult.value = InvestmentEngine.calculateStepUpComparison(_sipParams.value)
        _ppfResult.value = InvestmentEngine.calculatePpf(_ppfParams.value)
        _epfResult.value = InvestmentEngine.calculateEpf(_epfParams.value)
        _swpResult.value = InvestmentEngine.calculateSwp(_swpParams.value)
        _fdResult.value = InvestmentEngine.calculateFd(_fdParams.value)
        _goalResult.value = InvestmentEngine.calculateGoal(_goalParams.value)
        _inflationResult.value = InvestmentEngine.calculateInflationImpact(_inflationParams.value)
        _taxResult.value = TaxEngine.calculateTax(_taxParams.value)
        _retirementPlanResult.value = RetirementEngine.calculateRetirementPlan(_retirementPlanParams.value)
    }

    private fun persistBudgetState(context: Context) {
        val ctx = context.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_BUDGET_CATEGORIES, budgetListAdapter.toJson(_budgetCategories.value))
            .putBoolean(KEY_BUDGET_USE_RECURRING_INCOME, _useRecurringBudgetIncome.value)
            .putString(KEY_BUDGET_CUSTOM_INCOME, _customBudgetIncome.value.toString())
            .putString(KEY_BUDGET_MONTH, _currentBudgetMonth.value)
            .putString(KEY_BUDGET_HISTORY, budgetHistoryListAdapter.toJson(_budgetHistory.value))
            .apply()
    }

    private fun persistSmsEntries(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SMS_ENTRIES, smsEntryListAdapter.toJson(_smsEntries.value)).apply()
    }

    private fun persistRecurringTransactions(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_RECURRING, recurringListAdapter.toJson(_recurringTransactions.value)).apply()
    }

    private fun persistCashflowLogs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_CASHFLOW_LOGS, logListAdapter.toJson(_cashflowLogs.value)).apply()
    }

    // Debt Payoff actions
    fun addOrUpdateDebtAccount(context: Context, account: DebtAccount) {
        val idx = _debtAccounts.value.indexOfFirst { it.id == account.id }
        _debtAccounts.value = if (idx >= 0) {
            _debtAccounts.value.toMutableList().apply { set(idx, account) }
        } else {
            _debtAccounts.value + account.copy(id = UUID.randomUUID().toString())
        }
        markExampleDataModified(context)
        persistDebtAccounts(context)
        recalculateDebtPayoff()
    }

    fun removeDebtAccount(context: Context, accountId: String) {
        _debtAccounts.value = _debtAccounts.value.filterNot { it.id == accountId }
        markExampleDataModified(context)
        persistDebtAccounts(context)
        recalculateDebtPayoff()
    }

    fun importLiabilitiesToDebtTracker(context: Context): Int {
        val existingIds = _debtAccounts.value.map { it.id }.toSet()
        val imported = _liabilities.value.filter { it.balance > 0.0 && !existingIds.contains(it.id) }.map { item ->
            val estimatedApr = if (item.category.contains("Credit", ignoreCase = true)) 0.21 else item.interestRate.coerceAtLeast(0.05)
            val monthlyInterest = item.balance * (estimatedApr / 12.0)
            val estMin = maxOf(monthlyInterest * 1.35, item.balance * 0.025)
            DebtAccount(
                id = item.id,
                name = item.name,
                category = item.category,
                balance = item.balance,
                annualApr = estimatedApr,
                minimumPayment = estMin
            )
        }
        if (imported.isNotEmpty()) {
            _debtAccounts.value = _debtAccounts.value + imported
            markExampleDataModified(context)
            persistDebtAccounts(context)
            recalculateDebtPayoff()
        }
        return imported.size
    }

    fun updateExtraDebtPayment(extra: Double) {
        _extraDebtPayment.value = extra.coerceAtLeast(0.0)
        recalculateDebtPayoff()
        scheduleSavePlannerInputs()
    }

    fun selectDebtStrategy(strategy: DebtPayoffStrategy) {
        _debtStrategy.value = strategy
        recalculateDebtPayoff()
        scheduleSavePlannerInputs()
    }

    private fun recalculateDebtPayoff() {
        _debtPayoffResult.value = DebtPayoffEngine.calculateDebtPayoff(
            accounts = _debtAccounts.value,
            extraMonthlyPayment = _extraDebtPayment.value,
            selectedStrategy = _debtStrategy.value
        )
        recalculateFiScore()
    }

    private fun persistDebtAccounts(context: Context) {
        val ctx = context.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val json = debtListAdapter.toJson(_debtAccounts.value)
        val currentDebt = maxOf(_debtAccounts.value.sumOf { it.balance }, _liabilities.value.sumOf { it.balance })
        if (currentDebt > peakDebtBalance) peakDebtBalance = currentDebt
        prefs.edit()
            .putString(KEY_DEBTS, json)
            .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
            .apply()
    }

    fun addOrUpdateHolding(context: Context, holding: AssetHolding) {
        val existingIndex = _holdings.value.indexOfFirst { it.id == holding.id }
        _holdings.value = if (existingIndex >= 0) {
            _holdings.value.toMutableList().apply { set(existingIndex, holding) }
        } else {
            _holdings.value + holding.copy(id = UUID.randomUUID().toString())
        }
        markExampleDataModified(context)
        persistHoldings(context)
        recalculatePortfolio()
    }

    fun updateHoldingMarketValueOrPrice(context: Context, holdingId: String, newMarketInput: Double) {
        val safeVal = newMarketInput.coerceAtLeast(0.0)
        _holdings.value = _holdings.value.map { h ->
            if (h.id != holdingId) h
            else if (h.quantity > 0.0 && h.currentMarketPrice > 0.0) {
                h.copy(
                    currentMarketPrice = safeVal,
                    currentValue = h.quantity * safeVal
                )
            } else {
                h.copy(currentValue = safeVal)
            }
        }
        markExampleDataModified(context)
        persistHoldings(context)
        recalculatePortfolio()
    }

    fun removeHolding(context: Context, holdingId: String) {
        _holdings.value = _holdings.value.filterNot { it.id == holdingId }
        markExampleDataModified(context)
        persistHoldings(context)
        recalculatePortfolio()
    }

    fun addOrUpdateLiability(context: Context, liability: LiabilityItem) {
        val idx = _liabilities.value.indexOfFirst { it.id == liability.id }
        _liabilities.value = if (idx >= 0) {
            _liabilities.value.toMutableList().apply { set(idx, liability) }
        } else {
            _liabilities.value + liability.copy(id = UUID.randomUUID().toString())
        }
        markExampleDataModified(context)
        persistLiabilities(context)
        recalculatePortfolio()
    }

    fun removeLiability(context: Context, liabilityId: String) {
        _liabilities.value = _liabilities.value.filterNot { it.id == liabilityId }
        markExampleDataModified(context)
        persistLiabilities(context)
        recalculatePortfolio()
    }

    fun applyPortfolioPreset(context: Context, presetName: String) {
        val m = if (_isIndianCurrency.value) 25.0 else 1.0
        _holdings.value = when (presetName) {
            "Growth" -> listOf(
                AssetHolding(UUID.randomUUID().toString(), "S&P 500 Index ETF", AssetType.EQUITY, 60_000.0 * m, 1_400.0 * m, 0.12, 0.125, symbol = "VOO", quantity = 120.0, avgBuyPrice = 420.0 * m, currentMarketPrice = 500.0 * m, investedCost = 50_400.0 * m),
                AssetHolding(UUID.randomUUID().toString(), "Flexi-Cap Mutual Fund", AssetType.MUTUAL_FUND, 35_000.0 * m, 900.0 * m, 0.115, 0.125, symbol = "FLEXI", quantity = 350.0, avgBuyPrice = 85.0 * m, currentMarketPrice = 100.0 * m, investedCost = 29_750.0 * m),
                AssetHolding(UUID.randomUUID().toString(), "Emergency FD", AssetType.FIXED_DEPOSIT, 15_000.0 * m, 200.0 * m, 0.068, 0.25, symbol = "FD", investedCost = 14_200.0 * m)
            )
            "Conservative" -> listOf(
                AssetHolding(UUID.randomUUID().toString(), "High-Yield Fixed Deposit", AssetType.FIXED_DEPOSIT, 65_000.0 * m, 1_000.0 * m, 0.072, 0.30, symbol = "FD", investedCost = 60_000.0 * m),
                AssetHolding(UUID.randomUUID().toString(), "AAA Corporate & Govt Bonds", AssetType.BONDS, 40_000.0 * m, 700.0 * m, 0.078, 0.20, symbol = "BND", quantity = 400.0, avgBuyPrice = 96.0 * m, currentMarketPrice = 100.0 * m, investedCost = 38_400.0 * m),
                AssetHolding(UUID.randomUUID().toString(), "Large-Cap Mutual Fund", AssetType.MUTUAL_FUND, 25_000.0 * m, 500.0 * m, 0.105, 0.125, symbol = "LCAP", quantity = 250.0, avgBuyPrice = 90.0 * m, currentMarketPrice = 100.0 * m, investedCost = 22_500.0 * m)
            )
            else -> defaultHoldings(_isIndianCurrency.value)
        }
        markExampleDataModified(context)
        persistHoldings(context)
        recalculatePortfolio()
    }

    fun updatePortfolioProjectionYears(years: Int) {
        _portfolioProjectionYears.value = years.coerceIn(1, 40)
        recalculatePortfolio()
        scheduleSavePlannerInputs()
    }

    fun syncPortfolioToFire() {
        val summary = _portfolioSummary.value
        val current = _parameters.value
        updateParameters(
            current.copy(
                currentSavings = summary.netWorth.coerceAtLeast(0.0),
                monthlySip = summary.totalMonthlyContribution,
                expectedReturn = summary.weightedExpectedReturn.coerceIn(0.01, 0.25),
                taxRate = summary.weightedTaxRate.coerceIn(0.0, 0.50)
            )
        )
        _selectedTab.value = AppTab.FIRE
    }

    private fun recalculatePortfolio() {
        _portfolioSummary.value = InvestmentEngine.calculatePortfolio(
            _holdings.value,
            _portfolioProjectionYears.value,
            _liabilities.value
        )
        recalculateFiScore()
    }

    fun generateCsvContent(scope: CsvExportScope): String {
        val portfolioCsv = CsvExportService.buildPortfolioCsv(
            holdings = _holdings.value,
            liabilities = _liabilities.value,
            summary = _portfolioSummary.value,
            projectionYears = _portfolioProjectionYears.value,
            isIndianCurrency = _isIndianCurrency.value
        )
        val projectionsCsv = CsvExportService.buildSavingsProjectionsCsv(
            fireParams = _parameters.value,
            fireResult = _result.value,
            monteCarloResult = _monteCarloResult.value,
            sipParams = _sipParams.value,
            sipResult = _sipResult.value,
            swpParams = _swpParams.value,
            swpResult = _swpResult.value,
            fdParams = _fdParams.value,
            fdResult = _fdResult.value,
            goalParams = _goalParams.value,
            goalResult = _goalResult.value,
            inflationParams = _inflationParams.value,
            inflationResult = _inflationResult.value,
            isIndianCurrency = _isIndianCurrency.value,
            debtPayoffResult = _debtPayoffResult.value,
            taxParams = _taxParams.value,
            taxResult = _taxResult.value,
            retirementParams = _retirementPlanParams.value,
            retirementResult = _retirementPlanResult.value,
            recurringSummary = _cashflowSummary.value,
            recurringTransactions = _recurringTransactions.value,
            budgetSummary = _budgetSummary.value,
            fiScoreSummary = _fiScoreSummary.value,
            smsEntries = _smsEntries.value,
            smsLedgerSummary = _smsLedgerSummary.value
        )
        return when (scope) {
            CsvExportScope.PORTFOLIO -> portfolioCsv
            CsvExportScope.PROJECTIONS -> projectionsCsv
            CsvExportScope.FULL_BACKUP -> "$portfolioCsv\n$projectionsCsv"
        }
    }

    private fun persistHoldings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val json = holdingListAdapter.toJson(_holdings.value)
        prefs.edit().putString(KEY_HOLDINGS, json).apply()
    }

    private fun persistLiabilities(context: Context) {
        val ctx = context.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
        val json = liabilityListAdapter.toJson(_liabilities.value)
        val currentDebt = maxOf(_debtAccounts.value.sumOf { it.balance }, _liabilities.value.sumOf { it.balance })
        if (currentDebt > peakDebtBalance) peakDebtBalance = currentDebt
        prefs.edit()
            .putString(KEY_LIABILITIES, json)
            .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
            .apply()
    }

    // Currency formatting
    private fun normalizeZeroCurrency(amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        return if (abs(amount) < 0.5 || kotlin.math.round(amount) == 0.0) 0.0 else amount
    }

    fun formatCurrency(amount: Double, forceIndian: Boolean = _isIndianCurrency.value): String {
        val safeAmount = normalizeZeroCurrency(amount)
        val formatter = if (forceIndian) {
            NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        } else {
            NumberFormat.getCurrencyInstance(Locale.US)
        }
        formatter.maximumFractionDigits = 0
        return formatter.format(safeAmount)
    }

    fun formatShortCurrency(amount: Double, forceIndian: Boolean = _isIndianCurrency.value): String {
        val safeAmount = normalizeZeroCurrency(amount)
        val sign = if (safeAmount < 0.0) "-" else ""
        val value = abs(safeAmount)
        val symbol = if (forceIndian) "₹" else "$"

        return if (forceIndian) {
            when {
                value >= 1_00_00_000.0 -> "$sign$symbol${String.format(Locale.US, "%.2f", value / 1_00_00_000.0)} Cr"
                value >= 1_00_000.0 -> "$sign$symbol${String.format(Locale.US, "%.2f", value / 1_00_000.0)} L"
                else -> {
                    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
                    fmt.format(safeAmount)
                }
            }
        } else {
            when {
                value >= 1_000_000.0 -> "$sign$symbol${String.format(Locale.US, "%.2f", value / 1_000_000.0)}M"
                value >= 1_000.0 -> "$sign$symbol${String.format(Locale.US, "%.1f", value / 1_000.0)}k"
                else -> {
                    val fmt = NumberFormat.getCurrencyInstance(Locale.US).apply { maximumFractionDigits = 0 }
                    fmt.format(safeAmount)
                }
            }
        }
    }

    // Profiles persistence (Free tier up to 2 scenarios; Pro is unlimited)
    fun refreshSavedProfiles(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        _savedProfileNames.value = prefs.all.keys.sorted()
    }

    fun saveProfile(context: Context, profileName: String): Boolean {
        val cleanName = profileName.trim().ifEmpty { "Scenario ${_savedProfileNames.value.size + 1}" }
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        val existingKeys = prefs.all.keys
        val isOverwriting = existingKeys.contains(cleanName)
        if (!_proState.value.isProUnlocked && !isOverwriting && existingKeys.size >= FREE_SCENARIO_LIMIT) {
            maybeTriggerDailyPaywall(context)
            return false
        }
        val json = moshi.adapter(FireParameters::class.java).toJson(_parameters.value)
        prefs.edit().putString(cleanName, json).apply()
        refreshSavedProfiles(context)
        return true
    }

    fun loadProfile(context: Context, profileName: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        val json = prefs.getString(profileName, null) ?: return false
        return try {
            val params = moshi.adapter(FireParameters::class.java).fromJson(json)
            if (params != null) {
                updateParameters(params)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun deleteProfile(context: Context, profileName: String) {
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        prefs.edit().remove(profileName).apply()
        refreshSavedProfiles(context)
    }

    fun getSavedProfiles(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        return prefs.all.keys.sorted()
    }

    suspend fun compareSavedScenarios(
        context: Context,
        names: List<String> = _savedProfileNames.value.take(3)
    ): List<SavedScenarioComparisonItem> {
        val prefs = context.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        val adapter = moshi.adapter(FireParameters::class.java)
        val incomeRef = _cashflowSummary.value.totalMonthlyIncome.coerceAtLeast(1.0)
        return names.take(3).mapNotNull { name ->
            val raw = prefs.getString(name, null) ?: return@mapNotNull null
            val params = try {
                adapter.fromJson(raw)
            } catch (_: Exception) {
                null
            } ?: return@mapNotNull null
            val fireRes = FireEngine.calculateFire(params)
            val earliestAge = FireEngine.earliestFireAge(params)
            val cfg = _monteCarloSettings.value
            val mcRes = FireEngine.runMonteCarloSimulation(
                params = params,
                startBalance = fireRes.netAccumulated,
                iterations = cfg.iterations,
                returnVolatility = cfg.returnVolatility,
                inflationVolatility = cfg.inflationVolatility,
                random = Random(name.hashCode())
            )
            val savingsRate = ((params.monthlySip / incomeRef) * 100.0).coerceIn(0.0, 100.0)
            SavedScenarioComparisonItem(
                name = name,
                params = params,
                targetFireNumber = fireRes.targetFireNumber,
                netProjected = fireRes.netAccumulated,
                fireAge = earliestAge,
                savingsRatePercent = savingsRate,
                monteCarloSuccessPercent = mcRes.longevityProbability
            )
        }
    }

    // Pro Full JSON Backup & Restore (Offline via SAF)
    fun exportFullBackupJson(context: Context): String {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
        val adapter = moshi.adapter(FireParameters::class.java)
        val profilesMap = linkedMapOf<String, FireParameters>()
        prefs.all.keys.sorted().forEach { name ->
            val json = prefs.getString(name, null)
            if (json != null) {
                try {
                    adapter.fromJson(json)?.let { profilesMap[name] = it }
                } catch (_: Exception) {
                }
            }
        }
        val backup = AegisFullBackup(
            schemaVersion = 2,
            isIndianCurrency = _isIndianCurrency.value,
            fireParameters = _parameters.value,
            monteCarloSettings = _monteCarloSettings.value,
            plannerInputs = currentPlannerInputs(),
            peakDebtBalance = peakDebtBalance,
            holdings = _holdings.value,
            liabilities = _liabilities.value,
            debtAccounts = _debtAccounts.value,
            recurringTransactions = _recurringTransactions.value,
            cashflowLogs = _cashflowLogs.value,
            budgetCategories = _budgetCategories.value,
            useRecurringBudgetIncome = _useRecurringBudgetIncome.value,
            customBudgetIncome = _customBudgetIncome.value,
            smsEntries = _smsEntries.value.map { it.copy(rawMessage = "") },
            bookmarkedTipIds = _bookmarkedTipIds.value.sorted(),
            savedProfiles = profilesMap,
            budgetMonth = _currentBudgetMonth.value,
            budgetHistory = _budgetHistory.value
        )
        return JsonBackupService.serializeBackup(backup)
    }

    fun restoreFromBackup(context: Context, backup: AegisFullBackup) {
        val appCtx = context.applicationContext
        appContext = appCtx
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = null
        isHydrating = true
        try {
            val inputs = backup.plannerInputs
            val isIndian = inputs?.isIndianCurrency ?: backup.isIndianCurrency
            _isIndianCurrency.value = isIndian
            val restoredFireParams = (inputs?.fireParameters ?: backup.fireParameters).let {
                it.copy(targetAge = it.targetAge.coerceAtLeast(it.currentAge + 1))
            }
            _parameters.value = restoredFireParams
            _monteCarloSettings.value = inputs?.monteCarloSettings ?: backup.monteCarloSettings
            _sipParams.value = inputs?.sipParams ?: defaultSipParams(isIndian)
            _ppfParams.value = inputs?.ppfParams ?: PpfParams()
            _epfParams.value = inputs?.epfParams ?: EpfParams()
            _swpParams.value = inputs?.swpParams ?: defaultSwpParams(isIndian)
            _fdParams.value = inputs?.fdParams ?: defaultFdParams(isIndian)
            _goalParams.value = inputs?.goalParams ?: defaultGoalParams(isIndian)
            _inflationParams.value = inputs?.inflationParams ?: defaultInflationParams(isIndian)
            _taxParams.value = inputs?.taxParams ?: defaultTaxParams(isIndian)
            _retirementPlanParams.value = inputs?.retirementPlanParams ?: defaultRetirementParams(isIndian)
            _extraDebtPayment.value = (inputs?.extraDebtPayment ?: 0.0).coerceAtLeast(0.0)
            _debtStrategy.value = inputs?.debtStrategy ?: DebtPayoffStrategy.AVALANCHE
            _portfolioProjectionYears.value = (inputs?.portfolioProjectionYears ?: 10).coerceIn(1, 40)

            _holdings.value = backup.holdings
            _liabilities.value = backup.liabilities
            _debtAccounts.value = backup.debtAccounts
            _recurringTransactions.value = backup.recurringTransactions
            _cashflowLogs.value = backup.cashflowLogs
            _budgetCategories.value = backup.budgetCategories
            _useRecurringBudgetIncome.value = backup.useRecurringBudgetIncome
            _customBudgetIncome.value = backup.customBudgetIncome.coerceAtLeast(0.0)
            _currentBudgetMonth.value = backup.budgetMonth?.takeIf { it.isNotBlank() }
                ?: RecurringTransactionEngine.currentYearMonth()
            _budgetHistory.value = backup.budgetHistory
                .sortedByDescending { it.yearMonth }
                .take(MAX_BUDGET_HISTORY_MONTHS)
            val cleanedSms = backup.smsEntries.map { entry ->
                val normalizedMonth = entry.yearMonth.ifBlank {
                    RecurringTransactionEngine.yearMonthFromMillis(entry.importedAtMillis)
                }
                entry.copy(rawMessage = "", yearMonth = normalizedMonth)
            }
            _smsEntries.value = cleanedSms
            refreshSmsLedgerSummaryForCurrentMonth()
            _bookmarkedTipIds.value = backup.bookmarkedTipIds.toSet()

            val restoredDebtFloor = maxOf(
                backup.debtAccounts.sumOf { it.balance.coerceAtLeast(0.0) },
                backup.liabilities.sumOf { it.balance.coerceAtLeast(0.0) }
            )
            peakDebtBalance = maxOf(backup.peakDebtBalance ?: 0.0, restoredDebtFloor)

            _showSetupScreen.value = false
            _sampleDataActive.value = false
            exampleBaselineModified = false

            persistPlannerInputs(appCtx)
            persistHoldings(appCtx)
            persistLiabilities(appCtx)
            persistDebtAccounts(appCtx)
            persistRecurringTransactions(appCtx)
            persistCashflowLogs(appCtx)
            persistBudgetState(appCtx)
            persistSmsEntries(appCtx)

            val portfolioPrefs = appCtx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
            portfolioPrefs.edit()
                .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
                .putString(KEY_BOOKMARKED_TIPS, backup.bookmarkedTipIds.joinToString(","))
                .putBoolean(KEY_SETUP_DONE, true)
                .putBoolean(KEY_SAMPLE_DATA_ACTIVE, false)
                .putBoolean(KEY_EXAMPLE_MODIFIED, false)
                .apply()

            val profilePrefs = appCtx.getSharedPreferences(PREFS_PROFILES, Context.MODE_PRIVATE)
            val paramAdapter = moshi.adapter(FireParameters::class.java)
            val profileEditor = profilePrefs.edit().clear()
            backup.savedProfiles.forEach { (name, fireParams) ->
                profileEditor.putString(name, paramAdapter.toJson(fireParams))
            }
            profileEditor.apply()
            refreshSavedProfiles(appCtx)

            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)
            _recentAchievementUnlock.value = null
            _pendingInAppReviewMilestone.value = null
        } finally {
            isHydrating = false
        }
    }

    // Initial Setup & Example Mode Flows
    fun applyCustomSetup(
        context: Context,
        isIndianCurrency: Boolean,
        currentAge: Int,
        targetAge: Int,
        monthlyExpense: Double,
        currentSavings: Double,
        monthlySip: Double
    ) {
        val appCtx = context.applicationContext
        appContext = appCtx
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = null
        isHydrating = true
        try {
            val safeAge = currentAge.coerceIn(18, 85)
            val safeTargetAge = targetAge.coerceIn(safeAge + 1, 95)
            val safeExpense = monthlyExpense.coerceAtLeast(0.0)
            val safeSavings = currentSavings.coerceAtLeast(0.0)
            val safeSip = monthlySip.coerceAtLeast(0.0)

            _isIndianCurrency.value = isIndianCurrency
            _parameters.value = defaultFireParameters(isIndianCurrency).copy(
                currentAge = safeAge,
                targetAge = safeTargetAge,
                currentSavings = safeSavings,
                monthlySip = safeSip,
                monthlyExpense = safeExpense
            )
            _monteCarloSettings.value = MonteCarloSettings()
            _sipParams.value = defaultSipParams(isIndianCurrency)
            _ppfParams.value = PpfParams()
            _epfParams.value = EpfParams()
            _swpParams.value = defaultSwpParams(isIndianCurrency)
            _fdParams.value = defaultFdParams(isIndianCurrency)
            _goalParams.value = defaultGoalParams(isIndianCurrency)
            _inflationParams.value = defaultInflationParams(isIndianCurrency)
            _taxParams.value = defaultTaxParams(isIndianCurrency)

            val defaultRet = defaultRetirementParams(isIndianCurrency)
            val safeRetAge = defaultRet.retirementAge.coerceAtLeast(safeAge + 1).coerceAtMost(95)
            val safeLife = defaultRet.lifeExpectancy.coerceAtLeast(safeRetAge + 1)
            _retirementPlanParams.value = defaultRet.copy(
                currentAge = safeAge,
                retirementAge = safeRetAge,
                lifeExpectancy = safeLife,
                currentRetirementSavings = safeSavings,
                targetMonthlyExpensesToday = safeExpense
            )

            _holdings.value = emptyList()
            _liabilities.value = emptyList()
            _debtAccounts.value = emptyList()
            _extraDebtPayment.value = 0.0
            _debtStrategy.value = DebtPayoffStrategy.AVALANCHE
            _portfolioProjectionYears.value = 10
            _recurringTransactions.value = emptyList()
            _cashflowLogs.value = emptyList()
            _budgetCategories.value = emptyBudgetCategories()
            _useRecurringBudgetIncome.value = true
            _customBudgetIncome.value = 0.0
            _currentBudgetMonth.value = RecurringTransactionEngine.currentYearMonth()
            _budgetHistory.value = emptyList()
            _smsEntries.value = emptyList()
            refreshSmsLedgerSummaryForCurrentMonth()
            peakDebtBalance = 0.0

            _showSetupScreen.value = false
            _sampleDataActive.value = false
            exampleBaselineModified = false

            persistPlannerInputs(appCtx)
            persistHoldings(appCtx)
            persistLiabilities(appCtx)
            persistDebtAccounts(appCtx)
            persistRecurringTransactions(appCtx)
            persistCashflowLogs(appCtx)
            persistBudgetState(appCtx)
            persistSmsEntries(appCtx)

            val prefs = appCtx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_SETUP_DONE, true)
                .putBoolean(KEY_SAMPLE_DATA_ACTIVE, false)
                .putBoolean(KEY_EXAMPLE_MODIFIED, false)
                .putString(KEY_PEAK_DEBT_BALANCE, "0.0")
                .apply()

            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)
            _recentAchievementUnlock.value = null
            _pendingInAppReviewMilestone.value = null
        } finally {
            isHydrating = false
        }
    }

    fun chooseExampleMode(context: Context, isIndianCurrency: Boolean = _isIndianCurrency.value) {
        val appCtx = context.applicationContext
        appContext = appCtx
        savePlannerInputsJob?.cancel()
        savePlannerInputsJob = null
        isHydrating = true
        try {
            _isIndianCurrency.value = isIndianCurrency
            _parameters.value = defaultFireParameters(isIndianCurrency)
            _monteCarloSettings.value = MonteCarloSettings()
            _sipParams.value = defaultSipParams(isIndianCurrency)
            _ppfParams.value = PpfParams()
            _epfParams.value = EpfParams()
            _swpParams.value = defaultSwpParams(isIndianCurrency)
            _fdParams.value = defaultFdParams(isIndianCurrency)
            _goalParams.value = defaultGoalParams(isIndianCurrency)
            _inflationParams.value = defaultInflationParams(isIndianCurrency)
            _taxParams.value = defaultTaxParams(isIndianCurrency)
            _retirementPlanParams.value = defaultRetirementParams(isIndianCurrency)
            _extraDebtPayment.value = if (isIndianCurrency) 8_750.0 else 350.0
            _debtStrategy.value = DebtPayoffStrategy.AVALANCHE
            _portfolioProjectionYears.value = 10

            _holdings.value = defaultHoldings(isIndianCurrency)
            _liabilities.value = emptyList()
            _debtAccounts.value = defaultDebtAccounts(isIndianCurrency)
            _recurringTransactions.value = defaultRecurringTransactions(isIndianCurrency)
            _cashflowLogs.value = emptyList()
            _budgetCategories.value = defaultBudgetCategories(isIndianCurrency)
            _useRecurringBudgetIncome.value = true
            _customBudgetIncome.value = if (isIndianCurrency) 187_500.0 else 7_500.0
            _currentBudgetMonth.value = RecurringTransactionEngine.currentYearMonth()
            _budgetHistory.value = emptyList()
            _smsEntries.value = emptyList()
            refreshSmsLedgerSummaryForCurrentMonth()
            peakDebtBalance = _debtAccounts.value.sumOf { it.balance.coerceAtLeast(0.0) }

            _showSetupScreen.value = false
            _sampleDataActive.value = true
            exampleBaselineModified = false

            persistPlannerInputs(appCtx)
            persistHoldings(appCtx)
            persistLiabilities(appCtx)
            persistDebtAccounts(appCtx)
            persistRecurringTransactions(appCtx)
            persistCashflowLogs(appCtx)
            persistBudgetState(appCtx)
            persistSmsEntries(appCtx)

            val prefs = appCtx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_SETUP_DONE, true)
                .putBoolean(KEY_SAMPLE_DATA_ACTIVE, true)
                .putBoolean(KEY_EXAMPLE_MODIFIED, false)
                .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
                .apply()

            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)
            _recentAchievementUnlock.value = null
            _pendingInAppReviewMilestone.value = null
        } finally {
            isHydrating = false
        }
    }

    fun reopenSetupFromSampleBanner() {
        _showSetupScreen.value = true
    }

    fun closeSetupScreen() {
        _showSetupScreen.value = false
    }

    fun hasModifiedExampleData(): Boolean = _sampleDataActive.value && exampleBaselineModified

    private fun markExampleDataModified(context: Context?) {
        if (!_sampleDataActive.value || isHydrating) return
        exampleBaselineModified = true
        val ctx = context?.applicationContext ?: appContext ?: return
        ctx.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_EXAMPLE_MODIFIED, true)
            .apply()
    }

    @VisibleForTesting
    fun loadExampleDataForTest(
        context: Context? = null,
        isIndian: Boolean = localeIsIndia,
        markSampleMode: Boolean = false
    ) {
        isHydrating = true
        try {
            _isIndianCurrency.value = isIndian
            _parameters.value = defaultFireParameters(isIndian)
            _sipParams.value = defaultSipParams(isIndian)
            _swpParams.value = defaultSwpParams(isIndian)
            _fdParams.value = defaultFdParams(isIndian)
            _goalParams.value = defaultGoalParams(isIndian)
            _inflationParams.value = defaultInflationParams(isIndian)
            _taxParams.value = defaultTaxParams(isIndian)
            _retirementPlanParams.value = defaultRetirementParams(isIndian)
            _holdings.value = defaultHoldings(isIndian)
            _liabilities.value = emptyList()
            _debtAccounts.value = defaultDebtAccounts(isIndian)
            _extraDebtPayment.value = if (isIndian) 8_750.0 else 350.0
            _recurringTransactions.value = defaultRecurringTransactions(isIndian)
            _cashflowLogs.value = emptyList()
            _budgetCategories.value = defaultBudgetCategories(isIndian)
            _useRecurringBudgetIncome.value = true
            _customBudgetIncome.value = if (isIndian) 187_500.0 else 7_500.0
            _currentBudgetMonth.value = RecurringTransactionEngine.currentYearMonth()
            _budgetHistory.value = emptyList()
            _smsEntries.value = emptyList()
            refreshSmsLedgerSummaryForCurrentMonth()
            peakDebtBalance = _debtAccounts.value.sumOf { it.balance.coerceAtLeast(0.0) }
            _showSetupScreen.value = false
            _sampleDataActive.value = markSampleMode
            exampleBaselineModified = false
            if (context != null) {
                appContext = context.applicationContext
                persistPlannerInputs(context)
                persistHoldings(context)
                persistLiabilities(context)
                persistDebtAccounts(context)
                persistRecurringTransactions(context)
                persistCashflowLogs(context)
                persistBudgetState(context)
                persistSmsEntries(context)
                context.getSharedPreferences(PREFS_PORTFOLIO, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_SETUP_DONE, true)
                    .putBoolean(KEY_SAMPLE_DATA_ACTIVE, markSampleMode)
                    .putBoolean(KEY_EXAMPLE_MODIFIED, false)
                    .putBoolean(KEY_DISCLAIMER_ACCEPTED, true)
                    .putString(KEY_PEAK_DEBT_BALANCE, peakDebtBalance.toString())
                    .apply()
            }
            recalculateAllCalculators()
            recalculateFire(emitUnlockEvent = false)
            recalculateCashflow()
            recalculateDebtPayoff()
            recalculatePortfolio()
            recalculateFiScore(emitUnlockEvent = false)
            _recentAchievementUnlock.value = null
            _pendingInAppReviewMilestone.value = null
        } finally {
            isHydrating = false
        }
    }

    private fun emptyBudgetCategories(): List<BudgetCategoryEntry> = listOf(
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Housing",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = true
        ),
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Food & Dining",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = true
        ),
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Utilities",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = true
        ),
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Debt Payment",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = true
        ),
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Investment SIP",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = false
        ),
        BudgetCategoryEntry(
            id = UUID.randomUUID().toString(),
            name = "Subscription",
            monthlyLimit = 0.0,
            manualSpending = 0.0,
            savingTarget = 0.0,
            isEssential = false
        )
    )

    private fun defaultHoldings(isIndian: Boolean): List<AssetHolding> {
        val m = if (isIndian) 25.0 else 1.0
        return listOf(
            AssetHolding(
                id = UUID.randomUUID().toString(),
                name = "Core Equity Mutual Fund",
                assetType = AssetType.MUTUAL_FUND,
                currentValue = 45_000.0 * m,
                monthlyContribution = 1_100.0 * m,
                expectedReturn = 0.115,
                taxRate = 0.125,
                symbol = "MF-EQ",
                quantity = 300.0,
                avgBuyPrice = 125.0 * m,
                currentMarketPrice = 150.0 * m,
                investedCost = 37_500.0 * m
            ),
            AssetHolding(
                id = UUID.randomUUID().toString(),
                name = "Direct Equities / Index ETF",
                assetType = AssetType.EQUITY,
                currentValue = 30_000.0 * m,
                monthlyContribution = 500.0 * m,
                expectedReturn = 0.12,
                taxRate = 0.125,
                symbol = "VTI",
                quantity = 100.0,
                avgBuyPrice = 240.0 * m,
                currentMarketPrice = 300.0 * m,
                investedCost = 24_000.0 * m
            ),
            AssetHolding(
                id = UUID.randomUUID().toString(),
                name = "Bank Fixed Deposit",
                assetType = AssetType.FIXED_DEPOSIT,
                currentValue = 20_000.0 * m,
                monthlyContribution = 250.0 * m,
                expectedReturn = 0.07,
                taxRate = 0.25,
                symbol = "FD",
                investedCost = 18_800.0 * m
            ),
            AssetHolding(
                id = UUID.randomUUID().toString(),
                name = "Treasury & Corporate Bonds",
                assetType = AssetType.BONDS,
                currentValue = 15_000.0 * m,
                monthlyContribution = 200.0 * m,
                expectedReturn = 0.075,
                taxRate = 0.20,
                symbol = "AGG",
                quantity = 150.0,
                avgBuyPrice = 98.0 * m,
                currentMarketPrice = 100.0 * m,
                investedCost = 14_700.0 * m
            )
        )
    }

    private fun defaultDebtAccounts(isIndian: Boolean): List<DebtAccount> {
        val m = if (isIndian) 25.0 else 1.0
        return listOf(
            DebtAccount(
                id = UUID.randomUUID().toString(),
                name = "Rewards Credit Card",
                category = "Credit Card",
                balance = 6_500.0 * m,
                annualApr = 0.219,
                minimumPayment = 195.0 * m
            ),
            DebtAccount(
                id = UUID.randomUUID().toString(),
                name = "Auto Loan",
                category = "Auto Loan",
                balance = 14_000.0 * m,
                annualApr = 0.068,
                minimumPayment = 320.0 * m
            ),
            DebtAccount(
                id = UUID.randomUUID().toString(),
                name = "Student / Personal Loan",
                category = "Personal Loan",
                balance = 4_200.0 * m,
                annualApr = 0.095,
                minimumPayment = 135.0 * m
            )
        )
    }

    private fun defaultRecurringTransactions(isIndian: Boolean): List<RecurringTransaction> {
        val m = if (isIndian) 25.0 else 1.0
        val currentCycle = RecurringTransactionEngine.currentYearMonth()
        return listOf(
            RecurringTransaction(
                id = UUID.randomUUID().toString(),
                title = "Monthly Salary",
                amount = 7_500.0 * m,
                type = RecurringType.INCOME,
                category = "Salary",
                dayOfMonth = 1,
                frequency = RecurringFrequency.MONTHLY,
                targetLink = RecurringTargetLink.GENERAL,
                isActive = true,
                autoExecuteOnDue = true,
                lastProcessedYearMonth = currentCycle
            ),
            RecurringTransaction(
                id = UUID.randomUUID().toString(),
                title = "Core Equity Auto-SIP",
                amount = 1_100.0 * m,
                type = RecurringType.EXPENSE,
                category = "Investment SIP",
                dayOfMonth = 5,
                frequency = RecurringFrequency.MONTHLY,
                targetLink = RecurringTargetLink.PORTFOLIO_SIP,
                isActive = true,
                autoExecuteOnDue = true,
                lastProcessedYearMonth = currentCycle
            ),
            RecurringTransaction(
                id = UUID.randomUUID().toString(),
                title = "Living & Housing Expenses",
                amount = 3_600.0 * m,
                type = RecurringType.EXPENSE,
                category = "Housing",
                dayOfMonth = 3,
                frequency = RecurringFrequency.MONTHLY,
                targetLink = RecurringTargetLink.GENERAL,
                isActive = true,
                autoExecuteOnDue = true,
                lastProcessedYearMonth = currentCycle
            ),
            RecurringTransaction(
                id = UUID.randomUUID().toString(),
                title = "Extra Debt Accelerator",
                amount = 350.0 * m,
                type = RecurringType.EXPENSE,
                category = "Debt Payment",
                dayOfMonth = 10,
                frequency = RecurringFrequency.MONTHLY,
                targetLink = RecurringTargetLink.DEBT_PAYMENT,
                isActive = true,
                autoExecuteOnDue = true,
                lastProcessedYearMonth = currentCycle
            )
        )
    }

    private fun defaultBudgetCategories(isIndian: Boolean): List<BudgetCategoryEntry> {
        val m = if (isIndian) 25.0 else 1.0
        return listOf(
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Housing",
                monthlyLimit = 3_800.0 * m,
                manualSpending = 0.0,
                savingTarget = 200.0 * m,
                isEssential = true
            ),
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Food & Dining",
                monthlyLimit = 750.0 * m,
                manualSpending = 480.0 * m,
                savingTarget = 150.0 * m,
                isEssential = true
            ),
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Utilities",
                monthlyLimit = 300.0 * m,
                manualSpending = 190.0 * m,
                savingTarget = 50.0 * m,
                isEssential = true
            ),
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Debt Payment",
                monthlyLimit = 450.0 * m,
                manualSpending = 0.0,
                savingTarget = 100.0 * m,
                isEssential = true
            ),
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Investment SIP",
                monthlyLimit = 1_200.0 * m,
                manualSpending = 0.0,
                savingTarget = 100.0 * m,
                isEssential = false
            ),
            BudgetCategoryEntry(
                id = UUID.randomUUID().toString(),
                name = "Subscription",
                monthlyLimit = 250.0 * m,
                manualSpending = 135.0 * m,
                savingTarget = 75.0 * m,
                isEssential = false
            )
        )
    }

    private fun defaultFireParameters(isIndian: Boolean): FireParameters =
        if (isIndian) {
            FireParameters(
                currentAge = 30,
                targetAge = 50,
                currentSavings = 25_00_000.0,
                monthlySip = 50_000.0,
                stepUpRate = 0.06,
                expectedReturn = 0.11,
                inflationRate = 0.06,
                taxRate = 0.125,
                monthlyExpense = 75_000.0,
                safeWithdrawalRate = 0.04
            )
        } else {
            FireParameters()
        }

    private fun defaultSipParams(isIndian: Boolean): SipParams =
        if (isIndian) {
            SipParams(
                lumpsum = 5_00_000.0,
                monthlySip = 25_000.0,
                annualStepUpRate = 0.10,
                expectedReturn = 0.12,
                years = 15,
                inflationRate = 0.06
            )
        } else {
            SipParams()
        }

    private fun defaultSwpParams(isIndian: Boolean): SwpParams =
        if (isIndian) {
            SwpParams(
                initialCorpus = 1_25_00_000.0,
                monthlyWithdrawal = 75_000.0,
                annualWithdrawalStepUp = 0.06,
                expectedReturn = 0.085,
                years = 25
            )
        } else {
            SwpParams()
        }

    private fun defaultFdParams(isIndian: Boolean): FdParams =
        if (isIndian) {
            FdParams(principal = 10_00_000.0, annualRate = 0.0725, years = 5)
        } else {
            FdParams()
        }

    private fun defaultGoalParams(isIndian: Boolean): GoalParams =
        if (isIndian) {
            GoalParams(targetGoal = 50_00_000.0, currentSavings = 5_00_000.0, years = 10, expectedReturn = 0.11, inflationRate = 0.06)
        } else {
            GoalParams()
        }

    private fun defaultInflationParams(isIndian: Boolean): InflationImpactParams =
        if (isIndian) {
            InflationImpactParams(goalAmountToday = 25_00_000.0, annualInflationRate = 0.06, years = 15, expectedSavingsYield = 0.045)
        } else {
            InflationImpactParams()
        }

    private fun defaultTaxParams(isIndian: Boolean): TaxParams =
        if (isIndian) {
            TaxParams(
                regime = TaxRegime.IN_NEW,
                annualIncome = 1_800_000.0,
                retirementDeduction = 150_000.0,
                additionalInvestmentDeduction = 50_000.0,
                applyStandardDeduction = true,
                realizedCapitalGains = 200_000.0,
                longTermGains = true
            )
        } else {
            TaxParams()
        }

    private fun defaultRetirementParams(isIndian: Boolean): RetirementPlanParams =
        if (isIndian) {
            RetirementPlanParams(
                currentAge = 30,
                retirementAge = 60,
                lifeExpectancy = 85,
                targetMonthlyExpensesToday = 75_000.0,
                annualInflationRate = 0.06,
                preRetirementReturn = 0.11,
                postRetirementReturn = 0.075,
                currentRetirementSavings = 12_50_000.0
            )
        } else {
            RetirementPlanParams()
        }

    companion object {
        const val FREE_SCENARIO_LIMIT = 2
        private const val PREFS_PROFILES = "FireProfiles"
        private const val PREFS_PORTFOLIO = "AegisPortfolio"
        private const val KEY_HOLDINGS = "holdings_json"
        private const val KEY_LIABILITIES = "liabilities_json"
        private const val KEY_DEBTS = "debt_accounts_json"
        private const val KEY_RECURRING = "recurring_transactions_json"
        private const val KEY_CASHFLOW_LOGS = "cashflow_logs_json"
        private const val KEY_BUDGET_CATEGORIES = "budget_categories_json"
        private const val KEY_BUDGET_USE_RECURRING_INCOME = "budget_use_recurring_income"
        private const val KEY_BUDGET_CUSTOM_INCOME = "budget_custom_income"
        private const val KEY_PEAK_DEBT_BALANCE = "peak_debt_balance"
        private const val KEY_BOOKMARKED_TIPS = "bookmarked_daily_tips"
        private const val KEY_IN_APP_REVIEW_PROMPTED = "in_app_review_first_milestone_prompted"
        private const val KEY_PRO_UNLOCKED = "aegis_pro_unlocked"
        private const val KEY_SMS_ENTRIES = "sms_transaction_entries_json"
        private const val KEY_PLANNER_INPUTS = "planner_inputs_json"
        private const val KEY_DISCLAIMER_ACCEPTED = "aegis_financial_disclaimer_accepted"
        private const val KEY_MC_RUN_COUNT = "monte_carlo_run_count"
        private const val KEY_PDF_EXPORT_COUNT = "pdf_export_count"
        private const val KEY_SMART_PAYWALL_LAST_DATE = "smart_paywall_last_date"
        private const val KEY_SETUP_DONE = "setup_done"
        private const val KEY_SAMPLE_DATA_ACTIVE = "sample_data_active"
        private const val KEY_EXAMPLE_MODIFIED = "example_data_modified"
        private const val KEY_BUDGET_MONTH = "budget_current_month"
        private const val KEY_BUDGET_HISTORY = "budget_history_json"
        private const val MAX_BUDGET_HISTORY_MONTHS = 24
    }
}
