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
        "salary", "refund", "refunded", "cashback", "reimbursed", "dividend",
        "interest paid", "cr.", "cr", "added to"
    )

    private val expenseKeywords = listOf(
        "debited", "debit", "spent", "paid", "withdrawn", "withdraw",
        "purchase", "purchased", "charged", "sent", "transferred", "auto-pay",
        "autopay", "emi", "dr.", "dr", "pos txn", "upi/", "txfr", "deducted"
    )

    private val otpRejectionPatterns = listOf(
        Regex("""(?i)\b(?:otp|one[- ]time\s+password|verification\s+code|passcode|security\s+code|auth\s+code|mpin)\b"""),
        Regex("""(?i)\bdo\s+not\s+share\b.*\b(?:code|pin|otp)\b""")
    )

    private val failedRejectionPatterns = listOf(
        Regex("""(?i)\b(?:declined|failed|unsuccessful|could\s+not\s+be\s+processed|not\s+processed|insufficient\s+(?:funds|balance)|rejected|cancelled|canceled|invalid\s+(?:pin|cvv|card)|exceeds\s+limit|blocked)\b""")
    )

    private val reminderRejectionPatterns = listOf(
        Regex("""(?i)\b(?:due\s+on|is\s+due|will\s+be\s+(?:debited|charged|deducted|auto[- ]?debited)|auto[- ]?debit\s+scheduled|scheduled\s+for|upcoming\s+(?:bill|payment|emi|debit)|payment\s+reminder|friendly\s+reminder|minimum\s+(?:amount\s+)?due|total\s+(?:amount\s+)?due|pay\s+by|last\s+date\s+to\s+pay|mandate\s+reminder)\b""")
    )

    private val requestRejectionPatterns = listOf(
        Regex("""(?i)\b(?:has\s+requested|requested\s+(?:money|payment|rs|inr|\$|₹)|collect\s+request|payment\s+request|approve\s+to\s+pay|click\s+to\s+pay|tap\s+to\s+pay|accept\s+to\s+pay)\b""")
    )

    private val promoRejectionPatterns = listOf(
        Regex("""(?i)\b(?:pre[- ]?approved|loan\s+offer|special\s+offer|get\s+up\s+to|instant\s+loan|apply\s+now|upgrade\s+your\s+card|congratulations|eligible\s+for|cashback\s+offer|win\s+up\s+to|promo\s+code|flat\s+\d+%\s+off|zero\s+joining\s+fee)\b""")
    )

    private val balanceStatementRegex = Regex(
        """(?i)\b(?:avl\.?\s*bal(?:ance)?|available\s+(?:bal(?:ance)?|credit|limit)|clear\s+bal(?:ance)?|closing\s+bal(?:ance)?|current\s+bal(?:ance)?|total\s+bal(?:ance)?|statement\s+balance|credit\s+limit)\b"""
    )

    private val balancePrefixRegex = Regex(
        """(?i)\b(?:avl\.?\s*bal(?:ance)?|available\s+(?:bal(?:ance)?|credit|limit)|avail\.?\s*bal(?:ance)?|clear\s+bal(?:ance)?|closing\s+bal(?:ance)?|current\s+bal(?:ance)?|curr\.?\s*bal(?:ance)?|total\s+bal(?:ance)?|statement\s+bal(?:ance)?|credit\s+limit|avl\.?\s*limit|limit|min(?:imum)?\s+due|total\s+due|bal(?:ance)?)\b(?:\s*(?:is|of|remains|[:\-=]))?\s*$"""
    )

    private val txnClauseHintRegex = Regex(
        """(?i)\b(?:debited|debit|credited|credit|spent|paid|charged|received|deposited|withdrawn|purchased|purchase|sent|transferred|refund|refunded|cashback|deducted|txn\s+of|payment\s+of|amt\s+of|amount\s+of)\b"""
    )

    private val ownDebitClauseRegex = Regex(
        """(?i)\b(?:debited\s+(?:from|for|towards)|deducted\s+(?:from|for)|withdrawn\s+from|spent\s+on|charged\s+(?:on|to)\s+(?:your\s+)?(?:card|credit\s+card|amex|chase|hdfc|icici|sbi|axis|kotak|citi|discover|bofa|wells))\b"""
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
        "citibank" to "Citibank",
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
        pattern = """(?i)(?<![a-z0-9])(?:rs\.?|inr|usd|\$|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val trailingCurrencyRegex = Regex(
        pattern = """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|usd)(?![a-z0-9])"""
    )

    private val accountMaskRegex = Regex(
        pattern = """(?i)(?:a/c|acct|account|card|ending|xx|x{2,}|no\.?)\s*[*xX#-]*\s*([0-9]{3,4})\b"""
    )

    private val maskedDigitsRegex = Regex(
        pattern = """(?i)(?:xx+|[*]{2,})([0-9]{3,4})\b"""
    )

    private val merchantRegex = Regex(
        pattern = """(?i)\b(?:at|to|towards|for|merchant|vpa|from)\s+([A-Za-z0-9][A-Za-z0-9 &._'-]{1,34}?)(?=\s+(?:on|via|using|ref|bal|avl|is|if|not|info|a/c|acct|card|dated|and)\b|[.,;\n]|$)"""
    )

    private fun containsToken(text: String, token: String): Boolean {
        val pattern = """(?i)(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])"""
        return Regex(pattern).containsMatchIn(text)
    }

    private fun containsAnyToken(text: String, tokens: List<String>): Boolean =
        tokens.any { containsToken(text, it) }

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

        val lower = cleaned.lowercase(Locale.US)
        val rejectionLabel = detectNonPaymentReason(cleaned, lower)
        val amount = extractAmount(cleaned)
        if (rejectionLabel != null) {
            val fp = fingerprintFor(cleaned)
            val source = extractSourceName(cleaned, lower)
            return ParsedSmsDraft(
                rawMessage = cleaned,
                fingerprint = fp,
                type = SmsTransactionType.EXPENSE,
                amount = amount ?: 0.0,
                sourceName = source,
                merchant = rejectionLabel,
                suggestedCategory = "Not a payment",
                isDuplicate = existingFingerprints.contains(fp),
                isNotPayment = true
            )
        }

        if (amount == null || amount <= 0.0) return null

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
            isDuplicate = existingFingerprints.contains(fp),
            isNotPayment = false
        )
    }

    private fun detectNonPaymentReason(cleaned: String, lower: String): String? {
        if (otpRejectionPatterns.any { it.containsMatchIn(cleaned) }) {
            return "OTP / Verification Code"
        }
        if (requestRejectionPatterns.any { it.containsMatchIn(cleaned) }) {
            return "Payment Request"
        }
        if (reminderRejectionPatterns.any { it.containsMatchIn(cleaned) }) {
            return "Upcoming / Due Reminder"
        }
        if (promoRejectionPatterns.any { it.containsMatchIn(cleaned) }) {
            return "Promotional Offer"
        }
        val isRefundOrReversalCredit = (containsToken(lower, "refund") || containsToken(lower, "refunded")) &&
            (containsToken(lower, "credited") || containsToken(lower, "credit"))
        if (!isRefundOrReversalCredit && failedRejectionPatterns.any { it.containsMatchIn(cleaned) }) {
            return "Declined / Failed Attempt"
        }

        val sanitizedForCompletedCheck = lower.replace(
            Regex("""\b(?:credit\s+card|debit\s+card|credit\s+limit|available\s+credit|avl\.?\s*credit|credit\s+line)\b"""),
            " "
        )
        val hasCompletedTxnSignal = containsAnyToken(sanitizedForCompletedCheck, creditKeywords) ||
            containsAnyToken(sanitizedForCompletedCheck, expenseKeywords)
        val isOnlyStatementOrCreditCardBalance = balanceStatementRegex.containsMatchIn(cleaned) && !hasCompletedTxnSignal
        if (isOnlyStatementOrCreditCardBalance) {
            return "Balance / Statement Notice"
        }

        // Balance-only alerts sometimes use bare "Bal" or "Balance" without completed transaction verbs
        if ((containsToken(lower, "bal") || containsToken(lower, "balance")) && !hasCompletedTxnSignal) {
            return "Balance / Statement Notice"
        }
        return null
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
                if (lines.size > 1 && lines.all { extractAmount(it) != null || detectNonPaymentReason(it, it.lowercase(Locale.US)) != null }) {
                    lines
                } else {
                    listOf(chunk.trim())
                }
            }
            .filter { it.isNotBlank() }
        return byBlankLine
    }

    private data class AmountCandidate(
        val value: Double,
        val startIndex: Int,
        val endIndex: Int,
        val score: Int
    )

    private fun extractAmount(text: String): Double? {
        val matches = (currencyAmountRegex.findAll(text) + trailingCurrencyRegex.findAll(text))
            .distinctBy { it.range.first }
            .toList()
        if (matches.isEmpty()) return null

        val candidates = matches.mapNotNull { match ->
            val numeric = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (numeric == null || numeric <= 0.0) return@mapNotNull null

            val start = match.range.first
            val end = match.range.last + 1
            val clauseStart = findClauseBoundaryBefore(text, start)
            val clauseEnd = findClauseBoundaryAfter(text, end)
            val immediateBefore = text.substring((start - 28).coerceAtLeast(clauseStart), start)
            val beforeInClause = text.substring(clauseStart, start)
            val afterInClause = text.substring(end, clauseEnd)

            val isBalanceNumber = balancePrefixRegex.containsMatchIn(immediateBefore)
            val hasTxnVerbNearby = txnClauseHintRegex.containsMatchIn(beforeInClause) ||
                txnClauseHintRegex.containsMatchIn(afterInClause)

            var score = 0
            if (isBalanceNumber) {
                score -= 200
            } else if (hasTxnVerbNearby) {
                score += 100
            }
            if (!isBalanceNumber && start < text.length / 2) score += 5

            AmountCandidate(
                value = numeric,
                startIndex = start,
                endIndex = end,
                score = score
            )
        }
        if (candidates.isEmpty()) return null
        val best = candidates.maxByOrNull { it.score } ?: return null
        if (best.score <= -50 && candidates.none { it.score > -50 }) {
            // Every found amount was clearly a balance/limit value
            return candidates.first().value
        }
        return best.value
    }

    private fun findClauseBoundaryBefore(text: String, index: Int): Int {
        var i = (index - 1).coerceAtMost(text.length - 1)
        val minBound = (index - 45).coerceAtLeast(0)
        while (i > minBound) {
            val ch = text[i]
            if (ch == '\n' || ch == ';') return i + 1
            if (ch == '.' && i + 1 < text.length && text[i + 1] == ' ') {
                // Avoid splitting on decimal points or "Rs."
                val prevTwo = text.substring((i - 2).coerceAtLeast(0), i).lowercase(Locale.US)
                if (prevTwo != "rs" && prevTwo != "mr" && prevTwo != "no") {
                    return i + 1
                }
            }
            i--
        }
        return minBound
    }

    private fun findClauseBoundaryAfter(text: String, index: Int): Int {
        var i = index
        val maxBound = (index + 40).coerceAtMost(text.length)
        while (i < maxBound) {
            val ch = text[i]
            if (ch == '\n' || ch == ';') return i
            if (ch == '.' && (i + 1 == text.length || text[i + 1] == ' ')) {
                return i
            }
            i++
        }
        return maxBound
    }

    private fun detectTransactionType(lower: String): SmsTransactionType {
        // Explicit "debited from [own account]" (even when followed by "credited to [merchant/recipient]") is always an expense unless reversed/refunded
        val hasRefundSignal = containsToken(lower, "refund") || containsToken(lower, "refunded") || containsToken(lower, "cashback")
        if (!hasRefundSignal && ownDebitClauseRegex.containsMatchIn(lower)) {
            return SmsTransactionType.EXPENSE
        }

        // Check explicit credit signals when not negated by "credit card" spend phrasing
        val isCreditCardSpend = containsToken(lower, "credit card") &&
            (containsToken(lower, "spent") || containsToken(lower, "debited") || containsToken(lower, "charged") ||
                containsToken(lower, "purchase") || containsToken(lower, "purchased") || containsToken(lower, "paid"))

        if (!isCreditCardSpend) {
            val hasCreditSignal = containsAnyToken(lower, creditKeywords)
            val hasDebitSignal = containsAnyToken(lower, expenseKeywords)
            if (hasCreditSignal && !hasDebitSignal) return SmsTransactionType.CREDIT
            if (hasCreditSignal && (containsToken(lower, "credited") || containsToken(lower, "deposited") ||
                    containsToken(lower, "refund") || containsToken(lower, "refunded") ||
                    containsToken(lower, "salary") || containsToken(lower, "cashback"))
            ) {
                return SmsTransactionType.CREDIT
            }
        }
        return SmsTransactionType.EXPENSE
    }

    private fun extractSourceName(raw: String, lower: String): String {
        val matchedBank = knownSources.firstOrNull { (key, _) -> containsToken(lower, key) }?.second
        val lastDigits = accountMaskRegex.find(raw)?.groupValues?.getOrNull(1)
            ?: maskedDigitsRegex.find(raw)?.groupValues?.getOrNull(1)

        val instrumentLabel = when {
            matchedBank != null && containsToken(lower, "credit card") -> "$matchedBank Card"
            matchedBank != null -> matchedBank
            containsToken(lower, "credit card") -> "Credit Card"
            containsToken(lower, "debit card") -> "Debit Card"
            containsToken(lower, "card") -> "Card"
            containsToken(lower, "checking") -> "Checking"
            containsToken(lower, "savings") -> "Savings"
            containsToken(lower, "a/c") || containsToken(lower, "acct") || containsToken(lower, "account") -> "Bank A/c"
            else -> "Wallet / Bank"
        }

        return if (!lastDigits.isNullOrBlank()) {
            "$instrumentLabel ••$lastDigits"
        } else {
            instrumentLabel
        }
    }

    private fun extractMerchant(raw: String, type: SmsTransactionType, source: String): String {
        val match = merchantRegex.findAll(raw)
        for (m in match) {
            val extracted = m.groupValues.getOrNull(1)?.trim()
            if (!extracted.isNullOrBlank() && extracted.length >= 2) {
                val lowerExt = extracted.lowercase(Locale.US)
                val looksLikeBankSelfRef = lowerExt.startsWith("a/c") ||
                    lowerExt.startsWith("acct") ||
                    lowerExt.startsWith("xx") ||
                    lowerExt.startsWith("your ") ||
                    lowerExt.equals(source, ignoreCase = true)
                if (!looksLikeBankSelfRef) {
                    return extracted.trimEnd('-', '.', ',', ':')
                }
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
                containsAnyToken(combined, listOf("salary", "payroll")) -> "Salary"
                containsAnyToken(combined, listOf("dividend", "interest")) -> "Investment Return"
                containsAnyToken(combined, listOf("refund", "refunded", "cashback")) -> "Credit / Refund"
                else -> "Credit / Income"
            }
        }
        return when {
            containsAnyToken(
                combined,
                listOf("swiggy", "zomato", "uber eats", "starbucks", "cafe", "restaurant",
                    "trader joe", "trader joe's", "whole foods", "grocery", "food", "dining")
            ) -> "Food & Dining"

            containsAnyToken(
                combined,
                listOf("electric", "power", "water", "internet", "broadband", "airtel",
                    "jio", "verizon", "coned", "utilities", "bill")
            ) -> "Utilities"

            containsAnyToken(combined, listOf("rent", "mortgage", "housing")) -> "Housing"

            containsAnyToken(
                combined,
                listOf("netflix", "spotify", "prime", "subscription", "apple.com")
            ) -> "Subscription"

            containsAnyToken(combined, listOf("emi", "loan", "card bill", "repay", "repayment")) -> "Debt Payment"

            containsAnyToken(
                combined,
                listOf("sip", "mutual fund", "vanguard", "zerodha", "groww", "fidelity")
            ) -> "Investment SIP"

            containsAnyToken(
                combined,
                listOf("uber", "lyft", "ola", "fuel", "shell", "petrol", "metro", "transit")
            ) -> "Transport"

            else -> "Shopping & Misc"
        }
    }

    fun fingerprintFor(normalizedText: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizedText.lowercase(Locale.US).toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
