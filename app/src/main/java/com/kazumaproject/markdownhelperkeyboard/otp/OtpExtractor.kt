package com.kazumaproject.markdownhelperkeyboard.otp

/**
 * [email-otp] 通知のテキストからワンタイムコード（6〜8桁の数字）を取り出す。
 * Android に依存しない純粋関数にして単体テストできるようにしている。
 */
object OtpExtractor {

    /** 前後が数字でない 6〜8 桁の連続した数字（全角数字も対象） */
    private val CODE_REGEX = Regex("(?<![0-9０-９])[0-9０-９]{6,8}(?![0-9０-９])")

    /** コードの近くにあれば優先する語 */
    private val KEYWORD_REGEX = Regex(
        "(コード|認証|確認|ワンタイム|ログイン|パスコード|暗証|code|otp|verif|passcode|pin|2fa|one[- ]?time)",
        RegexOption.IGNORE_CASE
    )
    private const val KEYWORD_WINDOW = 40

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
        val matches = CODE_REGEX.findAll(source).toList()
        if (matches.isEmpty()) return null
        val best = matches.firstOrNull { match ->
            val from = (match.range.first - KEYWORD_WINDOW).coerceAtLeast(0)
            val to = (match.range.last + 1 + KEYWORD_WINDOW).coerceAtMost(source.length)
            KEYWORD_REGEX.containsMatchIn(source.substring(from, to))
        } ?: matches.first()
        return normalizeDigits(best.value)
    }

    fun looksRedacted(text: CharSequence?): Boolean {
        if (text.isNullOrEmpty()) return false
        return REDACTED_REGEX.containsMatchIn(text)
    }

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { c -> append(if (c in '０'..'９') '0' + (c - '０') else c) }
    }
}
