package com.sudutcorp.sudutbulat.feature.notification

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.local.AnomalyAlertState
import com.sudutcorp.sudutbulat.data.local.InMemoryNotificationToastStore
import com.sudutcorp.sudutbulat.data.local.InMemoryPushNotificationStore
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun evaluateCriticalPushes_onlyAllowsCriticalTypesAndRespects24HourWindow() {
        val now = 1_700_000_000L
        val notifications = listOf(
            AppNotification(
                id = "arrived_recent",
                title = "Kurir sampai",
                type = NotificationType.DISTRIBUTION_ARRIVED,
                recipientRole = Role.OUTLET,
                isRead = false,
                createdAt = Timestamp(now - 600, 0)
            ),
            AppNotification(
                id = "sent_non_critical",
                title = "Distribusi dikirim",
                type = NotificationType.DISTRIBUTION_SENT,
                recipientRole = Role.OUTLET,
                isRead = false,
                createdAt = Timestamp(now - 300, 0)
            ),
            AppNotification(
                id = "approved_non_critical",
                title = "Laporan disetujui",
                type = NotificationType.REPORT_APPROVED,
                recipientRole = Role.OUTLET,
                isRead = false,
                createdAt = Timestamp(now - 200, 0)
            ),
            AppNotification(
                id = "rejected_stale",
                title = "Laporan ditolak lama",
                type = NotificationType.REPORT_REJECTED,
                recipientRole = Role.OUTLET,
                isRead = false,
                createdAt = Timestamp(now - DIRECT_PUSH_MAX_AGE_SECONDS - 60, 0)
            ),
            AppNotification(
                id = "rejected_already_pushed",
                title = "Distribusi ditolak",
                type = NotificationType.DISTRIBUTION_REJECTED,
                recipientRole = Role.OUTLET,
                isRead = false,
                createdAt = Timestamp(now - 100, 0)
            )
        )

        val result = evaluateCriticalPushes(
            filteredNotifications = notifications,
            role = Role.OUTLET,
            alreadyPushedIds = setOf("rejected_already_pushed"),
            anomalyAlertState = AnomalyAlertState(),
            nowEpochSeconds = now
        )

        assertEquals(listOf("arrived_recent"), result.directPushes.map { it.id })
        assertNull(result.anomalySummary)
    }

    @Test
    fun evaluateCriticalPushes_ownerAnomalyThresholdTriggersAboveFiveDeduplicatesAndRearms() {
        val now = 1_700_000_000L
        fun makeAnomalies(count: Int) = (1..count).map { idx ->
            AppNotification(
                id = "anom_$idx",
                title = "Anomali $idx",
                type = NotificationType.REPORT_ANOMALY,
                recipientRole = Role.OWNER,
                isRead = false,
                createdAt = Timestamp(now - (100 - idx), 0)
            )
        }

        // 5 unread anomalies -> must NOT push
        val atFive = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(5),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = AnomalyAlertState(),
            nowEpochSeconds = now
        )
        assertTrue(atFive.directPushes.isEmpty())
        assertNull(atFive.anomalySummary)

        // 6 unread anomalies -> triggers 1 summary push
        val atSix = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(6),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = atFive.nextAnomalyAlertState,
            nowEpochSeconds = now
        )
        assertNotNull(atSix.anomalySummary)
        assertEquals(6, atSix.anomalySummary?.unreadCount)

        // Same 6 unread anomalies re-evaluated -> no duplicate push
        val repeatSix = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(6),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = atSix.nextAnomalyAlertState,
            nowEpochSeconds = now
        )
        assertNull(repeatSix.anomalySummary)

        // 7th unread anomaly arrives -> updates summary push
        val atSeven = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(7),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = repeatSix.nextAnomalyAlertState,
            nowEpochSeconds = now
        )
        assertNotNull(atSeven.anomalySummary)
        assertEquals(7, atSeven.anomalySummary?.unreadCount)

        // Owner reads anomalies down to 3 -> re-arms state
        val afterRead = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(3),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = atSeven.nextAnomalyAlertState,
            nowEpochSeconds = now
        )
        assertNull(afterRead.anomalySummary)
        assertEquals(0, afterRead.nextAnomalyAlertState.lastAlertedCount)

        // Rises back to 6 -> fires again
        val reTriggered = evaluateCriticalPushes(
            filteredNotifications = makeAnomalies(6),
            role = Role.OWNER,
            alreadyPushedIds = emptySet(),
            anomalyAlertState = afterRead.nextAnomalyAlertState,
            nowEpochSeconds = now
        )
        assertNotNull(reTriggered.anomalySummary)
        assertEquals(6, reTriggered.anomalySummary?.unreadCount)
    }

    @Test
    fun notificationViewModel_dispatchesCriticalPushOnceAndPersistsAcrossRestart() = runTest {
        val now = 1_700_000_000L
        val notificationsFlow = MutableStateFlow(
            listOf(
                AppNotification(
                    id = "req_1",
                    title = "Permintaan distribusi tambahan",
                    description = "Outlet Sudirman meminta stok",
                    type = NotificationType.DISTRIBUTION_REQUESTED,
                    recipientRole = Role.WAREHOUSE,
                    isRead = false,
                    createdAt = Timestamp(now - 60, 0)
                ),
                AppNotification(
                    id = "conf_1",
                    title = "Distribusi diterima",
                    description = "Diterima lengkap",
                    type = NotificationType.DISTRIBUTION_CONFIRMED,
                    recipientRole = Role.WAREHOUSE,
                    isRead = false,
                    createdAt = Timestamp(now - 30, 0)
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
        val persistentPushStore = InMemoryPushNotificationStore()
        val dispatched = mutableListOf<CriticalPushEvaluation>()

        val vm1 = NotificationViewModel(
            notificationRepository = fakeNotifRepo,
            userRepository = fakeUserRepo,
            authRepository = AuthRepository(),
            toastStore = InMemoryNotificationToastStore(),
            pushStore = persistentPushStore,
            onDispatchCriticalPush = { dispatched.add(it) },
            clockEpochSeconds = { now }
        )
        vm1.onEvent(NotificationUiEvent.SetActiveContext(Role.WAREHOUSE, "gudang@sudutbulat.id"))
        advanceUntilIdle()

        assertEquals(1, dispatched.size)
        assertEquals(listOf("req_1"), dispatched.first().directPushes.map { it.id })

        // Restart ViewModel with same pushStore -> must not re-push req_1
        val vm2 = NotificationViewModel(
            notificationRepository = fakeNotifRepo,
            userRepository = fakeUserRepo,
            authRepository = AuthRepository(),
            toastStore = InMemoryNotificationToastStore(),
            pushStore = persistentPushStore,
            onDispatchCriticalPush = { dispatched.add(it) },
            clockEpochSeconds = { now }
        )
        vm2.onEvent(NotificationUiEvent.SetActiveContext(Role.WAREHOUSE, "gudang@sudutbulat.id"))
        advanceUntilIdle()

        assertEquals(1, dispatched.size)
    }
}
