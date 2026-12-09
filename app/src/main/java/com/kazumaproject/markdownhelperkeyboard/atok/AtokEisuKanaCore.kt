package com.kazumaproject.markdownhelperkeyboard.atok

/**
 * [atok-style] ATOK風「カナ英数」変換の候補文字列を作る（Android 非依存の純粋ロジック）。
 *
 * テンキーのかな入力を「どのキーを押したか」に読み替えて、数字・英字・時刻を作る。
 * 例: 「かさた」→ 234 / ADG / adg / 2:34 / 23時4分 / 2時34分
 */
object AtokEisuKanaCore {

    /** 通常の候補欄に英数字（キー数字・英字・時刻・日付）を出す最小の文字数 */
    const val MIN_SUGGESTION_LENGTH = 3

    /**
     * 通常の候補欄に英数字候補を出してよいか。
     * 過去に英数字変換で確定したことがあり、かつ3文字以上のものだけ出す。
     */
    fun isAllowedInSuggestion(text: String, committedBefore: (String) -> Boolean): Boolean =
        text.length >= MIN_SUGGESTION_LENGTH && committedBefore(text)

    private val digitByKana: Map<Char, Char> = buildMap {
        fun row(chars: String, digit: Char) = chars.forEach { put(it, digit) }
        row("あいうえおぁぃぅぇぉゔ", '1')
        row("かきくけこがぎぐげご", '2')
        row("さしすせそざじずぜぞ", '3')
        row("たちつてとだぢづでどっ", '4')
        row("なにぬねの", '5')
        row("はひふへほばびぶべぼぱぴぷぺぽ", '6')
        row("まみむめも", '7')
        row("やゆよゃゅょ（）()", '8')
        row("らりるれろ", '9')
        row("わをんゎー", '0')
    }

    /** かな→テンキーの数字列。対応しない文字を含む場合は null */
    fun toKeyDigits(input: String): String? {
        if (input.isEmpty()) return null
        val sb = StringBuilder(input.length)
        for (c in input) {
            sb.append(digitByKana[c] ?: return null)
        }
        return sb.toString()
    }

    /**
     * 2〜4桁の数字列から時刻表記を作る（18 → 1時8分、118 → 11時8分・1:18・1時18分）。
     * 「:」表記は分が2桁のときだけ、「時分」表記は時0〜23・分0〜59の分け方をすべて出す。
     */
    fun timeCandidates(digits: String): List<String> {
        if (digits.length !in 2..4 || !digits.all { it in '0'..'9' }) return emptyList()
        val colon = mutableListOf<String>()
        val jikan = mutableListOf<String>()
        for (split in digits.length - 1 downTo 1) {
            val h = digits.substring(0, split)
            val m = digits.substring(split)
            if (h.length > 2 || m.length > 2) continue
            val hour = h.toInt()
            val minute = m.toInt()
            if (hour > 23 || minute > 59) continue
            if (m.length == 2) colon.add("$h:$m")
            jikan.add("${hour}時${minute}分")
        }
        return colon + jikan
    }

    private val daysInMonth = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    /**
     * 2〜4桁の数字列から日付表記を作る（18 → 1月8日 / 1/8、118 → 1月18日・11月8日、1214 → 12月14日）。
     * 月1〜12・その月にある日（2月は29日まで）の分け方をすべて出す。
     */
    fun dateCandidates(digits: String): List<String> {
        if (digits.length !in 2..4 || !digits.all { it in '0'..'9' }) return emptyList()
        val kanji = mutableListOf<String>()
        val slash = mutableListOf<String>()
        for (split in 1 until digits.length) {
            val m = digits.substring(0, split)
            val d = digits.substring(split)
            if (m.length > 2 || d.length > 2) continue
            if (m.startsWith("0") || d.startsWith("0")) continue
            val month = m.toInt()
            val day = d.toInt()
            if (month !in 1..12 || day !in 1..daysInMonth[month - 1]) continue
            kanji.add("${month}月${day}日")
            slash.add("$month/$day")
        }
        return kanji + slash
    }

    private fun String.toFullWidthAscii(): String =
        map { c -> if (c in '!'..'~') (c.code + 0xFEE0).toChar() else c }.joinToString("")

    /**
     * 候補文字列（表示順）。
     * @param english かな→英字の読み替え（本家スミレの対応表を渡す）
     * @param katakana かな→全角カタカナ
     * @param halfKatakana かな→半角カタカナ
     * @param allowEisu 英数字候補（キー数字・英字・時刻・日付）を出すかの判定。
     *   カタカナ（全角・半角）はこの判定にかかわらず出す
     */
    fun candidateStrings(
        input: String,
        english: (String) -> String,
        katakana: (String) -> String,
        halfKatakana: (String) -> String,
        allowEisu: (String) -> Boolean = { true },
    ): List<String> {
        if (input.isEmpty()) return emptyList()
        val result = LinkedHashSet<String>()
        result.add(katakana(input))
        result.add(halfKatakana(input))
        val eisu = LinkedHashSet<String>()
        val digits = toKeyDigits(input)
        if (digits != null) {
            eisu.add(digits)
            eisu.add(digits.toFullWidthAscii())
        }
        val en = english(input)
        if (en.isNotEmpty() && en.all { it in ' '..'~' }) {
            eisu.add(en.uppercase())
            eisu.add(en.lowercase())
            eisu.add(en.uppercase().toFullWidthAscii())
            eisu.add(en.lowercase().toFullWidthAscii())
        }
        if (digits != null) {
            val times = timeCandidates(digits) + dateCandidates(digits)
            times.forEach { eisu.add(it) }
            times.forEach { eisu.add(it.toFullWidthAscii()) }
        }
        eisu.filter(allowEisu).forEach { result.add(it) }
        result.remove(input)
        return result.toList()
    }

    /**
     * ATOK風のカナ英数ポップアップ用に、半角と全角の候補を分けて返す。
     * 半角: ｶﾅ / 数字 / 英字(大・小・先頭大) / 時刻 / 日付
     * 全角: カナ / 数字 / 英字(大・小・先頭大) / 時刻 / 日付
     */
    fun popupCandidates(
        input: String,
        english: (String) -> String?,
        katakana: (String) -> String,
        halfKatakana: (String) -> String,
    ): Pair<List<String>, List<String>> {
        if (input.isEmpty()) return emptyList<String>() to emptyList()
        val half = LinkedHashSet<String>()
        half.add(halfKatakana(input))
        val digits = toKeyDigits(input)
        if (digits != null) half.add(digits)
        val en = english(input)?.takeIf { it.isNotEmpty() && it.all { c -> c in ' '..'~' } }
        if (en != null) {
            half.add(en.uppercase())
            half.add(en.lowercase())
            half.add(en.lowercase().replaceFirstChar { it.uppercaseChar() })
        }
        if (digits != null) {
            timeCandidates(digits).forEach { half.add(it) }
            dateCandidates(digits).forEach { half.add(it) }
        }
        val full = LinkedHashSet<String>()
        full.add(katakana(input))
        half.drop(1).forEach { full.add(it.toFullWidthAscii()) }
        half.remove(input)
        full.remove(input)
        return half.toList() to full.toList()
    }
}
