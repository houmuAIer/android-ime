package com.kazumaproject.markdownhelperkeyboard.otp

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [email-otp] 通知から取り出したワンタイムコードをメモリだけに保持する。
 *
 * - ディスク・SharedPreferences・DB には一切書かない（プロセスが終われば消える）
 * - 受信から [TTL_MILLIS]（10分）を過ぎたものは読み出し時・追加時に破棄する
 * - IME と NotificationListenerService は同じプロセスで動くので、このシングルトンを共有する
 */
object OtpStore {

    const val TTL_MILLIS: Long = 10 * 60 * 1000L

    /** 数字以外の入力欄（テキスト欄など）でも候補に出すのは、受信からこの時間内だけ */
    const val TEXT_FIELD_WINDOW_MILLIS: Long = 3 * 60 * 1000L
    private const val MAX_CODES = 5

    data class OtpCode(
        val code: String,
        /** 受信時刻（elapsedRealtime 基準。時計変更の影響を受けない） */
        val receivedAtElapsed: Long,
        /** 受信時刻（表示・ログ用の壁時計） */
        val receivedAtWallClock: Long,
        val sourcePackage: String,
    )

    private val _codes = MutableStateFlow<List<OtpCode>>(emptyList())

    /** 新しい順。期限切れは [activeCodes] を呼んだ時点で除かれる */
    val codes: StateFlow<List<OtpCode>> = _codes.asStateFlow()

    @Synchronized
    fun add(
        code: String,
        sourcePackage: String,
        nowElapsed: Long = SystemClock.elapsedRealtime(),
        nowWallClock: Long = System.currentTimeMillis(),
    ) {
        val kept = _codes.value
            .filter { nowElapsed - it.receivedAtElapsed < TTL_MILLIS && it.code != code }
        _codes.value = (listOf(OtpCode(code, nowElapsed, nowWallClock, sourcePackage)) + kept)
            .take(MAX_CODES)
    }

    /** 期限内のコードを新しい順で返す。期限切れはここで破棄する */
    @Synchronized
    fun activeCodes(nowElapsed: Long = SystemClock.elapsedRealtime()): List<OtpCode> {
        val current = _codes.value
        val alive = current.filter { nowElapsed - it.receivedAtElapsed < TTL_MILLIS }
        if (alive.size != current.size) _codes.value = alive
        return alive
    }

    /** 一番早く期限が来るまでのミリ秒。保持していなければ null */
    @Synchronized
    fun millisUntilNextExpiry(nowElapsed: Long = SystemClock.elapsedRealtime()): Long? {
        return activeCodes(nowElapsed)
            .minOfOrNull { it.receivedAtElapsed + TTL_MILLIS - nowElapsed }
            ?.coerceAtLeast(0L)
    }

    /**
     * 保持中のコードについて、受信から [windowsMillis] のいずれかを経過する瞬間のうち
     * 一番近いものまでのミリ秒。表示条件が変わる境目で候補バーを描き直すために使う
     */
    @Synchronized
    fun millisUntilNextBoundary(
        windowsMillis: List<Long>,
        nowElapsed: Long = SystemClock.elapsedRealtime(),
    ): Long? {
        return activeCodes(nowElapsed)
            .flatMap { code -> windowsMillis.map { code.receivedAtElapsed + it - nowElapsed } }
            .filter { it > 0L }
            .minOrNull()
    }

    @Synchronized
    fun clear() {
        _codes.value = emptyList()
    }
}
