package com.renxing.hyperotp

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.renxing.hyperotp.data.AppPreferences

class HyperOtpApp : Application() {

    lateinit var preferences: AppPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val otpChannel = NotificationChannel(
            CHANNEL_OTP_ISLAND,
            "灵动岛验证码通知",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "收到验证码时推送至小米超级岛并提供一键复制按钮"
            enableVibration(true)
            setShowBadge(false)
        }

        val feedbackChannel = NotificationChannel(
            CHANNEL_FEEDBACK,
            "复制状态反馈",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "验证码复制成功后的轻量状态提示"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        manager.createNotificationChannel(otpChannel)
        manager.createNotificationChannel(feedbackChannel)
    }

    companion object {
        const val CHANNEL_OTP_ISLAND = "hyper_otp_island"
        const val CHANNEL_FEEDBACK = "hyper_otp_feedback"
    }
}
