package com.sudutcorp.sudutbulat.data.model

import com.google.firebase.Timestamp

enum class NotificationType {
    REPORT_ANOMALY,
    REPORT_REVISION_SUBMITTED,
    REPORT_REJECTED,
    REPORT_APPROVED,
    DISTRIBUTION_REQUESTED,
    DISTRIBUTION_REQUEST_CANCELLED,
    DISTRIBUTION_SENT,
    DISTRIBUTION_ARRIVED,
    DISTRIBUTION_REJECTED,
    DISTRIBUTION_CONFIRMED,
    DISTRIBUTION_ISSUE,
    STAFF_OUTLET_CHANGED,
    OUTLET_STATUS_CHANGED;

    companion object {
        fun fromString(raw: String?): NotificationType {
            val clean = raw?.trim()?.uppercase() ?: return OUTLET_STATUS_CHANGED
            return entries.firstOrNull { it.name == clean } ?: OUTLET_STATUS_CHANGED
        }
    }
}

data class AppNotification(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val type: NotificationType = NotificationType.OUTLET_STATUS_CHANGED,
    val recipientRole: Role = Role.OWNER,
    val recipientOutletId: String? = null,
    val recipientUserId: String? = null,
    val targetOutletId: String? = null,
    val targetReportId: String? = null,
    val targetDistributionId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Timestamp = Timestamp.now()
)
