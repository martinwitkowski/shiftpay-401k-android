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
                otherDeductions = otherDeductions.map { it.copy(percentOfGross = null) },
                unaccountedDeductionAmount = null,
                unaccountedDeductionPercent = null
            )
        }

        val tradAmt = traditional401kAmount ?: 0.0
        val preTaxOther = otherDeductions.filter { it.isPreTax }.sumOf { it.amount }
        val incomeTaxable = (newGrossPay - tradAmt - preTaxOther).coerceAtLeast(1.0)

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
        ).sum() + updatedOthers.sumOf { it.amount }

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
            otherDeductions = updatedOthers,
            unaccountedDeductionAmount = gap,
            unaccountedDeductionPercent = gap?.let { round2((it / newGrossPay) * 100.0) }
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

object PaystubParser {

    // Matches currency-like numbers such as $1,234.56, -245.10, (120.00), 42.50
    private val MONEY_REGEX = Regex("""(?<!\d)(?:\(?-?\$?\s*\d{1,3}(?:,\d{3})*\.\d{2}\)?|\(?-?\$\s*\d+(?:,\d{3})*(?:\.\d{2})?\)?)(?!\d)""")
    private val RATE_KEYWORD_REGEX = Regex("""(?i)(?:rate|@/hr|/hr|\bhr\b)""")

    // Splits side-by-side two-column paystub rows right after a dollar value when a new text label begins.
    // Example: "Federal Tax 225.80 10,120.00   Union Dues 46.20 2,066.40"
    // becomes ["Federal Tax 225.80 10,120.00", "Union Dues 46.20 2,066.40"].
    private val MULTI_COLUMN_SPLIT_REGEX = Regex(
        """(?<=\d\.\d{2}\)?)\s{2,}(?=[A-Za-z]{2,}|401\s*\(?k\)?)"""
    )

    fun parse(rawText: String): ParsedPaystubResult {
        val rawLines = rawText
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Expand any multi-column lines into individual label+amount segments
        val lines = rawLines.flatMap { splitMultiColumnRow(it) }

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
        val otherDeductions = mutableListOf<DetectedOtherDeduction>()
        val matchedLines = mutableListOf<String>()

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()
            val nextLine = lines.getOrNull(i + 1)

            // 1. Gross Pay
            if (grossPay == null && isGrossPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    grossPay = amount
                    matchedLines.add("Gross Pay: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 2. Net Pay
            if (netPay == null && isNetPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    netPay = amount
                    matchedLines.add("Net Pay: ${formatLineMatch(line, amount)}")
                    continue
                }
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
            if (isUnionDuesLine(lower)) {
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
            if (stateTax == null && isStateTaxLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    stateTax = amount
                    matchedLines.add("NY State Tax: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 14. Other common paycheck deductions (HRA, Medical, Dental, Vision, HSA, Annuity, Vacation Fund, etc.)
            detectOtherNamedDeduction(lower)?.let { (label, isPreTax) ->
                val amount = extractCurrentAmount(line, nextLine)
                if (amount != null && amount > 0.0) {
                    val existingIdx = otherDeductions.indexOfFirst { it.name == label }
                    if (existingIdx >= 0) {
                        val existing = otherDeductions[existingIdx]
                        otherDeductions[existingIdx] = existing.copy(amount = existing.amount + amount)
                    } else {
                        otherDeductions.add(
                            DetectedOtherDeduction(
                                name = label,
                                amount = amount,
                                isPreTax = isPreTax
                            )
                        )
                    }
                    matchedLines.add("$label: ${formatLineMatch(line, amount)}")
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
            ).sum() + otherDeductions.sumOf { it.amount }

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

        val detected401kType = when {
            traditional401k != null && roth401k != null -> Contribution401kType.SPLIT
            roth401k != null -> Contribution401kType.ROTH
            traditional401k != null -> Contribution401kType.TRADITIONAL
            else -> null
        }

        val base = ParsedPaystubResult(
            rawText = rawText,
            grossPay = grossPay,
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
            otherDeductions = otherDeductions,
            detected401kType = detected401kType,
            detectedNyLocalType = detectedNyLocalType,
            detectedFica = socialSecurity != null || medicare != null,
            detectedNyStatutory = nyPfl != null || nySdi != null,
            matchedLines = matchedLines
        )

        return base.withGrossPay(grossPay, inferred = grossInferred)
    }

    private fun splitMultiColumnRow(line: String): List<String> {
        val parts = MULTI_COLUMN_SPLIT_REGEX.split(line)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.size > 1) parts else listOf(line)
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
        if (lower.contains("match") || lower.contains("employer") || lower.contains("er ")) return false
        return (lower.contains("roth") && (lower.contains("401") || lower.contains("deferral") || lower.contains("retire"))) ||
            lower.contains("roth 401k") ||
            lower.contains("roth 401(k)")
    }

    private fun isTraditional401kLine(lower: String): Boolean {
        if (lower.contains("roth") || lower.contains("match") || lower.contains("employer") || lower.contains("er ")) {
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
        return lower.contains("union dues") ||
            lower.contains("working dues") ||
            lower.contains("work dues") ||
            lower.contains("wrk dues") ||
            lower.contains("local dues") ||
            lower.contains("union assessment") ||
            lower.contains("working assessment") ||
            lower.contains("dues checkoff") ||
            lower.contains("checkoff") ||
            lower.contains("union pac") ||
            lower.contains("ibew") ||
            Regex("""\b(union|dues|assess|assessment|cope)\b""").containsMatchIn(lower)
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
        if (lower.contains("employer") || lower.contains("er ") || lower.contains("taxable") || lower.contains("wages")) return false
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
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("union") || lower.contains("dues")) return false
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

    private fun isStateTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("disability") ||
            lower.contains("sdi") || lower.contains("dbl") || lower.contains("pfl") ||
            lower.contains("unemployment") || lower.contains("sui") || lower.contains("suta") ||
            lower.contains("new york city") || lower.contains("ny city") || lower.contains("nyc")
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
            lower.contains("state income") ||
            lower.contains("state tax") ||
            lower.contains("state withholding") ||
            lower.contains("state w/h") ||
            Regex("""\b(sit|swt|nys|nys wh|ny sit)\b""").containsMatchIn(lower)
    }

    /** Returns (displayLabel, isPreTax) for common non-tax paycheck deductions including HRA. */
    private fun detectOtherNamedDeduction(lower: String): Pair<String, Boolean>? {
        if (lower.contains("employer") || lower.contains("er ") || lower.contains("match")) return null
        return when {
            Regex("""\bhra\b""").containsMatchIn(lower) || lower.contains("health reimb") ->
                "HRA Deduction" to true
            lower.contains("medical") || lower.contains("health ins") || lower.contains("health plan") || lower.contains("med ins") ->
                "Health / Medical" to true
            lower.contains("dental") ->
                "Dental Insurance" to true
            lower.contains("vision") ->
                "Vision Insurance" to true
            Regex("""\bhsa\b""").containsMatchIn(lower) ->
                "HSA Contribution" to true
            Regex("""\bfsa\b""").containsMatchIn(lower) ->
                "FSA Contribution" to true
            lower.contains("commuter") || lower.contains("transit") || lower.contains("parking") ->
                "Transit / Commuter" to true
            lower.contains("vacation") || lower.contains("vac fund") || lower.contains("holiday fund") ->
                "Vacation Fund" to false
            lower.contains("annuity") ->
                "Annuity Fund" to false
            lower.contains("pension") ->
                "Pension Fund" to false
            lower.contains("benefit fund") || lower.contains("welfare") || lower.contains("h&w") ->
                "Benefit / Welfare" to false
            lower.contains("life ins") || lower.contains("add ins") ->
                "Life Insurance" to false
            lower.contains("long term dis") || lower.contains("short term dis") || Regex("""\b(ltd|std)\b""").containsMatchIn(lower) ->
                "Disability Insurance" to false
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
