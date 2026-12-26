package com.example.services

import java.util.Locale
import kotlin.math.roundToInt

object Formatters {
    const val FINANCIAL_DISCLAIMER =
        "For education and planning only. Not financial, investment or tax advice. Tax rules change — verify with a qualified professional."

    fun formatPercentValue(percent: Double): String {
        val roundedTenths = (percent * 10.0).roundToInt()
        return if (roundedTenths % 10 == 0) {
            "${roundedTenths / 10}%"
        } else {
            "${String.format(Locale.US, "%.1f", roundedTenths / 10.0)}%"
        }
    }

    fun formatRatePercent(rateDecimal: Double): String = formatPercentValue(rateDecimal * 100.0)
}
