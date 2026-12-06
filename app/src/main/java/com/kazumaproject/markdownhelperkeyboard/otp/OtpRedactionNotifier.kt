package com.kazumaproject.markdownhelperkeyboard.otp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kazumaproject.markdownhelperkeyboard.R

/**
 * [email-otp] 通知の本文が伏せ字で届いたことを、端末の通知でも知らせる（リリースビルドでも出す）。
 * 通知にはコードも本文も含めない。送り元のアプリ名（パッケージ名）だけ。
 */
object OtpRedactionNotifier {

    private const val CHANNEL_ID = "email_otp_redaction"

    fun notifyRedacted(context: Context, sourcePackage: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            Log.w(
                OtpNotificationListenerService.TAG,
                "REDACTED notice not shown: notifications are disabled for this app " +
                    "(POST_NOTIFICATIONS not granted?)"
            )
            return
        }
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.inline_suggestion_key_24)
            .setContentTitle(context.getString(R.string.otp_redacted_notice_title))
            .setContentText(context.getString(R.string.otp_redacted_notice_text, sourcePackage))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.otp_redacted_notice_text, sourcePackage))
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        try {
            // 送り元ごとに 1 件。同じアプリから続けて来たら置き換える
            manager.notify(sourcePackage.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(OtpNotificationListenerService.TAG, "REDACTED notice failed: ${e.javaClass.simpleName}")
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.otp_redacted_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }
}
