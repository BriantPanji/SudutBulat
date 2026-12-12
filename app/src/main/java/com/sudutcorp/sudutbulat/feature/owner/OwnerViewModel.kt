package com.sudutcorp.sudutbulat.feature.owner

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.core.util.orDefaultMedan
import com.sudutcorp.sudutbulat.core.util.sanitizeTimeDigits
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.ProductRepository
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

class OwnerViewModel(
    private val outletRepository: OutletRepository,
    private val userRepository: UserRepository,
    private val dailyReportRepository: DailyReportRepository,
    private val materialRepository: MaterialRepository,
    private val productRepository: ProductRepository,
    private val materialDistributionRepository: MaterialDistributionRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository? = null,
    mediaUploader: CloudinaryMediaUploader = CloudinaryMediaUploader(),
    private val computeDispatcher: CoroutineContext = EmptyCoroutineContext
) : ViewModel() {

    private val _state = MutableStateFlow(computeOwnerDerivedState(OwnerUiState(isLoading = true)))
    val state: StateFlow<OwnerUiState> = _state.asStateFlow()

    private val _effects = Channel<OwnerUiEffect>(Channel.BUFFERED)
    val effects: Flow<OwnerUiEffect> = _effects.receiveAsFlow().shareIn(viewModelScope, SharingStarted.Eagerly)

    private val actions = OwnerActionsHandler(
        outletRepository = outletRepository,
        userRepository = userRepository,
        authRepository = authRepository,
        state = _state,
        effects = _effects,
        dailyReportRepository = dailyReportRepository,
        notificationRepository = notificationRepository,
        mediaUploader = mediaUploader
    )

    init {
        observeFirestoreStreams()
    }

    private fun reportStreamError(source: String, error: Throwable) {
        Log.e("OwnerViewModel", "Firestore stream error ($source)", error)
        val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        val message = "Gagal memuat $source: $detail"
        _state.update { it.copy(backendError = message) }
        viewModelScope.launch { _effects.send(OwnerUiEffect.ShowSnackbar(message)) }
    }

    private fun observeFirestoreStreams() {
        authRepository.getCurrentUserEmail()?.takeIf { it.isNotBlank() }?.let { email ->
            _state.update { it.copy(ownerEmail = email) }
        }

        viewModelScope.launch(computeDispatcher) {
            outletRepository.getOutletsFlow(onlyActive = false)
                .catch { e -> reportStreamError("outlets", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(outlets = list, hasFirestoreSync = true, isLoading = false))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            userRepository.getAllUsersFlow()
                .catch { e -> reportStreamError("users", e) }
                .collect { list ->
                    _state.update { current ->
                        val email = authRepository.getCurrentUserEmail()
                        val matchedOwner = list.firstOrNull {
                            (!email.isNullOrBlank() && it.email.equals(email, ignoreCase = true)) || it.role == Role.OWNER
                        }
                        val ownerName = matchedOwner?.name?.replace(" (Owner)", "")?.takeIf { it.isNotBlank() }
                            ?: current.ownerName
                        computeOwnerDerivedState(
                            current.copy(
                                users = list,
                                ownerName = ownerName,
                                ownerInitials = buildInitials(ownerName),
                                ownerPhotoUrl = matchedOwner?.photoUrl,
                                ownerEmail = email ?: matchedOwner?.email ?: current.ownerEmail,
                                hasFirestoreSync = true,
                                isLoading = false
                            )
                        )
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getDailyReportsFlow()
                .catch { e -> reportStreamError("daily_reports", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(reports = list, hasFirestoreSync = true, isLoading = false))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllReportProductsFlow()
                .catch { e -> reportStreamError("daily_report_products", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(reportProducts = list, hasFirestoreSync = true))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllExpensesFlow()
                .catch { e -> reportStreamError("daily_report_expenses", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(expenses = list, hasFirestoreSync = true))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            dailyReportRepository.getAllDamagedMaterialsFlow()
                .catch { e -> reportStreamError("daily_report_damaged_materials", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(damagedMaterials = list, hasFirestoreSync = true))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            materialRepository.getMaterialsFlow()
                .catch { e -> reportStreamError("materials", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(materials = list, hasFirestoreSync = true))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            productRepository.getProductsFlow(onlyActive = false)
                .catch { e -> reportStreamError("products", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(products = list, hasFirestoreSync = true))
                    }
                }
        }
        viewModelScope.launch(computeDispatcher) {
            materialDistributionRepository.getDistributionsFlow()
                .catch { e -> reportStreamError("material_distributions", e) }
                .collect { list ->
                    _state.update {
                        computeOwnerDerivedState(it.copy(distributions = list, hasFirestoreSync = true))
                    }
                }
        }
    }

    fun getSingleReportDetail(reportId: String): SingleReportDetailUi? =
        buildSingleReportDetail(_state.value, reportId)

    fun getReportPeriodSummary(
        period: String = _state.value.selectedReportPeriod,
        customStartMillis: Long? = _state.value.reportCustomStartMillis,
        customEndMillis: Long? = _state.value.reportCustomEndMillis
    ): ReportPeriodSummaryUi =
        buildReportPeriodSummary(
            state = _state.value,
            period = period,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis
        )

    fun onEvent(event: OwnerUiEvent) {
        when (event) {
            is OwnerUiEvent.OutletSearchChanged -> _state.update { it.copy(outletSearchQuery = event.query) }
            is OwnerUiEvent.OutletFilterSelected -> _state.update { it.copy(outletFilter = event.filter) }
            is OwnerUiEvent.OutletSortChanged -> _state.update {
                computeOwnerDerivedState(it.copy(outletSortField = event.field, outletSortDirection = event.direction))
            }
            is OwnerUiEvent.OutletTabSelected -> _state.update { it.copy(outletTabMode = event.mode) }
            is OwnerUiEvent.ToggleOutletOpenStatus -> viewModelScope.launch { actions.toggleOutletOpenStatus(event.outletId) }
            is OwnerUiEvent.SaveOutletRoutinePreset -> viewModelScope.launch { actions.saveOutletRoutinePreset(event.outletId, event.items) }
            is OwnerUiEvent.UpdateOutletPhoto -> viewModelScope.launch { actions.updateOutletPhoto(event.outletId, event.jpegBytes) }
            is OwnerUiEvent.RemoveOutletPhoto -> viewModelScope.launch { actions.removeOutletPhoto(event.outletId) }

            is OwnerUiEvent.StaffSearchChanged -> _state.update { it.copy(staffSearchQuery = event.query) }
            is OwnerUiEvent.StaffRoleFilterSelected -> _state.update { it.copy(staffRoleFilter = event.filter) }
            is OwnerUiEvent.AssignStaffToOutlet -> viewModelScope.launch { actions.assignStaffToOutlet(event.outletId, event.staffIds) }
            is OwnerUiEvent.ReassignSingleStaffOutlet -> viewModelScope.launch { actions.reassignSingleStaffOutlet(event.userId, event.outletId) }
            is OwnerUiEvent.ToggleUserActive -> viewModelScope.launch { actions.toggleUserActive(event.userId) }

            is OwnerUiEvent.ReportTabSelected -> _state.update { it.copy(reportTabMode = event.mode) }
            is OwnerUiEvent.ReportPeriodSelected -> _state.update { it.copy(selectedReportPeriod = event.period) }
            is OwnerUiEvent.ReportCustomRangeSelected -> _state.update { current ->
                if (event.startMillis != null) {
                    current.copy(
                        selectedReportPeriod = "Custom",
                        reportCustomStartMillis = event.startMillis,
                        reportCustomEndMillis = event.endMillis ?: event.startMillis
                    )
                } else {
                    current.copy(
                        selectedReportPeriod = if (current.selectedReportPeriod.equals("Custom", ignoreCase = true)) {
                            "30 Hari"
                        } else {
                            current.selectedReportPeriod
                        },
                        reportCustomStartMillis = null,
                        reportCustomEndMillis = null
                    )
                }
            }
            is OwnerUiEvent.ReportSearchChanged -> _state.update { it.copy(reportSearchQuery = event.query) }
            is OwnerUiEvent.ReportOutletFilterSelected -> _state.update { it.copy(reportOutletFilterId = event.outletId) }
            is OwnerUiEvent.ReportDateFilterSelected -> _state.update {
                it.copy(
                    reportDateFilter = event.filter,
                    reportSelectedDateMillis = null,
                    listCustomStartMillis = null,
                    listCustomEndMillis = null
                )
            }
            is OwnerUiEvent.ReportSpecificDateSelected -> _state.update {
                it.copy(
                    reportSelectedDateMillis = event.dateMillis,
                    listCustomStartMillis = null,
                    listCustomEndMillis = null
                )
            }
            is OwnerUiEvent.ReportListCustomRangeSelected -> _state.update { current ->
                if (event.startMillis != null) {
                    current.copy(
                        reportDateFilter = "Custom",
                        reportSelectedDateMillis = null,
                        listCustomStartMillis = event.startMillis,
                        listCustomEndMillis = event.endMillis ?: event.startMillis
                    )
                } else {
                    current.copy(
                        reportDateFilter = if (current.reportDateFilter.equals("Custom", ignoreCase = true)) {
                            "Semua"
                        } else {
                            current.reportDateFilter
                        },
                        reportSelectedDateMillis = null,
                        listCustomStartMillis = null,
                        listCustomEndMillis = null
                    )
                }
            }
            is OwnerUiEvent.ReportReviewFilterSelected -> _state.update {
                it.copy(reportReviewFilter = event.filter)
            }
            is OwnerUiEvent.ApproveDailyReport -> viewModelScope.launch {
                actions.approveDailyReport(event.reportId, event.note)
            }
            is OwnerUiEvent.RejectDailyReport -> viewModelScope.launch {
                actions.rejectDailyReport(event.reportId, event.reason)
            }

            is OwnerUiEvent.StartEditOutlet -> _state.update { current ->
                val targetOutlet = current.outlets.firstOrNull { it.id == event.outletId }
                    ?: defaultSeededOutlets().firstOrNull { it.id == event.outletId }
                if (targetOutlet == null) {
                    current
                } else {
                    val coord = targetOutlet.coordinate.orDefaultMedan()
                    current.copy(
                        addOutletForm = AddOutletFormState(
                            editingOutletId = targetOutlet.id,
                            name = targetOutlet.name.removePrefix("Outlet ").trim().ifBlank { targetOutlet.name },
                            address = targetOutlet.address,
                            latitude = coord.latitude,
                            longitude = coord.longitude,
                            hasCustomCoordinate = true,
                            openTime = sanitizeTimeDigits(targetOutlet.openTime).ifBlank { "0800" },
                            closeTime = sanitizeTimeDigits(targetOutlet.closeTime).ifBlank { "2100" },
                            dailyTargetInput = targetOutlet.dailyTarget.coerceAtLeast(0L).toString(),
                            isActive = targetOutlet.isActive,
                            existingPhotoUrl = targetOutlet.photoUrl
                        )
                    )
                }
            }
            is OwnerUiEvent.AddOutletNameChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(name = event.name, errorMessage = null))
            }
            is OwnerUiEvent.AddOutletAddressChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(address = event.address, errorMessage = null))
            }
            is OwnerUiEvent.AddOutletCoordinateChanged -> _state.update {
                it.copy(
                    addOutletForm = it.addOutletForm.copy(
                        latitude = event.latitude,
                        longitude = event.longitude,
                        hasCustomCoordinate = true,
                        errorMessage = null
                    )
                )
            }
            is OwnerUiEvent.AddOutletOpenTimeChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(openTime = sanitizeTimeDigits(event.openTime), errorMessage = null))
            }
            is OwnerUiEvent.AddOutletCloseTimeChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(closeTime = sanitizeTimeDigits(event.closeTime), errorMessage = null))
            }
            is OwnerUiEvent.AddOutletTargetChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(dailyTargetInput = event.targetInput.filter(Char::isDigit), errorMessage = null))
            }
            is OwnerUiEvent.AddOutletActiveChanged -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(isActive = event.isActive, errorMessage = null))
            }
            is OwnerUiEvent.ToggleAddOutletStaff -> _state.update { current ->
                val set = current.addOutletForm.selectedStaffIds.toMutableSet()
                if (!set.add(event.userId)) set.remove(event.userId)
                current.copy(addOutletForm = current.addOutletForm.copy(selectedStaffIds = set, errorMessage = null))
            }
            is OwnerUiEvent.AddOutletPhotoSelected -> _state.update {
                it.copy(
                    addOutletForm = it.addOutletForm.copy(
                        pendingPhotoBytes = event.jpegBytes,
                        removeExistingPhoto = false,
                        errorMessage = null
                    )
                )
            }
            OwnerUiEvent.AddOutletPhotoRemoved -> _state.update {
                it.copy(
                    addOutletForm = it.addOutletForm.copy(
                        pendingPhotoBytes = null,
                        removeExistingPhoto = true,
                        errorMessage = null
                    )
                )
            }
            is OwnerUiEvent.AddOutletPhotoError -> _state.update {
                it.copy(addOutletForm = it.addOutletForm.copy(errorMessage = event.message))
            }
            OwnerUiEvent.ResetAddOutletForm -> _state.update { it.copy(addOutletForm = AddOutletFormState()) }
            OwnerUiEvent.SubmitNewOutlet -> viewModelScope.launch { actions.submitNewOutlet() }

            is OwnerUiEvent.InitAddUserForm -> _state.update { current ->
                val outletId = event.preselectedOutletId?.takeIf { it.isNotBlank() }
                    ?: current.outletItems.firstOrNull { it.isActive }?.id
                    ?: current.outletItems.firstOrNull()?.id.orEmpty()
                current.copy(addUserForm = AddUserFormState(selectedRole = Role.OUTLET, selectedOutletId = outletId))
            }
            is OwnerUiEvent.AddUserRoleSelected -> _state.update { current ->
                val form = current.addUserForm
                val nextLoginCode = if (form.isLoginCodeEdited) {
                    form.loginCode
                } else {
                    suggestUserLoginCode(event.role, form.fullName)
                }
                val nextOutletId = if (event.role == Role.OUTLET && form.selectedOutletId.isBlank()) {
                    current.outletItems.firstOrNull { it.isActive }?.id.orEmpty()
                } else {
                    form.selectedOutletId
                }
                current.copy(
                    addUserForm = form.copy(
                        selectedRole = event.role,
                        loginCode = nextLoginCode,
                        selectedOutletId = nextOutletId,
                        errorMessage = null
                    )
                )
            }
            is OwnerUiEvent.AddUserNameChanged -> _state.update { current ->
                val form = current.addUserForm
                val nextLoginCode = if (form.isLoginCodeEdited) {
                    form.loginCode
                } else {
                    suggestUserLoginCode(form.selectedRole, event.fullName)
                }
                current.copy(
                    addUserForm = form.copy(
                        fullName = event.fullName,
                        loginCode = nextLoginCode,
                        errorMessage = null
                    )
                )
            }
            is OwnerUiEvent.AddUserLoginCodeChanged -> _state.update { current ->
                val sanitized = event.loginCode
                    .lowercase(java.util.Locale.ROOT)
                    .replace(Regex("[^a-z0-9_]"), "")
                    .take(32)
                current.copy(
                    addUserForm = current.addUserForm.copy(
                        loginCode = sanitized,
                        isLoginCodeEdited = sanitized.isNotBlank(),
                        errorMessage = null
                    )
                )
            }
            is OwnerUiEvent.AddUserEmailChanged -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(email = event.email, errorMessage = null))
            }
            is OwnerUiEvent.AddUserPasswordChanged -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(password = event.password, errorMessage = null))
            }
            is OwnerUiEvent.AddUserConfirmPasswordChanged -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(confirmPassword = event.confirmPassword, errorMessage = null))
            }
            is OwnerUiEvent.AddUserOutletSelected -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(selectedOutletId = event.outletId, errorMessage = null))
            }
            is OwnerUiEvent.AddUserPhotoSelected -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(pendingPhotoBytes = event.jpegBytes, errorMessage = null))
            }
            OwnerUiEvent.AddUserPhotoRemoved -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(pendingPhotoBytes = null, errorMessage = null))
            }
            is OwnerUiEvent.AddUserPhotoError -> _state.update {
                it.copy(addUserForm = it.addUserForm.copy(errorMessage = event.message))
            }
            OwnerUiEvent.SubmitNewUser -> viewModelScope.launch { actions.submitNewUser() }

            OwnerUiEvent.MarkAllNotificationsRead -> _state.update { current ->
                val allIds = current.notifications.map { it.id }.toSet()
                current.copy(
                    readNotificationIds = current.readNotificationIds + allIds,
                    notifications = current.notifications.map { it.copy(isNeedsReview = false) }
                )
            }
            OwnerUiEvent.DismissBackendError -> _state.update { it.copy(backendError = null) }
        }
    }

    private fun suggestUserLoginCode(role: Role, fullName: String): String {
        val slug = fullName.trim()
            .lowercase(java.util.Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
        if (slug.isBlank()) return ""
        val prefix = if (role == Role.WAREHOUSE) "gudang" else "staff"
        return "${prefix}_$slug"
    }
}
