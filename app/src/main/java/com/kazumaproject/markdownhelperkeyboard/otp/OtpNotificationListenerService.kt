package com.kazumaproject.markdownhelperkeyboard.otp

import android.app.Notification
import android.os.Bundle
import android.os.Parcelable
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.kazumaproject.markdownhelperkeyboard.BuildConfig

/**
 * [email-otp] 通知からワンタイムコードを拾って [OtpStore] に入れる。
 *
 * 保存先はメモリだけ。ネットワークにもディスクにも出さない。
 * 本文が伏せ字（Android 15 以降のセンシティブ通知の差し替え）で届いた場合は logcat に出す。
 *
 * logcat のタグは [TAG]。デバッグビルドでは比較検証のため受け取った本文をそのまま出す。
 * リリースビルドではコードや本文を出さず、件数・長さ・伏せ字かどうかだけを出す。
 */
class OtpNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "listener connected")
        // 接続前から出ている通知も拾う（受信時刻は通知の postTime を使う）
        runCatching { activeNotifications }
            .onFailure { Log.w(TAG, "activeNotifications failed: ${it.javaClass.simpleName}") }
            .getOrNull()
            ?.forEach { handle(it, source = "active") }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.i(TAG, "listener disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        handle(sbn, source = "posted")
    }

    private fun handle(sbn: StatusBarNotification, source: String) {
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val fields = collectTextFields(notification)
        val body = fields.filterKeys { it != KEY_TITLE }.values.joinToString("\n")
        val title = fields[KEY_TITLE].orEmpty()

        val redacted = fields.values.any { OtpExtractor.looksRedacted(it) }
        val code = OtpExtractor.extract(body) ?: OtpExtractor.extract(title)

        // 本文全体を出すのはデバッグビルドで「コード候補が見つかった通知」か「伏せ字で届いた通知」だけ。
        // それ以外（とリリースビルド）はパッケージ名と文字数だけにする。
        // パッケージによる除外はしない（テスト通知の com.android.shell も対象にする）。
        if (BuildConfig.DEBUG && (code != null || redacted)) {
            Log.d(
                TAG,
                "[$source] pkg=${sbn.packageName} id=${sbn.id} tag=${sbn.tag} " +
                    "postTime=${sbn.postTime} category=${notification.category} fields=$fields"
            )
        } else {
            Log.d(
                TAG,
                "[$source] pkg=${sbn.packageName} fieldLengths=${fields.mapValues { it.value.length }}"
            )
        }

        if (redacted) {
            Log.w(
                TAG,
                "REDACTED: notification body arrived hidden (sensitive content). " +
                    "pkg=${sbn.packageName} id=${sbn.id} source=$source " +
                    "text=\"${fields[KEY_TEXT].orEmpty()}\""
            )
        }

        if (code == null) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val ageMillis = (nowWall - sbn.postTime).coerceAtLeast(0L)
        if (ageMillis >= OtpStore.TTL_MILLIS) return
        OtpStore.add(
            code = code,
            sourcePackage = sbn.packageName,
            nowElapsed = nowElapsed - ageMillis,
            nowWallClock = sbn.postTime,
        )
        val shown = if (BuildConfig.DEBUG) code else "*".repeat(code.length)
        Log.i(TAG, "OTP captured: code=$shown pkg=${sbn.packageName} postTime=${sbn.postTime}")
    }

    private fun collectTextFields(notification: Notification): Map<String, String> {
        val extras = notification.extras ?: Bundle.EMPTY
        val result = linkedMapOf<String, String>()
        fun put(key: String, value: CharSequence?) {
            val s = value?.toString()?.takeIf { it.isNotBlank() } ?: return
            result[key] = s
        }
        put(KEY_TITLE, extras.getCharSequence(Notification.EXTRA_TITLE))
        put(KEY_TEXT, extras.getCharSequence(Notification.EXTRA_TEXT))
        put("bigText", extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        put("subText", extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        put("summary", extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString("\n")
            ?.let { put("lines", it) }
        @Suppress("DEPRECATION")
        val messages: Array<Parcelable>? = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        messages
            ?.mapNotNull { (it as? Bundle)?.getCharSequence("text")?.toString() }
            ?.joinToString("\n")
            ?.let { put("messages", it) }
        put("ticker", notification.tickerText)
        return result
    }

    companion object {
        const val TAG = "EmailOtp"
        private const val KEY_TITLE = "title"
        private const val KEY_TEXT = "text"
    }
}
