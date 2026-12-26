package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.models.MonteCarloResult
import com.example.models.TrajectoryPoint
import com.example.services.AdMobService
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
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.round

fun parseFormattedNumber(raw: String): Double? {
    val cleaned = raw.trim().replace(",", "").replace(" ", "")
    if (cleaned.isEmpty()) return null
    val parsed = cleaned.toDoubleOrNull() ?: return null
    return if (parsed.isFinite()) parsed else null
}

private fun formatInitialEditValue(
    rawValue: Double,
    wholeNumberOnly: Boolean,
    isPercent: Boolean
): String {
    if (!rawValue.isFinite()) return "0"
    if (wholeNumberOnly) {
        return round(rawValue).toLong().toString()
    }
    if (isPercent) {
        val bd = BigDecimal.valueOf(rawValue).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }
    return if (abs(rawValue - round(rawValue)) < 1e-4) {
        round(rawValue).toLong().toString()
    } else {
        BigDecimal.valueOf(rawValue).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String? = null,
    color: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    var valueFontSizeSp by remember(value) { mutableStateOf(19f) }
    var readyToDraw by remember(value) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title.uppercase(),
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = color,
                fontSize = valueFontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { layoutResult ->
                    if (layoutResult.hasVisualOverflow && valueFontSizeSp > 11f) {
                        valueFontSizeSp = (valueFontSizeSp - 1.5f).coerceAtLeast(11f)
                    } else {
                        readyToDraw = true
                    }
                }
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun SliderInput(
    label: String,
    formattedValue: String,
    value: Float,
    min: Float,
    max: Float,
    valueColor: Color = EmeraldGreen,
    testTag: String = "",
    isMoney: Boolean = false,
    maxTypedValue: Double? = null,
    wholeNumberOnly: Boolean = false,
    exactValue: Double? = null,
    onExactValue: ((Double) -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val safeMax = max.coerceAtLeast(min + 1f)
    val clamped = value.coerceIn(min, safeMax)
    val isPercent = formattedValue.contains("%")

    var showEditDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showEditDialog = true }
                    .background(SurfaceElevated, RoundedCornerShape(8.dp))
                    .border(1.dp, valueColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .then(
                        if (testTag.isNotEmpty()) Modifier.testTag("${testTag}_value_button")
                        else Modifier
                    )
            ) {
                Text(
                    text = formattedValue,
                    color = valueColor,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit $label",
                    tint = valueColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Slider(
            value = clamped,
            onValueChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onValueChange(it)
            },
            valueRange = min..safeMax,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = valueColor,
                inactiveTrackColor = DeepObsidian
            ),
            modifier = Modifier
                .height(28.dp)
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
        )
    }

    if (showEditDialog) {
        val currentRaw = exactValue ?: value.toDouble()
        val initialText = formatInitialEditValue(
            rawValue = currentRaw,
            wholeNumberOnly = wholeNumberOnly,
            isPercent = isPercent
        )
        var textFieldValue by remember(showEditDialog) {
            mutableStateOf(
                TextFieldValue(
                    text = initialText,
                    selection = TextRange(0, initialText.length)
                )
            )
        }
        var inputError by remember(showEditDialog) { mutableStateOf<String?>(null) }

        val effectiveMax = maxTypedValue ?: if (isMoney) 10_000_000_000.0 else safeMax.toDouble()
        val effectiveMin = if (isMoney) 0.0 else min.toDouble()

        val isIndianMoney = formattedValue.contains("₹")
        val rangeCaption = if (isMoney) {
            if (isIndianMoney) {
                "Enter an amount from ₹0 to ₹1,000 Cr"
            } else {
                "Enter an amount from $0 to $1,000M"
            }
        } else {
            val minLabel = formatInitialEditValue(effectiveMin, wholeNumberOnly, isPercent)
            val maxLabel = formatInitialEditValue(effectiveMax, wholeNumberOnly, isPercent)
            val unitSuffix = if (isPercent) "%" else ""
            "Allowed range: $minLabel$unitSuffix to $maxLabel$unitSuffix"
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = SurfaceElevated,
            title = {
                Text(
                    text = "Edit $label",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = rangeCaption,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = textFieldValue,
                        onValueChange = { updated ->
                            textFieldValue = updated
                            inputError = null
                        },
                        singleLine = true,
                        isError = inputError != null,
                        supportingText = inputError?.let { err -> { Text(err, fontSize = 12.sp) } },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (wholeNumberOnly) KeyboardType.Number else KeyboardType.Decimal
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = valueColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                            errorBorderColor = RoseCrimson
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slider_edit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = parseFormattedNumber(textFieldValue.text)
                        if (parsed == null) {
                            inputError = "Enter a valid number"
                            return@Button
                        }
                        if (wholeNumberOnly && abs(parsed - round(parsed)) > 1e-6) {
                            inputError = "Enter a whole number"
                            return@Button
                        }
                        if (parsed < effectiveMin || parsed > effectiveMax) {
                            inputError = "Value must be within allowed range"
                            return@Button
                        }
                        val normalized = if (wholeNumberOnly) {
                            round(parsed)
                        } else if (isPercent) {
                            round(parsed * 100.0) / 100.0
                        } else {
                            parsed
                        }
                        showEditDialog = false
                        if (onExactValue != null) {
                            onExactValue(normalized)
                        } else {
                            onValueChange(normalized.toFloat())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                    modifier = Modifier.testTag("slider_edit_save_button")
                ) {
                    Text("Save", color = DeepObsidian, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditDialog = false },
                    modifier = Modifier.testTag("slider_edit_cancel_button")
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(4.dp))
        )
        Text(label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TrajectoryChart(
    trajectory: List<TrajectoryPoint>,
    formatShort: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val rawMax = trajectory.maxOfOrNull { maxOf(it.grossBalance, it.netBalance, it.targetBalance ?: 0.0) }
        ?.takeIf { it.isFinite() } ?: 1.0
    val maxVal = if (rawMax <= 0.0) 1.0 else rawMax * 1.08

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Peak ${formatShort(rawMax)}", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Mid ${formatShort(maxVal * 0.5)}", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            if (trajectory.size < 2) return@Canvas

            val width = size.width
            val height = size.height
            val xStep = width / (trajectory.size - 1).coerceAtLeast(1).toFloat()

            fun getY(value: Double): Float {
                val norm = if (value.isFinite()) (value / maxVal).coerceIn(0.0, 1.0) else 0.0
                return (height - norm * height).toFloat()
            }

            // Subtle horizontal guide lines
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.25f, 0.5f, 0.75f).forEach { ratio ->
                val y = height * ratio
                drawLine(
                    color = Color.White.copy(alpha = 0.06f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            // Target FIRE dashed line
            val targetPath = Path()
            targetPath.moveTo(0f, getY(trajectory.first().targetBalance ?: 0.0))
            trajectory.forEachIndexed { index, pt ->
                targetPath.lineTo(index * xStep, getY(pt.targetBalance ?: 0.0))
            }
            drawPath(
                path = targetPath,
                color = RoseCrimson,
                style = Stroke(width = 1.8.dp.toPx(), pathEffect = dashEffect)
            )

            // Gross area gradient
            val grossFill = Path().apply {
                moveTo(0f, height)
                trajectory.forEachIndexed { index, pt ->
                    lineTo(index * xStep, getY(pt.grossBalance))
                }
                lineTo((trajectory.size - 1) * xStep, height)
                close()
            }
            drawPath(
                path = grossFill,
                brush = Brush.verticalGradient(
                    listOf(EmeraldGreen.copy(alpha = 0.16f), Color.Transparent)
                )
            )

            // Net balance line
            val netPath = Path()
            netPath.moveTo(0f, getY(trajectory.first().netBalance))
            trajectory.forEachIndexed { index, pt ->
                netPath.lineTo(index * xStep, getY(pt.netBalance))
            }
            drawPath(netPath, color = CyanAccent, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))

            // Gross balance line
            val grossPath = Path()
            grossPath.moveTo(0f, getY(trajectory.first().grossBalance))
            trajectory.forEachIndexed { index, pt ->
                grossPath.lineTo(index * xStep, getY(pt.grossBalance))
            }
            drawPath(grossPath, color = EmeraldGreen, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val startAge = trajectory.firstOrNull()?.age ?: 0
            val midAge = trajectory.getOrNull(trajectory.size / 2)?.age ?: startAge
            val endAge = trajectory.lastOrNull()?.age ?: startAge
            Text("Age $startAge", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Age $midAge", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Age $endAge", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun DualSeriesChart(
    primaryValues: List<Double>,
    secondaryValues: List<Double>?,
    primaryColor: Color,
    secondaryColor: Color,
    xStartLabel: String,
    xEndLabel: String,
    formatShort: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val maxPrimary = primaryValues.filter { it.isFinite() }.maxOrNull() ?: 0.0
    val maxSecondary = secondaryValues?.filter { it.isFinite() }?.maxOrNull() ?: 0.0
    val rawMax = maxOf(maxPrimary, maxSecondary).let { if (it.isFinite()) it else 0.0 }
    val maxVal = if (rawMax <= 0.0) 1.0 else rawMax * 1.08

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = "Max ${formatShort(rawMax)}",
            color = TextMuted,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (primaryValues.size < 2) return@Canvas
            val width = size.width
            val height = size.height
            val xStep = width / (primaryValues.size - 1).coerceAtLeast(1).toFloat()

            fun getY(v: Double): Float {
                val norm = if (v.isFinite()) (v / maxVal).coerceIn(0.0, 1.0) else 0.0
                return (height - norm * height).toFloat()
            }

            if (secondaryValues != null && secondaryValues.size == primaryValues.size) {
                val secPath = Path()
                secPath.moveTo(0f, getY(secondaryValues.first()))
                secondaryValues.forEachIndexed { idx, v -> secPath.lineTo(idx * xStep, getY(v)) }
                drawPath(secPath, color = secondaryColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            }

            val fillPath = Path().apply {
                moveTo(0f, height)
                primaryValues.forEachIndexed { idx, v -> lineTo(idx * xStep, getY(v)) }
                lineTo((primaryValues.size - 1) * xStep, height)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.18f), Color.Transparent))
            )

            val priPath = Path()
            priPath.moveTo(0f, getY(primaryValues.first()))
            primaryValues.forEachIndexed { idx, v -> priPath.lineTo(idx * xStep, getY(v)) }
            drawPath(priPath, color = primaryColor, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(xStartLabel, color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text(xEndLabel, color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun MonteCarloFanChart(
    mcResult: MonteCarloResult,
    formatShort: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val rawMax = mcResult.percentile90.filter { it.isFinite() }.maxOrNull() ?: 1.0
    val maxVal = if (rawMax <= 0.0) 1.0 else rawMax * 1.05

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("40-Yr Wealth Fan (P10 / P50 / P90)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendDot("P90", EmeraldGreen)
                LegendDot("P50", CyanAccent)
                LegendDot("P10", AmberGold)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("90th Peak: ${formatShort(rawMax)}", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val count = mcResult.percentile50.size
            if (count < 2) return@Canvas
            val width = size.width
            val height = size.height
            val xStep = width / (count - 1).coerceAtLeast(1).toFloat()

            fun getY(v: Double): Float {
                val norm = if (v.isFinite()) (v / maxVal).coerceIn(0.0, 1.0) else 0.0
                return (height - norm * height).toFloat()
            }

            // Shaded confidence cone between P90 and P10
            val conePath = Path().apply {
                moveTo(0f, getY(mcResult.percentile90.first()))
                mcResult.percentile90.forEachIndexed { i, v -> lineTo(i * xStep, getY(v)) }
                for (i in count - 1 downTo 0) {
                    lineTo(i * xStep, getY(mcResult.percentile10[i]))
                }
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.verticalGradient(listOf(CyanAccent.copy(alpha = 0.16f), AmberGold.copy(alpha = 0.04f)))
            )

            val p90Path = Path().apply {
                moveTo(0f, getY(mcResult.percentile90.first()))
                mcResult.percentile90.forEachIndexed { i, v -> lineTo(i * xStep, getY(v)) }
            }
            drawPath(p90Path, color = EmeraldGreen, style = Stroke(width = 2.dp.toPx()))

            val p50Path = Path().apply {
                moveTo(0f, getY(mcResult.percentile50.first()))
                mcResult.percentile50.forEachIndexed { i, v -> lineTo(i * xStep, getY(v)) }
            }
            drawPath(p50Path, color = CyanAccent, style = Stroke(width = 2.8.dp.toPx()))

            val p10Path = Path().apply {
                moveTo(0f, getY(mcResult.percentile10.first()))
                mcResult.percentile10.forEachIndexed { i, v -> lineTo(i * xStep, getY(v)) }
            }
            drawPath(p10Path, color = AmberGold, style = Stroke(width = 2.dp.toPx()))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Yr 0", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Yr 20", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Yr 40", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun AdMobBanner(modifier: Modifier = Modifier) {
    var adFailed by remember { mutableStateOf(false) }
    if (adFailed) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard)
            .border(1.dp, Color.White.copy(alpha = 0.05f))
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceIn(320, 468)
        AndroidView(
            modifier = Modifier.wrapContentSize(),
            factory = { ctx ->
                val adaptiveSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, adWidthDp)
                AdView(ctx).apply {
                    setAdSize(adaptiveSize)
                    adUnitId = AdMobService.BANNER_AD_UNIT_ID
                    adListener = object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            adFailed = true
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }
        )
    }
}

@Composable
fun FinancialDisclaimerFooter(
    testTag: String = "financial_disclaimer_footer",
    modifier: Modifier = Modifier
) {
    Text(
        text = com.example.services.Formatters.FINANCIAL_DISCLAIMER,
        color = TextMuted,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    )
}

@Composable
fun FinancialDisclaimerDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text(
                text = "Educational Planning Disclaimer",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = com.example.services.Formatters.FINANCIAL_DISCLAIMER,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("dismiss_disclaimer_dialog_button")
            ) {
                Text("I Understand", color = DeepObsidian, fontWeight = FontWeight.Bold)
            }
        }
    )
}
