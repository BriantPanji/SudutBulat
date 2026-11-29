package com.sudutcorp.sudutbulat.data.auth

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.remote.FirestoreCollections
import kotlinx.coroutines.tasks.await

sealed interface SessionVerificationResult {
    data class Authenticated(val role: Role, val email: String?) : SessionVerificationResult
    data object Unauthenticated : SessionVerificationResult
    data class Deactivated(val message: String = "Akun Anda dinonaktifkan. Hubungi Owner.") : SessionVerificationResult
    data class Failed(val message: String) : SessionVerificationResult
}

open class AuthRepository(
    firebaseAuth: FirebaseAuth? = null,
    firestore: FirebaseFirestore? = null
) {
    private val auth: FirebaseAuth? by lazy {
        firebaseAuth ?: runCatching { FirebaseAuth.getInstance() }.getOrNull()
    }
    private val db: FirebaseFirestore? by lazy {
        firestore ?: runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    companion object {
        // Holds active session state across screens when operating in offline/fallback or post-login mode
        @Volatile
        private var activeSessionRole: Role? = null

        @Volatile
        private var activeSessionEmail: String? = null
    }

    open fun isUserLoggedIn(): Boolean {
        return auth?.currentUser != null
    }

    open fun getCurrentUserEmail(): String? {
        return activeSessionEmail ?: auth?.currentUser?.email
    }

    open fun getCurrentUserUid(): String? {
        return auth?.currentUser?.uid
    }

    fun getInitialRole(): Role {
        return activeSessionRole ?: Role.OWNER
    }

    /**
     * Verifies the currently signed-in Firebase Auth session against Firestore `users`
     * to resolve the authoritative [Role] and ensure `is_active != false`.
     * Forces logout if the account is missing, invalid, or deactivated.
     */
    open suspend fun verifyActiveSession(): SessionVerificationResult {
        val currentUser = auth?.currentUser ?: return SessionVerificationResult.Unauthenticated
        val currentDb = db ?: return SessionVerificationResult.Failed(
            "Layanan database tidak tersedia. Periksa koneksi internet Anda."
        )
        val email = currentUser.email?.trim()?.lowercase()
        val uid = currentUser.uid
        val usersCol = currentDb.collection(FirestoreCollections.USERS)

        return try {
            val doc: DocumentSnapshot? = when {
                !email.isNullOrBlank() -> {
                    usersCol.whereEqualTo("email", email).limit(1).get().await().documents.firstOrNull()
                        ?: uid.takeIf { it.isNotBlank() }?.let {
                            usersCol.whereEqualTo("uid", it).limit(1).get().await().documents.firstOrNull()
                        }
                }
                uid.isNotBlank() -> {
                    usersCol.whereEqualTo("uid", uid).limit(1).get().await().documents.firstOrNull()
                }
                else -> null
            }

            if (doc == null) {
                logout()
                return SessionVerificationResult.Unauthenticated
            }
            if (doc.getBoolean("is_active") == false) {
                logout()
                return SessionVerificationResult.Deactivated()
            }
            val role = doc.toRole()
            if (role == null) {
                logout()
                return SessionVerificationResult.Unauthenticated
            }
            val resolvedEmail = doc.getString("email")?.trim()?.lowercase() ?: email
            activeSessionRole = role
            activeSessionEmail = resolvedEmail
            SessionVerificationResult.Authenticated(role = role, email = resolvedEmail)
        } catch (_: Exception) {
            SessionVerificationResult.Failed("Gagal memverifikasi sesi akun. Periksa koneksi internet Anda.")
        }
    }

    fun fetchCurrentUserRole(onResult: (Role) -> Unit) {
        activeSessionRole?.let {
            onResult(it)
            return
        }

        val currentUser = auth?.currentUser ?: return
        val currentDb = db ?: return
        val email = currentUser.email?.trim()?.lowercase()
        val uid = currentUser.uid
        val usersCol = currentDb.collection(FirestoreCollections.USERS)

        if (!email.isNullOrBlank()) {
            usersCol.whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener { snapshot ->
                    val role = snapshot.documents.firstOrNull()?.toRole()
                    if (role != null) {
                        activeSessionRole = role
                        onResult(role)
                    } else {
                        fetchRoleByUid(uid, onResult)
                    }
                }
                .addOnFailureListener {
                    fetchRoleByUid(uid, onResult)
                }
        } else {
            fetchRoleByUid(uid, onResult)
        }
    }

    private fun fetchRoleByUid(uid: String, onResult: (Role) -> Unit) {
        val currentDb = db ?: return
        if (uid.isBlank()) return
        currentDb.collection(FirestoreCollections.USERS)
            .whereEqualTo("uid", uid)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.documents.firstOrNull()?.toRole() ?: return@addOnSuccessListener
                activeSessionRole = role
                onResult(role)
            }
    }

    fun logout() {
        activeSessionRole = null
        activeSessionEmail = null
        runCatching { auth?.signOut() }
    }

    fun loginWithCodeOrEmail(
        login: String,
        password: String,
        onSuccess: (Role) -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanLogin = login.trim()

        if (cleanLogin.isBlank() || password.isBlank()) {
            onError("Email/Kode Login dan password wajib diisi.")
            return
        }

        val currentAuth = auth
        if (currentAuth == null) {
            onError("Layanan autentikasi tidak tersedia.")
            return
        }

        val currentDb = db
        if (currentDb == null) {
            onError("Layanan database tidak tersedia.")
            return
        }

        if (isEmail(cleanLogin)) {
            val email = cleanLogin.lowercase()
            signInWithEmail(
                authInstance = currentAuth,
                email = email,
                password = password,
                onSuccess = { uid ->
                    resolveUserAfterEmailLogin(
                        firestore = currentDb,
                        authInstance = currentAuth,
                        email = email,
                        uid = uid,
                        onSuccess = { role ->
                            activeSessionEmail = email
                            activeSessionRole = role
                            onSuccess(role)
                        },
                        onError = onError
                    )
                },
                onError = onError
            )
            return
        }

        val loginCode = cleanLogin.lowercase()
        currentDb.collection(FirestoreCollections.LOGIN_CODES)
            .document(loginCode)
            .get()
            .addOnSuccessListener { document ->
                val email = document.takeIf { it.exists() }
                    ?.getString("email")
                    ?.trim()
                    ?.lowercase()
                if (email.isNullOrBlank()) {
                    onError("Email/Kode Login atau password salah.")
                    return@addOnSuccessListener
                }

                signInWithEmail(
                    authInstance = currentAuth,
                    email = email,
                    password = password,
                    onSuccess = { uid ->
                        resolveUserAfterEmailLogin(
                            firestore = currentDb,
                            authInstance = currentAuth,
                            email = email,
                            uid = uid,
                            onSuccess = { resolvedRole ->
                                activeSessionEmail = email
                                activeSessionRole = resolvedRole
                                onSuccess(resolvedRole)
                            },
                            onError = onError
                        )
                    },
                    onError = onError
                )
            }
            .addOnFailureListener {
                onError("Gagal menghubungi server. Periksa koneksi internet/DNS perangkat Anda.")
            }
    }

    private fun resolveUserAfterEmailLogin(
        firestore: FirebaseFirestore,
        authInstance: FirebaseAuth,
        email: String,
        uid: String?,
        onSuccess: (Role) -> Unit,
        onError: (String) -> Unit
    ) {
        val usersCol = firestore.collection(FirestoreCollections.USERS)
        usersCol.whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                val doc = snapshot.documents.firstOrNull()
                if (doc != null) {
                    handleResolvedUserDocument(doc, authInstance, onSuccess, onError)
                } else if (!uid.isNullOrBlank()) {
                    usersCol.whereEqualTo("uid", uid)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { uidSnapshot ->
                            val uidDoc = uidSnapshot.documents.firstOrNull()
                            if (uidDoc != null) {
                                handleResolvedUserDocument(uidDoc, authInstance, onSuccess, onError)
                            } else {
                                runCatching { authInstance.signOut() }
                                onError("Profil akun tidak ditemukan di database.")
                            }
                        }
                        .addOnFailureListener {
                            runCatching { authInstance.signOut() }
                            onError("Gagal memuat profil akun. Periksa koneksi internet Anda.")
                        }
                } else {
                    runCatching { authInstance.signOut() }
                    onError("Profil akun tidak ditemukan di database.")
                }
            }
            .addOnFailureListener {
                runCatching { authInstance.signOut() }
                onError("Gagal memuat profil akun. Periksa koneksi internet Anda.")
            }
    }

    private fun handleResolvedUserDocument(
        doc: DocumentSnapshot,
        authInstance: FirebaseAuth,
        onSuccess: (Role) -> Unit,
        onError: (String) -> Unit
    ) {
        if (doc.getBoolean("is_active") == false) {
            runCatching { authInstance.signOut() }
            onError("Akun Anda dinonaktifkan. Hubungi Owner.")
            return
        }
        val role = doc.toRole()
        if (role == null) {
            runCatching { authInstance.signOut() }
            onError("Peran akun tidak valid di database.")
            return
        }
        onSuccess(role)
    }

    private fun DocumentSnapshot.toRole(): Role? = Role.fromString(getString("role"))

    private fun isEmail(input: String): Boolean {
        return emailRegex.matches(input)
    }

    private fun signInWithEmail(
        authInstance: FirebaseAuth,
        email: String,
        password: String,
        onSuccess: (uid: String?) -> Unit,
        onError: (String) -> Unit
    ) {
        authInstance.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { authResult ->
                onSuccess(authResult.user?.uid)
            }
            .addOnFailureListener { exception ->
                val isNetworkError = exception is FirebaseNetworkException ||
                    exception.cause?.javaClass?.simpleName?.contains("UnknownHost") == true ||
                    exception.message?.contains("network", ignoreCase = true) == true
                if (isNetworkError) {
                    onError("Gagal terhubung ke server. Periksa koneksi internet/DNS perangkat Anda.")
                } else {
                    onError("Email/Kode Login atau password salah.")
                }
            }
    }

    /**
     * Creates a new Firebase Auth account using a secondary FirebaseApp instance so the
     * currently signed-in Owner session is never replaced or signed out.
     */
    open suspend fun registerUserAccount(email: String, password: String): Result<String> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(isEmail(cleanEmail)) { "Format email tidak valid: $cleanEmail" }
        val primaryApp = runCatching { FirebaseApp.getInstance() }.getOrNull()
            ?: throw IllegalStateException("Firebase belum terinisialisasi.")
        val secondaryAppName = "SecondaryRegistrationApp"
        val secondaryApp = runCatching { FirebaseApp.getInstance(secondaryAppName) }.getOrElse {
            FirebaseApp.initializeApp(primaryApp.applicationContext, primaryApp.options, secondaryAppName)
        }
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        try {
            val result = secondaryAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val uid = result.user?.uid ?: throw IllegalStateException("UID akun baru tidak diterima dari Firebase Auth.")
            uid
        } catch (e: FirebaseAuthUserCollisionException) {
            throw IllegalStateException("Email $cleanEmail sudah terdaftar di Firebase Auth.", e)
        } catch (e: FirebaseAuthWeakPasswordException) {
            throw IllegalArgumentException("Kata sandi terlalu lemah (minimal 6 karakter).", e)
        } catch (e: FirebaseNetworkException) {
            throw IllegalStateException("Gagal menghubungi Firebase Auth. Periksa koneksi internet Anda.", e)
        } finally {
            runCatching { secondaryAuth.signOut() }
        }
    }

    open suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(isEmail(cleanEmail)) { "Masukkan alamat email yang valid." }
        val currentAuth = auth ?: throw IllegalStateException("Layanan autentikasi tidak tersedia.")
        try {
            currentAuth.sendPasswordResetEmail(cleanEmail).await()
        } catch (_: FirebaseAuthInvalidUserException) {
            // Swallow unknown-account errors so the UI always returns a generic response (anti-enumeration).
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            throw IllegalArgumentException("Format alamat email tidak valid.", e)
        } catch (e: FirebaseTooManyRequestsException) {
            throw IllegalStateException("Terlalu banyak permintaan. Coba beberapa saat lagi.", e)
        } catch (e: FirebaseNetworkException) {
            throw IllegalStateException("Gagal terhubung ke server. Periksa koneksi internet Anda.", e)
        }
    }

    open suspend fun updatePassword(currentPassword: String, newPassword: String): Result<Unit> = runCatching {
        require(currentPassword.isNotBlank()) { "Kata sandi saat ini wajib diisi." }
        require(newPassword.length >= 6) { "Kata sandi baru minimal 6 karakter." }
        require(newPassword != currentPassword) {
            "Kata sandi baru tidak boleh sama dengan kata sandi saat ini."
        }
        val currentUser = auth?.currentUser
            ?: throw IllegalStateException("Sesi Firebase Auth tidak aktif. Silakan login ulang.")
        val email = currentUser.email
            ?: throw IllegalStateException("Email akun tidak ditemukan.")
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        try {
            currentUser.reauthenticate(credential).await()
            currentUser.updatePassword(newPassword).await()
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            throw IllegalArgumentException("Kata sandi saat ini salah.", e)
        } catch (e: FirebaseAuthWeakPasswordException) {
            throw IllegalArgumentException("Kata sandi baru terlalu lemah (minimal 6 karakter).", e)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            throw IllegalStateException("Sesi terlalu lama. Silakan keluar dan masuk kembali.", e)
        } catch (e: FirebaseTooManyRequestsException) {
            throw IllegalStateException("Terlalu banyak percobaan. Coba beberapa saat lagi.", e)
        } catch (e: FirebaseNetworkException) {
            throw IllegalStateException("Gagal terhubung ke server. Periksa koneksi internet Anda.", e)
        }
    }
}
