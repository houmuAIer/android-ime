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
 * 読むのは [ALLOWED_SOURCE_PACKAGES] の通知だけ（デバッグビルドでは adb のテスト通知も）。
 * 本文が伏せ字（Android 15 以降のセンシティブ通知の差し替え）で届いた場合は
 * logcat に出し、端末にも通知する。
 *
 * logcat のタグは [TAG]。ビルド種別にかかわらず本文は出さず、文字数とマスクしたコードだけを出す。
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
        // 許可リストにないアプリの通知は本文を読まない（ログにも出さない）
        if (!isAllowedSource(sbn.packageName)) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val fields = collectTextFields(notification)
        val body = fields.filterKeys { it != KEY_TITLE }.values.joinToString("\n")
        val title = fields[KEY_TITLE].orEmpty()

        val redactedFields = fields.filterValues { OtpExtractor.looksRedacted(it) }.keys
        val code = OtpExtractor.extract(body) ?: OtpExtractor.extract(title)

        // ビルド種別にかかわらず本文は出さない。パッケージ名と各欄の文字数だけ
        Log.d(
            TAG,
            "[$source] pkg=${sbn.packageName} category=${notification.category} " +
                "fieldLengths=${fields.mapValues { it.value.length }}"
        )

        if (redactedFields.isNotEmpty()) {
            Log.w(
                TAG,
                "REDACTED: notification body arrived hidden (sensitive content). " +
                    "pkg=${sbn.packageName} source=$source fields=$redactedFields"
            )
            OtpRedactionNotifier.notifyRedacted(this, sbn.packageName)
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
        Log.i(
            TAG,
            "OTP captured: code=${"*".repeat(code.length)} (len=${code.length}) " +
                "pkg=${sbn.packageName} postTime=${sbn.postTime}"
        )
    }

    private fun isAllowedSource(pkg: String): Boolean =
        pkg in ALLOWED_SOURCE_PACKAGES || (BuildConfig.DEBUG && pkg == SHELL_PACKAGE)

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

        /** コードを拾う通知の送り元（Gmail と Google メッセージ） */
        val ALLOWED_SOURCE_PACKAGES = setOf(
            "com.google.android.gm",
            "com.google.android.apps.messaging",
        )

        /** adb の cmd notification post の送り元。デバッグビルドでだけ許可する */
        private const val SHELL_PACKAGE = "com.android.shell"
        private const val KEY_TITLE = "title"
        private const val KEY_TEXT = "text"
    }
}
