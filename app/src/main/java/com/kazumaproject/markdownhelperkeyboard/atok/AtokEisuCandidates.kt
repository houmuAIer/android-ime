package com.kazumaproject.markdownhelperkeyboard.atok

import com.kazumaproject.core.domain.extensions.toHankakuKatakana
import com.kazumaproject.hiraToKata
import com.kazumaproject.markdownhelperkeyboard.ime_service.extensions.replaceJapaneseCharactersForEnglish

/** [atok-style] スミレ本体の変換関数をつないで、カナ英数の候補を作る */
object AtokEisuCandidates {

    private fun english(input: String): String? =
        AtokTenkeyAlphabet.toEnglish(input) ?: input.replaceJapaneseCharactersForEnglish()

    /** ポップアップ用（半角, 全角） */
    fun popup(input: String): Pair<List<String>, List<String>> =
        AtokEisuKanaCore.popupCandidates(
            input = input,
            english = { english(it) },
            katakana = { it.hiraToKata() },
            halfKatakana = { it.toHankakuKatakana() },
        )

    /** カナ英数で作られる英数字候補（キー数字・英字・時刻・日付。カタカナは含まない） */
    fun eisuOutputs(input: String): Set<String> {
        val (half, full) = popup(input)
        return (half + full).toSet() - setOf(input.hiraToKata(), input.toHankakuKatakana())
    }

    /** 候補欄に出さない短い英数字か（3文字未満の英数字候補） */
    fun isTooShortEisu(input: String, output: String): Boolean =
        output.length < AtokEisuKanaCore.MIN_SUGGESTION_LENGTH && output in eisuOutputs(input)
}
