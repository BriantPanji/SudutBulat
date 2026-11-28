package com.sudutcorp.sudutbulat.feature.notification

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.local.InMemoryNotificationToastStore
import com.sudutcorp.sudutbulat.data.local.NotificationToastStore
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val MAX_VISIBLE_NOTIFICATION_TOASTS = 3

data class NotificationItemUi(
    val id: String,
    val title: String,
    val description: String,
    val timeLabel: String,
    val type: NotificationType,
    val isRead: Boolean,
    val targetOutletId: String? = null,
    val targetReportId: String? = null,
    val targetDistributionId: String? = null,
    val createdAtSeconds: Long = 0L
)

data class NotificationUiState(
    val activeRole: Role = Role.OWNER,
    val activeUserEmail: String? = null,
    val rawNotifications: List<AppNotification> = emptyList(),
    val rawUsers: List<User> = emptyList(),
    val notifications: List<NotificationItemUi> = emptyList(),
    val unreadCount: Int = 0,
    val activeToasts: List<NotificationItemUi> = emptyList(),
    val isLoading: Boolean = true,
    val isUpdatingRead: Boolean = false
)

sealed interface NotificationUiEvent {
    data class SetActiveContext(val role: Role, val userEmail: String?) : NotificationUiEvent
    data class MarkAsRead(val notificationId: String) : NotificationUiEvent
    data object MarkAllAsRead : NotificationUiEvent
    data class DismissToast(val notificationId: String) : NotificationUiEvent
}

internal fun buildToastScopeKey(userEmail: String?, role: Role): String {
    val effectiveRole = if (role == Role.DEV) Role.OWNER else role
    val normalizedEmail = userEmail?.trim()?.lowercase(Locale.ROOT)?.ifBlank { null } ?: "anon"
    return "${normalizedEmail}_${effectiveRole.firestoreValue}"
}

internal fun filterNotificationsForContext(
    notifications: List<AppNotification>,
    role: Role,
    currentUser: User?
): List<AppNotification> {
    val effectiveRole = if (role == Role.DEV) Role.OWNER else role
    return notifications
        .filter { notif ->
            if (notif.recipientRole != effectiveRole) return@filter false
            when (effectiveRole) {
                Role.OWNER, Role.DEV -> true
                Role.WAREHOUSE -> {
                    notif.recipientUserId.isNullOrBlank() ||
                        currentUser == null ||
                        notif.recipientUserId == currentUser.id
                }
                Role.OUTLET -> {
                    val userIdMatches = when {
                        !notif.recipientUserId.isNullOrBlank() ->
                            currentUser != null && notif.recipientUserId == currentUser.id
                        else -> true
                    }
                    val outletMatches = when {
                        !notif.recipientUserId.isNullOrBlank() -> true
                        notif.recipientOutletId.isNullOrBlank() -> true
                        currentUser?.outletId.isNullOrBlank() -> true
                        else -> notif.recipientOutletId == currentUser.outletId
                    }
                    userIdMatches && outletMatches
                }
            }
        }
        .sortedByDescending { it.createdAt.seconds }
}

internal fun selectVisibleToasts(
    unreadNotifications: List<NotificationItemUi>,
    shownOrDismissedIds: Set<String>,
    currentToasts: List<NotificationItemUi>,
    maxToasts: Int = MAX_VISIBLE_NOTIFICATION_TOASTS
): List<NotificationItemUi> {
    val unreadById = unreadNotifications.associateBy { it.id }
    val kept = currentToasts.mapNotNull { unreadById[it.id] }
    val keptIds = kept.map { it.id }.toSet()
    val slotsLeft = (maxToasts - kept.size).coerceAtLeast(0)
    if (slotsLeft == 0) return kept.take(maxToasts)

    val incoming = unreadNotifications
        .filter { it.id !in shownOrDismissedIds && it.id !in keptIds }
        .take(slotsLeft)
    return (kept + incoming).take(maxToasts)
}

class NotificationViewModel(
    private val notificationRepository: NotificationRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val toastStore: NotificationToastStore = InMemoryNotificationToastStore()
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationUiState())
    val state: StateFlow<NotificationUiState> = _state.asStateFlow()

    // In-memory cache merged with DataStore so rapid emissions never duplicate a toast while disk write is in flight.
    private val sessionShownIdsByScope = mutableMapOf<String, MutableSet<String>>()
    private var persistedShownToastIds: Set<String> = emptySet()
    private var hasLoadedPersistedToastIds: Boolean = false
    private var activeToastScopeKey: String? = null
    private var toastStoreJob: Job? = null

    private val timeFormatter = SimpleDateFormat("dd MMM, HH.mm", Locale.forLanguageTag("id-ID"))

    init {
        val initialEmail = authRepository.getCurrentUserEmail()
        _state.update { it.copy(activeUserEmail = initialEmail) }
        restartToastStoreObserver(buildToastScopeKey(initialEmail, Role.OWNER))
        observeStreams()
    }

    private fun restartToastStoreObserver(scopeKey: String) {
        if (activeToastScopeKey == scopeKey && toastStoreJob?.isActive == true) return
        activeToastScopeKey = scopeKey
        hasLoadedPersistedToastIds = false
        persistedShownToastIds = emptySet()
        toastStoreJob?.cancel()
        toastStoreJob = viewModelScope.launch {
            toastStore.observeShownToastIds(scopeKey)
                .catch { e ->
                    Log.e("NotificationViewModel", "Gagal memuat riwayat toast lokal", e)
                    hasLoadedPersistedToastIds = true
                    _state.update { recompute(it) }
                }
                .collect { storedIds ->
                    persistedShownToastIds = storedIds
                    hasLoadedPersistedToastIds = true
                    _state.update { recompute(it) }
                }
        }
    }

    private fun persistShownToastIds(scopeKey: String, ids: Set<String>) {
        if (ids.isEmpty()) return
        val sessionSet = sessionShownIdsByScope.getOrPut(scopeKey) { mutableSetOf() }
        val toPersist = ids.filter { it.isNotBlank() && it !in persistedShownToastIds }.toSet()
        sessionSet.addAll(ids)
        if (toPersist.isEmpty()) return
        persistedShownToastIds = persistedShownToastIds + toPersist
        viewModelScope.launch {
            runCatching { toastStore.markToastsShown(scopeKey, toPersist) }
                .onFailure { e -> Log.e("NotificationViewModel", "Gagal menyimpan riwayat toast lokal", e) }
        }
    }

    private fun currentScopeKey(state: NotificationUiState = _state.value): String {
        val email = state.activeUserEmail?.takeIf { it.isNotBlank() } ?: authRepository.getCurrentUserEmail()
        return buildToastScopeKey(email, state.activeRole)
    }

    private fun observeStreams() {
        viewModelScope.launch {
            notificationRepository.getNotificationsFlow()
                .catch { e ->
                    Log.e("NotificationViewModel", "Gagal memuat notifikasi", e)
                    _state.update { it.copy(isLoading = false) }
                }
                .collect { list ->
                    _state.update { current ->
                        recompute(current.copy(rawNotifications = list, isLoading = false))
                    }
                }
        }
        viewModelScope.launch {
            userRepository.getAllUsersFlow()
                .catch { e -> Log.e("NotificationViewModel", "Gagal memuat users", e) }
                .collect { users ->
                    _state.update { current ->
                        recompute(current.copy(rawUsers = users))
                    }
                }
        }
    }

    fun onEvent(event: NotificationUiEvent) {
        when (event) {
            is NotificationUiEvent.SetActiveContext -> {
                val effectiveRole = if (event.role == Role.DEV) Role.OWNER else event.role
                val resolvedEmail = event.userEmail?.takeIf { it.isNotBlank() } ?: authRepository.getCurrentUserEmail()
                val nextScope = buildToastScopeKey(resolvedEmail, effectiveRole)
                val current = _state.value
                val emailChanged = current.activeUserEmail != resolvedEmail
                val roleChanged = current.activeRole != effectiveRole
                if (!emailChanged && !roleChanged && activeToastScopeKey == nextScope) return

                _state.update {
                    recompute(
                        it.copy(
                            activeRole = effectiveRole,
                            activeUserEmail = resolvedEmail,
                            activeToasts = emptyList()
                        )
                    )
                }
                restartToastStoreObserver(nextScope)
            }
            is NotificationUiEvent.MarkAsRead -> markAsRead(event.notificationId)
            NotificationUiEvent.MarkAllAsRead -> markAllAsRead()
            is NotificationUiEvent.DismissToast -> dismissToast(event.notificationId)
        }
    }

    private fun dismissToast(notificationId: String) {
        val scopeKey = currentScopeKey()
        val newlyShownIds = mutableSetOf(notificationId)
        _state.update { current ->
            val sessionSet = sessionShownIdsByScope.getOrPut(scopeKey) { mutableSetOf() }
            sessionSet.add(notificationId)
            val knownShown = persistedShownToastIds + sessionSet
            val remaining = current.activeToasts.filterNot { it.id == notificationId }
            val unread = current.notifications.filter { !it.isRead }
            val nextToasts = if (hasLoadedPersistedToastIds) {
                selectVisibleToasts(
                    unreadNotifications = unread,
                    shownOrDismissedIds = knownShown,
                    currentToasts = remaining
                )
            } else {
                emptyList()
            }
            nextToasts.forEach {
                sessionSet.add(it.id)
                newlyShownIds.add(it.id)
            }
            current.copy(activeToasts = nextToasts)
        }
        persistShownToastIds(scopeKey, newlyShownIds)
    }

    private fun markAsRead(notificationId: String) {
        if (notificationId.isBlank()) return
        val scopeKey = currentScopeKey()
        val target = _state.value.notifications.firstOrNull { it.id == notificationId }
        persistShownToastIds(scopeKey, setOf(notificationId))
        _state.update { current ->
            val updatedRaw = current.rawNotifications.map {
                if (it.id == notificationId) it.copy(isRead = true) else it
            }
            recompute(
                current.copy(
                    rawNotifications = updatedRaw,
                    activeToasts = current.activeToasts.filterNot { it.id == notificationId }
                )
            )
        }
        if (target?.isRead == true) return
        viewModelScope.launch {
            notificationRepository.markAsRead(notificationId)
                .onFailure { e -> Log.e("NotificationViewModel", "Gagal menandai dibaca ($notificationId)", e) }
        }
    }

    private fun markAllAsRead() {
        val unreadIds = _state.value.notifications.filter { !it.isRead }.map { it.id }
        if (unreadIds.isEmpty()) return

        val scopeKey = currentScopeKey()
        val unreadSet = unreadIds.toSet()
        persistShownToastIds(scopeKey, unreadSet)
        _state.update { current ->
            val updatedRaw = current.rawNotifications.map {
                if (it.id in unreadSet) it.copy(isRead = true) else it
            }
            recompute(
                current.copy(
                    rawNotifications = updatedRaw,
                    activeToasts = emptyList(),
                    isUpdatingRead = true
                )
            )
        }

        viewModelScope.launch {
            notificationRepository.markAllAsRead(unreadIds)
                .onFailure { e -> Log.e("NotificationViewModel", "Gagal menandai semua dibaca", e) }
            _state.update { it.copy(isUpdatingRead = false) }
        }
    }

    private fun recompute(raw: NotificationUiState): NotificationUiState {
        val email = raw.activeUserEmail?.takeIf { it.isNotBlank() } ?: authRepository.getCurrentUserEmail()
        val matchedUser = raw.rawUsers.firstOrNull {
            !email.isNullOrBlank() && it.email.equals(email, ignoreCase = true)
        }
        val filtered = filterNotificationsForContext(
            notifications = raw.rawNotifications,
            role = raw.activeRole,
            currentUser = matchedUser
        )
        val uiItems = filtered.map { notif ->
            NotificationItemUi(
                id = notif.id,
                title = notif.title,
                description = notif.description,
                timeLabel = timeFormatter.format(Date(notif.createdAt.toDate().time)),
                type = notif.type,
                isRead = notif.isRead,
                targetOutletId = notif.targetOutletId,
                targetReportId = notif.targetReportId,
                targetDistributionId = notif.targetDistributionId,
                createdAtSeconds = notif.createdAt.seconds
            )
        }
        val unreadItems = uiItems.filter { !it.isRead }
        val scopeKey = buildToastScopeKey(email, raw.activeRole)
        val nextToasts = if (hasLoadedPersistedToastIds && activeToastScopeKey == scopeKey) {
            val sessionSet = sessionShownIdsByScope.getOrPut(scopeKey) { mutableSetOf() }
            val knownShown = persistedShownToastIds + sessionSet
            val selected = selectVisibleToasts(
                unreadNotifications = unreadItems,
                shownOrDismissedIds = knownShown,
                currentToasts = raw.activeToasts
            )
            val newIds = selected.map { it.id }.toSet()
            if (newIds.isNotEmpty()) {
                persistShownToastIds(scopeKey, newIds)
            }
            selected
        } else {
            emptyList()
        }

        return raw.copy(
            notifications = uiItems,
            unreadCount = unreadItems.size,
            activeToasts = nextToasts
        )
    }
}
