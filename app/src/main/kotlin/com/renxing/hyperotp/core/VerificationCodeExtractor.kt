package com.renxing.hyperotp.core

data class ExtractedOtp(
    val code: String,
    val senderLabel: String?,
)

/**
 * Extracts one-time verification / OTP codes from Chinese and English notification text.
 * Designed to avoid false positives on phone numbers, currency amounts, years, and order IDs.
 */
object VerificationCodeExtractor {

    private val KEYWORD_REGEX = Regex(
        """(?i)(验证码|校验码|动态码|动态口令|安全码|确认码|口令|登录码|注册码|短信码|取件码|核销码|verification\s*code|security\s*code|confirmation\s*code|passcode|one[- ]time\s*(?:passcode|password|code|pin)|login\s*code|auth(?:entication)?\s*code|sign[- ]in\s*code|2fa|mfa|\botp\b|\bpin\b|\bcode\b)""",
    )

    // Keyword followed closely by the code, e.g. "验证码：123456", "Your code is 123-456", "OTP: G-847291"
    private val AFTER_KEYWORD_REGEX = Regex(
        """(?i)(?:验证码|校验码|动态码|动态口令|安全码|确认码|登录码|注册码|短信码|口令|verification\s*code|security\s*code|confirmation\s*code|passcode|one[- ]time\s*(?:passcode|password|code|pin)|login\s*code|auth(?:entication)?\s*code|sign[- ]in\s*code|\botp\b|\bpin\b|\bcode\b)\s*(?:is|为|是|如下)?\s*[:：#\-—]?\s*(?:[A-Za-z]-)?([0-9]{4,8}|[0-9]{3}[\s\-][0-9]{3}|(?=[A-Za-z0-9]*[0-9])(?=[A-Za-z0-9]*[A-Za-z])[A-Za-z0-9]{6,8})(?![0-9])""",
    )

    // Code followed by keyword, e.g. "123456 是您的验证码", "847291 is your Apple Account verification code"
    private val BEFORE_KEYWORD_REGEX = Regex(
        """(?i)(?<![0-9A-Za-z])([0-9]{4,8}|[0-9]{3}[\s\-][0-9]{3})\s*(?:is\s+(?:your|the)|为|是您的|是你的|为您的|为你的|为你本次|为您本次)?\s*(?:[\u4e00-\u9fa5A-Za-z0-9\s]{0,20})?(?:验证码|校验码|动态码|安全码|确认码|口令|verification\s*code|security\s*code|passcode|one[- ]time|login\s*code|\botp\b|\bcode\b)""",
    )

    // Fallback numeric candidate when a keyword is present anywhere in the message
    private val NUMERIC_CANDIDATE_REGEX = Regex("""(?<![0-9A-Za-z])([0-9]{4,8}|[0-9]{3}-[0-9]{3})(?![0-9A-Za-z])""")

    // Bracketed signature like 【支付宝】 or [Apple]
    private val BRAND_SIGNATURE_REGEX = Regex("""(?:【([^】]{1,16})】|\[([^\]]{1,16})\])""")

    private val MONEY_PREFIX_REGEX = Regex("""[¥$€£￥]\s*$""")
    private val MONEY_SUFFIX_REGEX = Regex("""^\s*(?:元|块|美元|港币|USD|CNY|RMB|HKD|EUR|\.[0-9]{1,2})""", RegexOption.IGNORE_CASE)
    private val DATE_SEPARATOR_PREFIX = Regex("""[0-9]{2,4}[/\-.年月日]\s*$""")
    private val DATE_SEPARATOR_SUFFIX = Regex("""^\s*(?:年|月|日|号|小时|分钟|秒|天|个月|/|:[0-9]{2})""")
    private val PHONE_CONTEXT_PREFIX = Regex("""(?:电话|客服|热线|致电|联系|tel|call|phone)\s*[:：]?\s*$""", RegexOption.IGNORE_CASE)
    private val ORDER_CONTEXT_PREFIX = Regex("""(?:单号|订单|运单|流水号|账号|卡号|尾号|尾数为)\s*[:：]?\s*$""")

    fun extract(text: String?, fallbackSender: String? = null): ExtractedOtp? {
        val code = extractCode(text) ?: return null
        val brand = extractBrandLabel(text) ?: fallbackSender?.takeIf { it.isNotBlank() }
        return ExtractedOtp(code = code, senderLabel = brand)
    }

    fun extractCode(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val normalized = text.replace('\u00A0', ' ').trim()
        if (!KEYWORD_REGEX.containsMatchIn(normalized)) return null

        AFTER_KEYWORD_REGEX.find(normalized)?.let { match ->
            val raw = match.groupValues[1]
            val cleaned = cleanCode(raw)
            if (isValidCode(cleaned, normalized, match.range)) return cleaned
        }

        BEFORE_KEYWORD_REGEX.find(normalized)?.let { match ->
            val raw = match.groupValues[1]
            val cleaned = cleanCode(raw)
            if (isValidCode(cleaned, normalized, match.range)) return cleaned
        }

        val candidates = NUMERIC_CANDIDATE_REGEX.findAll(normalized)
            .mapNotNull { match ->
                val cleaned = cleanCode(match.groupValues[1])
                if (!isValidCode(cleaned, normalized, match.range)) return@mapNotNull null
                val score = scoreCandidate(cleaned, normalized, match.range)
                cleaned to score
            }
            .sortedByDescending { it.second }
            .toList()

        return candidates.firstOrNull()?.first
    }

    fun extractBrandLabel(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = BRAND_SIGNATURE_REGEX.find(text) ?: return null
        val candidate = (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
        return candidate.takeIf { it.isNotBlank() && it.length <= 16 }
    }

    private fun cleanCode(raw: String): String = raw.replace(" ", "").replace("-", "")

    private fun isValidCode(code: String, fullText: String, range: IntRange): Boolean {
        if (code.length !in 4..8) return false

        val beforeStart = (range.first - 14).coerceAtLeast(0)
        val before = fullText.substring(beforeStart, range.first)
        val afterEnd = (range.last + 1 + 10).coerceAtMost(fullText.length)
        val after = fullText.substring((range.last + 1).coerceAtMost(fullText.length), afterEnd)

        if (MONEY_PREFIX_REGEX.containsMatchIn(before) || MONEY_SUFFIX_REGEX.containsMatchIn(after)) {
            return false
        }
        if (DATE_SEPARATOR_PREFIX.containsMatchIn(before) || DATE_SEPARATOR_SUFFIX.containsMatchIn(after)) {
            return false
        }
        if (PHONE_CONTEXT_PREFIX.containsMatchIn(before) || ORDER_CONTEXT_PREFIX.containsMatchIn(before)) {
            return false
        }

        // Reject likely calendar years when 4 digits (e.g. 2024, 2025, 2026) unless adjacent to keyword
        if (code.length == 4 && code.all { it.isDigit() }) {
            val year = code.toIntOrNull()
            if (year != null && year in 1990..2099 && after.startsWith("年")) {
                return false
            }
        }
        return true
    }

    private fun scoreCandidate(code: String, fullText: String, range: IntRange): Int {
        var score = 0
        when (code.length) {
            6 -> score += 40
            4 -> score += 25
            5 -> score += 20
            else -> score += 10
        }
        val keywordMatches = KEYWORD_REGEX.findAll(fullText).toList()
        val minDistance = keywordMatches.minOfOrNull { kw ->
            when {
                range.first >= kw.range.last -> range.first - kw.range.last
                kw.range.first >= range.last -> kw.range.first - range.last
                else -> 0
            }
        } ?: 999
        score += (60 - minDistance).coerceAtLeast(0)
        return score
    }
}
