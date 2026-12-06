package com.kazumaproject.markdownhelperkeyboard.otp

/**
 * [email-otp] 通知のテキストからワンタイムコードを取り出す。
 * Android に依存しない純粋関数にして単体テストできるようにしている。
 *
 * 選ぶ順番:
 * 1. キーワードの近く（前後 [KEYWORD_WINDOW] 文字）にある 6〜8 桁
 * 2. キーワードの直近（間に数字を挟まない短い距離）にある 4〜5 桁
 * 3. どこかにある 6〜8 桁
 */
object OtpExtractor {

    private const val DIGIT = "[0-9０-９]"
    private const val NOT_DIGIT = "[^0-9０-９\\n]"

    /** 前後が数字でない 6〜8 桁の連続した数字（全角数字も対象） */
    private val LONG_CODE_REGEX = Regex("(?<!$DIGIT)$DIGIT{6,8}(?!$DIGIT)")

    /** 6〜8 桁のコードの近くにあれば優先する語 */
    private val KEYWORD_REGEX = Regex(
        "(コード|認証|確認|ワンタイム|ログイン|パスコード|暗証|code|otp|verif|passcode|pin|2fa|one[- ]?time)",
        RegexOption.IGNORE_CASE
    )
    private const val KEYWORD_WINDOW = 40

    /**
     * 4〜5 桁を拾うときのキーワード。誤検出を減らすため 6〜8 桁より狭くする。
     * 英単語は前後が英字でないときだけ（"encode" などに反応しないように）
     */
    private const val SHORT_KEYWORDS =
        "(?:認証コード|確認コード|認証番号|確認番号|ワンタイムパスワード|ワンタイムコード|" +
            "セキュリティコード|パスコード|コード|" +
            "(?<![A-Za-z])(?:verification code|security code|login code|passcode|code|otp)(?![A-Za-z]))"

    /** キーワードのすぐ後ろ（12 文字以内、間に数字なし）にある 4〜5 桁。例: 「認証コード：4821」「code is 4821」 */
    private val SHORT_AFTER_KEYWORD = Regex(
        "$SHORT_KEYWORDS$NOT_DIGIT{0,12}?(?<!$DIGIT)($DIGIT{4,5})(?!$DIGIT)",
        RegexOption.IGNORE_CASE
    )

    /** キーワードのすぐ前（20 文字以内、間に数字なし）にある 4〜5 桁。例: 「4821 is your verification code」 */
    private val SHORT_BEFORE_KEYWORD = Regex(
        "(?<!$DIGIT)($DIGIT{4,5})(?!$DIGIT)$NOT_DIGIT{0,20}?$SHORT_KEYWORDS",
        RegexOption.IGNORE_CASE
    )

    /** 4〜5 桁の直後にあれば、コードではなく数量・年などとみなす文字 */
    private const val SHORT_REJECT_SUFFIX = "年円件個分秒時日月歳人回%"

    /** 4〜5 桁の直前にあれば、コードではなく金額・番号などとみなす文字 */
    private const val SHORT_REJECT_PREFIX = "¥￥$＄#＃"

    /**
     * Android 15 以降、RECEIVE_SENSITIVE_NOTIFICATIONS を持たないリスナーには
     * OTP を含む通知の本文が差し替えられて届く。その差し替え文言の判定。
     */
    private val REDACTED_REGEX = Regex(
        "(sensitive notification content hidden|content hidden|" +
            "機密性の高い通知|通知の内容は非表示|コンテンツは非表示|非表示になっています)",
        RegexOption.IGNORE_CASE
    )

    /** 見つかったコードのうち一番それらしいもの。なければ null */
    fun extract(text: CharSequence?): String? {
        if (text.isNullOrEmpty()) return null
        val source = text.toString()

        val longMatches = LONG_CODE_REGEX.findAll(source).toList()
        longMatches.firstOrNull { match ->
            val from = (match.range.first - KEYWORD_WINDOW).coerceAtLeast(0)
            val to = (match.range.last + 1 + KEYWORD_WINDOW).coerceAtMost(source.length)
            KEYWORD_REGEX.containsMatchIn(source.substring(from, to))
        }?.let { return normalizeDigits(it.value) }

        extractShortNearKeyword(source)?.let { return it }

        return longMatches.firstOrNull()?.let { normalizeDigits(it.value) }
    }

    private fun extractShortNearKeyword(source: String): String? {
        val candidates = (SHORT_AFTER_KEYWORD.findAll(source) + SHORT_BEFORE_KEYWORD.findAll(source))
            .mapNotNull { it.groups[1] }
            .filter { group -> isPlausibleShortCode(source, group.range) }
            .sortedBy { it.range.first }
            .toList()
        return candidates.firstOrNull()?.let { normalizeDigits(it.value) }
    }

    private fun isPlausibleShortCode(source: String, range: IntRange): Boolean {
        val after = source.getOrNull(range.last + 1)
        val before = source.getOrNull(range.first - 1)
        if (after != null && after in SHORT_REJECT_SUFFIX) return false
        if (before != null && before in SHORT_REJECT_PREFIX) return false
        return true
    }

    fun looksRedacted(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) return false
        return REDACTED_REGEX.containsMatchIn(text)
    }

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { c -> append(if (c in '０'..'９') '0' + (c - '０') else c) }
    }
}
