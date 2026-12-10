package com.sudutcorp.sudutbulat.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.remote.FirestoreMappers.toFirestoreMap
import com.sudutcorp.sudutbulat.data.remote.FirestoreMappers.toUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

open class UserRemoteDataSource(
    firestore: FirebaseFirestore? = null
) {
    private val db: FirebaseFirestore? by lazy {
        firestore ?: runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    private val usersCollection
        get() = db?.collection(FirestoreCollections.USERS)

    private val loginCodesCollection
        get() = db?.collection(FirestoreCollections.LOGIN_CODES)

    private val userRolesCollection
        get() = db?.collection(FirestoreCollections.USER_ROLES)

    private suspend fun resolveAuthUid(userId: String): String {
        val col = usersCollection ?: return userId
        val snapshot = runCatching { col.document(userId).get().await() }.getOrNull()
        return snapshot?.getString("uid")?.takeIf { it.isNotBlank() } ?: userId
    }

    private fun User.toUserRoleMap(): Map<String, Any?> = mapOf(
        "role" to role.firestoreValue,
        "is_active" to isActive,
        "outlet_id" to outletId,
        "user_id" to id
    )

    open suspend fun getUserById(userId: String): Result<User?> = runCatching {
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val snapshot = col.document(userId).get().await()
        if (snapshot.exists()) snapshot.toUser() else null
    }

    open fun getUserFlow(userId: String): Flow<User?> = callbackFlow {
        val col = usersCollection
        if (col == null) {
            close(IllegalStateException("Layanan Firestore tidak tersedia."))
            return@callbackFlow
        }

        val registration = col.document(userId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val parsed = snapshot?.takeIf { it.exists() }?.toUser()
            trySend(parsed)
        }

        awaitClose { registration.remove() }
    }

    open fun getAllUsersFlow(): Flow<List<User>> = callbackFlow {
        val col = usersCollection
        if (col == null) {
            close(IllegalStateException("Layanan Firestore tidak tersedia."))
            return@callbackFlow
        }

        val registration = col.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val users = snapshot?.documents?.map { it.toUser() } ?: emptyList()
            trySend(users)
        }

        awaitClose { registration.remove() }
    }

    open suspend fun getAllUsers(): Result<List<User>> = runCatching {
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val snapshot = col.get().await()
        snapshot.documents.map { it.toUser() }
    }

    open suspend fun getUsersByRole(role: Role): Result<List<User>> = runCatching {
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val snapshot = col.whereIn("role", listOf(role.firestoreValue, role.name)).get().await()
        snapshot.documents.map { it.toUser() }
    }

    open suspend fun getUsersByOutlet(outletId: String): Result<List<User>> = runCatching {
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val snapshot = col.whereEqualTo("outlet_id", outletId).get().await()
        snapshot.documents.map { it.toUser() }
    }

    open suspend fun saveUser(user: User): Result<Unit> = runCatching {
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val loginCodes = loginCodesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val docRef = if (user.id.isNotBlank()) col.document(user.id) else col.document()
        val dataToSave = if (user.id.isBlank()) user.copy(id = docRef.id) else user
        val batch = firestore.batch()
        batch.set(docRef, dataToSave.toFirestoreMap())
        val cleanEmail = dataToSave.email.trim().lowercase()
        if (cleanEmail.isNotBlank()) {
            batch.set(loginCodes.document(dataToSave.id.lowercase()), mapOf("email" to cleanEmail))
        }
        batch.set(userRoles.document(dataToSave.uid), dataToSave.toUserRoleMap())
        batch.commit().await()
    }

    open suspend fun updateUser(user: User): Result<Unit> = runCatching {
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val loginCodes = loginCodesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        require(user.id.isNotBlank()) { "User ID tidak boleh kosong saat memperbarui data." }
        val batch = firestore.batch()
        batch.set(col.document(user.id), user.toFirestoreMap())
        val cleanEmail = user.email.trim().lowercase()
        if (cleanEmail.isNotBlank()) {
            batch.set(loginCodes.document(user.id.lowercase()), mapOf("email" to cleanEmail))
        }
        batch.set(userRoles.document(user.uid), user.toUserRoleMap())
        batch.commit().await()
    }

    open suspend fun setUserActive(userId: String, isActive: Boolean): Result<Unit> = runCatching {
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val authUid = resolveAuthUid(userId)
        val batch = firestore.batch()
        batch.update(col.document(userId), "is_active", isActive)
        batch.set(userRoles.document(authUid), mapOf("is_active" to isActive, "user_id" to userId), SetOptions.merge())
        batch.commit().await()
    }

    open suspend fun assignUsersToOutlet(userIds: List<String>, outletId: String): Result<Unit> = runCatching {
        if (userIds.isEmpty()) return@runCatching
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val validIds = userIds.filter { it.isNotBlank() }
        val authUids = validIds.associateWith { resolveAuthUid(it) }
        val batch = firestore.batch()
        validIds.forEach { userId ->
            batch.update(col.document(userId), "outlet_id", outletId)
            batch.set(
                userRoles.document(authUids.getValue(userId)),
                mapOf("outlet_id" to outletId, "user_id" to userId),
                SetOptions.merge()
            )
        }
        batch.commit().await()
    }

    open suspend fun updateOutletStaffAssignments(
        outletId: String,
        addUserIds: List<String>,
        removeUserIds: List<String>
    ): Result<Unit> = runCatching {
        if (addUserIds.isEmpty() && removeUserIds.isEmpty()) return@runCatching
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val validAdds = addUserIds.filter { it.isNotBlank() }
        val validRemoves = removeUserIds.filter { it.isNotBlank() }
        val authUids = (validAdds + validRemoves).distinct().associateWith { resolveAuthUid(it) }
        val batch = firestore.batch()
        validAdds.forEach { userId ->
            batch.update(col.document(userId), "outlet_id", outletId)
            batch.set(
                userRoles.document(authUids.getValue(userId)),
                mapOf("outlet_id" to outletId, "user_id" to userId),
                SetOptions.merge()
            )
        }
        validRemoves.forEach { userId ->
            batch.update(col.document(userId), "outlet_id", null)
            batch.set(
                userRoles.document(authUids.getValue(userId)),
                mapOf("outlet_id" to null, "user_id" to userId),
                SetOptions.merge()
            )
        }
        batch.commit().await()
    }

    open suspend fun setUserOutlet(userId: String, outletId: String?): Result<Unit> = runCatching {
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val userRoles = userRolesCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val authUid = resolveAuthUid(userId)
        val batch = firestore.batch()
        batch.update(col.document(userId), "outlet_id", outletId)
        batch.set(
            userRoles.document(authUid),
            mapOf("outlet_id" to outletId, "user_id" to userId),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    open suspend fun updateUserPhoto(userId: String, photoUrl: String?): Result<Unit> = runCatching {
        require(userId.isNotBlank()) { "User ID tidak boleh kosong saat memperbarui foto profil." }
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        col.document(userId).set(
            mapOf("photo_url" to photoUrl?.takeIf { it.isNotBlank() }),
            SetOptions.merge()
        ).await()
    }

    open suspend fun updateUserProfile(
        userId: String,
        name: String,
        phone: String?
    ): Result<Unit> = runCatching {
        require(userId.isNotBlank()) { "User ID tidak boleh kosong saat memperbarui profil." }
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Nama lengkap wajib diisi." }
        val cleanPhone = phone?.trim()?.takeIf { it.isNotBlank() }
        val col = usersCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        col.document(userId).set(
            mapOf(
                "name" to cleanName,
                "phone" to cleanPhone
            ),
            SetOptions.merge()
        ).await()
    }
}
