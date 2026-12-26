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

    private val completedTransactionVerbs = listOf(
        "debited", "credited", "spent", "paid", "sent", "received",
        "withdrawn", "deposited", "charged", "deducted", "purchased",
        "transferred", "refunded"
    )

    private val madeTransactionVerbRegex = Regex(
        """(?i)\bmade\s+an?\b.{0,60}?\btransaction\b"""
    )

    private val sentenceDisqualifierPatterns = listOf(
        Regex("""(?i)\b(?:will\s+be|to\s+be|is\s+due|scheduled|declined|failed|unsuccessful|rejected|could\s+not|not\s+processed|insufficient|requested|approve\s+to\s+pay|pre[- ]?approved|get\s+up\s+to|win\s+up\s+to|eligible)\b"""),
        Regex("""(?i)\b(?:otp\s+(?:for|is)|is\s+your\s+otp|code\s+is)\b""")
    )

    private val crossSentenceFailureRegex = Regex(
        """(?i)\b(?:transaction\s+(?:failed|declined|was\s+declined|has\s+been\s+declined|unsuccessful)|tx?n\s+failed|has\s+been\s+declined|was\s+declined|payment\s+failed)\b"""
    )

    private val nonSplittingAbbreviations = setOf(
        "rs", "no", "ref", "trxn", "avl", "dr", "cr", "mr", "ms", "st", "etc"
    )

    private val ownDebitClauseRegex = Regex(
        """(?i)\b(?:debited\s+(?:from|for|towards|by)|deducted\s+(?:from|for)|withdrawn\s+from|spent\s+on|charged\s+(?:on|to)\s+(?:your\s+)?(?:card|credit\s+card|amex|chase|hdfc|icici|sbi|axis|kotak|citi|citibank|discover|bofa|wells))\b"""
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

    private val ownBankOrAccountExactTokens = setOf(
        "hdfc", "hdfc bank", "icici", "icici bank", "sbi", "state bank of india",
        "axis", "axis bank", "kotak", "kotak bank", "kotak mahindra bank",
        "chase", "amex", "american express", "citi", "citibank", "capital one",
        "bank of america", "bofa", "wells fargo", "discover", "apple card",
        "paytm", "google pay", "gpay", "phonepe", "paypal", "venmo", "zelle",
        "upi", "upi wallet", "your account", "your card", "account", "acct",
        "bank", "bank a/c", "credit card", "debit card", "checking", "savings",
        "anyone", "someone", "no one"
    )

    private val currencyAmountRegex = Regex(
        pattern = """(?i)(?<![a-z0-9])(?:rs\.?|inr|usd|\$|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val trailingCurrencyRegex = Regex(
        pattern = """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|usd)(?![a-z0-9])"""
    )

    private val verbAmountFallbackRegex = Regex(
        pattern = """(?i)\b(?:debited|credited)\s+(?:by|for|with)\s+([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?=\s|$|[,;!?]|\.(?:\s|$))"""
    )

    private val accountMaskRegex = Regex(
        pattern = """(?i)(?:a/c|acct|account|card|ending|xx|x{2,}|no\.?)\s*[*xX#-]*\s*([0-9]{3,4})\b"""
    )

    private val maskedDigitsRegex = Regex(
        pattern = """(?i)(?:xx+|[*]{2,})([0-9]{3,4})\b"""
    )

    private const val MERCHANT_BODY = """([A-Za-z0-9₹$][A-Za-z0-9 @&._'/-]{0,42}?)"""
    private const val MERCHANT_STOP =
        """(?=\s+(?:on|via|using|ref[:#.]?|refno|ref\s+no\.?|upi(?::|/|\s|$)|avl\.?|bal|not|if|is|has\s+been|was|were|debited|paid|for|from|dated|and|a/c|acct|account|card|credited|by)\b|\s+\d{1,2}[/-]\d{1,2}(?:[/-]\d{2,4})?\b|\s+\d{1,2}[-\s]?(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*(?:[-\s]?\d{2,4})?\b|\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+\d{1,2}\b|[.,](?=\s|$)|[;(\n]|$)"""

    private val expenseMerchantPatterns = listOf(
        Regex("""(?i)\bat\s+$MERCHANT_BODY$MERCHANT_STOP"""),
        Regex("""(?i)(?<!trf\s)\bto\s+$MERCHANT_BODY$MERCHANT_STOP"""),
        Regex("""(?i)\btrf\s+to\s+$MERCHANT_BODY$MERCHANT_STOP"""),
        Regex("""(?i)\btowards\s+$MERCHANT_BODY$MERCHANT_STOP"""),
        Regex("""(?i);\s*$MERCHANT_BODY\s+credited\b"""),
        Regex("""(?i)\bwith\s+$MERCHANT_BODY$MERCHANT_STOP""")
    )

    private val creditMerchantPatterns = listOf(
        Regex("""(?i)\bby\s+(?:neft|imps|upi|rtgs)\s+from\s+$MERCHANT_BODY$MERCHANT_STOP"""),
        Regex("""(?i)\bfrom\s+$MERCHANT_BODY$MERCHANT_STOP""")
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
        val isCardBillPayment = isCardBillPaymentMessage(completedText(cleaned), type)
        val category = if (isCardBillPayment) "Debt Payment" else inferCategory(lower, type, merchant)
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
            isNotPayment = false,
            isCardBillPayment = isCardBillPayment
        )
    }

    private fun completedText(cleaned: String): String =
        splitIntoSentences(cleaned).filter { isCompletedTransactionSentence(it) }.joinToString(" ").ifBlank { cleaned }.lowercase(Locale.US)

    private fun isCardBillPaymentMessage(lower: String, type: SmsTransactionType): Boolean {
        if (type != SmsTransactionType.CREDIT) return false
        val hasRefundSignal = containsToken(lower, "refund") ||
            containsToken(lower, "refunded") ||
            containsToken(lower, "cashback")
        if (hasRefundSignal) return false
        val mentionsCreditCard = containsToken(lower, "credit card")
        val hasPaymentReceived = containsToken(lower, "payment") ||
            containsToken(lower, "received") ||
            containsToken(lower, "bill")
        return mentionsCreditCard && hasPaymentReceived
    }

    private fun splitIntoSentences(text: String): List<String> {
        val sentences = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '\r' || ch == '\n' || ch == ';' || ch == '!' || ch == '?' -> {
                    val part = current.toString().trim()
                    if (part.isNotEmpty()) sentences.add(part)
                    current.clear()
                }
                ch == '.' && i + 1 < text.length && text[i + 1].isWhitespace() -> {
                    // Do not split inside known abbreviations or inside decimal numbers (already guarded by next whitespace check)
                    val wordBefore = current.toString()
                        .takeLastWhile { it.isLetter() }
                        .lowercase(Locale.US)
                    if (wordBefore in nonSplittingAbbreviations) {
                        current.append(ch)
                    } else {
                        val part = current.toString().trim()
                        if (part.isNotEmpty()) sentences.add(part)
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
            i++
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) sentences.add(tail)
        return sentences
    }

    private fun isCompletedTransactionSentence(sentence: String): Boolean {
        val lowerSentence = sentence.lowercase(Locale.US)
        if (extractAmount(sentence) == null) return false
        val hasCompletedVerb = containsAnyToken(lowerSentence, completedTransactionVerbs) ||
            madeTransactionVerbRegex.containsMatchIn(sentence)
        if (!hasCompletedVerb) return false
        return sentenceDisqualifierPatterns.none { it.containsMatchIn(lowerSentence) }
    }

    private fun detectNonPaymentReason(cleaned: String, lower: String): String? {
        val sentences = splitIntoSentences(cleaned)
        val completedSentenceIndices = sentences.indices.filter { idx ->
            isCompletedTransactionSentence(sentences[idx])
        }
        if (completedSentenceIndices.isNotEmpty()) {
            // Point 1d exception: another sentence explicitly indicates this transaction failed / was declined without a credit/refund
            val hasRefundOrCredit = containsToken(lower, "refund") ||
                containsToken(lower, "refunded") ||
                containsToken(lower, "cashback")
            val otherSentenceDeclinedOrFailed = sentences.indices.any { idx ->
                idx !in completedSentenceIndices &&
                    !hasRefundOrCredit &&
                    crossSentenceFailureRegex.containsMatchIn(sentences[idx])
            }
            if (otherSentenceDeclinedOrFailed) {
                return "Declined / Failed Attempt"
            }
            return null
        }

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
        val currencyMatches = (currencyAmountRegex.findAll(text) + trailingCurrencyRegex.findAll(text))
            .distinctBy { it.range.first }
            .toList()

        val candidates = mutableListOf<AmountCandidate>()

        currencyMatches.forEach { match ->
            val numeric = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (numeric == null || numeric <= 0.0) return@forEach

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

            candidates.add(
                AmountCandidate(
                    value = numeric,
                    startIndex = start,
                    endIndex = end,
                    score = score
                )
            )
        }

        verbAmountFallbackRegex.findAll(text).forEach { match ->
            val rawToken = match.groupValues[1]
            // Avoid matching unformatted 9+ digit phone, account, or reference numbers
            if (!rawToken.contains(',') && !rawToken.contains('.') && rawToken.length >= 9) return@forEach
            val numeric = rawToken.replace(",", "").toDoubleOrNull() ?: return@forEach
            if (numeric <= 0.0 || numeric >= 1_000_000_000.0) return@forEach
            val overlapsCurrency = candidates.any {
                match.range.first < it.endIndex && match.range.last >= it.startIndex
            }
            if (!overlapsCurrency) {
                candidates.add(
                    AmountCandidate(
                        value = numeric,
                        startIndex = match.range.first,
                        endIndex = match.range.last + 1,
                        score = 80
                    )
                )
            }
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

    private fun isValidMerchantCandidate(candidate: String, source: String): Boolean {
        val trimmed = candidate.trim().trimEnd('-', '.', ',', ':')
        if (trimmed.length < 2) return false
        val first = trimmed.first()
        if (first == '$' || first == '₹' || first == '€' || first == '£' || first.isDigit()) return false

        val lower = trimmed.lowercase(Locale.US)
        if (Regex("""^(?:rs|inr|usd)(?:\.|\b)""").containsMatchIn(lower)) return false
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.")) return false

        val strippedSource = source.replace(Regex("""\s*••[0-9]+$"""), "").trim().lowercase(Locale.US)
        if (lower == source.lowercase(Locale.US) || (strippedSource.isNotEmpty() && lower == strippedSource)) {
            return false
        }
        if (lower in ownBankOrAccountExactTokens) return false
        if (lower.startsWith("a/c") ||
            lower.startsWith("acct") ||
            lower.startsWith("account") ||
            lower.startsWith("card ") ||
            lower.startsWith("your ") ||
            lower.startsWith("xx") ||
            lower.startsWith("*") ||
            lower.startsWith("ending ")
        ) {
            return false
        }
        if (Regex("""^(?:[a-z\s]+?\s+)?(?:bank|a/c|acct|account|credit card|debit card|card)\s+(?:a/c|acct|xx|\*|ending|no\.?|[0-9x*]+)""").containsMatchIn(lower)) {
            return false
        }
        return true
    }

    private fun extractMerchant(raw: String, type: SmsTransactionType, source: String): String {
        val patterns = if (type == SmsTransactionType.CREDIT) {
            creditMerchantPatterns
        } else {
            expenseMerchantPatterns
        }
        for (regex in patterns) {
            for (m in regex.findAll(raw)) {
                val extracted = m.groupValues.getOrNull(1)
                    ?.trim()
                    ?.trimEnd('-', '.', ',', ':')
                    ?: continue
                if (isValidMerchantCandidate(extracted, source)) {
                    return extracted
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
