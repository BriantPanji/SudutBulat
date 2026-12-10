package com.sudutcorp.sudutbulat.feature.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.repository.UserRepository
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

@Immutable
data class ProfileIdentityUi(
    val userId: String,
    val displayName: String,
    val email: String,
    val phone: String? = null,
    val roleLabel: String,
    val initials: String,
    val photoUrl: String?,
    val outletId: String? = null,
    val isActive: Boolean = true
)

data class ChangePasswordUiState(
    val isSheetVisible: Boolean = false,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

data class EditProfileUiState(
    val isSheetVisible: Boolean = false,
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val initialName: String = "",
    val initialPhone: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    val hasChanges: Boolean
        get() = name.trim() != initialName.trim() || phone.trim() != initialPhone.trim()
}

@Immutable
data class ProfileUiState(
    val users: List<User> = emptyList(),
    val localPhotoOverrides: Map<String, String?> = emptyMap(),
    val isPhotoUpdating: Boolean = false,
    val showPhotoOptionsSheet: Boolean = false,
    val showDeletePhotoConfirmDialog: Boolean = false,
    val changePassword: ChangePasswordUiState = ChangePasswordUiState(),
    val editProfile: EditProfileUiState = EditProfileUiState()
)

sealed interface ProfileUiEvent {
    data object OpenPhotoOptionsSheet : ProfileUiEvent
    data object DismissPhotoOptionsSheet : ProfileUiEvent
    data object RequestDeletePhoto : ProfileUiEvent
    data object DismissDeletePhotoConfirm : ProfileUiEvent
    data class UploadProfilePhoto(
        val userId: String,
        val jpegBytes: ByteArray
    ) : ProfileUiEvent {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is UploadProfilePhoto) return false
            return userId == other.userId && jpegBytes.contentEquals(other.jpegBytes)
        }

        override fun hashCode(): Int = 31 * userId.hashCode() + jpegBytes.contentHashCode()
    }
    data class ConfirmDeleteProfilePhoto(val userId: String) : ProfileUiEvent
    data class PhotoProcessFailed(val errorMessage: String) : ProfileUiEvent
    data object OpenChangePasswordSheet : ProfileUiEvent
    data object DismissChangePasswordSheet : ProfileUiEvent
    data class CurrentPasswordChanged(val value: String) : ProfileUiEvent
    data class NewPasswordChanged(val value: String) : ProfileUiEvent
    data class ConfirmPasswordChanged(val value: String) : ProfileUiEvent
    data object SubmitChangePassword : ProfileUiEvent
    data class OpenEditProfileSheet(
        val userId: String,
        val currentName: String,
        val currentPhone: String?
    ) : ProfileUiEvent
    data object DismissEditProfileSheet : ProfileUiEvent
    data class EditProfileNameChanged(val value: String) : ProfileUiEvent
    data class EditProfilePhoneChanged(val value: String) : ProfileUiEvent
    data object SubmitEditProfile : ProfileUiEvent
}

sealed interface ProfileUiEffect {
    data class ShowSnackbar(val message: String) : ProfileUiEffect
}

/**
 * Resolves the active user's profile identity (name, email, role label, photo URL, and 1-or-2 word initials)
 * from Firestore users + local overrides.
 */
fun resolveProfileIdentity(
    state: ProfileUiState,
    userRole: Role,
    userEmail: String?,
    ownerFallbackName: String = "",
    ownerFallbackEmail: String = ""
): ProfileIdentityUi {
    val cleanEmail = userEmail?.trim()?.takeIf { it.isNotBlank() }
    val matchedByEmail = cleanEmail?.let { email ->
        state.users.firstOrNull { it.email.equals(email, ignoreCase = true) }
    }
    val matchedByRole = state.users.firstOrNull { it.role == userRole }
    val matchedUser = matchedByEmail?.takeIf { it.role == userRole } ?: matchedByEmail ?: matchedByRole

    val resolvedUserId = matchedUser?.id?.takeIf { it.isNotBlank() }.orEmpty()

    val rawDisplayName = when {
        matchedUser != null && matchedUser.name.isNotBlank() -> matchedUser.name
        userRole == Role.OWNER && ownerFallbackName.isNotBlank() -> ownerFallbackName
        else -> userRole.displayName
    }
    val cleanDisplayName = rawDisplayName.replace(Regex("\\s*\\(.*?\\)"), "").trim().ifBlank { rawDisplayName }

    val resolvedEmail = cleanEmail
        ?: matchedUser?.email?.takeIf { it.isNotBlank() }
        ?: if (userRole == Role.OWNER) ownerFallbackEmail else ""

    val roleLabel = userRole.displayName

    val hasLocalOverride = state.localPhotoOverrides.containsKey(resolvedUserId)
    val resolvedPhotoUrl = if (hasLocalOverride) {
        state.localPhotoOverrides[resolvedUserId]
    } else {
        matchedUser?.photoUrl?.takeIf { it.isNotBlank() }
    }

    return ProfileIdentityUi(
        userId = resolvedUserId,
        displayName = cleanDisplayName,
        email = resolvedEmail,
        phone = matchedUser?.phone?.trim()?.takeIf { it.isNotBlank() },
        roleLabel = roleLabel,
        initials = buildInitials(cleanDisplayName),
        photoUrl = resolvedPhotoUrl,
        outletId = matchedUser?.outletId?.takeIf { it.isNotBlank() },
        isActive = matchedUser?.isActive ?: true
    )
}

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val mediaUploader: CloudinaryMediaUploader = CloudinaryMediaUploader()
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private val _effects = Channel<ProfileUiEffect>(Channel.BUFFERED)
    val effects: Flow<ProfileUiEffect> = _effects.receiveAsFlow().shareIn(viewModelScope, SharingStarted.Eagerly)

    init {
        observeUsers()
    }

    private fun observeUsers() {
        viewModelScope.launch {
            userRepository.getAllUsersFlow()
                .catch { /* Fallback gracefully to seeded / local state when offline */ }
                .collect { users ->
                    _state.update { current ->
                        // Once Firestore reflects the updated photoUrl, drop redundant override entry
                        val cleanedOverrides = current.localPhotoOverrides.filter { (uid, overrideUrl) ->
                            val remoteUser = users.firstOrNull { it.id == uid }
                            remoteUser == null || remoteUser.photoUrl != overrideUrl
                        }
                        current.copy(
                            users = users,
                            localPhotoOverrides = cleanedOverrides
                        )
                    }
                }
        }
    }

    fun onEvent(event: ProfileUiEvent) {
        when (event) {
            ProfileUiEvent.OpenPhotoOptionsSheet -> {
                _state.update { it.copy(showPhotoOptionsSheet = true) }
            }
            ProfileUiEvent.DismissPhotoOptionsSheet -> {
                _state.update { it.copy(showPhotoOptionsSheet = false) }
            }
            ProfileUiEvent.RequestDeletePhoto -> {
                _state.update {
                    it.copy(
                        showPhotoOptionsSheet = false,
                        showDeletePhotoConfirmDialog = true
                    )
                }
            }
            ProfileUiEvent.DismissDeletePhotoConfirm -> {
                _state.update { it.copy(showDeletePhotoConfirmDialog = false) }
            }
            is ProfileUiEvent.UploadProfilePhoto -> {
                uploadAndSaveProfilePhoto(event.userId, event.jpegBytes)
            }
            is ProfileUiEvent.ConfirmDeleteProfilePhoto -> {
                deleteProfilePhoto(event.userId)
            }
            is ProfileUiEvent.PhotoProcessFailed -> {
                _state.update { it.copy(isPhotoUpdating = false, showPhotoOptionsSheet = false) }
                viewModelScope.launch {
                    _effects.send(ProfileUiEffect.ShowSnackbar(event.errorMessage))
                }
            }
            ProfileUiEvent.OpenChangePasswordSheet -> {
                _state.update {
                    it.copy(changePassword = ChangePasswordUiState(isSheetVisible = true))
                }
            }
            ProfileUiEvent.DismissChangePasswordSheet -> {
                if (!_state.value.changePassword.isSubmitting) {
                    _state.update { it.copy(changePassword = ChangePasswordUiState()) }
                }
            }
            is ProfileUiEvent.CurrentPasswordChanged -> {
                _state.update {
                    it.copy(
                        changePassword = it.changePassword.copy(
                            currentPassword = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            is ProfileUiEvent.NewPasswordChanged -> {
                _state.update {
                    it.copy(
                        changePassword = it.changePassword.copy(
                            newPassword = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            is ProfileUiEvent.ConfirmPasswordChanged -> {
                _state.update {
                    it.copy(
                        changePassword = it.changePassword.copy(
                            confirmPassword = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            ProfileUiEvent.SubmitChangePassword -> {
                submitChangePassword()
            }
            is ProfileUiEvent.OpenEditProfileSheet -> {
                val cleanName = event.currentName.trim()
                val cleanPhone = event.currentPhone?.trim().orEmpty()
                _state.update {
                    it.copy(
                        editProfile = EditProfileUiState(
                            isSheetVisible = true,
                            userId = event.userId.trim(),
                            name = cleanName,
                            phone = cleanPhone,
                            initialName = cleanName,
                            initialPhone = cleanPhone
                        )
                    )
                }
            }
            ProfileUiEvent.DismissEditProfileSheet -> {
                if (!_state.value.editProfile.isSubmitting) {
                    _state.update { it.copy(editProfile = EditProfileUiState()) }
                }
            }
            is ProfileUiEvent.EditProfileNameChanged -> {
                _state.update {
                    it.copy(
                        editProfile = it.editProfile.copy(
                            name = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            is ProfileUiEvent.EditProfilePhoneChanged -> {
                _state.update {
                    it.copy(
                        editProfile = it.editProfile.copy(
                            phone = event.value,
                            errorMessage = null
                        )
                    )
                }
            }
            ProfileUiEvent.SubmitEditProfile -> {
                submitEditProfile()
            }
        }
    }

    private fun submitEditProfile() {
        val form = _state.value.editProfile
        if (form.isSubmitting) return

        val targetId = form.userId.trim()
        val cleanName = form.name.trim()
        val normalizedPhone = form.phone.trim()
            .replace(Regex("[\\s-]+"), "")
            .takeIf { it.isNotBlank() }

        val validationError = when {
            targetId.isBlank() -> "ID akun tidak ditemukan. Coba muat ulang profil."
            cleanName.isBlank() -> "Nama lengkap wajib diisi."
            cleanName.length < 2 -> "Nama lengkap minimal 2 karakter."
            cleanName.length > 100 -> "Nama lengkap maksimal 100 karakter."
            normalizedPhone != null && (normalizedPhone.length > 20 || !PHONE_REGEX.matches(normalizedPhone)) ->
                "Format nomor HP tidak valid (contoh: 081234567890)."
            else -> null
        }
        if (validationError != null) {
            _state.update {
                it.copy(editProfile = it.editProfile.copy(errorMessage = validationError))
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(editProfile = it.editProfile.copy(isSubmitting = true, errorMessage = null))
            }
            userRepository.updateUserProfile(targetId, cleanName, normalizedPhone)
                .onSuccess {
                    _state.update { current ->
                        val updatedUsers = current.users.map { u ->
                            if (u.id == targetId) u.copy(name = cleanName, phone = normalizedPhone) else u
                        }
                        current.copy(
                            users = updatedUsers,
                            editProfile = EditProfileUiState()
                        )
                    }
                    _effects.send(ProfileUiEffect.ShowSnackbar("Profil berhasil diperbarui."))
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            editProfile = it.editProfile.copy(
                                isSubmitting = false,
                                errorMessage = e.localizedMessage ?: "Gagal memperbarui profil."
                            )
                        )
                    }
                }
        }
    }

    private fun submitChangePassword() {
        val form = _state.value.changePassword
        if (form.isSubmitting) return

        val validationError = when {
            form.currentPassword.isBlank() -> "Kata sandi saat ini wajib diisi."
            form.newPassword.length < 6 -> "Kata sandi baru minimal 6 karakter."
            form.newPassword == form.currentPassword -> "Kata sandi baru tidak boleh sama dengan kata sandi saat ini."
            form.confirmPassword != form.newPassword -> "Konfirmasi kata sandi baru tidak cocok."
            else -> null
        }
        if (validationError != null) {
            _state.update {
                it.copy(changePassword = it.changePassword.copy(errorMessage = validationError))
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(changePassword = it.changePassword.copy(isSubmitting = true, errorMessage = null))
            }
            authRepository.updatePassword(form.currentPassword, form.newPassword)
                .onSuccess {
                    _state.update { it.copy(changePassword = ChangePasswordUiState()) }
                    _effects.send(ProfileUiEffect.ShowSnackbar("Kata sandi berhasil diperbarui."))
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            changePassword = it.changePassword.copy(
                                isSubmitting = false,
                                errorMessage = e.localizedMessage ?: "Gagal memperbarui kata sandi."
                            )
                        )
                    }
                }
        }
    }

    private fun uploadAndSaveProfilePhoto(userId: String, jpegBytes: ByteArray) {
        val targetId = userId.trim().ifBlank { authRepository.getCurrentUserUid() ?: "owner" }
        if (jpegBytes.isEmpty()) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isPhotoUpdating = true,
                    showPhotoOptionsSheet = false
                )
            }

            val uploadResult = mediaUploader.uploadProfilePhoto(
                userId = targetId,
                jpegBytes = jpegBytes,
                folder = CloudinaryMediaUploader.DEFAULT_PROFILE_PHOTO_FOLDER
            )
            if (uploadResult.isFailure) {
                _state.update { it.copy(isPhotoUpdating = false) }
                val detail = uploadResult.exceptionOrNull()?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal mengunggah foto ke Cloudinary."
                _effects.send(ProfileUiEffect.ShowSnackbar(detail))
                return@launch
            }

            val secureUrl = uploadResult.getOrThrow()

            userRepository.updateUserPhoto(targetId, secureUrl)
                .onSuccess {
                    _state.update { current ->
                        val updatedUsers = current.users.map { u ->
                            if (u.id == targetId) u.copy(photoUrl = secureUrl) else u
                        }
                        current.copy(
                            users = updatedUsers,
                            localPhotoOverrides = current.localPhotoOverrides + (targetId to secureUrl),
                            isPhotoUpdating = false
                        )
                    }
                    _effects.send(ProfileUiEffect.ShowSnackbar("Foto profil berhasil diperbarui."))
                }
                .onFailure { e ->
                    _state.update { it.copy(isPhotoUpdating = false) }
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    _effects.send(ProfileUiEffect.ShowSnackbar("Gagal menyimpan URL foto profil: $detail"))
                }
        }
    }

    private fun deleteProfilePhoto(userId: String) {
        val targetId = userId.trim().ifBlank { authRepository.getCurrentUserUid() ?: "owner" }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isPhotoUpdating = true,
                    showPhotoOptionsSheet = false,
                    showDeletePhotoConfirmDialog = false
                )
            }
            userRepository.updateUserPhoto(targetId, null)
                .onSuccess {
                    _state.update { current ->
                        val updatedUsers = current.users.map { u ->
                            if (u.id == targetId) u.copy(photoUrl = null) else u
                        }
                        current.copy(
                            users = updatedUsers,
                            localPhotoOverrides = current.localPhotoOverrides + (targetId to null),
                            isPhotoUpdating = false
                        )
                    }
                    _effects.send(ProfileUiEffect.ShowSnackbar("Foto profil berhasil dihapus."))
                }
                .onFailure { e ->
                    _state.update { it.copy(isPhotoUpdating = false) }
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    _effects.send(ProfileUiEffect.ShowSnackbar("Gagal menghapus foto profil: $detail"))
                }
        }
    }

    companion object {
        private val PHONE_REGEX = Regex("^(\\+62|62|0)[0-9]{8,14}$")
    }
}
