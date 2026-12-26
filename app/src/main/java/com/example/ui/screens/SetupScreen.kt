package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.parseFormattedNumber
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.RoseCrimson
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SetupScreen(
    initialIsIndian: Boolean,
    canDismiss: Boolean = false,
    onDismiss: () -> Unit = {},
    onShowMyPlan: (
        isIndianCurrency: Boolean,
        currentAge: Int,
        targetAge: Int,
        monthlyExpense: Double,
        currentSavings: Double,
        monthlySip: Double
    ) -> Unit,
    onExploreWithExampleNumbers: (isIndianCurrency: Boolean) -> Unit
) {
    var selectedIsIndian by rememberSaveable { mutableStateOf(initialIsIndian) }
    var currentAgeText by rememberSaveable { mutableStateOf("") }
    var targetAgeText by rememberSaveable { mutableStateOf("") }
    var monthlyExpenseText by rememberSaveable { mutableStateOf("") }
    var currentSavingsText by rememberSaveable { mutableStateOf("") }
    var monthlySipText by rememberSaveable { mutableStateOf("") }

    var ageError by rememberSaveable { mutableStateOf<String?>(null) }
    var targetAgeError by rememberSaveable { mutableStateOf<String?>(null) }
    var expenseError by rememberSaveable { mutableStateOf<String?>(null) }
    var savingsError by rememberSaveable { mutableStateOf<String?>(null) }
    var sipError by rememberSaveable { mutableStateOf<String?>(null) }

    if (canDismiss) {
        BackHandler { onDismiss() }
    }

    val currencySymbol = if (selectedIsIndian) "₹" else "$"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("setup_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, EmeraldGreen.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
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
                        text = "QUICK SETUP",
                        color = EmeraldGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = "Set up your numbers",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Everything stays offline on your device. Enter your starting numbers or explore with sample figures first.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            // Currency Selector
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CURRENCY",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !selectedIsIndian,
                            onClick = { selectedIsIndian = false },
                            label = {
                                Text(
                                    text = "US Dollar ($)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldGreen,
                                selectedLabelColor = DeepObsidian,
                                containerColor = DeepObsidian,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("setup_currency_usd")
                        )
                        FilterChip(
                            selected = selectedIsIndian,
                            onClick = { selectedIsIndian = true },
                            label = {
                                Text(
                                    text = "Indian Rupee (₹)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldGreen,
                                selectedLabelColor = DeepObsidian,
                                containerColor = DeepObsidian,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("setup_currency_inr")
                        )
                    }
                }
            }

            // 5 Empty Setup Inputs
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SetupNumberField(
                        label = "Current age",
                        value = currentAgeText,
                        onValueChange = {
                            currentAgeText = it
                            ageError = null
                        },
                        placeholder = "Example: 30",
                        helperText = "Between 18 and 85 years",
                        errorText = ageError,
                        keyboardType = KeyboardType.Number,
                        testTag = "setup_age_input"
                    )

                    SetupNumberField(
                        label = "Age to stop working",
                        value = targetAgeText,
                        onValueChange = {
                            targetAgeText = it
                            targetAgeError = null
                        },
                        placeholder = "Example: 50",
                        helperText = "Greater than your current age, up to 95",
                        errorText = targetAgeError,
                        keyboardType = KeyboardType.Number,
                        testTag = "setup_retire_age_input"
                    )

                    SetupNumberField(
                        label = "Monthly spending ($currencySymbol)",
                        value = monthlyExpenseText,
                        onValueChange = {
                            monthlyExpenseText = it
                            expenseError = null
                        },
                        placeholder = if (selectedIsIndian) "Example: 75,000" else "Example: 4,000",
                        helperText = "0 or more",
                        errorText = expenseError,
                        keyboardType = KeyboardType.Decimal,
                        testTag = "setup_expense_input"
                    )

                    SetupNumberField(
                        label = "Savings and investments today ($currencySymbol)",
                        value = currentSavingsText,
                        onValueChange = {
                            currentSavingsText = it
                            savingsError = null
                        },
                        placeholder = if (selectedIsIndian) "Example: 15,00,000" else "Example: 50,000",
                        helperText = "0 or more",
                        errorText = savingsError,
                        keyboardType = KeyboardType.Decimal,
                        testTag = "setup_savings_input"
                    )

                    SetupNumberField(
                        label = "Monthly investment / SIP ($currencySymbol)",
                        value = monthlySipText,
                        onValueChange = {
                            monthlySipText = it
                            sipError = null
                        },
                        placeholder = if (selectedIsIndian) "Example: 35,000" else "Example: 1,500",
                        helperText = "0 or more",
                        errorText = sipError,
                        keyboardType = KeyboardType.Decimal,
                        testTag = "setup_sip_input"
                    )
                }
            }

            Button(
                onClick = {
                    val parsedAgeRaw = parseFormattedNumber(currentAgeText)
                    val parsedTargetRaw = parseFormattedNumber(targetAgeText)
                    val parsedExpense = parseFormattedNumber(monthlyExpenseText)
                    val parsedSavings = parseFormattedNumber(currentSavingsText)
                    val parsedSip = parseFormattedNumber(monthlySipText)

                    val isAgeWhole = parsedAgeRaw != null && kotlin.math.abs(parsedAgeRaw - kotlin.math.round(parsedAgeRaw)) < 1e-6
                    val ageInt = parsedAgeRaw?.let { kotlin.math.round(it).toInt() }
                    val isTargetWhole = parsedTargetRaw != null && kotlin.math.abs(parsedTargetRaw - kotlin.math.round(parsedTargetRaw)) < 1e-6
                    val targetInt = parsedTargetRaw?.let { kotlin.math.round(it).toInt() }

                    var hasError = false

                    if (!isAgeWhole || ageInt == null || ageInt !in 18..85) {
                        ageError = "Enter a whole age between 18 and 85"
                        hasError = true
                    }
                    if (!isTargetWhole || targetInt == null || targetInt > 95 || (ageInt != null && targetInt <= ageInt)) {
                        targetAgeError = if (ageInt != null && ageInt in 18..85) {
                            "Enter a whole age from ${ageInt + 1} to 95"
                        } else {
                            "Enter a whole target age up to 95 (greater than current age)"
                        }
                        hasError = true
                    }
                    if (parsedExpense == null || parsedExpense < 0.0) {
                        expenseError = "Enter monthly spending (0 or more)"
                        hasError = true
                    }
                    if (parsedSavings == null || parsedSavings < 0.0) {
                        savingsError = "Enter current savings and investments (0 or more)"
                        hasError = true
                    }
                    if (parsedSip == null || parsedSip < 0.0) {
                        sipError = "Enter monthly investment / SIP (0 or more)"
                        hasError = true
                    }

                    if (!hasError && ageInt != null && targetInt != null && parsedExpense != null && parsedSavings != null && parsedSip != null) {
                        onShowMyPlan(
                            selectedIsIndian,
                            ageInt,
                            targetInt,
                            parsedExpense,
                            parsedSavings,
                            parsedSip
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("setup_show_plan_button")
            ) {
                Text(
                    text = "Show my plan",
                    color = DeepObsidian,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { onExploreWithExampleNumbers(selectedIsIndian) },
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("setup_example_button")
            ) {
                Text(
                    text = "Look around with example numbers",
                    color = CyanAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SetupNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    helperText: String,
    errorText: String?,
    keyboardType: KeyboardType,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 13.sp) },
            placeholder = { Text(placeholder, color = TextMuted, fontSize = 13.sp) },
            singleLine = true,
            isError = errorText != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedBorderColor = EmeraldGreen,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                errorBorderColor = RoseCrimson,
                focusedLabelColor = EmeraldGreen,
                unfocusedLabelColor = TextSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
        Text(
            text = errorText ?: helperText,
            color = if (errorText != null) RoseCrimson else TextMuted,
            fontSize = 12.sp
        )
    }
}
