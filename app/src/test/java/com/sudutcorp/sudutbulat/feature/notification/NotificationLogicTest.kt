package com.sudutcorp.sudutbulat.feature.notification

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationLogicTest {

    @Test
    fun filterNotificationsForContext_isolatesByRoleUserAndOutlet() {
        val staffSudirman = User(
            id = "staff_budi",
            name = "Budi",
            email = "budi@sudutbulat.id",
            role = Role.OUTLET,
            outletId = "outlet_sudirman"
        )
        val notifications = listOf(
            AppNotification(
                id = "n_owner",
                title = "Laporan mencurigakan",
                type = NotificationType.REPORT_ANOMALY,
                recipientRole = Role.OWNER,
                createdAt = Timestamp(100, 0)
            ),
            AppNotification(
                id = "n_wh",
                title = "Permintaan stok",
                type = NotificationType.DISTRIBUTION_REQUESTED,
                recipientRole = Role.WAREHOUSE,
                createdAt = Timestamp(200, 0)
            ),
            AppNotification(
                id = "n_outlet_sudirman",
                title = "Distribusi tiba",
                type = NotificationType.DISTRIBUTION_ARRIVED,
                recipientRole = Role.OUTLET,
                recipientOutletId = "outlet_sudirman",
                createdAt = Timestamp(300, 0)
            ),
            AppNotification(
                id = "n_outlet_mansyur",
                title = "Distribusi Mansyur",
                type = NotificationType.DISTRIBUTION_ARRIVED,
                recipientRole = Role.OUTLET,
                recipientOutletId = "outlet_mansyur",
                createdAt = Timestamp(400, 0)
            ),
            AppNotification(
                id = "n_staff_reassigned",
                title = "Perubahan penugasan outlet",
                type = NotificationType.STAFF_OUTLET_CHANGED,
                recipientRole = Role.OUTLET,
                recipientUserId = "staff_budi",
                recipientOutletId = "outlet_sudirman",
                createdAt = Timestamp(500, 0)
            ),
            AppNotification(
                id = "n_other_staff",
                title = "Staff lain pindah",
                type = NotificationType.STAFF_OUTLET_CHANGED,
                recipientRole = Role.OUTLET,
                recipientUserId = "staff_andi",
                recipientOutletId = "outlet_sudirman",
                createdAt = Timestamp(600, 0)
            )
        )

        val ownerList = filterNotificationsForContext(notifications, Role.OWNER, null)
        assertEquals(listOf("n_owner"), ownerList.map { it.id })

        val devList = filterNotificationsForContext(notifications, Role.DEV, null)
        assertEquals(listOf("n_owner"), devList.map { it.id })

        val warehouseList = filterNotificationsForContext(notifications, Role.WAREHOUSE, null)
        assertEquals(listOf("n_wh"), warehouseList.map { it.id })

        val outletList = filterNotificationsForContext(notifications, Role.OUTLET, staffSudirman)
        assertEquals(listOf("n_staff_reassigned", "n_outlet_sudirman"), outletList.map { it.id })
    }

    @Test
    fun selectVisibleToasts_capsAtThreeAndRefillsAfterDismiss() {
        val unread = (1..5).map { idx ->
            NotificationItemUi(
                id = "n$idx",
                title = "Notif $idx",
                description = "Desc $idx",
                timeLabel = "10.00",
                type = NotificationType.DISTRIBUTION_ARRIVED,
                isRead = false
            )
        }
        val shownIds = mutableSetOf<String>()

        val firstBatch = selectVisibleToasts(unread, shownIds, emptyList(), maxToasts = 3)
        assertEquals(listOf("n1", "n2", "n3"), firstBatch.map { it.id })
        shownIds.addAll(firstBatch.map { it.id })

        // Dismiss n2 -> n4 enters the freed slot, still capped at 3
        val remainingAfterDismiss = firstBatch.filterNot { it.id == "n2" }
        val secondBatch = selectVisibleToasts(unread, shownIds, remainingAfterDismiss, maxToasts = 3)
        assertEquals(listOf("n1", "n3", "n4"), secondBatch.map { it.id })
        shownIds.addAll(secondBatch.map { it.id })

        // Marking n1 read removes it from active toasts
        val unreadAfterRead = unread.filterNot { it.id == "n1" }
        val thirdBatch = selectVisibleToasts(unreadAfterRead, shownIds, secondBatch, maxToasts = 3)
        assertEquals(listOf("n3", "n4", "n5"), thirdBatch.map { it.id })
        assertTrue(thirdBatch.size <= MAX_VISIBLE_NOTIFICATION_TOASTS)
    }
}
