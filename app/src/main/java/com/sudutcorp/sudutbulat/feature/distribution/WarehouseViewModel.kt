package com.sudutcorp.sudutbulat.feature.distribution

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.DeliveryMethod
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.MaterialDistributionItem
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.RoutinePresetItem
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class WarehouseViewModel(
    private val outletRepository: OutletRepository,
    private val materialRepository: MaterialRepository,
    private val distributionRepository: MaterialDistributionRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository? = null,
    private val computeDispatcher: CoroutineContext = EmptyCoroutineContext
) : ViewModel() {

    private val _state = MutableStateFlow(WarehouseUiState())
    val state: StateFlow<WarehouseUiState> = _state.asStateFlow()

    private val _effects = Channel<WarehouseUiEffect>(Channel.BUFFERED)
    val effects: Flow<WarehouseUiEffect> = _effects.receiveAsFlow().shareIn(viewModelScope, SharingStarted.Eagerly)

    private val reconcilingDraftIds = ConcurrentHashMap.newKeySet<String>()

    init {
        observeStreams()
    }

    private fun reportError(source: String, error: Throwable) {
        Log.e("WarehouseViewModel", "Backend error ($source)", error)
        val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        val message = "Gagal $source: $detail"
        _state.update { it.copy(backendError = message, isActionLoading = false) }
        viewModelScope.launch { _effects.send(WarehouseUiEffect.ShowSnackbar(message)) }
    }

    private fun recompute(raw: WarehouseUiState): WarehouseUiState =
        recomputeWarehouseState(raw, authRepository.getCurrentUserEmail())

    private fun observeStreams() {
        viewModelScope.launch(computeDispatcher) {
            outletRepository.getOutletsFlow(onlyActive = false)
                .catch { e -> reportError("memuat outlets", e) }
                .collect { list -> _state.update { recompute(it.copy(outlets = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            materialRepository.getMaterialsFlow()
                .catch { e -> reportError("memuat materials", e) }
                .collect { list -> _state.update { recompute(it.copy(materials = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            userRepository.getAllUsersFlow()
                .catch { e -> reportError("memuat users", e) }
                .collect { list -> _state.update { recompute(it.copy(users = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            distributionRepository.getDistributionsFlow(outletId = null)
                .catch { e -> reportError("memuat distribusi", e) }
                .collect { list ->
                    _state.update { recompute(it.copy(distributions = list)) }
                    reconcileExpiredDrafts(list)
                }
        }
    }

    private fun startOfTodaySeconds(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis / 1000L

    private fun reconcileExpiredDrafts(distributions: List<MaterialDistribution>) {
        val actions = partitionExpiredDraftDistributions(distributions, startOfTodaySeconds())
        actions.routineToDelete.forEach { dist ->
            if (dist.id.isBlank() || !reconcilingDraftIds.add(dist.id)) return@forEach
            viewModelScope.launch {
                distributionRepository.deleteDistribution(dist.id)
                    .onFailure { e ->
                        reconcilingDraftIds.remove(dist.id)
                        Log.e("WarehouseViewModel", "Gagal menghapus draft rutin kadaluarsa (${dist.id})", e)
                    }
            }
        }
        actions.additionalToReject.forEach { dist ->
            if (dist.id.isBlank() || !reconcilingDraftIds.add(dist.id)) return@forEach
            viewModelScope.launch {
                distributionRepository.updateDistributionStatus(
                    id = dist.id,
                    status = DistributionStatus.CANCELLED,
                    confirmedBy = "system",
                    confirmationNote = "Ditolak otomatis karena melewati batas tanggal permintaan",
                    confirmedAt = Timestamp.now()
                ).onFailure { e ->
                    reconcilingDraftIds.remove(dist.id)
                    Log.e("WarehouseViewModel", "Gagal auto-reject permintaan kadaluarsa (${dist.id})", e)
                }
            }
        }
    }

    private fun presetMapFor(state: WarehouseUiState, outletId: String): Map<String, String> {
        val outlet = state.outlets.firstOrNull { it.id == outletId }
        val activeMatIds = state.activeMaterials.map { it.id }.toSet()
        return presetQuantitiesForOutlet(outlet, activeMatIds)
    }

    private fun updateTabFilter(
        tab: WarehouseDistributionTab,
        transform: (DistributionTabFilterState) -> DistributionTabFilterState
    ) {
        _state.update { current ->
            when (tab) {
                WarehouseDistributionTab.ROUTINE -> current.copy(routineFilter = transform(current.routineFilter))
                WarehouseDistributionTab.ADDITIONAL -> current.copy(additionalFilter = transform(current.additionalFilter))
                WarehouseDistributionTab.HISTORY -> current.copy(historyFilter = transform(current.historyFilter))
            }
        }
    }

    fun onEvent(event: WarehouseUiEvent) {
        when (event) {
            is WarehouseUiEvent.SelectDistributionTab -> _state.update {
                it.copy(selectedTab = event.tab)
            }
            is WarehouseUiEvent.SelectAdditionalSubTab -> updateTabFilter(WarehouseDistributionTab.ADDITIONAL) {
                it.copy(
                    additionalSubTab = event.subTab,
                    statusFilter = DistributionStatusFilter.ALL
                )
            }
            is WarehouseUiEvent.UpdateSearchQuery -> updateTabFilter(event.tab) {
                it.copy(searchQuery = event.query)
            }
            is WarehouseUiEvent.SelectStatusFilter -> updateTabFilter(event.tab) {
                it.copy(statusFilter = event.statusFilter)
            }
            is WarehouseUiEvent.SelectOutletFilter -> updateTabFilter(event.tab) {
                it.copy(selectedOutletId = event.outletId)
            }
            is WarehouseUiEvent.UpdateSort -> updateTabFilter(event.tab) {
                it.copy(sortField = event.field, sortDirection = event.direction)
            }
            is WarehouseUiEvent.SelectHistoryDate -> updateTabFilter(WarehouseDistributionTab.HISTORY) {
                it.copy(selectedDateMillis = event.dateMillis)
            }
            is WarehouseUiEvent.ResetTabFilters -> updateTabFilter(event.tab) {
                DistributionTabFilterState(
                    sortField = it.sortField,
                    sortDirection = it.sortDirection,
                    additionalSubTab = it.additionalSubTab
                )
            }

            is WarehouseUiEvent.InitCreateForm -> _state.update { current ->
                val outletId = event.preselectedOutletId?.takeIf { it.isNotBlank() }
                    ?: if (event.defaultType == DistributionType.ROUTINE) {
                        current.outletsPendingMorning.firstOrNull()?.id
                    } else {
                        null
                    }
                    ?: current.activeOutlets.firstOrNull()?.id.orEmpty()
                val initialQuantities = if (event.defaultType == DistributionType.ROUTINE) {
                    presetMapFor(current, outletId)
                } else {
                    emptyMap()
                }
                current.copy(
                    createForm = CreateDistributionFormState(
                        selectedOutletId = outletId,
                        distributionType = event.defaultType,
                        itemQuantities = initialQuantities
                    )
                )
            }
            is WarehouseUiEvent.SelectOutlet -> _state.update { current ->
                val nextQuantities = if (current.createForm.distributionType == DistributionType.ROUTINE) {
                    presetMapFor(current, event.outletId)
                } else {
                    current.createForm.itemQuantities
                }
                current.copy(
                    createForm = current.createForm.copy(
                        selectedOutletId = event.outletId,
                        itemQuantities = nextQuantities,
                        errorMessage = null
                    )
                )
            }
            WarehouseUiEvent.ApplyOutletPresetToForm -> _state.update { current ->
                current.copy(
                    createForm = current.createForm.copy(
                        itemQuantities = presetMapFor(current, current.createForm.selectedOutletId),
                        errorMessage = null
                    )
                )
            }
            is WarehouseUiEvent.SaveOutletRoutinePreset -> saveOutletRoutinePreset(event.outletId, event.items)
            is WarehouseUiEvent.UpdateItemQuantity -> _state.update { current ->
                val digits = event.qtyInput.filter(Char::isDigit)
                val updated = current.createForm.itemQuantities.toMutableMap()
                if (digits.isBlank()) updated.remove(event.materialId) else updated[event.materialId] = digits
                current.copy(createForm = current.createForm.copy(itemQuantities = updated, errorMessage = null))
            }
            is WarehouseUiEvent.SelectDeliveryMethod -> _state.update {
                it.copy(createForm = it.createForm.copy(deliveryMethod = event.method, errorMessage = null))
            }
            is WarehouseUiEvent.UpdateNote -> _state.update {
                it.copy(createForm = it.createForm.copy(note = event.note, errorMessage = null))
            }
            WarehouseUiEvent.SubmitCreateDistribution -> submitCreateDistribution()
            is WarehouseUiEvent.ApproveRequest -> approveRequest(event.distributionId, event.deliveryMethod)
            is WarehouseUiEvent.MarkDistributionArrived -> markDistributionArrived(event.distributionId)
            is WarehouseUiEvent.RejectRequest -> rejectRequest(event.distributionId, event.reason)
        }
    }

    private fun resolveCurrentUserId(): String {
        val email = authRepository.getCurrentUserEmail()
        val matched = _state.value.users.firstOrNull {
            !email.isNullOrBlank() && it.email.equals(email, ignoreCase = true)
        }
        return matched?.id ?: authRepository.getCurrentUserUid() ?: "gudang"
    }

    private fun submitCreateDistribution() {
        val form = _state.value.createForm
        val items = form.itemQuantities.mapNotNull { (matId, qtyStr) ->
            val qty = qtyStr.toIntOrNull() ?: 0
            if (qty > 0) MaterialDistributionItem(materialId = matId, quantitySent = qty) else null
        }

        val error = when {
            form.selectedOutletId.isBlank() -> "Pilih outlet tujuan distribusi."
            items.isEmpty() -> "Masukkan jumlah minimal 1 bahan mentah (> 0)."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(createForm = form.copy(errorMessage = error)) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(createForm = form.copy(isSaving = true, errorMessage = null)) }
            val now = Timestamp.now()
            val defaultNote = if (form.distributionType == DistributionType.ROUTINE) {
                "Distribusi rutin dari gudang"
            } else {
                "Distribusi tambahan stok dari gudang"
            }
            val distribution = MaterialDistribution(
                outletId = form.selectedOutletId,
                createdBy = resolveCurrentUserId(),
                status = DistributionStatus.SENT,
                type = form.distributionType,
                deliveryMethod = form.deliveryMethod,
                note = form.note.trim().ifBlank { defaultNote },
                createdAt = now,
                sentAt = now
            )

            distributionRepository.createDistribution(distribution, items)
                .onSuccess { savedId ->
                    val totalUnit = items.sumOf { it.quantitySent }
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Distribusi ${form.distributionType.label.lowercase()} dikirim",
                            description = "Gudang mengirim ${items.size} bahan ($totalUnit unit) via ${form.deliveryMethod.label}.",
                            type = NotificationType.DISTRIBUTION_SENT,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = form.selectedOutletId,
                            targetOutletId = form.selectedOutletId,
                            targetDistributionId = savedId
                        )
                    )
                    _state.update { it.copy(createForm = CreateDistributionFormState()) }
                    _effects.send(WarehouseUiEffect.ShowSnackbar("Distribusi ${form.distributionType.label.lowercase()} berhasil dikirim ke outlet."))
                    _effects.send(WarehouseUiEffect.DistributionSaved)
                }
                .onFailure { e ->
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    val msg = "Gagal menyimpan distribusi: $detail"
                    _state.update { it.copy(createForm = form.copy(isSaving = false, errorMessage = msg)) }
                    _effects.send(WarehouseUiEffect.ShowSnackbar(msg))
                }
        }
    }

    private fun saveOutletRoutinePreset(outletId: String, items: List<RoutinePresetItem>) {
        viewModelScope.launch {
            _state.update { it.copy(isActionLoading = true) }
            outletRepository.updateRoutinePreset(outletId, items)
                .onSuccess {
                    val outlet = _state.value.outlets.firstOrNull { it.id == outletId }
                    val outletName = outlet?.let {
                        if (it.name.startsWith("Outlet", ignoreCase = true)) it.name else "Outlet ${it.name}"
                    } ?: outletId
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Preset distribusi rutin diperbarui",
                            description = "Admin Gudang memperbarui preset rutin pagi untuk $outletName (${items.size} bahan).",
                            type = NotificationType.OUTLET_STATUS_CHANGED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = outletId,
                            targetOutletId = outletId
                        )
                    )
                    _state.update { it.copy(isActionLoading = false) }
                    _effects.send(WarehouseUiEffect.ShowSnackbar("Preset distribusi rutin berhasil disimpan."))
                    _effects.send(WarehouseUiEffect.RoutinePresetSaved)
                }
                .onFailure { e ->
                    reportError("menyimpan preset distribusi rutin", e)
                }
        }
    }

    private fun approveRequest(
        distributionId: String,
        deliveryMethod: DeliveryMethod = DeliveryMethod.WAREHOUSE_COURIER
    ) {
        val targetCard = _state.value.distributionCards.firstOrNull { it.id == distributionId }
        viewModelScope.launch {
            _state.update { it.copy(isActionLoading = true) }
            distributionRepository.updateDistributionStatus(
                id = distributionId,
                status = DistributionStatus.SENT,
                sentAt = Timestamp.now(),
                deliveryMethod = deliveryMethod
            ).onSuccess {
                if (targetCard != null) {
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Permintaan stok disetujui & dikirim",
                            description = "Gudang menyetujui permintaan (${targetCard.totalQuantity} unit) dan mengirim via ${deliveryMethod.label}.",
                            type = NotificationType.DISTRIBUTION_SENT,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = targetCard.outletId,
                            targetOutletId = targetCard.outletId,
                            targetDistributionId = distributionId
                        )
                    )
                }
                _state.update { it.copy(isActionLoading = false) }
                _effects.send(WarehouseUiEffect.ShowSnackbar("Permintaan stok disetujui & dikirim (${deliveryMethod.label})."))
            }.onFailure { e ->
                reportError("menyetujui permintaan stok", e)
            }
        }
    }

    private fun markDistributionArrived(distributionId: String) {
        val card = _state.value.distributionCards.firstOrNull { it.id == distributionId }
        if (card != null && card.status != DistributionStatus.SENT) return

        viewModelScope.launch {
            _state.update { it.copy(isActionLoading = true) }
            distributionRepository.updateDistributionStatus(
                id = distributionId,
                status = DistributionStatus.ARRIVED,
                arrivedAt = Timestamp.now()
            ).onSuccess {
                if (card != null) {
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Distribusi sudah sampai di outlet",
                            description = "Distribusi ${card.type.label.lowercase()} (${card.totalQuantity} unit via ${card.deliveryMethod.label}) sudah tiba. Segera cek & konfirmasi penerimaan.",
                            type = NotificationType.DISTRIBUTION_ARRIVED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = card.outletId,
                            targetOutletId = card.outletId,
                            targetDistributionId = distributionId
                        )
                    )
                }
                _state.update { it.copy(isActionLoading = false) }
                _effects.send(
                    WarehouseUiEffect.ShowSnackbar("Status diubah ke Tiba di Outlet. Notifikasi dikirim ke staf outlet.")
                )
            }.onFailure { e ->
                reportError("memperbarui status tiba di outlet", e)
            }
        }
    }

    private fun rejectRequest(distributionId: String, reason: String) {
        val card = _state.value.distributionCards.firstOrNull { it.id == distributionId }
        val cleanReason = reason.trim().ifBlank { "Ditolak oleh Admin Gudang" }
        viewModelScope.launch {
            _state.update { it.copy(isActionLoading = true) }
            distributionRepository.updateDistributionStatus(
                id = distributionId,
                status = DistributionStatus.CANCELLED,
                confirmedBy = resolveCurrentUserId(),
                confirmationNote = cleanReason,
                confirmedAt = Timestamp.now()
            ).onSuccess {
                if (card != null) {
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Permintaan distribusi ditolak Gudang",
                            description = "Permintaan stok tambahan (${card.totalQuantity} unit) ditolak. Alasan: $cleanReason",
                            type = NotificationType.DISTRIBUTION_REJECTED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = card.outletId,
                            targetOutletId = card.outletId,
                            targetDistributionId = distributionId
                        )
                    )
                }
                _state.update { it.copy(isActionLoading = false) }
                _effects.send(WarehouseUiEffect.ShowSnackbar("Permintaan stok dibatalkan."))
            }.onFailure { e ->
                reportError("membatalkan permintaan stok", e)
            }
        }
    }
}
