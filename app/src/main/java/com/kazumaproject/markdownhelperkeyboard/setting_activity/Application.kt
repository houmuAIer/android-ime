package com.kazumaproject.markdownhelperkeyboard.setting_activity

import android.app.Application
import androidx.preference.PreferenceManager
import com.kazumaproject.markdownhelperkeyboard.BuildConfig
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import java.io.File

@HiltAndroidApp
class Application : Application() {
    override fun onCreate() {
        super.onCreate()
        // Start SharedPreferences' asynchronous disk load while the process is starting.
        // MainActivity resolves AppPreference on an I/O dispatcher before building its UI.
        preloadSharedPreferences()
        AppPreference.startInitialization(this)
        // Timber のログは入力文字列や変換候補を含むことがあるため、普段のデバッグビルドでは出さない。
        // 開発用フラグ（-PverboseTextLogging=true でビルド）をオンにしたときだけ出す。
        // 自分で android.util.Log に出しているログ（EmailOtp など）はこの設定の影響を受けない。
        if (BuildConfig.DEBUG && BuildConfig.VERBOSE_TEXT_LOGGING) {
            Timber.plant(Timber.DebugTree())
        }
        val dexOutputDir: File = codeCacheDir
        dexOutputDir.setReadOnly()
    }

    @Suppress("DEPRECATION")
    private fun preloadSharedPreferences() {
        PreferenceManager.getDefaultSharedPreferences(this)
    }
}
