package com.kazumaproject.markdownhelperkeyboard.ime_service.logging

import com.kazumaproject.markdownhelperkeyboard.BuildConfig
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.CANDIDATE_TYPE_OTP
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.Candidate

/**
 * 候補や入力文字列をログに出すときの整形。
 *
 * - 通常は中身を出さず、長さと候補の種類だけにする
 * - 全文を出すのは開発用フラグ（BuildConfig.VERBOSE_TEXT_LOGGING、
 *   `-PverboseTextLogging=true` でビルドしたときだけ true）がオンのときだけ
 * - ワンタイムコード候補（[CANDIDATE_TYPE_OTP]）はフラグにかかわらず常にマスクする
 */
object TextLogFormatter {

    fun candidate(
        candidate: Candidate,
        verbose: Boolean = BuildConfig.VERBOSE_TEXT_LOGGING,
    ): String {
        if (candidate.type == CANDIDATE_TYPE_OTP) {
            return "Candidate(type=OTP, len=${candidate.string.length}, text=<masked>)"
        }
        if (verbose) return candidate.toString()
        return "Candidate(type=${candidate.type}, len=${candidate.string.length})"
    }

    fun text(
        value: CharSequence?,
        verbose: Boolean = BuildConfig.VERBOSE_TEXT_LOGGING,
    ): String {
        if (value == null) return "null"
        return if (verbose) "\"$value\"" else "<len=${value.length}>"
    }
}
