package com.sudutcorp.sudutbulat.feature.auth

import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.repository.FakeUserRemoteDataSource
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiEffect
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiEvent
import com.sudutcorp.sudutbulat.feature.profile.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakePasswordAuthRepository : AuthRepository() {
    var resetCalls = 0
    var lastResetEmail: String? = null
    var resetError: Throwable? = null

    var updateCalls = 0
    var lastCurrentPassword: String? = null
    var lastNewPassword: String? = null
    var updateError: Throwable? = null

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        resetCalls++
        lastResetEmail = email
        resetError?.let { throw it }
    }

    override suspend fun updatePassword(currentPassword: String, newPassword: String): Result<Unit> = runCatching {
        updateCalls++
        lastCurrentPassword = currentPassword
        lastNewPassword = newPassword
        updateError?.let { throw it }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PasswordManagementViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `AuthViewModel forgot password pre-fills email, validates empty input, and handles success and error`() = runTest {
        val fakeAuth = FakePasswordAuthRepository()
        val vm = AuthViewModel(repository = fakeAuth)

        // Login code should not pre-fill email
        vm.onLoginChanged("owner")
        vm.openForgotPasswordSheet()
        assertTrue(vm.uiState.value.forgotPassword.isSheetVisible)
        assertEquals("", vm.uiState.value.forgotPassword.email)

        // Blank email rejected locally
        vm.submitForgotPassword()
        assertEquals(0, fakeAuth.resetCalls)
        assertNotNull(vm.uiState.value.forgotPassword.errorMessage)

        // Email in login field pre-fills sheet
        vm.dismissForgotPasswordSheet()
        vm.onLoginChanged("sdb.owner@gmail.com")
        vm.openForgotPasswordSheet()
        assertEquals("sdb.owner@gmail.com", vm.uiState.value.forgotPassword.email)

        // Network/service failure shows error and keeps isEmailSent false
        fakeAuth.resetError = IllegalStateException("Gagal terhubung ke server. Periksa koneksi internet Anda.")
        vm.submitForgotPassword()
        assertEquals(1, fakeAuth.resetCalls)
        assertFalse(vm.uiState.value.forgotPassword.isEmailSent)
        assertEquals(
            "Gagal terhubung ke server. Periksa koneksi internet Anda.",
            vm.uiState.value.forgotPassword.errorMessage
        )

        // Success (including unregistered email swallowed as generic success) sets isEmailSent true
        fakeAuth.resetError = null
        vm.submitForgotPassword()
        assertEquals(2, fakeAuth.resetCalls)
        assertEquals("sdb.owner@gmail.com", fakeAuth.lastResetEmail)
        assertTrue(vm.uiState.value.forgotPassword.isEmailSent)
        assertNull(vm.uiState.value.forgotPassword.errorMessage)
    }

    @Test
    fun `ProfileViewModel change password validates inputs, surfaces wrong current password, and emits snackbar on success`() = runTest {
        val fakeAuth = FakePasswordAuthRepository()
        val vm = ProfileViewModel(
            userRepository = UserRepository(FakeUserRemoteDataSource()),
            authRepository = fakeAuth
        )
        val collectedEffects = mutableListOf<ProfileUiEffect>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collect { collectedEffects.add(it) }
        }

        vm.onEvent(ProfileUiEvent.OpenChangePasswordSheet)
        assertTrue(vm.state.value.changePassword.isSheetVisible)

        // 1. Missing current password
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(0, fakeAuth.updateCalls)
        assertEquals("Kata sandi saat ini wajib diisi.", vm.state.value.changePassword.errorMessage)

        // 2. New password too short
        vm.onEvent(ProfileUiEvent.CurrentPasswordChanged("oldpass123"))
        vm.onEvent(ProfileUiEvent.NewPasswordChanged("123"))
        vm.onEvent(ProfileUiEvent.ConfirmPasswordChanged("123"))
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(0, fakeAuth.updateCalls)
        assertEquals("Kata sandi baru minimal 6 karakter.", vm.state.value.changePassword.errorMessage)

        // 3. New password same as current password
        vm.onEvent(ProfileUiEvent.NewPasswordChanged("oldpass123"))
        vm.onEvent(ProfileUiEvent.ConfirmPasswordChanged("oldpass123"))
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(0, fakeAuth.updateCalls)
        assertEquals(
            "Kata sandi baru tidak boleh sama dengan kata sandi saat ini.",
            vm.state.value.changePassword.errorMessage
        )

        // 4. Confirm password mismatch
        vm.onEvent(ProfileUiEvent.NewPasswordChanged("newpass123"))
        vm.onEvent(ProfileUiEvent.ConfirmPasswordChanged("different123"))
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(0, fakeAuth.updateCalls)
        assertEquals("Konfirmasi kata sandi baru tidak cocok.", vm.state.value.changePassword.errorMessage)

        // 5. Wrong current password from Firebase re-authentication
        vm.onEvent(ProfileUiEvent.ConfirmPasswordChanged("newpass123"))
        fakeAuth.updateError = IllegalArgumentException("Kata sandi saat ini salah.")
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(1, fakeAuth.updateCalls)
        assertTrue(vm.state.value.changePassword.isSheetVisible)
        assertEquals("Kata sandi saat ini salah.", vm.state.value.changePassword.errorMessage)

        // 6. Success closes sheet, clears state, and emits snackbar effect
        fakeAuth.updateError = null
        vm.onEvent(ProfileUiEvent.SubmitChangePassword)
        assertEquals(2, fakeAuth.updateCalls)
        assertEquals("oldpass123", fakeAuth.lastCurrentPassword)
        assertEquals("newpass123", fakeAuth.lastNewPassword)
        assertFalse(vm.state.value.changePassword.isSheetVisible)
        assertEquals("", vm.state.value.changePassword.currentPassword)
        assertEquals("", vm.state.value.changePassword.newPassword)
        assertTrue(collectedEffects.any { it is ProfileUiEffect.ShowSnackbar && it.message.contains("berhasil") })

        collectJob.cancel()
    }

    @Test
    fun `AuthRepository validates email format and password rules before hitting Firebase`() = runTest {
        val repo = AuthRepository()

        val badEmail = repo.sendPasswordResetEmail("not-an-email")
        assertTrue(badEmail.isFailure)
        assertEquals("Masukkan alamat email yang valid.", badEmail.exceptionOrNull()?.message)

        val emptyCurrent = repo.updatePassword("", "newpass123")
        assertTrue(emptyCurrent.isFailure)
        assertEquals("Kata sandi saat ini wajib diisi.", emptyCurrent.exceptionOrNull()?.message)

        val shortNew = repo.updatePassword("oldpass123", "12345")
        assertTrue(shortNew.isFailure)
        assertEquals("Kata sandi baru minimal 6 karakter.", shortNew.exceptionOrNull()?.message)

        val samePassword = repo.updatePassword("samepass123", "samepass123")
        assertTrue(samePassword.isFailure)
        assertEquals(
            "Kata sandi baru tidak boleh sama dengan kata sandi saat ini.",
            samePassword.exceptionOrNull()?.message
        )
    }

    @Test
    fun `AuthRepository verifyActiveSession returns Unauthenticated when no Firebase user is signed in`() = runTest {
        val repo = AuthRepository()
        assertEquals(
            com.sudutcorp.sudutbulat.data.auth.SessionVerificationResult.Unauthenticated,
            repo.verifyActiveSession()
        )
    }
}
