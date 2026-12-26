package com.example.services

import com.example.models.TaxBracketSlice
import com.example.models.TaxParams
import com.example.models.TaxRegime
import com.example.models.TaxResult
import kotlin.math.abs

object TaxYearConstants {
    const val TAX_YEAR_LABEL = "Rules: Tax Year 2026-27 • TY 2026"
    const val INDIA_TAX_YEAR_LABEL = "Rules: Tax Year 2026-27"
    const val US_TAX_YEAR_LABEL = "Rules: TY 2026"

    fun labelForRegime(regime: TaxRegime): String =
        if (regime.isIndian) INDIA_TAX_YEAR_LABEL else US_TAX_YEAR_LABEL

    // India Tax Year 2026-27
    const val IN_NEW_STANDARD_DEDUCTION = 75_000.0
    const val IN_OLD_STANDARD_DEDUCTION = 50_000.0
    const val IN_OLD_SEC_80C_CAP = 150_000.0
    const val IN_OLD_ADDITIONAL_CAP = 150_000.0

    const val IN_NEW_BASIC_EXEMPTION = 400_000.0
    const val IN_OLD_BASIC_EXEMPTION = 250_000.0
    const val IN_NEW_REBATE_LIMIT = 1_200_000.0
    const val IN_NEW_REBATE_MAX = 60_000.0
    const val IN_OLD_REBATE_LIMIT = 500_000.0
    const val IN_OLD_REBATE_MAX = 12_500.0

    const val IN_SURCHARGE_50L_THRESHOLD = 5_000_000.0
    const val IN_SURCHARGE_1CR_THRESHOLD = 10_000_000.0
    const val IN_SURCHARGE_2CR_THRESHOLD = 20_000_000.0
    const val IN_SURCHARGE_5CR_THRESHOLD = 50_000_000.0
    const val IN_GAINS_SURCHARGE_CAP = 0.15

    const val IN_CESS_RATE = 0.04
    const val IN_LTCG_EXEMPTION = 125_000.0
    const val IN_LTCG_RATE = 0.125
    const val IN_STCG_RATE = 0.20

    val IN_NEW_SLABS = listOf(
        TaxSlabSpec("0% (Up to ₹4L)", 400_000.0, 0.00),
        TaxSlabSpec("5% (₹4L – ₹8L)", 800_000.0, 0.05),
        TaxSlabSpec("10% (₹8L – ₹12L)", 1_200_000.0, 0.10),
        TaxSlabSpec("15% (₹12L – ₹16L)", 1_600_000.0, 0.15),
        TaxSlabSpec("20% (₹16L – ₹20L)", 2_000_000.0, 0.20),
        TaxSlabSpec("25% (₹20L – ₹24L)", 2_400_000.0, 0.25),
        TaxSlabSpec("30% (Over ₹24L)", Double.POSITIVE_INFINITY, 0.30)
    )

    val IN_OLD_SLABS = listOf(
        TaxSlabSpec("0% (Up to ₹2.5L)", 250_000.0, 0.00),
        TaxSlabSpec("5% (₹2.5L – ₹5L)", 500_000.0, 0.05),
        TaxSlabSpec("20% (₹5L – ₹10L)", 1_000_000.0, 0.20),
        TaxSlabSpec("30% (Over ₹10L)", Double.POSITIVE_INFINITY, 0.30)
    )

    // US Federal Tax Year 2026
    const val US_SINGLE_STANDARD_DEDUCTION = 16_100.0
    const val US_JOINT_STANDARD_DEDUCTION = 32_200.0
    const val US_RETIREMENT_401K_CAP = 24_500.0
    const val US_HSA_FAMILY_CAP = 8_750.0

    const val US_SINGLE_LTCG_ZERO_LIMIT = 49_450.0
    const val US_SINGLE_LTCG_FIFTEEN_LIMIT = 545_500.0
    const val US_JOINT_LTCG_ZERO_LIMIT = 98_900.0
    const val US_JOINT_LTCG_FIFTEEN_LIMIT = 613_700.0

    const val US_NIIT_RATE = 0.038
    const val US_NIIT_SINGLE_THRESHOLD = 200_000.0
    const val US_NIIT_JOINT_THRESHOLD = 250_000.0

    val US_SINGLE_SLABS = listOf(
        TaxSlabSpec("10% ($0 – $12.4k)", 12_400.0, 0.10),
        TaxSlabSpec("12% ($12.4k – $50.4k)", 50_400.0, 0.12),
        TaxSlabSpec("22% ($50.4k – $105.7k)", 105_700.0, 0.22),
        TaxSlabSpec("24% ($105.7k – $201.8k)", 201_775.0, 0.24),
        TaxSlabSpec("32% ($201.8k – $256.2k)", 256_225.0, 0.32),
        TaxSlabSpec("35% ($256.2k – $640.6k)", 640_600.0, 0.35),
        TaxSlabSpec("37% (Over $640.6k)", Double.POSITIVE_INFINITY, 0.37)
    )

    val US_JOINT_SLABS = listOf(
        TaxSlabSpec("10% ($0 – $24.8k)", 24_800.0, 0.10),
        TaxSlabSpec("12% ($24.8k – $100.8k)", 100_800.0, 0.12),
        TaxSlabSpec("22% ($100.8k – $211.4k)", 211_400.0, 0.22),
        TaxSlabSpec("24% ($211.4k – $403.5k)", 403_550.0, 0.24),
        TaxSlabSpec("32% ($403.5k – $512.4k)", 512_450.0, 0.32),
        TaxSlabSpec("35% ($512.4k – $768.7k)", 768_700.0, 0.35),
        TaxSlabSpec("37% (Over $768.7k)", Double.POSITIVE_INFINITY, 0.37)
    )
}

data class TaxSlabSpec(val label: String, val upperLimit: Double, val rate: Double)

data class IndianTaxRegimeComparison(
    val oldResult: TaxResult,
    val newResult: TaxResult,
    val recommendedRegime: TaxRegime,
    val taxSavings: Double,
    val isTie: Boolean
)

object TaxEngine {

    private val INDIA_SURCHARGE_THRESHOLDS = listOf(
        TaxYearConstants.IN_SURCHARGE_50L_THRESHOLD,
        TaxYearConstants.IN_SURCHARGE_1CR_THRESHOLD,
        TaxYearConstants.IN_SURCHARGE_2CR_THRESHOLD,
        TaxYearConstants.IN_SURCHARGE_5CR_THRESHOLD
    )

    fun calculateTax(params: TaxParams): TaxResult {
        val gross = params.annualIncome.coerceAtLeast(0.0)
        val capGains = params.realizedCapitalGains.coerceAtLeast(0.0)

        val coreWithDeductions = computeCoreTax(params, includeInvestmentDeductions = true)
        val coreWithoutDeductions = computeCoreTax(params, includeInvestmentDeductions = false)
        val taxSaved = (coreWithoutDeductions.totalTax - coreWithDeductions.totalTax).coerceAtLeast(0.0)

        val totalEarnings = gross + capGains
        val effectiveRate = if (totalEarnings > 0.0) {
            (coreWithDeductions.totalTax / totalEarnings).coerceIn(0.0, 0.99)
        } else {
            0.0
        }

        return TaxResult(
            grossIncome = gross,
            standardDeductionUsed = coreWithDeductions.standardDeduction,
            investmentDeductionsUsed = coreWithDeductions.investmentDeduction,
            totalDeductions = coreWithDeductions.standardDeduction + coreWithDeductions.investmentDeduction,
            taxableIncome = coreWithDeductions.taxableIncome,
            ordinaryIncomeTax = coreWithDeductions.ordinaryTax,
            capitalGainsTax = coreWithDeductions.capitalGainsTax,
            surcharge = coreWithDeductions.surcharge,
            netInvestmentIncomeTax = coreWithDeductions.netInvestmentIncomeTax,
            cessOrSurtax = coreWithDeductions.cessOrSurtax,
            totalTaxLiability = coreWithDeductions.totalTax,
            netTakeHomeIncome = (totalEarnings - coreWithDeductions.totalTax).coerceAtLeast(0.0),
            effectiveTaxRate = effectiveRate,
            marginalBracketRate = coreWithDeductions.marginalRate,
            taxSavedFromDeductions = taxSaved,
            bracketBreakdown = coreWithDeductions.breakdown
        )
    }

    fun compareIndianRegimes(params: TaxParams): IndianTaxRegimeComparison {
        val oldRes = calculateTax(params.copy(regime = TaxRegime.IN_OLD))
        val newRes = calculateTax(params.copy(regime = TaxRegime.IN_NEW))
        val diff = newRes.totalTaxLiability - oldRes.totalTaxLiability
        val isTie = abs(diff) < 1.0
        val recommended = if (oldRes.totalTaxLiability < newRes.totalTaxLiability) TaxRegime.IN_OLD else TaxRegime.IN_NEW
        return IndianTaxRegimeComparison(
            oldResult = oldRes,
            newResult = newRes,
            recommendedRegime = recommended,
            taxSavings = abs(diff),
            isTie = isTie
        )
    }

    private data class CoreTaxOutcome(
        val standardDeduction: Double,
        val investmentDeduction: Double,
        val taxableIncome: Double,
        val ordinaryTax: Double,
        val capitalGainsTax: Double,
        val surcharge: Double,
        val netInvestmentIncomeTax: Double,
        val cessOrSurtax: Double,
        val totalTax: Double,
        val marginalRate: Double,
        val breakdown: List<TaxBracketSlice>
    )

    private fun computeCoreTax(params: TaxParams, includeInvestmentDeductions: Boolean): CoreTaxOutcome {
        val gross = params.annualIncome.coerceAtLeast(0.0)
        val capGains = params.realizedCapitalGains.coerceAtLeast(0.0)

        val standardDeduction = if (!params.applyStandardDeduction) {
            0.0
        } else {
            when (params.regime) {
                TaxRegime.US_SINGLE -> TaxYearConstants.US_SINGLE_STANDARD_DEDUCTION
                TaxRegime.US_JOINT -> TaxYearConstants.US_JOINT_STANDARD_DEDUCTION
                TaxRegime.IN_OLD -> TaxYearConstants.IN_OLD_STANDARD_DEDUCTION
                TaxRegime.IN_NEW -> TaxYearConstants.IN_NEW_STANDARD_DEDUCTION
            }
        }

        val rawInvestDeduction = if (!includeInvestmentDeductions) {
            0.0
        } else {
            when (params.regime) {
                TaxRegime.US_SINGLE, TaxRegime.US_JOINT -> {
                    val retCap = params.retirementDeduction.coerceIn(0.0, TaxYearConstants.US_RETIREMENT_401K_CAP)
                    val hsaCap = params.additionalInvestmentDeduction.coerceIn(0.0, TaxYearConstants.US_HSA_FAMILY_CAP)
                    retCap + hsaCap
                }
                TaxRegime.IN_OLD -> {
                    val sec80C = params.retirementDeduction.coerceIn(0.0, TaxYearConstants.IN_OLD_SEC_80C_CAP)
                    val npsAndHealth = params.additionalInvestmentDeduction.coerceIn(0.0, TaxYearConstants.IN_OLD_ADDITIONAL_CAP)
                    sec80C + npsAndHealth
                }
                TaxRegime.IN_NEW -> {
                    // New India regime disallows 80C/80D personal deductions
                    0.0
                }
            }
        }

        val clampedStandard = minOf(gross, standardDeduction)
        val clampedInvest = minOf((gross - clampedStandard).coerceAtLeast(0.0), rawInvestDeduction)
        val taxableIncome = (gross - clampedStandard - clampedInvest).coerceAtLeast(0.0)

        val slabs = slabsForRegime(params.regime)
        val (_, marginalRate, breakdown) = evaluateSlabs(taxableIncome, slabs)

        return if (params.regime.isIndian) {
            val indiaTaxes = computeIndiaTaxAndSurcharge(
                regime = params.regime,
                taxableOrdinary = taxableIncome,
                realizedGains = capGains,
                longTerm = params.longTermGains
            )
            val preCessTotal = indiaTaxes.ordinaryTax + indiaTaxes.capitalGainsTax + indiaTaxes.surcharge
            val cess = preCessTotal * TaxYearConstants.IN_CESS_RATE
            CoreTaxOutcome(
                standardDeduction = clampedStandard,
                investmentDeduction = clampedInvest,
                taxableIncome = taxableIncome,
                ordinaryTax = indiaTaxes.ordinaryTax,
                capitalGainsTax = indiaTaxes.capitalGainsTax,
                surcharge = indiaTaxes.surcharge,
                netInvestmentIncomeTax = 0.0,
                cessOrSurtax = cess,
                totalTax = preCessTotal + cess,
                marginalRate = marginalRate,
                breakdown = breakdown
            )
        } else {
            val unusedDeductions = ((standardDeduction + rawInvestDeduction) - (clampedStandard + clampedInvest))
                .coerceAtLeast(0.0)
            val adjustedGains = (capGains - unusedDeductions).coerceAtLeast(0.0)

            val ordinaryTax = evaluateSlabs(taxableIncome, slabs).first
            val capGainsTax = computeUsCapitalGainsTax(
                regime = params.regime,
                taxableOrdinaryIncome = taxableIncome,
                ordinaryTax = ordinaryTax,
                adjustedGains = adjustedGains,
                longTerm = params.longTermGains,
                slabs = slabs
            )

            val niitThreshold = if (params.regime == TaxRegime.US_JOINT) {
                TaxYearConstants.US_NIIT_JOINT_THRESHOLD
            } else {
                TaxYearConstants.US_NIIT_SINGLE_THRESHOLD
            }
            val magi = (gross - rawInvestDeduction).coerceAtLeast(0.0) + capGains
            val excessAboveThreshold = (magi - niitThreshold).coerceAtLeast(0.0)
            val niitBase = minOf(adjustedGains, excessAboveThreshold)
            val niit = niitBase * TaxYearConstants.US_NIIT_RATE

            CoreTaxOutcome(
                standardDeduction = clampedStandard,
                investmentDeduction = clampedInvest,
                taxableIncome = taxableIncome,
                ordinaryTax = ordinaryTax,
                capitalGainsTax = capGainsTax,
                surcharge = 0.0,
                netInvestmentIncomeTax = niit,
                cessOrSurtax = 0.0,
                totalTax = ordinaryTax + capGainsTax + niit,
                marginalRate = marginalRate,
                breakdown = breakdown
            )
        }
    }

    private data class IndiaTaxComponents(
        val ordinaryTax: Double,
        val capitalGainsTax: Double,
        val surcharge: Double
    )

    private fun computeIndiaTaxAndSurcharge(
        regime: TaxRegime,
        taxableOrdinary: Double,
        realizedGains: Double,
        longTerm: Boolean
    ): IndiaTaxComponents {
        val slabs = slabsForRegime(regime)
        val combinedTotalIncome = taxableOrdinary + realizedGains
        val ordinaryBeforeRebate = evaluateSlabs(taxableOrdinary, slabs).first
        val ordinaryTax = applyIndiaRebate(regime, combinedTotalIncome, ordinaryBeforeRebate)

        val basicExemption = if (regime == TaxRegime.IN_NEW) {
            TaxYearConstants.IN_NEW_BASIC_EXEMPTION
        } else {
            TaxYearConstants.IN_OLD_BASIC_EXEMPTION
        }
        val unusedBasicExemption = (basicExemption - taxableOrdinary).coerceAtLeast(0.0)
        val gainsAfterBasic = (realizedGains - unusedBasicExemption).coerceAtLeast(0.0)
        val capitalGainsTax = if (gainsAfterBasic <= 0.0) {
            0.0
        } else if (longTerm) {
            (gainsAfterBasic - TaxYearConstants.IN_LTCG_EXEMPTION).coerceAtLeast(0.0) * TaxYearConstants.IN_LTCG_RATE
        } else {
            gainsAfterBasic * TaxYearConstants.IN_STCG_RATE
        }

        val ordinarySurchargeRate = when {
            combinedTotalIncome > TaxYearConstants.IN_SURCHARGE_5CR_THRESHOLD -> when {
                regime == TaxRegime.IN_OLD && taxableOrdinary > TaxYearConstants.IN_SURCHARGE_5CR_THRESHOLD -> 0.37
                taxableOrdinary > TaxYearConstants.IN_SURCHARGE_2CR_THRESHOLD -> 0.25
                else -> 0.15
            }
            combinedTotalIncome > TaxYearConstants.IN_SURCHARGE_2CR_THRESHOLD -> {
                if (taxableOrdinary > TaxYearConstants.IN_SURCHARGE_2CR_THRESHOLD) 0.25 else 0.15
            }
            combinedTotalIncome > TaxYearConstants.IN_SURCHARGE_1CR_THRESHOLD -> 0.15
            combinedTotalIncome > TaxYearConstants.IN_SURCHARGE_50L_THRESHOLD -> 0.10
            else -> 0.0
        }
        val gainsSurchargeRate = minOf(ordinarySurchargeRate, TaxYearConstants.IN_GAINS_SURCHARGE_CAP)
        var surcharge = ordinaryTax * ordinarySurchargeRate + capitalGainsTax * gainsSurchargeRate

        for (threshold in INDIA_SURCHARGE_THRESHOLDS) {
            if (combinedTotalIncome > threshold && realizedGains <= threshold) {
                val ordinaryAtThreshold = (threshold - realizedGains).coerceAtLeast(0.0)
                val atThreshold = computeIndiaTaxAndSurcharge(
                    regime = regime,
                    taxableOrdinary = ordinaryAtThreshold,
                    realizedGains = realizedGains,
                    longTerm = longTerm
                )
                val thresholdTotalTax = atThreshold.ordinaryTax + atThreshold.capitalGainsTax + atThreshold.surcharge
                val maxAllowedTaxPlusSurcharge = thresholdTotalTax + (combinedTotalIncome - threshold)
                if (ordinaryTax + capitalGainsTax + surcharge > maxAllowedTaxPlusSurcharge) {
                    surcharge = (maxAllowedTaxPlusSurcharge - ordinaryTax - capitalGainsTax).coerceAtLeast(0.0)
                }
            }
        }

        return IndiaTaxComponents(
            ordinaryTax = ordinaryTax,
            capitalGainsTax = capitalGainsTax,
            surcharge = surcharge
        )
    }

    private fun slabsForRegime(regime: TaxRegime): List<TaxSlabSpec> = when (regime) {
        TaxRegime.US_SINGLE -> TaxYearConstants.US_SINGLE_SLABS
        TaxRegime.US_JOINT -> TaxYearConstants.US_JOINT_SLABS
        TaxRegime.IN_OLD -> TaxYearConstants.IN_OLD_SLABS
        TaxRegime.IN_NEW -> TaxYearConstants.IN_NEW_SLABS
    }

    private fun evaluateSlabs(taxableIncome: Double, slabs: List<TaxSlabSpec>): Triple<Double, Double, List<TaxBracketSlice>> {
        var prevCap = 0.0
        var totalTax = 0.0
        var marginal = slabs.firstOrNull()?.rate ?: 0.0
        val breakdown = mutableListOf<TaxBracketSlice>()

        for (slab in slabs) {
            if (taxableIncome <= prevCap) break
            val ceiling = if (slab.upperLimit.isInfinite()) taxableIncome else minOf(taxableIncome, slab.upperLimit)
            val sliceAmount = (ceiling - prevCap).coerceAtLeast(0.0)
            if (sliceAmount > 0.0) {
                val sliceTax = sliceAmount * slab.rate
                totalTax += sliceTax
                marginal = slab.rate
                breakdown.add(
                    TaxBracketSlice(
                        bracketLabel = slab.label,
                        rate = slab.rate,
                        taxableAmount = sliceAmount,
                        taxAmount = sliceTax
                    )
                )
            }
            prevCap = slab.upperLimit
        }

        return Triple(totalTax, marginal, breakdown)
    }

    private fun applyIndiaRebate(
        regime: TaxRegime,
        totalTaxableIncome: Double,
        ordinaryTax: Double
    ): Double = when (regime) {
        TaxRegime.IN_OLD -> {
            if (totalTaxableIncome <= TaxYearConstants.IN_OLD_REBATE_LIMIT) {
                (ordinaryTax - TaxYearConstants.IN_OLD_REBATE_MAX).coerceAtLeast(0.0)
            } else {
                ordinaryTax
            }
        }
        TaxRegime.IN_NEW -> {
            if (totalTaxableIncome <= TaxYearConstants.IN_NEW_REBATE_LIMIT) {
                (ordinaryTax - TaxYearConstants.IN_NEW_REBATE_MAX).coerceAtLeast(0.0)
            } else {
                val excessAboveLimit = (totalTaxableIncome - TaxYearConstants.IN_NEW_REBATE_LIMIT).coerceAtLeast(0.0)
                minOf(ordinaryTax, excessAboveLimit)
            }
        }
        else -> ordinaryTax
    }

    private fun computeUsCapitalGainsTax(
        regime: TaxRegime,
        taxableOrdinaryIncome: Double,
        ordinaryTax: Double,
        adjustedGains: Double,
        longTerm: Boolean,
        slabs: List<TaxSlabSpec>
    ): Double {
        if (adjustedGains <= 0.0) return 0.0
        if (!longTerm) {
            val combinedTax = evaluateSlabs(taxableOrdinaryIncome + adjustedGains, slabs).first
            return (combinedTax - ordinaryTax).coerceAtLeast(0.0)
        }
        val (zeroLimit, fifteenLimit) = if (regime == TaxRegime.US_JOINT) {
            TaxYearConstants.US_JOINT_LTCG_ZERO_LIMIT to TaxYearConstants.US_JOINT_LTCG_FIFTEEN_LIMIT
        } else {
            TaxYearConstants.US_SINGLE_LTCG_ZERO_LIMIT to TaxYearConstants.US_SINGLE_LTCG_FIFTEEN_LIMIT
        }
        val start = taxableOrdinaryIncome
        val end = taxableOrdinaryIncome + adjustedGains
        val amountAt15 = (minOf(end, fifteenLimit) - maxOf(start, zeroLimit)).coerceAtLeast(0.0)
        val amountAt20 = (end - maxOf(start, fifteenLimit)).coerceAtLeast(0.0)
        return amountAt15 * 0.15 + amountAt20 * 0.20
    }
}
