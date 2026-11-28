package com.sudutcorp.sudutbulat.feature.notification

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.local.InMemoryNotificationToastStore
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.remote.UserRemoteDataSource
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationLogicTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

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

    @Test
    fun notificationViewModel_persistsShownToastsAcrossRestartEvenWhenUnread() = runTest {
        val notificationsFlow = MutableStateFlow(
            listOf(
                AppNotification(
                    id = "notif_1",
                    title = "Laporan perlu ditinjau",
                    description = "Anomali pengeluaran",
                    type = NotificationType.REPORT_ANOMALY,
                    recipientRole = Role.OWNER,
                    isRead = false,
                    createdAt = Timestamp(200, 0)
                ),
                AppNotification(
                    id = "notif_2",
                    title = "Outlet Sudirman buka",
                    description = "Status berubah",
                    type = NotificationType.OUTLET_STATUS_CHANGED,
                    recipientRole = Role.OWNER,
                    isRead = false,
                    createdAt = Timestamp(100, 0)
                )
            )
        )
        val usersFlow = MutableStateFlow<List<User>>(emptyList())
        val fakeNotifRepo = object : NotificationRepository() {
            override fun getNotificationsFlow(): Flow<List<AppNotification>> = notificationsFlow
            override suspend fun markAsRead(notificationId: String): Result<Unit> = Result.success(Unit)
            override suspend fun markAllAsRead(notificationIds: List<String>): Result<Unit> = Result.success(Unit)
        }
        val fakeUserRepo = UserRepository(
            object : UserRemoteDataSource(firestore = null) {
                override fun getAllUsersFlow(): Flow<List<User>> = usersFlow
            }
        )
        val fakeAuthRepo = AuthRepository()
        val persistentLocalStore = InMemoryNotificationToastStore()

        // First app session: both unread notifications appear as toasts and get saved locally
        val vm1 = NotificationViewModel(
            notificationRepository = fakeNotifRepo,
            userRepository = fakeUserRepo,
            authRepository = fakeAuthRepo,
            toastStore = persistentLocalStore
        )
        vm1.onEvent(NotificationUiEvent.SetActiveContext(Role.OWNER, "sdb.owner@gmail.com"))
        advanceUntilIdle()

        assertEquals(2, vm1.state.value.unreadCount)
        assertEquals(listOf("notif_1", "notif_2"), vm1.state.value.activeToasts.map { it.id })

        // Simulate app restart (new ViewModel instance, same local store, notifications still unread in Firestore)
        val vm2 = NotificationViewModel(
            notificationRepository = fakeNotifRepo,
            userRepository = fakeUserRepo,
            authRepository = fakeAuthRepo,
            toastStore = persistentLocalStore
        )
        vm2.onEvent(NotificationUiEvent.SetActiveContext(Role.OWNER, "sdb.owner@gmail.com"))
        advanceUntilIdle()

        assertEquals(2, vm2.state.value.unreadCount)
        assertTrue(vm2.state.value.activeToasts.isEmpty())

        // A brand new unread notification arrives -> only the new one is toasted
        notificationsFlow.value = notificationsFlow.value + AppNotification(
            id = "notif_3",
            title = "Revisi laporan dikirim",
            description = "Staf mengirim ulang",
            type = NotificationType.REPORT_REVISION_SUBMITTED,
            recipientRole = Role.OWNER,
            isRead = false,
            createdAt = Timestamp(300, 0)
        )
        advanceUntilIdle()

        assertEquals(3, vm2.state.value.unreadCount)
        assertEquals(listOf("notif_3"), vm2.state.value.activeToasts.map { it.id })
    }
}
