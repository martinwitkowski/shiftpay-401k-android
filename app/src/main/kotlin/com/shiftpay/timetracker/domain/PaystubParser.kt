package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import com.shiftpay.timetracker.model.NyLocalTaxType
import kotlin.math.abs
import kotlin.math.roundToInt

data class DetectedOtherDeduction(
    val name: String,
    val amount: Double,
    val percentOfGross: Double? = null,
    val isPreTax: Boolean = false
)

data class DetectedCustomTax(
    val name: String,
    val amount: Double,
    val percentOfGross: Double? = null,
    val appliesToTaxableWages: Boolean = false
)

data class ParsedPaystubResult(
    val rawText: String,
    val grossPay: Double? = null,
    val grossPayWasInferred: Boolean = false,
    val netPay: Double? = null,
    val regularHourlyRate: Double? = null,
    val overtimeHourlyRate: Double? = null,
    val federalTaxAmount: Double? = null,
    val stateTaxAmount: Double? = null,
    val localTaxAmount: Double? = null,
    val socialSecurityAmount: Double? = null,
    val medicareAmount: Double? = null,
    val nyPflAmount: Double? = null,
    val nySdiAmount: Double? = null,
    val unionDuesAmount: Double? = null,
    val traditional401kAmount: Double? = null,
    val roth401kAmount: Double? = null,
    val customTaxes: List<DetectedCustomTax> = emptyList(),
    val otherDeductions: List<DetectedOtherDeduction> = emptyList(),
    val unaccountedDeductionAmount: Double? = null,
    val unaccountedDeductionPercent: Double? = null,
    val federalTaxPercent: Double? = null,
    val stateTaxPercent: Double? = null,
    val localTaxPercent: Double? = null,
    val unionDuesPercent: Double? = null,
    val traditional401kPercent: Double? = null,
    val roth401kPercent: Double? = null,
    val detected401kType: Contribution401kType? = null,
    val detectedNyLocalType: NyLocalTaxType? = null,
    val detectedFica: Boolean = false,
    val detectedNyStatutory: Boolean = false,
    val matchedLines: List<String> = emptyList()
) {
    val hasAnyDeductions: Boolean
        get() = federalTaxAmount != null ||
            stateTaxAmount != null ||
            localTaxAmount != null ||
            socialSecurityAmount != null ||
            medicareAmount != null ||
            nyPflAmount != null ||
            nySdiAmount != null ||
            unionDuesAmount != null ||
            traditional401kAmount != null ||
            roth401kAmount != null ||
            customTaxes.isNotEmpty() ||
            otherDeductions.isNotEmpty() ||
            (unaccountedDeductionAmount != null && unaccountedDeductionAmount > 1.0)

    /**
     * Recalculates all deduction percentages and net-pay reconciliation
     * when Gross Pay is edited or supplied in the scan review screen.
     */
    fun withGrossPay(newGrossPay: Double?, inferred: Boolean = false): ParsedPaystubResult {
        if (newGrossPay == null || newGrossPay <= 0.0) {
            return copy(
                grossPay = newGrossPay,
                grossPayWasInferred = false,
                federalTaxPercent = null,
                stateTaxPercent = null,
                localTaxPercent = null,
                unionDuesPercent = null,
                traditional401kPercent = null,
                roth401kPercent = null,
                customTaxes = customTaxes.map { it.copy(percentOfGross = null) },
                otherDeductions = otherDeductions.map { it.copy(percentOfGross = null) },
                unaccountedDeductionAmount = null,
                unaccountedDeductionPercent = null
            )
        }

        val tradAmt = traditional401kAmount ?: 0.0
        val preTaxOther = otherDeductions.filter { it.isPreTax }.sumOf { it.amount }
        val incomeTaxable = (newGrossPay - tradAmt - preTaxOther).coerceAtLeast(1.0)

        val updatedCustomTaxes = customTaxes.map { tax ->
            val denom = if (tax.appliesToTaxableWages) incomeTaxable else newGrossPay
            tax.copy(percentOfGross = round2((tax.amount / denom) * 100.0))
        }

        val updatedOthers = otherDeductions.map {
            it.copy(percentOfGross = round2((it.amount / newGrossPay) * 100.0))
        }

        val totalDetected = listOfNotNull(
            federalTaxAmount,
            stateTaxAmount,
            localTaxAmount,
            socialSecurityAmount,
            medicareAmount,
            nyPflAmount,
            nySdiAmount,
            unionDuesAmount,
            traditional401kAmount,
            roth401kAmount
        ).sum() + updatedCustomTaxes.sumOf { it.amount } + updatedOthers.sumOf { it.amount }

        val gap = if (netPay != null && netPay > 0.0 && newGrossPay > netPay) {
            val expectedTotalDeductions = newGrossPay - netPay
            val diff = expectedTotalDeductions - totalDetected
            if (diff > 1.50) round2(diff) else null
        } else null

        return copy(
            grossPay = newGrossPay,
            grossPayWasInferred = inferred,
            traditional401kPercent = traditional401kAmount?.let { round2((it / newGrossPay) * 100.0) },
            roth401kPercent = roth401kAmount?.let { round2((it / newGrossPay) * 100.0) },
            federalTaxPercent = federalTaxAmount?.let { round2((it / incomeTaxable) * 100.0) },
            stateTaxPercent = stateTaxAmount?.let { round2((it / incomeTaxable) * 100.0) },
            localTaxPercent = localTaxAmount?.let { round2((it / newGrossPay) * 100.0) },
            unionDuesPercent = unionDuesAmount?.let { round2((it / newGrossPay) * 100.0) },
            customTaxes = updatedCustomTaxes,
            otherDeductions = updatedOthers,
            unaccountedDeductionAmount = gap,
            unaccountedDeductionPercent = gap?.let { round2((it / newGrossPay) * 100.0) }
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

object PaystubParser {

    private enum class Section {
        UNKNOWN,
        EARNINGS,
        TAXES,
        PRE_TAX_DEDUCTIONS,
        POST_TAX_DEDUCTIONS,
        DEDUCTIONS,
        EMPLOYER_MEMO
    }

    // Matches currency-like numbers such as $1,234.56, -245.10, (120.00), 42.50
    private val MONEY_REGEX = Regex("""(?<!\d)(?:\(?-?\$?\s*\d{1,3}(?:,\d{3})*\.\d{2}\)?|\(?-?\$\s*\d+(?:,\d{3})*(?:\.\d{2})?\)?)(?!\d)""")
    private val NEGATIVE_MONEY_REGEX = Regex("""(?<!\d)(?:-\s*\$?\s*\d{1,3}(?:,\d{3})*\.\d{2}|\(\s*\$?\s*\d{1,3}(?:,\d{3})*\.\d{2}\s*\))""")
    private val RATE_KEYWORD_REGEX = Regex("""(?i)(?:rate|@/hr|/hr|\bhr\b)""")

    // Splits side-by-side two-column paystub rows right after a dollar value when a new text label begins.
    // Example: "Federal Tax 225.80 10,120.00   Union Dues 46.20 2,066.40"
    // becomes ["Federal Tax 225.80 10,120.00", "Union Dues 46.20 2,066.40"].
    private val MULTI_COLUMN_SPLIT_REGEX = Regex(
        """(?<=\d\.\d{2}\)?)\s{2,}(?=[A-Za-z]{2,}|401\s*\(?k\)?)"""
    )

    private val COLUMN_ONLY_LABELS = setOf(
        "current", "ytd", "year to date", "amount", "current ytd",
        "description", "hours", "rate", "hours rate", "hours rate current ytd",
        "type", "code", "deduction", "tax", "taxes", "deductions", "earnings"
    )

    fun parse(rawText: String): ParsedPaystubResult {
        val rawLines = rawText
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Expand any multi-column lines into individual label+amount segments
        val lines = rawLines.flatMap { splitMultiColumnRow(it) }
        val hasExplicitNyStateLine = lines.any { isExplicitNyStateTaxLine(it.lowercase()) }

        var currentSection = Section.UNKNOWN
        var grossPay: Double? = null
        var netPay: Double? = null
        var regularRate: Double? = null
        var overtimeRate: Double? = null
        var regularPayAmount: Double? = null
        var overtimePayAmount: Double? = null
        var federalTax: Double? = null
        var stateTax: Double? = null
        var localTax: Double? = null
        var socialSecurity: Double? = null
        var medicare: Double? = null
        var nyPfl: Double? = null
        var nySdi: Double? = null
        var unionDues: Double? = null
        var traditional401k: Double? = null
        var roth401k: Double? = null
        var detectedNyLocalType: NyLocalTaxType? = null
        val customTaxes = mutableListOf<DetectedCustomTax>()
        val otherDeductions = mutableListOf<DetectedOtherDeduction>()
        val matchedLines = mutableListOf<String>()

        fun addOrMergeCustomTax(name: String, amount: Double, appliesToTaxableWages: Boolean = false) {
            val norm = normalizeNameKey(name)
            val existingIdx = customTaxes.indexOfFirst { normalizeNameKey(it.name) == norm }
            if (existingIdx >= 0) {
                val existing = customTaxes[existingIdx]
                customTaxes[existingIdx] = existing.copy(amount = existing.amount + amount)
            } else {
                customTaxes.add(
                    DetectedCustomTax(
                        name = name,
                        amount = amount,
                        appliesToTaxableWages = appliesToTaxableWages
                    )
                )
            }
        }

        fun addOrMergeOtherDeduction(name: String, amount: Double, isPreTax: Boolean) {
            val norm = normalizeNameKey(name)
            val existingIdx = otherDeductions.indexOfFirst { normalizeNameKey(it.name) == norm }
            if (existingIdx >= 0) {
                val existing = otherDeductions[existingIdx]
                otherDeductions[existingIdx] = existing.copy(
                    amount = existing.amount + amount,
                    isPreTax = existing.isPreTax || isPreTax
                )
            } else {
                otherDeductions.add(
                    DetectedOtherDeduction(
                        name = name,
                        amount = amount,
                        isPreTax = isPreTax
                    )
                )
            }
        }

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()
            val nextLine = lines.getOrNull(i + 1)

            // 0. Section header detection (lines with no money values)
            val headerSection = detectSectionHeader(line, lower)
            if (headerSection != null) {
                currentSection = headerSection
                continue
            }

            // 1. Gross Pay (allowed even in summary sections, unless explicitly employer)
            if (grossPay == null && !isEmployerLine(lower) && isGrossPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    grossPay = amount
                    matchedLines.add("Gross Pay: ${formatLineMatch(line, amount)}")
                    if (currentSection == Section.EARNINGS) {
                        currentSection = Section.UNKNOWN
                    }
                    continue
                }
            }

            // 2. Net Pay (allowed even in summary/direct-deposit sections)
            if (netPay == null && !isEmployerLine(lower) && isNetPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    netPay = amount
                    matchedLines.add("Net Pay: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // Skip all lines inside employer/memo/direct-deposit/accrual sections
            if (currentSection == Section.EMPLOYER_MEMO) {
                continue
            }

            // 3. Regular / Overtime Hourly Rates & Earnings
            if (isRegularRateLine(lower)) {
                if (regularRate == null) {
                    extractHourlyRate(line, nextLine)?.let { rate ->
                        regularRate = rate
                        matchedLines.add("Regular Rate: $${"%.2f".format(rate)}/hr")
                    }
                }
                if (regularPayAmount == null) {
                    regularPayAmount = extractEarningsTotal(line, nextLine)
                }
                continue
            }
            if (isOvertimeRateLine(lower)) {
                if (overtimeRate == null) {
                    extractHourlyRate(line, nextLine)?.let { rate ->
                        overtimeRate = rate
                        matchedLines.add("Overtime Rate: $${"%.2f".format(rate)}/hr")
                    }
                }
                if (overtimePayAmount == null) {
                    overtimePayAmount = extractEarningsTotal(line, nextLine)
                }
                continue
            }

            // Skip lines explicitly marked as employer contributions/matches/totals/banking
            if (isEmployerLine(lower)) {
                continue
            }

            // 4. Roth 401(k) (before Traditional 401k)
            if (roth401k == null && isRoth401kLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    roth401k = amount
                    matchedLines.add("Roth 401(k): ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 5. Traditional 401(k)
            if (traditional401k == null && isTraditional401kLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    traditional401k = amount
                    matchedLines.add("Traditional 401(k): ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 6. Union Dues / Working Dues / Assessment (sum multiple union lines if present)
            if (currentSection != Section.EARNINGS && isUnionDuesLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    unionDues = (unionDues ?: 0.0) + amount
                    matchedLines.add("Union Dues: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 7. Social Security (OASDI)
            if (socialSecurity == null && isSocialSecurityLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    socialSecurity = amount
                    matchedLines.add("Social Security: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 8. Medicare
            if (medicare == null && isMedicareLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    medicare = amount
                    matchedLines.add("Medicare: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 9. NY Paid Family Leave (PFL)
            if (nyPfl == null && isNyPflLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    nyPfl = amount
                    matchedLines.add("NY PFL: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 10. NY State Disability Insurance (SDI / DBL)
            if (nySdi == null && isNySdiLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    nySdi = amount
                    matchedLines.add("NY SDI/DBL: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 11. Federal Income Tax
            if (federalTax == null && isFederalTaxLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    federalTax = amount
                    matchedLines.add("Federal Tax: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 12. Local / NYC / Yonkers Tax (before NY State so "New York City" isn't read as NY State)
            if (localTax == null && isLocalTaxLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    localTax = amount
                    detectedNyLocalType = when {
                        lower.contains("nyc") || lower.contains("new york city") || lower.contains("ny city") ->
                            NyLocalTaxType.NYC_RESIDENT
                        lower.contains("yonkers") -> NyLocalTaxType.YONKERS_RESIDENT
                        else -> NyLocalTaxType.CUSTOM_LOCAL
                    }
                    matchedLines.add("Local/NYC Tax: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 13. NY State / State Income Tax
            if (stateTax == null && isStateTaxLine(lower, preferExplicitNy = hasExplicitNyStateLine)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    stateTax = amount
                    matchedLines.add("NY State Tax: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 14. Other common named deductions (HRA, Medical, Dental, Vision, HSA, Annuity, Vacation Fund, etc.)
            if (currentSection != Section.EARNINGS &&
                currentSection != Section.TAXES &&
                !isCustomTaxIndicator(lower) &&
                !isSkippableDynamicLine(lower)
            ) {
                val named = detectOtherNamedDeduction(line, lower, currentSection)
                if (named != null) {
                    val (label, isPreTax) = named
                    val amount = extractCurrentAmount(line, nextLine)
                    if (amount != null && amount > 0.0 && amount < (grossPay ?: 100000.0)) {
                        addOrMergeOtherDeduction(label, amount, isPreTax)
                        matchedLines.add("$label: ${formatLineMatch(line, amount)}")
                        continue
                    }
                }
            }

            // 15. Dynamic Catch-All for any unrecognized custom tax or custom deduction line
            if (currentSection != Section.EARNINGS && !isSkippableDynamicLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                val maxBound = grossPay ?: 100000.0
                if (amount != null && amount >= 0.01 && amount < maxBound) {
                    val cleanLabel = cleanDynamicLabel(line)
                    if (cleanLabel != null) {
                        val cleanLower = cleanLabel.lowercase()
                        val isTaxLine = currentSection == Section.TAXES || isCustomTaxIndicator(cleanLower)
                        val isDeductionLine = currentSection == Section.PRE_TAX_DEDUCTIONS ||
                            currentSection == Section.POST_TAX_DEDUCTIONS ||
                            currentSection == Section.DEDUCTIONS ||
                            hasNegativeOrParenAmount(line)

                        when {
                            isTaxLine -> {
                                addOrMergeCustomTax(cleanLabel, amount)
                                matchedLines.add("Custom Tax ($cleanLabel): ${formatLineMatch(line, amount)}")
                            }
                            isDeductionLine -> {
                                val preTax = currentSection == Section.PRE_TAX_DEDUCTIONS ||
                                    (currentSection != Section.POST_TAX_DEDUCTIONS && looksPreTax(cleanLower))
                                addOrMergeOtherDeduction(cleanLabel, amount, preTax)
                                matchedLines.add("$cleanLabel: ${formatLineMatch(line, amount)}")
                            }
                        }
                    }
                }
            }
        }

        // Fallback Gross Pay inference if OCR didn't recognize a "Gross Pay" label:
        // 1) Sum of Regular + Overtime earnings, OR
        // 2) Net Pay + total detected deductions
        var grossInferred = false
        if (grossPay == null) {
            val earningsSum = (regularPayAmount ?: 0.0) + (overtimePayAmount ?: 0.0)
            val deductionsSum = listOfNotNull(
                federalTax, stateTax, localTax, socialSecurity, medicare,
                nyPfl, nySdi, unionDues, traditional401k, roth401k
            ).sum() + customTaxes.sumOf { it.amount } + otherDeductions.sumOf { it.amount }

            when {
                earningsSum > 0.0 && earningsSum > deductionsSum -> {
                    grossPay = earningsSum
                    grossInferred = true
                }
                netPay != null && netPay > 0.0 && deductionsSum > 0.0 -> {
                    grossPay = netPay + deductionsSum
                    grossInferred = true
                }
            }
        }

        // Guard against any dynamic item parsed before Gross Pay appeared that is >= Gross Pay
        val finalGross = grossPay
        val filteredCustomTaxes = if (finalGross != null && finalGross > 0.0) {
            customTaxes.filter { it.amount < finalGross }
        } else {
            customTaxes.toList()
        }
        val filteredOtherDeductions = if (finalGross != null && finalGross > 0.0) {
            otherDeductions.filter { it.amount < finalGross }
        } else {
            otherDeductions.toList()
        }

        val detected401kType = when {
            traditional401k != null && roth401k != null -> Contribution401kType.SPLIT
            roth401k != null -> Contribution401kType.ROTH
            traditional401k != null -> Contribution401kType.TRADITIONAL
            else -> null
        }

        val base = ParsedPaystubResult(
            rawText = rawText,
            grossPay = finalGross,
            grossPayWasInferred = grossInferred,
            netPay = netPay,
            regularHourlyRate = regularRate,
            overtimeHourlyRate = overtimeRate,
            federalTaxAmount = federalTax,
            stateTaxAmount = stateTax,
            localTaxAmount = localTax,
            socialSecurityAmount = socialSecurity,
            medicareAmount = medicare,
            nyPflAmount = nyPfl,
            nySdiAmount = nySdi,
            unionDuesAmount = unionDues,
            traditional401kAmount = traditional401k,
            roth401kAmount = roth401k,
            customTaxes = filteredCustomTaxes,
            otherDeductions = filteredOtherDeductions,
            detected401kType = detected401kType,
            detectedNyLocalType = detectedNyLocalType,
            detectedFica = socialSecurity != null || medicare != null,
            detectedNyStatutory = nyPfl != null || nySdi != null,
            matchedLines = matchedLines
        )

        return base.withGrossPay(finalGross, inferred = grossInferred)
    }

    private fun splitMultiColumnRow(line: String): List<String> {
        val parts = MULTI_COLUMN_SPLIT_REGEX.split(line)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.size > 1) parts else listOf(line)
    }

    private fun detectSectionHeader(line: String, lower: String): Section? {
        // Section headers never contain dollar/money values
        if (extractMoneyValues(line).isNotEmpty()) return null
        if (lower.contains("pay period") || lower.contains("paystub") || lower.contains("pay stub")) return null

        // Employer / Memo / Direct Deposit / Summary / Accruals headers
        if (lower.contains("employer") ||
            lower.contains("er contrib") ||
            lower.contains("er paid") ||
            lower.contains("er benefit") ||
            lower.contains("er tax") ||
            lower.contains("company paid") ||
            lower.contains("company contrib") ||
            lower.contains("direct deposit") ||
            lower.contains("net pay distribution") ||
            lower.contains("pay distribution") ||
            lower.contains("bank distribution") ||
            lower.contains("deposit distribution") ||
            Regex("""\b(memo|informational|accruals?|pto|time off|leave balance|vacation balance|sick balance)\b""").containsMatchIn(lower)
        ) {
            return Section.EMPLOYER_MEMO
        }

        // Pre-tax deductions header
        if ((lower.contains("pre-tax") || lower.contains("pretax") || lower.contains("before-tax") || lower.contains("before tax")) &&
            (lower.contains("deduct") || lower.contains("benefit") || line.length <= 42)
        ) {
            return Section.PRE_TAX_DEDUCTIONS
        }

        // Post-tax deductions header
        if ((lower.contains("post-tax") || lower.contains("posttax") || lower.contains("after-tax") || lower.contains("after tax")) &&
            (lower.contains("deduct") || lower.contains("benefit") || line.length <= 42)
        ) {
            return Section.POST_TAX_DEDUCTIONS
        }

        // Taxes header
        if (!lower.contains("taxable") &&
            !lower.contains("earnings") &&
            Regex("""\b(employee taxes|statutory taxes|statutory deductions?|statutory|taxes|tax withholdings?|withholdings?)\b""").containsMatchIn(lower)
        ) {
            return Section.TAXES
        }

        // Deductions header
        if (Regex("""\b(other deductions?|voluntary deductions?|union deductions?|employee deductions?|benefits?\s*(?:&|and)\s*deductions?|deductions?)\b""").containsMatchIn(lower)) {
            return Section.DEDUCTIONS
        }

        // Earnings header
        if (Regex("""\b(hours\s*(?:&|and)\s*earnings?|earnings?)\b""").containsMatchIn(lower)) {
            return Section.EARNINGS
        }

        // Standalone summary header -> treat as memo (Gross Pay & Net Pay still run before memo skip!)
        if (Regex("""^(?:pay\s+|check\s+|ytd\s+)?summary(?:\s+current)?(?:\s+ytd)?$""").containsMatchIn(lower.replace(Regex("""\s+"""), " ").trim())) {
            return Section.EMPLOYER_MEMO
        }

        return null
    }

    private fun isEmployerLine(lower: String): Boolean {
        return lower.contains("employer") ||
            lower.contains("company paid") ||
            lower.contains("company contrib") ||
            lower.contains("company match") ||
            lower.contains("match") ||
            lower.contains("er contrib") ||
            lower.contains("er paid") ||
            lower.contains("er benefit") ||
            lower.contains("er tax") ||
            lower.contains("er fica") ||
            lower.contains("er med") ||
            lower.contains("er ss") ||
            lower.contains("er 401") ||
            Regex("""(?:^|\s)er\s+""").containsMatchIn(lower)
    }

    private fun isSkippableDynamicLine(lower: String): Boolean {
        if (isEmployerLine(lower)) return true
        return lower.contains("total ") ||
            lower.endsWith(" total") ||
            lower == "total" ||
            lower.contains("subtotal") ||
            lower.contains("sub-total") ||
            lower.contains("sub total") ||
            lower.contains("taxable wages") ||
            lower.contains("taxable gross") ||
            lower.contains("ytd only") ||
            lower.contains("pay date") ||
            lower.contains("check date") ||
            lower.contains("pay period") ||
            lower.contains("check #") ||
            lower.contains("check no") ||
            lower.contains("check number") ||
            lower.contains("routing") ||
            lower.contains("account") ||
            lower.contains("acct") ||
            lower.contains("checking") ||
            lower.contains("savings") ||
            lower.contains("direct deposit") ||
            lower.contains("net pay") ||
            lower.contains("net check") ||
            lower.contains("take home") ||
            lower.contains("check amount") ||
            lower.contains("gross pay") ||
            lower.contains("gross wages") ||
            lower.contains("gross earnings") ||
            lower.contains("reimbursement") ||
            lower.contains("mileage") ||
            lower.contains("per diem") ||
            lower.contains("bonus") ||
            lower.contains("commission") ||
            lower.contains("pto balance") ||
            lower.contains("sick balance") ||
            lower.contains("vacation balance") ||
            lower.contains("hours worked")
    }

    private fun isCustomTaxIndicator(lower: String): Boolean {
        val stripped = lower
            .replace("pre-tax", " ")
            .replace("pretax", " ")
            .replace("post-tax", " ")
            .replace("posttax", " ")
            .replace("after-tax", " ")
            .replace("after tax", " ")
            .replace("before-tax", " ")
            .replace("before tax", " ")

        return Regex("""\btax(?:es)?\b""").containsMatchIn(stripped) ||
            stripped.contains("withhold") ||
            stripped.contains("w/h") ||
            Regex("""\b(sui|suta|fli|mctmt|eit|lst|cit)\b""").containsMatchIn(stripped) ||
            stripped.contains("addl med") ||
            stripped.contains("additional med") ||
            stripped.contains("transit tax") ||
            stripped.contains("wage tax") ||
            stripped.contains("school") ||
            stripped.contains("county") ||
            stripped.contains("municipal") ||
            stripped.contains("state ")
    }

    private fun looksPreTax(lower: String): Boolean {
        return lower.contains("pre-tax") ||
            lower.contains("pretax") ||
            lower.contains("before-tax") ||
            lower.contains("before tax") ||
            Regex("""\b(hra|hsa|fsa|125|sec\s*125)\b""").containsMatchIn(lower) ||
            lower.contains("medical") ||
            lower.contains("health") ||
            lower.contains("dental") ||
            lower.contains("vision") ||
            lower.contains("commuter") ||
            lower.contains("parking")
    }

    private fun hasNegativeOrParenAmount(line: String): Boolean {
        return NEGATIVE_MONEY_REGEX.containsMatchIn(line)
    }

    private fun cleanDynamicLabel(line: String): String? {
        val firstMoney = MONEY_REGEX.find(line)
        val rawPrefix = if (firstMoney != null) {
            line.substring(0, firstMoney.range.first)
        } else {
            line
        }
        val cleaned = rawPrefix
            .replace(Regex("""^[\s*\-•:|/]+"""), "")
            .replace(Regex("""[\s*\-•:|/]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.length !in 2..48) return null
        if (cleaned.count { it.isLetter() } < 2) return null
        if (cleaned.lowercase() in COLUMN_ONLY_LABELS) return null
        return cleaned
    }

    private fun normalizeNameKey(name: String): String {
        return name.lowercase().replace(Regex("""[^a-z0-9]+"""), " ").trim()
    }

    private fun isGrossPayLine(lower: String): Boolean {
        if (lower.contains("ytd gross") && !lower.contains("current")) return false
        if (lower.contains("taxable") || lower.contains("fica") || lower.contains("medicare")) return false
        return lower.contains("gross pay") ||
            lower.contains("gross earnings") ||
            lower.contains("total gross") ||
            lower.contains("current gross") ||
            lower.contains("total earnings") ||
            lower.contains("total pay") ||
            lower.contains("gross wages") ||
            Regex("""\bgross\b""").containsMatchIn(lower)
    }

    private fun isNetPayLine(lower: String): Boolean {
        if (lower.contains("distribution")) return false
        return lower.contains("net pay") ||
            lower.contains("net check") ||
            lower.contains("take home") ||
            lower.contains("check amount") ||
            lower.contains("direct deposit")
    }

    private fun isRegularRateLine(lower: String): Boolean {
        if (lower.contains("overtime") || Regex("""\bot\b""").containsMatchIn(lower)) return false
        return (lower.contains("regular") || lower.contains("straight") || lower.startsWith("reg ") || lower.startsWith("reg.")) &&
            (RATE_KEYWORD_REGEX.containsMatchIn(lower) || extractMoneyValues(lower).size >= 2)
    }

    private fun isOvertimeRateLine(lower: String): Boolean {
        return (lower.contains("overtime") || Regex("""\bot\b""").containsMatchIn(lower) || lower.startsWith("o/t")) &&
            (RATE_KEYWORD_REGEX.containsMatchIn(lower) || extractMoneyValues(lower).size >= 2)
    }

    private fun isRoth401kLine(lower: String): Boolean {
        if (lower.contains("match") || lower.contains("employer") || lower.contains("er ") || lower.contains("loan")) return false
        return (lower.contains("roth") && (lower.contains("401") || lower.contains("deferral") || lower.contains("retire"))) ||
            lower.contains("roth 401k") ||
            lower.contains("roth 401(k)")
    }

    private fun isTraditional401kLine(lower: String): Boolean {
        if (lower.contains("roth") || lower.contains("match") || lower.contains("employer") || lower.contains("er ") || lower.contains("loan")) {
            return false
        }
        return lower.contains("401k") ||
            lower.contains("401(k)") ||
            lower.contains("401 k") ||
            lower.contains("def comp") ||
            (lower.contains("pre-tax") && lower.contains("401")) ||
            (lower.contains("traditional") && lower.contains("401"))
    }

    private fun isUnionDuesLine(lower: String): Boolean {
        if (lower.contains("employer") || lower.contains("er ")) return false
        if (lower.contains("union dues") ||
            lower.contains("working dues") ||
            lower.contains("work dues") ||
            lower.contains("wrk dues") ||
            lower.contains("local dues") ||
            lower.contains("union assessment") ||
            lower.contains("working assessment") ||
            lower.contains("dues checkoff") ||
            lower.contains("checkoff") ||
            lower.contains("union pac") ||
            Regex("""\b(dues|assess|assessment|cope)\b""").containsMatchIn(lower)
        ) {
            return true
        }
        // Don't swallow specific union benefit plans (e.g. "Union Optical Plan", "Union Medical", "Union Annuity")
        if (Regex("""\b(optical|vision|dental|medical|health|welfare|benefit|annuity|pension|vacation|holiday|apprentice|training|education|loan|life|disability|plan|insurance|ins)\b""")
                .containsMatchIn(lower)
        ) {
            return false
        }
        return lower.contains("ibew") || Regex("""\bunion\b""").containsMatchIn(lower)
    }

    private fun isSocialSecurityLine(lower: String): Boolean {
        if (lower.contains("employer") || lower.contains("er ") || lower.contains("taxable") || lower.contains("wages")) return false
        return lower.contains("social security") ||
            lower.contains("soc sec") ||
            lower.contains("oasdi") ||
            lower.contains("fica ss") ||
            lower.contains("fica-ss") ||
            Regex("""\b(ss tax|fica|ss ee)\b""").containsMatchIn(lower) && !lower.contains("med")
    }

    private fun isMedicareLine(lower: String): Boolean {
        if (lower.contains("employer") || lower.contains("er ") || lower.contains("taxable") || lower.contains("wages") ||
            lower.contains("addl") || lower.contains("additional")
        ) return false
        return lower.contains("medicare") ||
            lower.contains("fica med") ||
            lower.contains("fica-med") ||
            Regex("""\b(med tax|med ee)\b""").containsMatchIn(lower)
    }

    private fun isNyPflLine(lower: String): Boolean {
        return lower.contains("ny pfl") ||
            lower.contains("nys pfl") ||
            lower.contains("paid family") ||
            lower.contains("nyfli") ||
            lower.contains("family leave") ||
            Regex("""\bpfl\b""").containsMatchIn(lower)
    }

    private fun isNySdiLine(lower: String): Boolean {
        return lower.contains("ny sdi") ||
            lower.contains("nys sdi") ||
            lower.contains("ny dbl") ||
            lower.contains("nys dbl") ||
            lower.contains("ny disability") ||
            lower.contains("nys disability") ||
            lower.contains("state disability") ||
            Regex("""\b(sdi|dbl)\b""").containsMatchIn(lower)
    }

    private fun isFederalTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("fica") ||
            lower.contains("medicare") || lower.contains("social") || lower.contains("oasdi") ||
            lower.contains("unemployment") || lower.contains("futa")
        ) {
            return false
        }
        return lower.contains("federal") ||
            lower.contains("fed income") ||
            lower.contains("fed inc") ||
            lower.contains("fed tax") ||
            lower.contains("fed withholding") ||
            lower.contains("fed w/h") ||
            Regex("""\b(fit|fwt|fed wh|fed)\b""").containsMatchIn(lower)
    }

    private fun isLocalTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("union") ||
            lower.contains("dues") || lower.contains("transit") || lower.contains("mctmt")
        ) return false
        return lower.contains("nyc") ||
            lower.contains("new york city") ||
            lower.contains("ny city") ||
            lower.contains("yonkers") ||
            lower.contains("local tax") ||
            lower.contains("local income") ||
            lower.contains("local withholding") ||
            lower.contains("local w/h") ||
            lower.contains("city tax") ||
            lower.contains("city income") ||
            lower.contains("municipal tax") ||
            lower.contains("county tax") ||
            lower.contains("school district") ||
            Regex("""\b(lit|lwt)\b""").containsMatchIn(lower)
    }

    private fun isExplicitNyStateTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("disability") ||
            lower.contains("sdi") || lower.contains("dbl") || lower.contains("pfl") ||
            lower.contains("unemployment") || lower.contains("sui") || lower.contains("suta") ||
            lower.contains("new york city") || lower.contains("ny city") || lower.contains("nyc") ||
            lower.contains("transit") || lower.contains("mctmt")
        ) {
            return false
        }
        return lower.contains("ny state") ||
            lower.contains("nys tax") ||
            lower.contains("nys inc") ||
            lower.contains("nys income") ||
            lower.contains("nys withholding") ||
            lower.contains("new york state") ||
            lower.contains("ny income") ||
            lower.contains("ny inc") ||
            lower.contains("ny tax") ||
            lower.contains("ny st") ||
            lower.contains("ny withholding") ||
            Regex("""\b(nys|nys wh|ny sit)\b""").containsMatchIn(lower)
    }

    private fun isStateTaxLine(lower: String, preferExplicitNy: Boolean = false): Boolean {
        if (isExplicitNyStateTaxLine(lower)) return true
        if (preferExplicitNy) return false
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("disability") ||
            lower.contains("sdi") || lower.contains("dbl") || lower.contains("pfl") ||
            lower.contains("unemployment") || lower.contains("sui") || lower.contains("suta") ||
            lower.contains("new york city") || lower.contains("ny city") || lower.contains("nyc") ||
            lower.contains("transit") || lower.contains("mctmt")
        ) {
            return false
        }
        return lower.contains("state income") ||
            lower.contains("state tax") ||
            lower.contains("state withholding") ||
            lower.contains("state w/h") ||
            Regex("""\b(sit|swt)\b""").containsMatchIn(lower)
    }

    /** Returns (displayLabel, isPreTax) for common non-tax paycheck deductions including HRA. */
    private fun detectOtherNamedDeduction(
        rawLine: String,
        lower: String,
        section: Section
    ): Pair<String, Boolean>? {
        if (lower.contains("employer") || lower.contains("er ") || lower.contains("match")) return null
        val forcePreTax = section == Section.PRE_TAX_DEDUCTIONS
        val forcePostTax = section == Section.POST_TAX_DEDUCTIONS
        fun resolvePreTax(defaultPreTax: Boolean): Boolean = when {
            forcePreTax -> true
            forcePostTax -> false
            else -> defaultPreTax
        }
        return when {
            Regex("""\bhra\b""").containsMatchIn(lower) || lower.contains("health reimb") ->
                "HRA Deduction" to resolvePreTax(true)
            lower.contains("medical") || lower.contains("health ins") || lower.contains("health plan") || lower.contains("med ins") ->
                "Health / Medical" to resolvePreTax(true)
            lower.contains("dental") ->
                "Dental Insurance" to resolvePreTax(true)
            lower.contains("vision") ->
                "Vision Insurance" to resolvePreTax(true)
            Regex("""\bhsa\b""").containsMatchIn(lower) ->
                "HSA Contribution" to resolvePreTax(true)
            Regex("""\bfsa\b""").containsMatchIn(lower) ->
                "FSA Contribution" to resolvePreTax(true)
            lower.contains("commuter") || lower.contains("transit") || lower.contains("parking") ->
                "Transit / Commuter" to resolvePreTax(true)
            lower.contains("vacation") || lower.contains("vac fund") || lower.contains("holiday fund") ->
                "Vacation Fund" to resolvePreTax(false)
            lower.contains("annuity") ->
                "Annuity Fund" to resolvePreTax(false)
            lower.contains("pension") ->
                "Pension Fund" to resolvePreTax(false)
            lower.contains("benefit fund") || lower.contains("welfare") || lower.contains("h&w") ->
                (cleanDynamicLabel(rawLine) ?: "Benefit / Welfare") to resolvePreTax(false)
            lower.contains("life ins") || lower.contains("add ins") ->
                "Life Insurance" to resolvePreTax(false)
            lower.contains("long term dis") || lower.contains("short term dis") || Regex("""\b(ltd|std)\b""").containsMatchIn(lower) ->
                "Disability Insurance" to resolvePreTax(false)
            else -> null
        }
    }

    private fun extractCurrentAmount(line: String, nextLine: String?): Double? {
        val valuesOnLine = extractMoneyValues(line)
        val candidates = if (valuesOnLine.isNotEmpty()) {
            valuesOnLine
        } else if (nextLine != null && !containsAlphaKeyword(nextLine)) {
            extractMoneyValues(nextLine)
        } else {
            emptyList()
        }

        if (candidates.isEmpty()) return null
        return candidates.first()
    }

    private fun extractHourlyRate(line: String, nextLine: String?): Double? {
        val explicitRate = Regex("""(?i)(?:rate[:\s]*\$?\s*(\d{1,3}\.\d{2})|\$?\s*(\d{1,3}\.\d{2})\s*/\s*hr)""")
            .find(line)
        if (explicitRate != null) {
            val raw = explicitRate.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
            raw?.toDoubleOrNull()?.let { if (it in 5.0..500.0) return it }
        }

        val values = extractMoneyValues(line).ifEmpty {
            if (nextLine != null && !containsAlphaKeyword(nextLine)) extractMoneyValues(nextLine) else emptyList()
        }
        if (values.size >= 3) {
            val hours = values[0]
            val rate = values[1]
            val total = values[2]
            if (hours > 0 && rate in 5.0..500.0 && abs(hours * rate - total) <= 1.0) {
                return rate
            }
            if (values[0] in 5.0..500.0 && values[1] > 0 && abs(values[0] * values[1] - total) <= 1.0) {
                return values[0]
            }
        }
        return null
    }

    private fun extractEarningsTotal(line: String, nextLine: String?): Double? {
        val values = extractMoneyValues(line).ifEmpty {
            if (nextLine != null && !containsAlphaKeyword(nextLine)) extractMoneyValues(nextLine) else emptyList()
        }
        if (values.size >= 3) {
            // [hours, rate, currentTotal, (optional YTD)]
            val candidate = values[2]
            if (candidate > 0.0 && abs(values[0] * values[1] - candidate) <= 1.5) {
                return candidate
            }
        }
        return null
    }

    private fun extractMoneyValues(text: String): List<Double> {
        val sanitized = text.replace(Regex("""(?i)401\s*\(?k\)?"""), " ")
        return MONEY_REGEX.findAll(sanitized).mapNotNull { match ->
            val cleaned = match.value
                .replace("$", "")
                .replace(",", "")
                .replace("(", "")
                .replace(")", "")
                .replace("-", "")
                .replace(" ", "")
                .trim()
            cleaned.toDoubleOrNull()?.let { abs(it) }
        }.toList()
    }

    private fun containsAlphaKeyword(text: String): Boolean {
        val letters = text.count { it.isLetter() }
        return letters >= 4
    }

    private fun formatLineMatch(line: String, amount: Double): String {
        val compact = line.take(36)
        return "$${"%.2f".format(amount)} (\"$compact\")"
    }

    val SAMPLE_PAYSTUB_TEXT = """
METRO NY CONTRACTORS INC. - WEEKLY PAYSTUB
Pay Period: 12/10/2026 - 12/16/2026

EARNINGS          HOURS     RATE      CURRENT       YTD
Regular           35.00    42.00     1,470.00   70,560.00
Overtime           6.00    63.00       378.00   12,096.00
Gross Pay                            1,848.00   82,656.00

TAXES                                 CURRENT       YTD
Federal Income Tax                    -225.80   10,120.00
NY State Tax                           -84.10    3,810.00
NYC Local Tax                          -58.20    2,615.00
Social Security (OASDI)               -111.79    5,010.00
Medicare                               -26.14    1,172.00
NY PFL                                  -7.98      357.00
NY DBL                                  -0.60       28.80

DEDUCTIONS                            CURRENT       YTD
Traditional 401(k)                    -110.88    4,959.36
Roth 401(k)                            -36.96    1,653.12
Union Dues                             -46.20    2,066.40
HRA Deduction                          -45.00    2,160.00

Net Pay                              1,094.35   48,704.32
""".trim()
}
