package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.Contribution401kType
import kotlin.math.abs
import kotlin.math.roundToInt

data class ParsedPaystubResult(
    val rawText: String,
    val grossPay: Double? = null,
    val netPay: Double? = null,
    val regularHourlyRate: Double? = null,
    val overtimeHourlyRate: Double? = null,
    val federalTaxAmount: Double? = null,
    val localTaxAmount: Double? = null,
    val traditional401kAmount: Double? = null,
    val roth401kAmount: Double? = null,
    val federalTaxPercent: Double? = null,
    val localTaxPercent: Double? = null,
    val traditional401kPercent: Double? = null,
    val roth401kPercent: Double? = null,
    val detected401kType: Contribution401kType? = null,
    val matchedLines: List<String> = emptyList()
) {
    val hasAnyDeductions: Boolean
        get() = federalTaxAmount != null ||
            localTaxAmount != null ||
            traditional401kAmount != null ||
            roth401kAmount != null

    /**
     * Recalculates deduction percentages if the user edits or supplies Gross Pay
     * in the scan review screen.
     */
    fun withGrossPay(newGrossPay: Double?): ParsedPaystubResult {
        if (newGrossPay == null || newGrossPay <= 0.0) {
            return copy(
                grossPay = newGrossPay,
                federalTaxPercent = null,
                localTaxPercent = null,
                traditional401kPercent = null,
                roth401kPercent = null
            )
        }
        val tradAmt = traditional401kAmount ?: 0.0
        val federalTaxable = (newGrossPay - tradAmt).coerceAtLeast(1.0)

        return copy(
            grossPay = newGrossPay,
            traditional401kPercent = traditional401kAmount?.let { round2((it / newGrossPay) * 100.0) },
            roth401kPercent = roth401kAmount?.let { round2((it / newGrossPay) * 100.0) },
            federalTaxPercent = federalTaxAmount?.let { round2((it / federalTaxable) * 100.0) },
            localTaxPercent = localTaxAmount?.let { round2((it / newGrossPay) * 100.0) }
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

object PaystubParser {

    // Matches currency-like numbers such as $1,234.56, -245.10, (120.00), 42.50
    private val MONEY_REGEX = Regex("""(?<!\d)(?:\(?-?\$?\s*\d{1,3}(?:,\d{3})*\.\d{2}\)?|\(?-?\$\s*\d+(?:,\d{3})*(?:\.\d{2})?\)?)(?!\d)""")
    private val RATE_KEYWORD_REGEX = Regex("""(?i)(?:rate|@/hr|/hr|\bhr\b)""")

    fun parse(rawText: String): ParsedPaystubResult {
        val lines = rawText
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var grossPay: Double? = null
        var netPay: Double? = null
        var regularRate: Double? = null
        var overtimeRate: Double? = null
        var federalTax: Double? = null
        var localTax: Double? = null
        var traditional401k: Double? = null
        var roth401k: Double? = null
        val matchedLines = mutableListOf<String>()

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()
            val nextLine = lines.getOrNull(i + 1)

            // 1. Gross Pay
            if (grossPay == null && isGrossPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    grossPay = amount
                    matchedLines.add("Gross Pay: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 2. Net Pay
            if (netPay == null && isNetPayLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    netPay = amount
                    matchedLines.add("Net Pay: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 3. Regular / Overtime Hourly Rates
            if (regularRate == null && isRegularRateLine(lower)) {
                val rate = extractHourlyRate(line, nextLine)
                if (rate != null) {
                    regularRate = rate
                    matchedLines.add("Regular Rate: $${"%.2f".format(rate)}/hr")
                }
            }
            if (overtimeRate == null && isOvertimeRateLine(lower)) {
                val rate = extractHourlyRate(line, nextLine)
                if (rate != null) {
                    overtimeRate = rate
                    matchedLines.add("Overtime Rate: $${"%.2f".format(rate)}/hr")
                }
            }

            // 4. Roth 401(k) — check before Traditional 401(k) so "Roth 401k" isn't classified as Traditional
            if (roth401k == null && isRoth401kLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    roth401k = amount
                    matchedLines.add("Roth 401(k): ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 5. Traditional 401(k)
            if (traditional401k == null && isTraditional401kLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    traditional401k = amount
                    matchedLines.add("Traditional 401(k): ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 6. Federal Income Tax
            if (federalTax == null && isFederalTaxLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    federalTax = amount
                    matchedLines.add("Federal Tax: ${formatLineMatch(line, amount)}")
                    continue
                }
            }

            // 7. Local / City / Municipal Tax
            if (localTax == null && isLocalTaxLine(lower)) {
                val amount = extractCurrentAmount(line, nextLine, preferLargerIfTwo = false)
                if (amount != null && amount > 0.0) {
                    localTax = amount
                    matchedLines.add("Local Tax: ${formatLineMatch(line, amount)}")
                    continue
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
            netPay = netPay,
            regularHourlyRate = regularRate,
            overtimeHourlyRate = overtimeRate,
            federalTaxAmount = federalTax,
            localTaxAmount = localTax,
            traditional401kAmount = traditional401k,
            roth401kAmount = roth401k,
            detected401kType = detected401kType,
            matchedLines = matchedLines
        )

        return base.withGrossPay(grossPay)
    }

    private fun isGrossPayLine(lower: String): Boolean {
        if (lower.contains("ytd gross") && !lower.contains("current")) return false
        return lower.contains("gross pay") ||
            lower.contains("gross earnings") ||
            lower.contains("total gross") ||
            lower.contains("current gross") ||
            Regex("""\bgross\b""").containsMatchIn(lower) && !lower.contains("taxable")
    }

    private fun isNetPayLine(lower: String): Boolean {
        return lower.contains("net pay") ||
            lower.contains("net check") ||
            lower.contains("take home") ||
            lower.contains("check amount")
    }

    private fun isRegularRateLine(lower: String): Boolean {
        if (lower.contains("overtime") || lower.contains("ot ")) return false
        return (lower.contains("regular") || lower.contains("straight") || lower.startsWith("reg ")) &&
            (RATE_KEYWORD_REGEX.containsMatchIn(lower) || extractMoneyValues(lower).size >= 2)
    }

    private fun isOvertimeRateLine(lower: String): Boolean {
        return (lower.contains("overtime") || Regex("""\bot\b""").containsMatchIn(lower)) &&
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
            (lower.contains("pre-tax") && lower.contains("401")) ||
            (lower.contains("traditional") && lower.contains("401"))
    }

    private fun isFederalTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages") || lower.contains("fica") ||
            lower.contains("medicare") || lower.contains("social") || lower.contains("oasdi") ||
            lower.contains("unemployment") || lower.contains("futa")
        ) {
            return false
        }
        return lower.contains("federal income") ||
            lower.contains("federal tax") ||
            lower.contains("federal withholding") ||
            lower.contains("fed income") ||
            lower.contains("fed tax") ||
            lower.contains("fed withholding") ||
            lower.contains("fed w/h") ||
            Regex("""\b(fit|fwt|fed wh)\b""").containsMatchIn(lower)
    }

    private fun isLocalTaxLine(lower: String): Boolean {
        if (lower.contains("taxable") || lower.contains("wages")) return false
        return lower.contains("local tax") ||
            lower.contains("local income") ||
            lower.contains("local withholding") ||
            lower.contains("local w/h") ||
            lower.contains("city tax") ||
            lower.contains("city income") ||
            lower.contains("municipal tax") ||
            lower.contains("county tax") ||
            lower.contains("school district") ||
            Regex("""\b(lit|lwt|local)\b""").containsMatchIn(lower)
    }

    /**
     * Extracts the current pay-period dollar amount from a line (or the next line if the label
     * was separated from its numbers by OCR).
     * When a paystub line contains both Current and YTD columns (e.g. `240.00   3,120.00`),
     * the first value is Current and the second is YTD.
     */
    private fun extractCurrentAmount(
        line: String,
        nextLine: String?,
        preferLargerIfTwo: Boolean
    ): Double? {
        val valuesOnLine = extractMoneyValues(line)
        val candidates = if (valuesOnLine.isNotEmpty()) {
            valuesOnLine
        } else if (nextLine != null && !containsAlphaKeyword(nextLine)) {
            extractMoneyValues(nextLine)
        } else {
            emptyList()
        }

        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()

        // Typically [Current, YTD] on paystubs; Current is first (and usually <= YTD).
        return if (preferLargerIfTwo) candidates.maxOrNull() else candidates.first()
    }

    private fun extractHourlyRate(line: String, nextLine: String?): Double? {
        // Look for explicit "Rate: $28.50" or "$28.50/hr" first
        val explicitRate = Regex("""(?i)(?:rate[:\s]*\$?\s*(\d{1,3}\.\d{2})|\$?\s*(\d{1,3}\.\d{2})\s*/\s*hr)""")
            .find(line)
        if (explicitRate != null) {
            val raw = explicitRate.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
            raw?.toDoubleOrNull()?.let { if (it in 5.0..500.0) return it }
        }

        // Standard earnings row format: "Regular   40.00   28.50   1,140.00" -> [hours, rate, total]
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
            // Alternate column order: [rate, hours, total]
            if (values[0] in 5.0..500.0 && values[1] > 0 && abs(values[0] * values[1] - total) <= 1.0) {
                return values[0]
            }
        }
        return null
    }

    private fun extractMoneyValues(text: String): List<Double> {
        // Strip "401(k)" / "401k" before matching numbers so "401" is never misread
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
ACME MANUFACTURING LLC - EARNINGS STATEMENT
Pay Period: 12/01/2026 - 12/14/2026

EARNINGS          HOURS     RATE      CURRENT       YTD
Regular           80.00    28.50     2,280.00   54,720.00
Overtime          10.00    42.75       427.50    6,412.50
Gross Pay                            2,707.50   61,132.50

TAXES & DEDUCTIONS                    CURRENT       YTD
Federal Income Tax                    -305.41    7,120.40
Local City Tax                         -67.69    1,528.31
Traditional 401(k)                    -162.45    3,667.95
Roth 401(k)                            -54.15    1,222.65

Net Pay                              2,117.80   47,593.19
""".trim()
}
