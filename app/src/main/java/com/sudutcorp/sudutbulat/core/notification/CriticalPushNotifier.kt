package com.sudutcorp.sudutbulat.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sudutcorp.sudutbulat.MainActivity
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.feature.notification.AnomalySummaryPush
import com.sudutcorp.sudutbulat.feature.notification.CriticalPushEvaluation
import kotlin.math.abs

data class PushNotificationPayload(
    val notificationId: String,
    val type: NotificationType,
    val targetOutletId: String? = null,
    val targetReportId: String? = null,
    val targetDistributionId: String? = null,
    val isAnomalySummary: Boolean = false
)

class CriticalPushNotifier(
    private val context: Context
) {
    private val appContext = context.applicationContext

    fun dispatch(evaluation: CriticalPushEvaluation) {
        if (!evaluation.hasPushToDispatch) return
        if (!canPostNotifications(appContext)) return

        ensureChannel(appContext)
        evaluation.directPushes.forEach { notifyDirect(it) }
        evaluation.anomalySummary?.let { notifyAnomalySummary(it) }
    }

    private fun notifyDirect(notification: AppNotification) {
        val systemId = stableNotificationId(notification.id)
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FROM_PUSH, true)
            putExtra(EXTRA_NOTIF_ID, notification.id)
            putExtra(EXTRA_NOTIF_TYPE, notification.type.name)
            putExtra(EXTRA_TARGET_OUTLET_ID, notification.targetOutletId)
            putExtra(EXTRA_TARGET_REPORT_ID, notification.targetReportId)
            putExtra(EXTRA_TARGET_DISTRIBUTION_ID, notification.targetDistributionId)
            putExtra(EXTRA_IS_ANOMALY_SUMMARY, false)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            systemId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val built = NotificationCompat.Builder(appContext, CHANNEL_ID_CRITICAL)
            .setSmallIcon(R.drawable.ic_notification_sudutbulat)
            .setColor(ContextCompat.getColor(appContext, R.color.splash_background))
            .setContentTitle(notification.title)
            .setContentText(notification.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.description))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(systemId, built)
        }
    }

    private fun notifyAnomalySummary(summary: AnomalySummaryPush) {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_FROM_PUSH, true)
            putExtra(EXTRA_NOTIF_ID, "anomaly_summary")
            putExtra(EXTRA_NOTIF_TYPE, NotificationType.REPORT_ANOMALY.name)
            putExtra(EXTRA_IS_ANOMALY_SUMMARY, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            ANOMALY_SUMMARY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val built = NotificationCompat.Builder(appContext, CHANNEL_ID_CRITICAL)
            .setSmallIcon(R.drawable.ic_notification_sudutbulat)
            .setColor(ContextCompat.getColor(appContext, R.color.splash_background))
            .setContentTitle(summary.title)
            .setContentText(summary.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary.description))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(ANOMALY_SUMMARY_NOTIFICATION_ID, built)
        }
    }

    companion object {
        const val CHANNEL_ID_CRITICAL = "sudutbulat_critical_alerts"
        private const val ANOMALY_SUMMARY_NOTIFICATION_ID = 990_001

        private const val EXTRA_FROM_PUSH = "extra_sb_from_push"
        private const val EXTRA_NOTIF_ID = "extra_sb_notif_id"
        private const val EXTRA_NOTIF_TYPE = "extra_sb_notif_type"
        private const val EXTRA_TARGET_OUTLET_ID = "extra_sb_target_outlet_id"
        private const val EXTRA_TARGET_REPORT_ID = "extra_sb_target_report_id"
        private const val EXTRA_TARGET_DISTRIBUTION_ID = "extra_sb_target_distribution_id"
        private const val EXTRA_IS_ANOMALY_SUMMARY = "extra_sb_is_anomaly_summary"

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID_CRITICAL,
                "Peringatan Penting",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi krusial untuk kurir tiba, permintaan & kendala distribusi, serta peringatan laporan mencurigakan."
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }

        fun canPostNotifications(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        fun extractPayload(intent: Intent?): PushNotificationPayload? {
            if (intent == null || !intent.getBooleanExtra(EXTRA_FROM_PUSH, false)) return null
            val notifId = intent.getStringExtra(EXTRA_NOTIF_ID).orEmpty()
            val type = NotificationType.fromString(intent.getStringExtra(EXTRA_NOTIF_TYPE))
            return PushNotificationPayload(
                notificationId = notifId,
                type = type,
                targetOutletId = intent.getStringExtra(EXTRA_TARGET_OUTLET_ID),
                targetReportId = intent.getStringExtra(EXTRA_TARGET_REPORT_ID),
                targetDistributionId = intent.getStringExtra(EXTRA_TARGET_DISTRIBUTION_ID),
                isAnomalySummary = intent.getBooleanExtra(EXTRA_IS_ANOMALY_SUMMARY, false)
            )
        }

        fun clearPayload(intent: Intent?) {
            intent?.removeExtra(EXTRA_FROM_PUSH)
        }

        private fun stableNotificationId(id: String): Int {
            val hash = abs(id.hashCode())
            return if (hash == ANOMALY_SUMMARY_NOTIFICATION_ID) hash + 1 else hash
        }
    }
}
