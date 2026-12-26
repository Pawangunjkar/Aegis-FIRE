package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.models.AppTab
import com.example.models.CalculatorMode
import com.example.providers.FireViewModel
import com.example.services.AdMobService
import com.example.services.ConsentManager
import com.example.services.InAppReviewService
import com.example.services.PdfExportService
import com.example.ui.components.AdMobBanner
import com.example.ui.components.FinancialDisclaimerDialog
import com.example.ui.components.ProUpgradeDialog
import com.example.ui.screens.CalculatorsTab
import com.example.ui.screens.FirePlannerTab
import com.example.ui.screens.PortfolioTab
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.RoadmapTab
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PendingRewardedAction {
    MONTE_CARLO,
    PRINT_PDF,
    SHARE_PDF
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: FireViewModel = viewModel(),
    sharedSmsText: String? = null,
    onSharedSmsConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsState()
    val isIndian by viewModel.isIndianCurrency.collectAsState()
    val parameters by viewModel.parameters.collectAsState()
    val result by viewModel.result.collectAsState()
    val mcResult by viewModel.monteCarloResult.collectAsState()
    val portfolioSummary by viewModel.portfolioSummary.collectAsState()
    val proState by viewModel.proState.collectAsState()
    val recentUnlock by viewModel.recentAchievementUnlock.collectAsState()
    val pendingReviewMilestone by viewModel.pendingInAppReviewMilestone.collectAsState()
    val showPrivacyPolicy by viewModel.showPrivacyPolicy.collectAsState()
    val showFirstLaunchDisclaimer by viewModel.showFirstLaunchDisclaimer.collectAsState()
    val showSetupScreen by viewModel.showSetupScreen.collectAsState()
    val sampleDataActive by viewModel.sampleDataActive.collectAsState()
    val shouldShowSmartPaywall by viewModel.shouldShowSmartPaywall.collectAsState()
    val canRequestAds by ConsentManager.canRequestAds.collectAsState()
    val isPrivacyOptionsRequired by ConsentManager.isPrivacyOptionsRequired.collectAsState()

    var isAdLoading by remember { mutableStateOf(false) }
    var showProDialog by remember { mutableStateOf(false) }
    var showChangeCurrencyDialog by remember { mutableStateOf(false) }
    var showReplaceExampleConfirmDialog by remember { mutableStateOf(false) }
    var pendingRewardedAction by remember { mutableStateOf<PendingRewardedAction?>(null) }
    var previousTab by remember { mutableStateOf(selectedTab) }
    var hasViewedRoadmapResults by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.initPortfolioAndProfiles(context)
    }

    // Gather UMP GDPR consent and initialize AdMob ONLY when user is NOT Pro and consent clears.
    LaunchedEffect(proState.isProUnlocked) {
        if (!proState.isProUnlocked) {
            val activity = context.findHostActivity()
            if (activity != null) {
                ConsentManager.gatherConsent(activity) { allowed ->
                    if (allowed && !viewModel.proState.value.isProUnlocked) {
                        AdMobService.initializeIfAllowed(
                            context = context,
                            isPro = false,
                            canRequestAds = true
                        )
                    }
                }
            }
        }
    }

    // Re-query Play purchases, check monthly budget rollover, catch up due recurring rules, & refresh UMP consent on resume.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val catchUpCount = viewModel.onAppResumed(context)
                if (catchUpCount > 1) {
                    scope.launch {
                        snackbarHostState.showSnackbar("$catchUpCount entries from past months added")
                    }
                }
                if (!viewModel.proState.value.isProUnlocked) {
                    ConsentManager.refreshStatus(context)
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.savePlannerInputsNow(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Track Roadmap results viewing & show at most ONE interstitial per session when leaving Roadmap.
    LaunchedEffect(selectedTab, result, mcResult) {
        val prev = previousTab
        if (prev == AppTab.ROADMAP && selectedTab != AppTab.ROADMAP) {
            AdMobService.maybeShowRoadmapExitInterstitial(
                context = context,
                isPro = proState.isProUnlocked,
                canRequestAds = canRequestAds,
                hasViewedResults = hasViewedRoadmapResults
            )
        }
        if (selectedTab == AppTab.ROADMAP && (result != null || mcResult != null)) {
            hasViewedRoadmapResults = true
        }
        previousTab = selectedTab
    }

    LaunchedEffect(sharedSmsText) {
        if (!sharedSmsText.isNullOrBlank()) {
            viewModel.stageSharedSmsText(sharedSmsText)
            viewModel.selectCalculatorMode(CalculatorMode.BUDGET)
            viewModel.selectTab(AppTab.CALCULATORS)
            onSharedSmsConsumed()
        }
    }

    LaunchedEffect(proState.statusMessage) {
        val msg = proState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBillingStatusMessage()
        }
    }

    LaunchedEffect(recentUnlock) {
        val unlocked = recentUnlock
        if (unlocked != null) {
            snackbarHostState.showSnackbar("Achievement Unlocked: ${unlocked.title} (+${unlocked.points} pts)")
            viewModel.clearRecentAchievementUnlock()
        }
    }

    LaunchedEffect(shouldShowSmartPaywall) {
        if (shouldShowSmartPaywall && !proState.isProUnlocked) {
            showProDialog = true
        }
    }

    LaunchedEffect(pendingReviewMilestone) {
        if (pendingReviewMilestone != null) {
            delay(1200)
            val activity = context.findHostActivity()
            viewModel.markInAppReviewPrompted(context)
            if (activity != null) {
                InAppReviewService.requestAndLaunchReview(activity)
            }
        }
    }

    // Back gesture returns to primary FIRE tab before closing the app
    BackHandler(enabled = selectedTab != AppTab.FIRE) {
        viewModel.selectTab(AppTab.FIRE)
    }

    val openPrivacyOptionsForm: (() -> Unit)? = if (isPrivacyOptionsRequired) {
        {
            val activity = context.findHostActivity()
            if (activity != null) {
                ConsentManager.showPrivacyOptionsForm(activity) { err ->
                    if (!err.isNullOrBlank()) {
                        scope.launch { snackbarHostState.showSnackbar(err) }
                    }
                }
            }
        }
    } else {
        null
    }

    val executeMonteCarlo: () -> Unit = {
        viewModel.runMonteCarlo(context)
        viewModel.selectTab(AppTab.ROADMAP)
    }

    val executePrintPdf: () -> Unit = {
        val res = result
        if (res != null) {
            val ok = PdfExportService.generateAndPrintPdf(
                context = context,
                params = parameters,
                result = res,
                mcResult = mcResult,
                portfolioSummary = portfolioSummary,
                isIndianCurrency = isIndian
            )
            if (ok) {
                viewModel.recordPdfExport(context)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Unable to create PDF document") }
            }
        }
    }

    val executeSharePdf: () -> Unit = {
        val res = result
        if (res != null) {
            val ok = PdfExportService.generateAndSharePdf(
                context = context,
                params = parameters,
                result = res,
                mcResult = mcResult,
                portfolioSummary = portfolioSummary,
                isIndianCurrency = isIndian
            )
            if (ok) {
                viewModel.recordPdfExport(context)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Unable to share PDF document") }
            }
        }
    }

    val runMonteCarloWithChoice: () -> Unit = {
        if (proState.isProUnlocked) {
            executeMonteCarlo()
        } else {
            pendingRewardedAction = PendingRewardedAction.MONTE_CARLO
        }
    }

    val printPdfWithChoice: () -> Unit = {
        if (proState.isProUnlocked) {
            executePrintPdf()
        } else {
            pendingRewardedAction = PendingRewardedAction.PRINT_PDF
        }
    }

    val sharePdfWithChoice: () -> Unit = {
        if (proState.isProUnlocked) {
            executeSharePdf()
        } else {
            pendingRewardedAction = PendingRewardedAction.SHARE_PDF
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyScreen(
            onBack = { viewModel.closePrivacyPolicy() },
            onFeedbackMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            isPrivacyOptionsRequired = isPrivacyOptionsRequired,
            onOpenPrivacyOptions = openPrivacyOptionsForm
        )
        return
    }

    if (!showFirstLaunchDisclaimer && showSetupScreen) {
        SetupScreen(
            initialIsIndian = isIndian,
            canDismiss = sampleDataActive,
            onDismiss = { viewModel.closeSetupScreen() },
            onShowMyPlan = { chosenIndian, age, targetAge, expense, savings, sip ->
                viewModel.applyCustomSetup(
                    context = context,
                    isIndianCurrency = chosenIndian,
                    currentAge = age,
                    targetAge = targetAge,
                    monthlyExpense = expense,
                    currentSavings = savings,
                    monthlySip = sip
                )
            },
            onExploreWithExampleNumbers = { chosenIndian ->
                viewModel.chooseExampleMode(
                    context = context,
                    isIndianCurrency = chosenIndian
                )
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, EmeraldGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_aegis_emblem_1794662932086),
                                    contentDescription = "Aegis FIRE Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(id = R.string.app_tagline),
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.6.sp
                                )
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    color = TextPrimary,
                                    letterSpacing = (-0.5).sp
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showProDialog = true },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(48.dp)
                                .background(
                                    if (proState.isProUnlocked) AmberGold.copy(alpha = 0.16f) else SurfaceCard,
                                    RoundedCornerShape(12.dp)
                                )
                                .border(
                                    1.dp,
                                    if (proState.isProUnlocked) AmberGold else AmberGold.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("aegis_pro_button")
                        ) {
                            if (proState.isProUnlocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Aegis Pro Active",
                                    tint = AmberGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "PRO",
                                    color = AmberGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showChangeCurrencyDialog = true
                            },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(48.dp)
                                .background(SurfaceCard, RoundedCornerShape(12.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .testTag("currency_toggle_button")
                        ) {
                            Text(
                                text = if (isIndian) "INR" else "USD",
                                color = EmeraldGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.selectTab(AppTab.ROADMAP)
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(48.dp)
                                .background(SurfaceCard, RoundedCornerShape(12.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .testTag("open_roadmap_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = "Saved Scenarios and Roadmap",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = TextPrimary
                    )
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!proState.isProUnlocked && canRequestAds) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        AdMobBanner(
                            modifier = if (isWideScreen) Modifier.navigationBarsPadding() else Modifier
                        )
                    }
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = SurfaceCard,
                            contentColor = TextPrimary
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = DeepObsidian,
                                        selectedTextColor = EmeraldGreen,
                                        indicatorColor = EmeraldGreen,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = SurfaceCard,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DeepObsidian,
                                    selectedTextColor = EmeraldGreen,
                                    indicatorColor = EmeraldGreen,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        if (sampleDataActive) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AmberGold.copy(alpha = 0.14f))
                                    .border(1.dp, AmberGold.copy(alpha = 0.35f))
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .testTag("sample_data_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Example numbers",
                                    color = AmberGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        if (viewModel.hasModifiedExampleData()) {
                                            showReplaceExampleConfirmDialog = true
                                        } else {
                                            viewModel.reopenSetupFromSampleBanner()
                                        }
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("use_my_own_button")
                                ) {
                                    Text(
                                        text = "Use my own",
                                        color = EmeraldGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        val showMessage: (String) -> Unit = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (selectedTab) {
                                AppTab.FIRE -> FirePlannerTab(
                                    viewModel = viewModel,
                                    isAdLoading = isAdLoading,
                                    onRunMonteCarlo = runMonteCarloWithChoice,
                                    onExportPdf = printPdfWithChoice,
                                    onFeedbackMessage = showMessage,
                                    onPresetLoaded = { tier ->
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar(
                                                message = "$tier FIRE example loaded",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                viewModel.undoFirePreset()
                                            }
                                        }
                                    },
                                    isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                                    onOpenPrivacyOptions = openPrivacyOptionsForm
                                )
                                AppTab.CALCULATORS -> CalculatorsTab(
                                    viewModel = viewModel,
                                    onExportFeedback = showMessage,
                                    onOpenProUpgrade = { showProDialog = true }
                                )
                                AppTab.PORTFOLIO -> PortfolioTab(
                                    viewModel = viewModel,
                                    onSyncedToFire = {
                                        showMessage("Blended portfolio synced to FIRE Planner")
                                    },
                                    onExportFeedback = showMessage,
                                    onOpenProUpgrade = { showProDialog = true }
                                )
                                AppTab.ROADMAP -> RoadmapTab(
                                    viewModel = viewModel,
                                    isAdLoading = isAdLoading,
                                    onRunMonteCarlo = runMonteCarloWithChoice,
                                    onPrintPdf = printPdfWithChoice,
                                    onSharePdf = sharePdfWithChoice,
                                    onLoadProfile = { profileName ->
                                        val loaded = viewModel.loadProfile(context, profileName)
                                        if (loaded) {
                                            viewModel.selectTab(AppTab.FIRE)
                                            showMessage("Loaded scenario: $profileName")
                                        }
                                    },
                                    onExportFeedback = showMessage,
                                    onOpenProUpgrade = { showProDialog = true },
                                    isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                                    onOpenPrivacyOptions = openPrivacyOptionsForm
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeRewarded = pendingRewardedAction
    if (activeRewarded != null) {
        RewardedChoiceBottomSheet(
            action = activeRewarded,
            priceLabel = proState.formattedPrice,
            onWatchAd = {
                pendingRewardedAction = null
                val rewardCallback: () -> Unit = when (activeRewarded) {
                    PendingRewardedAction.MONTE_CARLO -> executeMonteCarlo
                    PendingRewardedAction.PRINT_PDF -> executePrintPdf
                    PendingRewardedAction.SHARE_PDF -> executeSharePdf
                }
                AdMobService.showRewardedWithFallback(
                    context = context,
                    onLoadingChanged = { isAdLoading = it },
                    onReward = rewardCallback
                )
            },
            onGoPro = {
                pendingRewardedAction = null
                showProDialog = true
            },
            onDismiss = { pendingRewardedAction = null }
        )
    }

    if (showFirstLaunchDisclaimer) {
        FinancialDisclaimerDialog(
            onDismiss = { viewModel.dismissFirstLaunchDisclaimer(context) }
        )
    }

    if (showChangeCurrencyDialog) {
        ChangeCurrencyDialog(
            targetIsIndian = !isIndian,
            onDismiss = { showChangeCurrencyDialog = false },
            onConfirm = { convertNumbers, rate ->
                showChangeCurrencyDialog = false
                viewModel.changeCurrency(
                    context = context,
                    convertNumbers = convertNumbers,
                    usdToInrRate = rate
                )
            }
        )
    }

    if (showProDialog) {
        ProUpgradeDialog(
            proState = proState,
            onPurchaseClick = {
                val activity = context.findHostActivity()
                if (activity != null) {
                    viewModel.launchProPurchase(activity)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Unable to start Play Store checkout") }
                }
            },
            onRestoreClick = {
                viewModel.restoreProPurchases()
            },
            onDismiss = {
                showProDialog = false
                viewModel.dismissSmartPaywall()
            }
        )
    }

    if (showReplaceExampleConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceExampleConfirmDialog = false },
            containerColor = SurfaceElevated,
            title = {
                Text(
                    text = "Replace example numbers?",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "Your edits in example holdings, debts, rules, and budget will be replaced so you can enter your own plan. Saved scenarios stay untouched.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceExampleConfirmDialog = false
                        viewModel.reopenSetupFromSampleBanner()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    modifier = Modifier.testTag("confirm_replace_example_button")
                ) {
                    Text("Continue", color = DeepObsidian, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showReplaceExampleConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_replace_example_button")
                ) {
                    Text("Keep exploring", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ChangeCurrencyDialog(
    targetIsIndian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (convertNumbers: Boolean, usdToInrRate: Double?) -> Unit
) {
    var convertNumbers by remember { mutableStateOf(false) }
    var rateText by remember { mutableStateOf("") }

    val trimmedRate = rateText.trim()
    val rateFormatRegex = remember { Regex("""^\d+(\.\d{1,4})?$""") }
    val parsedRate = if (rateFormatRegex.matches(trimmedRate)) {
        trimmedRate.toDoubleOrNull()?.takeIf { it in 1.0..1000.0 }
    } else {
        null
    }
    val canConfirm = !convertNumbers || parsedRate != null
    val validationError = when {
        !convertNumbers || trimmedRate.isEmpty() -> null
        parsedRate == null -> "Enter a rate from 1 to 1000 (up to 4 decimals)"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                text = "Change currency",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (targetIsIndian) {
                        "Switching currency to INR (₹)."
                    } else {
                        "Switching currency to USD ($)."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { convertNumbers = false }
                        .testTag("currency_option_keep"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = !convertNumbers,
                        onClick = { convertNumbers = false },
                        colors = RadioButtonDefaults.colors(selectedColor = EmeraldGreen)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Keep my numbers, change only the currency sign",
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { convertNumbers = true }
                        .testTag("currency_option_convert"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = convertNumbers,
                        onClick = { convertNumbers = true },
                        colors = RadioButtonDefaults.colors(selectedColor = EmeraldGreen)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Convert my numbers",
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
                if (convertNumbers) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { raw ->
                            rateText = raw.filter { it.isDigit() || it == '.' }
                        },
                        label = { Text("1 US dollar = ___ rupees") },
                        singleLine = true,
                        isError = validationError != null,
                        supportingText = validationError?.let { err -> { Text(err) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = EmeraldGreen,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedLabelColor = EmeraldGreen,
                            unfocusedLabelColor = TextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("currency_exchange_rate_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(convertNumbers, parsedRate) },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                modifier = Modifier.testTag("currency_confirm_button")
            ) {
                Text("Apply", color = DeepObsidian, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("currency_cancel_button")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RewardedChoiceBottomSheet(
    action: PendingRewardedAction,
    priceLabel: String,
    onWatchAd: () -> Unit,
    onGoPro: () -> Unit,
    onDismiss: () -> Unit
) {
    val actionDescription = when (action) {
        PendingRewardedAction.MONTE_CARLO -> "Run Monte Carlo market stress simulations on your FIRE trajectory."
        PendingRewardedAction.PRINT_PDF,
        PendingRewardedAction.SHARE_PDF -> "Export or share your formatted PDF FIRE roadmap."
    }
    val proCta = if (priceLabel.isNotBlank()) {
        "Go Pro — no ads, forever ($priceLabel)"
    } else {
        "Go Pro — no ads, forever"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        modifier = Modifier.testTag("rewarded_choice_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Unlock This Run",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Text(
                text = actionDescription,
                color = TextSecondary,
                fontSize = 13.sp
            )
            Button(
                onClick = onWatchAd,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("rewarded_watch_ad_button")
            ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = DeepObsidian, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Watch a short ad to continue",
                    color = DeepObsidian,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            OutlinedButton(
                onClick = onGoPro,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("rewarded_go_pro_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = proCta,
                    color = AmberGold,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector = when (tab) {
    AppTab.FIRE -> if (selected) Icons.Rounded.LocalFireDepartment else Icons.Outlined.LocalFireDepartment
    AppTab.CALCULATORS -> if (selected) Icons.Rounded.Calculate else Icons.Outlined.Calculate
    AppTab.PORTFOLIO -> if (selected) Icons.Rounded.PieChart else Icons.Outlined.PieChart
    AppTab.ROADMAP -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
}
