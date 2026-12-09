package com.kazumaproject.markdownhelperkeyboard.atok

import android.content.Context
import android.content.SharedPreferences

/**
 * [atok-style] 英数字変換（カナ英数ポップアップ）で確定した文字列の記録。
 *
 * 通常の候補欄には、ここに記録された（＝過去に一度でも英数字変換で確定した）
 * 3文字以上の英数字だけを出す。判定そのものは [AtokEisuKanaCore.isAllowedInSuggestion]。
 */
object AtokEisuHistory {

    private const val PREFS_NAME = "atok_eisu_history"
    private const val KEY_COMMITTED = "committed_eisu"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var committed: Set<String> = emptySet()

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            committed = p.getStringSet(KEY_COMMITTED, emptySet())?.toSet().orEmpty()
            prefs = p
        }
    }

    /** 英数字変換で確定した文字列を記録する（3文字未満は候補に出さないので記録しない） */
    fun record(text: String) {
        if (text.length < AtokEisuKanaCore.MIN_SUGGESTION_LENGTH) return
        synchronized(this) {
            if (text in committed) return
            committed = committed + text
            prefs?.edit()?.putStringSet(KEY_COMMITTED, committed)?.apply()
        }
    }

    fun contains(text: String): Boolean = text in committed
}
