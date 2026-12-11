package com.example.services

import com.example.models.ParsedSmsDraft
import com.example.models.SmsLedgerSummary
import com.example.models.SmsTransactionEntry
import com.example.models.SmsTransactionType
import com.example.models.SourceLedgerBreakdown
import java.security.MessageDigest
import java.util.Locale

object SmsTransactionParser {

    private val creditKeywords = listOf(
        "credited", "credit", "received", "deposited", "deposit",
        "salary", "refund", "cashback", "reimbursed", "dividend",
        "interest paid", "cr.", " cr ", "added to"
    )

    private val expenseKeywords = listOf(
        "debited", "debit", "spent", "paid", "withdrawn", "withdraw",
        "purchase", "charged", "sent", "transferred", "auto-pay",
        "autopay", "emi", "dr.", " dr ", "pos txn", "upi/", "txfr"
    )

    private val knownSources = listOf(
        "hdfc" to "HDFC Bank",
        "icici" to "ICICI Bank",
        "sbi" to "SBI",
        "axis" to "Axis Bank",
        "kotak" to "Kotak Bank",
        "chase" to "Chase",
        "amex" to "American Express",
        "american express" to "American Express",
        "citi" to "Citibank",
        "capital one" to "Capital One",
        "bank of america" to "Bank of America",
        "bofa" to "Bank of America",
        "wells fargo" to "Wells Fargo",
        "discover" to "Discover",
        "apple card" to "Apple Card",
        "paytm" to "Paytm",
        "gpay" to "Google Pay",
        "google pay" to "Google Pay",
        "phonepe" to "PhonePe",
        "paypal" to "PayPal",
        "venmo" to "Venmo",
        "zelle" to "Zelle",
        "upi" to "UPI Wallet"
    )

    private val currencyAmountRegex = Regex(
        pattern = """(?i)(?:rs\.?|inr|usd|\$|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val trailingCurrencyRegex = Regex(
        pattern = """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|usd)"""
    )

    private val accountMaskRegex = Regex(
        pattern = """(?i)(?:a/c|acct|account|card|ending|xx|x{2,}|no\.?)\s*[*xX#-]*\s*([0-9]{3,4})\b"""
    )

    private val maskedDigitsRegex = Regex(
        pattern = """(?i)(?:xx+|[*]{2,})([0-9]{3,4})\b"""
    )

    private val merchantRegex = Regex(
        pattern = """(?i)\b(?:at|to|towards|for|merchant|vpa|from)\s+([A-Za-z0-9][A-Za-z0-9 &._'-]{1,34}?)(?=\s+(?:on|via|using|ref|bal|avl|is|if|not|info|a/c|acct|card|dated)\b|[.,;\n]|$)"""
    )

    fun parseBulkMessages(
        rawText: String,
        existingFingerprints: Set<String> = emptySet()
    ): List<ParsedSmsDraft> {
        if (rawText.isBlank()) return emptyList()
        val blocks = splitIntoMessages(rawText)
        return blocks.mapNotNull { msg ->
            parseSingleMessage(msg, existingFingerprints)
        }
    }

    fun parseSingleMessage(
        rawMessage: String,
        existingFingerprints: Set<String> = emptySet()
    ): ParsedSmsDraft? {
        val cleaned = rawMessage.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length < 6) return null

        val amount = extractAmount(cleaned) ?: return null
        if (amount <= 0.0) return null

        val lower = cleaned.lowercase(Locale.US)
        val type = detectTransactionType(lower)
        val source = extractSourceName(cleaned, lower)
        val merchant = extractMerchant(cleaned, type, source)
        val category = inferCategory(lower, type, merchant)
        val fp = fingerprintFor(cleaned)

        return ParsedSmsDraft(
            rawMessage = cleaned,
            fingerprint = fp,
            type = type,
            amount = amount,
            sourceName = source,
            merchant = merchant,
            suggestedCategory = category,
            isDuplicate = existingFingerprints.contains(fp)
        )
    }

    fun summarizeLedger(entries: List<SmsTransactionEntry>): SmsLedgerSummary {
        var totalExp = 0.0
        var totalCr = 0.0
        val bySource = linkedMapOf<String, MutableList<SmsTransactionEntry>>()

        entries.forEach { entry ->
            when (entry.type) {
                SmsTransactionType.EXPENSE -> totalExp += entry.amount
                SmsTransactionType.CREDIT -> totalCr += entry.amount
            }
            bySource.getOrPut(entry.sourceName) { mutableListOf() }.add(entry)
        }

        val breakdowns = bySource.map { (source, list) ->
            SourceLedgerBreakdown(
                sourceName = source,
                totalExpenses = list.filter { it.type == SmsTransactionType.EXPENSE }.sumOf { it.amount },
                totalCredits = list.filter { it.type == SmsTransactionType.CREDIT }.sumOf { it.amount },
                transactionCount = list.size
            )
        }.sortedByDescending { it.totalExpenses + it.totalCredits }

        return SmsLedgerSummary(
            totalExpenses = totalExp,
            totalCredits = totalCr,
            entryCount = entries.size,
            sourceBreakdowns = breakdowns
        )
    }

    fun sampleMessages(isIndianCurrency: Boolean): String {
        return if (isIndianCurrency) {
            listOf(
                "Rs. 840.00 debited from HDFC Bank A/c XX4521 at Swiggy Instamart via UPI Ref 6129.",
                "INR 2,150.00 spent on ICICI Credit Card XX8812 at Reliance Power Utilities on 23-Nov.",
                "HDFC Bank A/c XX4521 credited with Rs. 15,000.00 from Freelance Consulting Payout."
            ).joinToString("\n\n")
        } else {
            listOf(
                "Chase Card XX4521: You spent $64.50 at Trader Joe's on Nov 23.",
                "Amex ending 8812 charged $129.00 at ConEd Utilities AutoPay.",
                "Direct Deposit: $1,250.00 credited to Chase Checking XX4521 from Acme Corp Payroll."
            ).joinToString("\n\n")
        }
    }

    private fun splitIntoMessages(rawText: String): List<String> {
        val byBlankLine = rawText.split(Regex("\\r?\\n\\s*\\r?\\n"))
            .flatMap { chunk ->
                val lines = chunk.lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (lines.size > 1 && lines.all { extractAmount(it) != null }) {
                    lines
                } else {
                    listOf(chunk.trim())
                }
            }
            .filter { it.isNotBlank() }
        return byBlankLine
    }

    private fun extractAmount(text: String): Double? {
        val match = currencyAmountRegex.find(text) ?: trailingCurrencyRegex.find(text)
        if (match != null) {
            val numeric = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (numeric != null && numeric > 0.0) return numeric
        }
        return null
    }

    private fun detectTransactionType(lower: String): SmsTransactionType {
        // Check explicit credit signals when not negated by "credit card" spend phrasing
        val isCreditCardSpend = lower.contains("credit card") &&
            (lower.contains("spent") || lower.contains("debited") || lower.contains("charged") || lower.contains("purchase") || lower.contains("paid"))

        if (!isCreditCardSpend) {
            val hasCreditSignal = creditKeywords.any { lower.contains(it) }
            val hasDebitSignal = expenseKeywords.any { lower.contains(it) }
            if (hasCreditSignal && !hasDebitSignal) return SmsTransactionType.CREDIT
            if (hasCreditSignal && (lower.contains("credited") || lower.contains("deposited") || lower.contains("refund") || lower.contains("salary") || lower.contains("cashback"))) {
                return SmsTransactionType.CREDIT
            }
        }
        return SmsTransactionType.EXPENSE
    }

    private fun extractSourceName(raw: String, lower: String): String {
        val matchedBank = knownSources.firstOrNull { (key, _) -> lower.contains(key) }?.second
        val lastDigits = accountMaskRegex.find(raw)?.groupValues?.getOrNull(1)
            ?: maskedDigitsRegex.find(raw)?.groupValues?.getOrNull(1)

        val instrumentLabel = when {
            matchedBank != null && lower.contains("credit card") -> "$matchedBank Card"
            matchedBank != null -> matchedBank
            lower.contains("credit card") -> "Credit Card"
            lower.contains("debit card") -> "Debit Card"
            lower.contains("card") -> "Card"
            lower.contains("checking") -> "Checking"
            lower.contains("savings") -> "Savings"
            lower.contains("a/c") || lower.contains("acct") || lower.contains("account") -> "Bank A/c"
            else -> "Wallet / Bank"
        }

        return if (!lastDigits.isNullOrBlank()) {
            "$instrumentLabel ••$lastDigits"
        } else {
            instrumentLabel
        }
    }

    private fun extractMerchant(raw: String, type: SmsTransactionType, source: String): String {
        val match = merchantRegex.find(raw)
        val extracted = match?.groupValues?.getOrNull(1)?.trim()
        if (!extracted.isNullOrBlank() && extracted.length >= 2) {
            val lowerExt = extracted.lowercase(Locale.US)
            val looksLikeBankSelfRef = lowerExt.startsWith("a/c") ||
                lowerExt.startsWith("acct") ||
                lowerExt.startsWith("xx") ||
                lowerExt.equals(source, ignoreCase = true)
            if (!looksLikeBankSelfRef) {
                return extracted.trimEnd('-', '.', ',', ':')
            }
        }
        return if (type == SmsTransactionType.CREDIT) "Credit Deposit" else "Card / UPI Spend"
    }

    private fun inferCategory(
        lower: String,
        type: SmsTransactionType,
        merchant: String
    ): String {
        val combined = "$lower ${merchant.lowercase(Locale.US)}"
        if (type == SmsTransactionType.CREDIT) {
            return when {
                combined.contains("salary") || combined.contains("payroll") -> "Salary"
                combined.contains("dividend") || combined.contains("interest") -> "Investment Return"
                combined.contains("refund") || combined.contains("cashback") -> "Credit / Refund"
                else -> "Credit / Income"
            }
        }
        return when {
            combined.contains("swiggy") || combined.contains("zomato") || combined.contains("uber eats") ||
                combined.contains("starbucks") || combined.contains("cafe") || combined.contains("restaurant") ||
                combined.contains("trader joe") || combined.contains("whole foods") || combined.contains("grocery") ||
                combined.contains("food") || combined.contains("dining") -> "Food & Dining"

            combined.contains("electric") || combined.contains("power") || combined.contains("water") ||
                combined.contains("internet") || combined.contains("broadband") || combined.contains("airtel") ||
                combined.contains("jio") || combined.contains("verizon") || combined.contains("coned") ||
                combined.contains("utilities") || combined.contains("bill") -> "Utilities"

            combined.contains("rent") || combined.contains("mortgage") || combined.contains("housing") -> "Housing"

            combined.contains("netflix") || combined.contains("spotify") || combined.contains("prime") ||
                combined.contains("subscription") || combined.contains("apple.com") -> "Subscription"

            combined.contains("emi") || combined.contains("loan") || combined.contains("card bill") ||
                combined.contains("repay") -> "Debt Payment"

            combined.contains("sip") || combined.contains("mutual fund") || combined.contains("vanguard") ||
                combined.contains("zerodha") || combined.contains("groww") || combined.contains("fidelity") -> "Investment SIP"

            combined.contains("uber") || combined.contains("lyft") || combined.contains("ola") ||
                combined.contains("fuel") || combined.contains("shell") || combined.contains("petrol") ||
                combined.contains("metro") || combined.contains("transit") -> "Transport"

            else -> "Shopping & Misc"
        }
    }

    fun fingerprintFor(normalizedText: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizedText.lowercase(Locale.US).toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
