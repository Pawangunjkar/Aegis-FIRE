package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ParsedSmsDraft
import com.example.models.SmsTransactionType
import com.example.services.SmsTransactionParser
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

@Composable
fun SmsImportDialog(
    initialText: String,
    isIndianCurrency: Boolean,
    existingBudgetCategories: List<String>,
    formatCurrency: (Double) -> String,
    parseSmsInput: (String) -> List<ParsedSmsDraft>,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedSmsDraft>) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var drafts by remember { mutableStateOf<List<ParsedSmsDraft>>(emptyList()) }
    var selectedFingerprints by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(rawText) {
        val parsed = parseSmsInput(rawText)
        drafts = parsed
        selectedFingerprints = parsed
            .filter { !it.isDuplicate && !it.isNotPayment && !it.isCardBillPayment && it.amount > 0.0 }
            .map { it.fingerprint }
            .toSet()
    }

    val actionableDrafts = drafts.filter {
        !it.isDuplicate && !it.isNotPayment && it.amount > 0.0 && selectedFingerprints.contains(it.fingerprint)
    }
    val expenseCategoryOptions = remember(existingBudgetCategories) {
        (existingBudgetCategories + listOf(
            "Food & Dining",
            "Utilities",
            "Housing",
            "Transport",
            "Subscription",
            "Debt Payment",
            "Investment SIP",
            "Shopping & Misc"
        )).map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }
    val creditCategoryOptions = remember {
        listOf("Salary", "Credit / Income", "Credit / Refund", "Investment Return", "Debt Payment")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Column {
                Text(
                    text = "Import Bank & UPI SMS",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "On-device parser • Zero READ_SMS permission",
                        color = EmeraldGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Paste one or more bank/card/UPI alerts below, or share any SMS directly from your Messages app into Aegis FIRE. Expenses update matching budget categories; credits update monthly income & source totals.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipText = clipboardManager.getText()?.text
                            if (!clipText.isNullOrBlank()) {
                                rawText = if (rawText.isBlank()) clipText else "$rawText\n\n$clipText"
                            }
                        },
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sms_paste_clipboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste SMS from clipboard",
                            tint = CyanAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Paste", color = CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            rawText = SmsTransactionParser.sampleMessages(isIndianCurrency)
                        },
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sms_load_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Load sample bank SMS alerts",
                            tint = AmberGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Sample SMS", color = AmberGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Paste bank / UPI / card SMS alert(s)") },
                    placeholder = {
                        Text(
                            text = if (isIndianCurrency) {
                                "e.g. Rs. 840 debited from HDFC Bank A/c XX4521 at Swiggy..."
                            } else {
                                "e.g. Chase Card XX4521: You spent $64.50 at Trader Joe's..."
                            },
                            fontSize = 12.sp
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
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
                        .testTag("sms_raw_input")
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "DETECTED TRANSACTIONS (${drafts.size})",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(6.dp))

                if (drafts.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = if (rawText.isBlank()) {
                                "Paste or load a sample SMS above to preview parsed Expenses, Credits, and Bank/Card Sources."
                            } else {
                                "No currency amount detected yet. Include a valid amount like $64.50, Rs. 840, or INR 2,150."
                            },
                            color = TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    drafts.forEachIndexed { index, draft ->
                        ParsedSmsDraftCard(
                            draft = draft,
                            isSelected = selectedFingerprints.contains(draft.fingerprint),
                            formatCurrency = formatCurrency,
                            categoryOptions = if (draft.type == SmsTransactionType.CREDIT) {
                                creditCategoryOptions
                            } else {
                                expenseCategoryOptions
                            },
                            onToggleSelected = { checked ->
                                selectedFingerprints = if (checked) {
                                    selectedFingerprints + draft.fingerprint
                                } else {
                                    selectedFingerprints - draft.fingerprint
                                }
                            },
                            onToggleType = { newType ->
                                val nextDefaultCategory = if (newType == SmsTransactionType.CREDIT) {
                                    "Credit / Income"
                                } else {
                                    "Shopping & Misc"
                                }
                                drafts = drafts.toMutableList().apply {
                                    set(
                                        index,
                                        draft.copy(
                                            type = newType,
                                            suggestedCategory = nextDefaultCategory
                                        )
                                    )
                                }
                            },
                            onSelectCategory = { newCategory ->
                                drafts = drafts.toMutableList().apply {
                                    set(index, draft.copy(suggestedCategory = newCategory))
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmImport(actionableDrafts) },
                enabled = actionableDrafts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldGreen,
                    disabledContainerColor = SurfaceCard
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("sms_import_confirm_button")
            ) {
                Text(
                    text = if (actionableDrafts.isEmpty()) {
                        "Import"
                    } else {
                        "Import ${actionableDrafts.size}"
                    },
                    color = if (actionableDrafts.isNotEmpty()) DeepObsidian else TextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun ParsedSmsDraftCard(
    draft: ParsedSmsDraft,
    isSelected: Boolean,
    formatCurrency: (Double) -> String,
    categoryOptions: List<String>,
    onToggleSelected: (Boolean) -> Unit,
    onToggleType: (SmsTransactionType) -> Unit,
    onSelectCategory: (String) -> Unit
) {
    val isCredit = draft.type == SmsTransactionType.CREDIT
    val isInactive = draft.isDuplicate || draft.isNotPayment
    val accentColor = when {
        isInactive -> TextMuted
        draft.isCardBillPayment -> AmberGold
        isCredit -> EmeraldGreen
        else -> RoseCrimson
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isInactive || !isSelected) Color.White.copy(alpha = 0.08f) else accentColor.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp)
            )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isInactive) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = onToggleSelected,
                        colors = CheckboxDefaults.colors(
                            checkedColor = EmeraldGreen,
                            checkmarkColor = DeepObsidian,
                            uncheckedColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("sms_draft_checkbox_${draft.fingerprint}")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.merchant,
                        color = if (isInactive) TextMuted else TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(CyanAccent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = draft.sourceName,
                                color = CyanAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (draft.isNotPayment) {
                            Box(
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("sms_not_payment_badge")
                            ) {
                                Text(
                                    text = "Not a payment",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (draft.isCardBillPayment) {
                            Box(
                                modifier = Modifier
                                    .background(AmberGold.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("sms_card_bill_payment_badge")
                            ) {
                                Text(
                                    text = "Card bill payment",
                                    color = AmberGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (draft.isDuplicate) {
                            Box(
                                modifier = Modifier
                                    .background(AmberGold.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "ALREADY IMPORTED",
                                    color = AmberGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (draft.isNotPayment) "—" else "${if (isCredit) "+" else "-"}${formatCurrency(draft.amount)}",
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            if (!isInactive) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmsTransactionType.entries.forEach { option ->
                        val selected = draft.type == option
                        val chipColor = if (option == SmsTransactionType.CREDIT) EmeraldGreen else RoseCrimson
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleType(option) },
                            label = {
                                Text(
                                    text = option.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor,
                                selectedLabelColor = DeepObsidian,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categoryOptions.forEach { category ->
                        val selected = draft.suggestedCategory.equals(category, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(category) },
                            label = { Text(category, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberGold,
                                selectedLabelColor = DeepObsidian,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}
