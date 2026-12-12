package com.sudutcorp.sudutbulat.feature.outlet

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.remote.MAX_REPORT_CREATE_DAYS_BACK
import com.sudutcorp.sudutbulat.data.remote.calendarDaysBetween
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.ProductRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import com.sudutcorp.sudutbulat.feature.distribution.partitionExpiredDraftDistributions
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

class OutletViewModel(
    private val outletRepository: OutletRepository,
    private val userRepository: UserRepository,
    private val materialRepository: MaterialRepository,
    private val productRepository: ProductRepository,
    private val distributionRepository: MaterialDistributionRepository,
    private val dailyReportRepository: DailyReportRepository,
    private val authRepository: AuthRepository,
    mediaUploader: CloudinaryMediaUploader = CloudinaryMediaUploader(),
    notificationRepository: NotificationRepository? = null,
    private val computeDispatcher: CoroutineContext = EmptyCoroutineContext
) : ViewModel() {

    private val _state = MutableStateFlow(OutletUiState())
    val state: StateFlow<OutletUiState> = _state.asStateFlow()

    private val _effects = Channel<OutletUiEffect>(Channel.BUFFERED)
    val effects: Flow<OutletUiEffect> = _effects.receiveAsFlow().shareIn(viewModelScope, SharingStarted.Eagerly)

    private val reconcilingDraftIds = ConcurrentHashMap.newKeySet<String>()

    private val actions = OutletActionsHandler(
        outletRepository = outletRepository,
        distributionRepository = distributionRepository,
        dailyReportRepository = dailyReportRepository,
        authRepository = authRepository,
        mediaUploader = mediaUploader,
        notificationRepository = notificationRepository,
        state = _state,
        effects = _effects,
        onReportError = ::reportError
    )

    init {
        observeStreams()
    }

    private fun reportError(source: String, error: Throwable) {
        Log.e("OutletViewModel", "Backend error ($source)", error)
        val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        val message = "Gagal $source: $detail"
        _state.update { it.copy(backendError = message, isActionLoading = false) }
        viewModelScope.launch { _effects.send(OutletUiEffect.ShowSnackbar(message)) }
    }

    private fun recompute(raw: OutletUiState): OutletUiState =
        recomputeOutletState(raw, authRepository.getCurrentUserEmail())

    private fun observeStreams() {
        viewModelScope.launch(computeDispatcher) {
            outletRepository.getOutletsFlow(onlyActive = false)
                .catch { e -> reportError("memuat outlets", e) }
                .collect { list -> _state.update { recompute(it.copy(rawOutlets = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            userRepository.getAllUsersFlow()
                .catch { e -> reportError("memuat users", e) }
                .collect { list -> _state.update { recompute(it.copy(rawUsers = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            materialRepository.getMaterialsFlow()
                .catch { e -> reportError("memuat materials", e) }
                .collect { list -> _state.update { recompute(it.copy(rawMaterials = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            productRepository.getProductsFlow(onlyActive = false)
                .catch { e -> reportError("memuat products", e) }
                .collect { list -> _state.update { recompute(it.copy(rawProducts = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            distributionRepository.getDistributionsFlow(outletId = null)
                .catch { e -> reportError("memuat distribusi", e) }
                .collect { list ->
                    _state.update { recompute(it.copy(rawDistributions = list)) }
                    reconcileExpiredDrafts(list)
                }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getDailyReportsFlow(outletId = null)
                .catch { e -> reportError("memuat laporan harian", e) }
                .collect { list -> _state.update { recompute(it.copy(rawReports = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllReportProductsFlow()
                .catch { e -> reportError("memuat rincian produk laporan", e) }
                .collect { list -> _state.update { recompute(it.copy(rawReportProducts = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllExpensesFlow()
                .catch { e -> reportError("memuat pengeluaran laporan", e) }
                .collect { list -> _state.update { recompute(it.copy(rawReportExpenses = list)) } }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllDamagedMaterialsFlow()
                .catch { e -> reportError("memuat bahan rusak laporan", e) }
                .collect { list -> _state.update { recompute(it.copy(rawReportDamaged = list)) } }
        }
    }

    private fun reconcileExpiredDrafts(distributions: List<MaterialDistribution>) {
        val startOfTodaySec = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis / 1000L

        val actions = partitionExpiredDraftDistributions(distributions, startOfTodaySec)
        actions.routineToDelete.forEach { dist ->
            if (dist.id.isBlank() || !reconcilingDraftIds.add(dist.id)) return@forEach
            viewModelScope.launch {
                distributionRepository.deleteDistribution(dist.id)
                    .onFailure { e ->
                        reconcilingDraftIds.remove(dist.id)
                        Log.e("OutletViewModel", "Gagal menghapus draft rutin kadaluarsa (${dist.id})", e)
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
                    Log.e("OutletViewModel", "Gagal auto-reject permintaan kadaluarsa (${dist.id})", e)
                }
            }
        }
    }

    fun onEvent(event: OutletUiEvent) {
        when (event) {
            OutletUiEvent.ToggleAssignedOutletOpen -> viewModelScope.launch { actions.toggleAssignedOutletOpen() }
            is OutletUiEvent.UpdateAssignedOutletPhoto -> viewModelScope.launch {
                actions.updateAssignedOutletPhoto(event.jpegBytes)
            }
            OutletUiEvent.RemoveAssignedOutletPhoto -> viewModelScope.launch {
                actions.removeAssignedOutletPhoto()
            }
            is OutletUiEvent.ConfirmDistribution -> viewModelScope.launch {
                actions.confirmDistribution(
                    event.distributionId,
                    event.receivedByItemId,
                    event.note,
                    event.receiptPhotoBytes
                )
            }
            is OutletUiEvent.SelectStockFilter -> _state.update {
                it.copy(selectedStockFilter = event.filter)
            }
            is OutletUiEvent.OpenConfirmDistribution -> _state.update {
                it.copy(
                    pendingConfirmDistributionId = event.distributionId,
                    selectedStockFilter = if (event.distributionId != null) OutletStockFilter.NEED_CONFIRM else it.selectedStockFilter
                )
            }
            is OutletUiEvent.SetStockRequestSheetVisible -> _state.update {
                it.copy(
                    showStockRequestSheet = event.visible,
                    requestForm = if (event.visible) StockRequestFormState() else it.requestForm
                )
            }
            OutletUiEvent.ResetStockRequestForm -> _state.update {
                it.copy(requestForm = StockRequestFormState())
            }
            is OutletUiEvent.UpdateRequestQty -> _state.update { current ->
                val digits = event.qtyInput.filter(Char::isDigit)
                val updated = current.requestForm.itemQuantities.toMutableMap()
                if (digits.isBlank()) updated.remove(event.materialId) else updated[event.materialId] = digits
                current.copy(requestForm = current.requestForm.copy(itemQuantities = updated, errorMessage = null))
            }
            is OutletUiEvent.UpdateRequestNote -> _state.update {
                it.copy(requestForm = it.requestForm.copy(note = event.note, errorMessage = null))
            }
            OutletUiEvent.SubmitStockRequest -> viewModelScope.launch { actions.submitStockRequest() }
            is OutletUiEvent.CancelStockRequest -> viewModelScope.launch { actions.cancelStockRequest(event.distributionId) }

            is OutletUiEvent.SelectReportTab -> _state.update {
                it.copy(reportTabMode = event.tab)
            }
            is OutletUiEvent.SelectReportSummaryPeriod -> _state.update {
                recompute(it.copy(selectedReportPeriod = event.period))
            }
            is OutletUiEvent.SelectReportSummaryCustomRange -> _state.update { current ->
                val next = if (event.startMillis != null) {
                    current.copy(
                        selectedReportPeriod = "Custom",
                        customReportStartMillis = event.startMillis,
                        customReportEndMillis = event.endMillis ?: event.startMillis
                    )
                } else {
                    current.copy(
                        selectedReportPeriod = if (current.selectedReportPeriod.equals("Custom", ignoreCase = true)) {
                            "7 Hari"
                        } else {
                            current.selectedReportPeriod
                        },
                        customReportStartMillis = null,
                        customReportEndMillis = null
                    )
                }
                recompute(next)
            }
            is OutletUiEvent.OpenCreateDailyReport -> openCreateDailyReport(event.preferredDate)
            is OutletUiEvent.SelectCreateReportDate -> selectCreateReportDate(event.date)
            OutletUiEvent.CloseDailyReportForm -> _state.update {
                it.copy(reportForm = DailyReportFormState())
            }
            is OutletUiEvent.UpdateProductQty -> _state.update { current ->
                val digits = event.qtyInput.filter(Char::isDigit)
                val updated = current.reportForm.productQuantities.toMutableMap()
                if (digits.isBlank()) updated.remove(event.productId) else updated[event.productId] = digits
                current.copy(reportForm = current.reportForm.copy(productQuantities = updated, errorMessage = null))
            }
            is OutletUiEvent.UpdateCashRevenue -> _state.update {
                it.copy(reportForm = it.reportForm.copy(cashRevenueInput = event.input.filter(Char::isDigit), errorMessage = null))
            }
            is OutletUiEvent.UpdateQrisRevenue -> _state.update {
                it.copy(reportForm = it.reportForm.copy(qrisRevenueInput = event.input.filter(Char::isDigit), errorMessage = null))
            }
            is OutletUiEvent.AddDraftExpense -> _state.update { current ->
                val entry = DraftExpenseEntry(
                    id = "exp_${System.currentTimeMillis()}",
                    category = event.category,
                    amount = event.amount,
                    note = event.note.trim()
                )
                current.copy(reportForm = current.reportForm.copy(expenses = current.reportForm.expenses + entry))
            }
            is OutletUiEvent.RemoveDraftExpense -> _state.update { current ->
                current.copy(
                    reportForm = current.reportForm.copy(
                        expenses = current.reportForm.expenses.filterNot { it.id == event.id }
                    )
                )
            }
            is OutletUiEvent.AddDraftDamaged -> _state.update { current ->
                val matName = current.rawMaterials.firstOrNull { it.id == event.materialId }?.name ?: event.materialId
                val entry = DraftDamagedEntry(
                    id = "dmg_${System.currentTimeMillis()}",
                    materialId = event.materialId,
                    materialName = matName,
                    quantity = event.quantity,
                    note = event.note.trim()
                )
                current.copy(reportForm = current.reportForm.copy(damagedMaterials = current.reportForm.damagedMaterials + entry))
            }
            is OutletUiEvent.RemoveDraftDamaged -> _state.update { current ->
                current.copy(
                    reportForm = current.reportForm.copy(
                        damagedMaterials = current.reportForm.damagedMaterials.filterNot { it.id == event.id }
                    )
                )
            }
            OutletUiEvent.SubmitDailyReport -> viewModelScope.launch { actions.submitDailyReport(overwriteReportId = null) }
            is OutletUiEvent.ConfirmOverwriteDuplicateReport -> viewModelScope.launch {
                actions.submitDailyReport(overwriteReportId = event.reportId)
            }
            is OutletUiEvent.LoadExistingReportForEdit -> viewModelScope.launch {
                actions.loadExistingReportForEdit(event.reportId)
            }
            OutletUiEvent.DismissDuplicateReportAlert -> _state.update {
                it.copy(reportForm = it.reportForm.copy(pendingDuplicateReport = null))
            }
            OutletUiEvent.CancelEditDailyReport -> _state.update {
                it.copy(reportForm = DailyReportFormState())
            }
        }
    }

    private fun openCreateDailyReport(preferredDate: Timestamp?) {
        val current = _state.value
        val candidates = current.reportDateCandidates.ifEmpty {
            buildReportDateCandidates(current.recentReports, Timestamp.now())
        }
        val availableDate = preferredDate?.takeIf { pref ->
            candidates.any { !it.hasExistingReport && isSameCalendarDay(it.timestamp, pref) }
        } ?: candidates.firstOrNull { !it.hasExistingReport }?.timestamp

        if (availableDate == null) {
            viewModelScope.launch {
                _effects.send(
                    OutletUiEffect.ShowSnackbar("Seluruh tanggal dalam 7 hari terakhir sudah memiliki laporan harian.")
                )
            }
            return
        }

        _state.update {
            it.copy(
                reportForm = DailyReportFormState(
                    isFormVisible = true,
                    selectedCreateDate = availableDate
                )
            )
        }
    }

    private fun selectCreateReportDate(targetDate: Timestamp) {
        val current = _state.value
        val now = Timestamp.now()
        val daysAgo = calendarDaysBetween(targetDate, now)
        val error = when {
            daysAgo < 0 -> "Tidak dapat memilih tanggal di masa depan."
            daysAgo > MAX_REPORT_CREATE_DAYS_BACK -> "Laporan susulan dibatasi maksimal $MAX_REPORT_CREATE_DAYS_BACK hari ke belakang."
            current.recentReports.any { isSameCalendarDay(it.date, targetDate) } ->
                "Tanggal tersebut sudah memiliki laporan harian. Pilih tanggal lain yang masih kosong."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(reportForm = it.reportForm.copy(errorMessage = error)) }
            viewModelScope.launch { _effects.send(OutletUiEffect.ShowSnackbar(error)) }
            return
        }
        _state.update {
            it.copy(
                reportForm = it.reportForm.copy(
                    selectedCreateDate = targetDate,
                    errorMessage = null
                )
            )
        }
    }
}
