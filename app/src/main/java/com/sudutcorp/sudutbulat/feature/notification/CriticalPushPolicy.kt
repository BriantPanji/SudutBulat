package com.sudutcorp.sudutbulat.feature.notification

import com.sudutcorp.sudutbulat.data.local.AnomalyAlertState
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role

const val ANOMALY_PUSH_THRESHOLD = 5
const val DIRECT_PUSH_MAX_AGE_SECONDS = 24L * 60L * 60L
const val MAX_DIRECT_PUSHES_PER_BATCH = 3

/**
 * Only critical/warning events are allowed to trigger Android system push notifications.
 * All other [NotificationType] values stay in-app only.
 */
val CRITICAL_DIRECT_PUSH_TYPES: Set<NotificationType> = setOf(
    NotificationType.DISTRIBUTION_ARRIVED,
    NotificationType.DISTRIBUTION_REQUESTED,
    NotificationType.DISTRIBUTION_ISSUE,
    NotificationType.REPORT_REJECTED,
    NotificationType.DISTRIBUTION_REJECTED
)

data class AnomalySummaryPush(
    val unreadCount: Int,
    val title: String,
    val description: String
)

data class CriticalPushEvaluation(
    val directPushes: List<AppNotification> = emptyList(),
    val anomalySummary: AnomalySummaryPush? = null,
    val nextAnomalyAlertState: AnomalyAlertState = AnomalyAlertState()
) {
    val hasPushToDispatch: Boolean
        get() = directPushes.isNotEmpty() || anomalySummary != null
}

/**
 * Evaluates context-filtered notifications against the selective push allowlist and
 * the Owner unread anomaly threshold (> 5).
 */
fun evaluateCriticalPushes(
    filteredNotifications: List<AppNotification>,
    role: Role,
    alreadyPushedIds: Set<String>,
    anomalyAlertState: AnomalyAlertState,
    nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
): CriticalPushEvaluation {
    val minAllowedTimestamp = nowEpochSeconds - DIRECT_PUSH_MAX_AGE_SECONDS

    val directPushes = filteredNotifications
        .asSequence()
        .filter { notif ->
            !notif.isRead &&
                notif.id.isNotBlank() &&
                notif.type in CRITICAL_DIRECT_PUSH_TYPES &&
                notif.id !in alreadyPushedIds &&
                notif.createdAt.seconds >= minAllowedTimestamp
        }
        .sortedByDescending { it.createdAt.seconds }
        .take(MAX_DIRECT_PUSHES_PER_BATCH)
        .toList()

    if (role != Role.OWNER) {
        return CriticalPushEvaluation(
            directPushes = directPushes,
            anomalySummary = null,
            nextAnomalyAlertState = anomalyAlertState
        )
    }

    val unreadAnomalies = filteredNotifications
        .filter { !it.isRead && it.type == NotificationType.REPORT_ANOMALY }
        .sortedByDescending { it.createdAt.seconds }

    val unreadCount = unreadAnomalies.size
    if (unreadCount <= ANOMALY_PUSH_THRESHOLD) {
        // Re-arm once Owner reads anomalies down to <= threshold.
        return CriticalPushEvaluation(
            directPushes = directPushes,
            anomalySummary = null,
            nextAnomalyAlertState = AnomalyAlertState(lastAlertedCount = 0, lastLatestId = null)
        )
    }

    val latestAnomalyId = unreadAnomalies.firstOrNull()?.id
    val shouldAlert = anomalyAlertState.lastAlertedCount <= ANOMALY_PUSH_THRESHOLD ||
        (latestAnomalyId != null &&
            latestAnomalyId != anomalyAlertState.lastLatestId &&
            unreadCount > anomalyAlertState.lastAlertedCount)

    return if (shouldAlert) {
        CriticalPushEvaluation(
            directPushes = directPushes,
            anomalySummary = AnomalySummaryPush(
                unreadCount = unreadCount,
                title = "Peringatan: $unreadCount Laporan Mencurigakan",
                description = "Ada $unreadCount laporan harian mencurigakan yang belum dibaca. Segera tinjau di aplikasi."
            ),
            nextAnomalyAlertState = AnomalyAlertState(
                lastAlertedCount = unreadCount,
                lastLatestId = latestAnomalyId
            )
        )
    } else {
        CriticalPushEvaluation(
            directPushes = directPushes,
            anomalySummary = null,
            nextAnomalyAlertState = anomalyAlertState
        )
    }
}
