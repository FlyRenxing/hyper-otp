package com.renxing.hyperotp.core

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.renxing.hyperotp.HyperOtpApp
import com.renxing.hyperotp.MainActivity
import com.renxing.hyperotp.R
import com.renxing.hyperotp.data.HyperOtpSettings
import com.renxing.hyperotp.service.OtpActionReceiver
import io.github.d4viddf.hyperisland_kit.HyperAction
import io.github.d4viddf.hyperisland_kit.HyperIslandNotification
import io.github.d4viddf.hyperisland_kit.HyperPicture
import io.github.d4viddf.hyperisland_kit.models.ImageTextInfoLeft
import io.github.d4viddf.hyperisland_kit.models.ImageTextInfoRight
import io.github.d4viddf.hyperisland_kit.models.PicInfo
import io.github.d4viddf.hyperisland_kit.models.TextInfo

object HyperIslandOtpNotifier {

    const val OTP_NOTIFICATION_ID = 202601

    private const val PIC_KEY_OTP = "otp_badge"
    private const val ACTION_KEY_COPY = "copy_otp"
    private const val ACTION_KEY_DISMISS = "dismiss_otp"

    fun showOtpIsland(
        context: Context,
        code: String,
        senderLabel: String,
        sourceAppName: String,
        snippet: String,
        autoCopied: Boolean,
        settings: HyperOtpSettings,
    ) {
        if (!HyperOsDiagnostics.isPostNotificationGranted(context)) return

        val copyPendingIntent = buildActionIntent(
            context = context,
            action = OtpActionReceiver.ACTION_COPY_OTP,
            code = code,
            notificationId = OTP_NOTIFICATION_ID,
            requestCode = 1001,
        )
        val dismissPendingIntent = buildActionIntent(
            context = context,
            action = OtpActionReceiver.ACTION_DISMISS_OTP,
            code = code,
            notificationId = OTP_NOTIFICATION_ID,
            requestCode = 1002,
        )
        val openAppIntent = PendingIntent.getActivity(
            context,
            1000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val badgeIcon = createCircularBadgeIcon(
            context = context,
            drawableRes = R.drawable.ic_island_otp,
            bgColor = if (autoCopied) Color.parseColor("#1FA968") else Color.parseColor("#267BFF"),
        )
        val badgePicture = HyperPicture(PIC_KEY_OTP, badgeIcon)

        val copyButtonLabel = if (autoCopied) "再次复制" else "复制验证码"
        val copyAction = HyperAction(
            key = ACTION_KEY_COPY,
            title = copyButtonLabel,
            pendingIntent = copyPendingIntent,
            actionIntentType = 2, // BroadcastReceiver
            bgColor = "#267BFF",
            bgColorDark = "#3B8AFF",
            titleColor = "#FFFFFF",
            titleColorDark = "#FFFFFF",
        )
        val dismissAction = HyperAction(
            key = ACTION_KEY_DISMISS,
            title = "关闭",
            pendingIntent = dismissPendingIntent,
            actionIntentType = 2, // BroadcastReceiver
            bgColor = "#EFEFF4",
            bgColorDark = "#2C2C2E",
            titleColor = "#222222",
            titleColorDark = "#F2F2F7",
        )

        val displaySource = senderLabel.ifBlank { sourceAppName }.take(14)
        val subLine = if (autoCopied) {
            "来自 $displaySource · 已自动复制"
        } else {
            "来自 $displaySource · 点击下方按钮复制"
        }
        val cleanSnippet = snippet.replace('\n', ' ').trim().take(60)
        val timeoutMs = settings.islandTimeoutSeconds * 1000L

        val islandBuilder = HyperIslandNotification.Builder(
            context = context,
            businessName = "otp_verification",
            ticker = "$displaySource $code",
        )
            .setSmallWindowTarget("${context.packageName}.MainActivity")
            .addPicture(badgePicture)
            .addHiddenAction(copyAction)
            .addHiddenAction(dismissAction)
            .setBaseInfo(
                type = 1,
                title = code,
                subTitle = if (autoCopied) "已自动复制" else "验证码",
                content = subLine,
                subContent = cleanSnippet.ifBlank { null },
                colorTitle = "#267BFF",
                colorTitleDark = "#66A6FF",
            )
            .setTextButtons(copyAction, dismissAction)
            .setSmallIsland(PIC_KEY_OTP)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = PIC_KEY_OTP),
                    textInfo = TextInfo(
                        title = displaySource,
                        content = if (autoCopied) "已复制" else "验证码",
                    ),
                ),
                right = ImageTextInfoRight(
                    type = 2,
                    textInfo = TextInfo(
                        title = code,
                        showHighlightColor = true,
                    ),
                ),
            )
            .setIslandConfig(
                priority = 3,
                timeout = timeoutMs.toInt(),
                dismissible = true,
                highlightColor = if (autoCopied) "#1FA968" else "#267BFF",
                expandedTimeMs = if (settings.islandFirstFloat) 6000 else null,
                needCloseAnimation = true,
            )
            .setIslandFirstFloat(settings.islandFirstFloat)
            .setEnableFloat(true)
            .setShowNotification(true)
            .setTimeout(timeoutMs)

        val notification = NotificationCompat.Builder(context, HyperOtpApp.CHANNEL_OTP_ISLAND)
            .setSmallIcon(R.drawable.ic_island_otp)
            .setContentTitle("$displaySource 验证码：$code")
            .setContentText(cleanSnippet.ifBlank { subLine })
            .setStyle(NotificationCompat.BigTextStyle().bigText(cleanSnippet.ifBlank { subLine }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setTimeoutAfter(timeoutMs)
            .setContentIntent(openAppIntent)
            // Standard Android fallback actions so one-tap copy ALWAYS works in notification shade too
            .addAction(R.drawable.ic_copy_otp, "复制 $code", copyPendingIntent)
            .addAction(0, "关闭", dismissPendingIntent)
            .addExtras(islandBuilder.buildResourceBundle())
            .build()

        notification.extras.putString("miui.focus.param", islandBuilder.buildJsonParam())

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(OTP_NOTIFICATION_ID, notification)
    }

    fun showCopiedConfirmation(context: Context, code: String) {
        if (!HyperOsDiagnostics.isPostNotificationGranted(context)) return

        val badgeIcon = createCircularBadgeIcon(
            context = context,
            drawableRes = R.drawable.ic_copy_otp,
            bgColor = Color.parseColor("#1FA968"),
        )
        val badgePicture = HyperPicture(PIC_KEY_OTP, badgeIcon)

        val islandBuilder = HyperIslandNotification.Builder(
            context = context,
            businessName = "otp_verification",
            ticker = "已复制 $code",
        )
            .addPicture(badgePicture)
            .setBaseInfo(
                type = 1,
                title = "已复制 $code",
                content = "验证码已写入剪贴板",
                colorTitle = "#1FA968",
                colorTitleDark = "#4CD98B",
            )
            .setSmallIsland(PIC_KEY_OTP)
            .setBigIslandInfo(
                left = ImageTextInfoLeft(
                    type = 1,
                    picInfo = PicInfo(type = 1, pic = PIC_KEY_OTP),
                    textInfo = TextInfo(title = "已复制"),
                ),
                right = ImageTextInfoRight(
                    type = 2,
                    textInfo = TextInfo(title = code, showHighlightColor = true),
                ),
            )
            .setIslandConfig(
                priority = 3,
                timeout = 3000,
                dismissible = true,
                highlightColor = "#1FA968",
                needCloseAnimation = true,
            )
            .setIslandFirstFloat(false)
            .setEnableFloat(false)
            .setShowNotification(false)
            .setTimeout(3000L)

        val notification = NotificationCompat.Builder(context, HyperOtpApp.CHANNEL_FEEDBACK)
            .setSmallIcon(R.drawable.ic_copy_otp)
            .setContentTitle("已复制验证码 $code")
            .setContentText("可直接粘贴使用")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setTimeoutAfter(3000L)
            .addExtras(islandBuilder.buildResourceBundle())
            .build()

        notification.extras.putString("miui.focus.param", islandBuilder.buildJsonParam())

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(OTP_NOTIFICATION_ID, notification)
    }

    fun cancelOtpIsland(context: Context, notificationId: Int = OTP_NOTIFICATION_ID) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(notificationId)
    }

    private fun buildActionIntent(
        context: Context,
        action: String,
        code: String,
        notificationId: Int,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, OtpActionReceiver::class.java).apply {
            this.action = action
            putExtra(OtpActionReceiver.EXTRA_CODE, code)
            putExtra(OtpActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createCircularBadgeIcon(
        context: Context,
        drawableRes: Int,
        bgColor: Int,
    ): Icon {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        val drawable = ContextCompat.getDrawable(context, drawableRes)?.mutate()
        if (drawable != null) {
            val pad = (size * 0.24f).toInt()
            drawable.setBounds(pad, pad, size - pad, size - pad)
            drawable.setTint(Color.WHITE)
            drawable.draw(canvas)
        }
        return Icon.createWithBitmap(bitmap)
    }
}
