package com.sudutcorp.sudutbulat.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.remote.FirestoreMappers.toAppNotification
import com.sudutcorp.sudutbulat.data.remote.FirestoreMappers.toFirestoreMap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

open class NotificationRemoteDataSource(
    firestore: FirebaseFirestore? = null
) {
    private val db: FirebaseFirestore? by lazy {
        firestore ?: runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    private val notificationsCollection
        get() = db?.collection(FirestoreCollections.NOTIFICATIONS)

    open fun getNotificationsFlow(): Flow<List<AppNotification>> = callbackFlow {
        val col = notificationsCollection
        if (col == null) {
            close(IllegalStateException("Layanan Firestore tidak tersedia."))
            return@callbackFlow
        }

        val registration = col
            .orderBy("created_at", Query.Direction.DESCENDING)
            .limit(150)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.map { it.toAppNotification() }
                    ?.sortedByDescending { it.createdAt.seconds }
                    ?: emptyList()
                trySend(list)
            }

        awaitClose { registration.remove() }
    }

    open suspend fun getRecentNotificationsOnce(): Result<List<AppNotification>> = runCatching {
        val col = notificationsCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val snapshot = col
            .orderBy("created_at", Query.Direction.DESCENDING)
            .limit(150)
            .get()
            .await()
        snapshot.documents
            .map { it.toAppNotification() }
            .sortedByDescending { it.createdAt.seconds }
    }

    open suspend fun createNotification(notification: AppNotification): Result<String> = runCatching {
        val col = notificationsCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val docRef = if (notification.id.isNotBlank()) col.document(notification.id) else col.document()
        val dataToSave = if (notification.id.isBlank()) notification.copy(id = docRef.id) else notification
        docRef.set(dataToSave.toFirestoreMap()).await()
        docRef.id
    }

    open suspend fun createNotifications(notifications: List<AppNotification>): Result<Unit> = runCatching {
        if (notifications.isEmpty()) return@runCatching
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = notificationsCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val batch = firestore.batch()
        notifications.forEach { notif ->
            val docRef = if (notif.id.isNotBlank()) col.document(notif.id) else col.document()
            val dataToSave = if (notif.id.isBlank()) notif.copy(id = docRef.id) else notif
            batch.set(docRef, dataToSave.toFirestoreMap())
        }
        batch.commit().await()
    }

    open suspend fun markAsRead(notificationId: String): Result<Unit> = runCatching {
        require(notificationId.isNotBlank()) { "ID notifikasi tidak boleh kosong." }
        val col = notificationsCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        col.document(notificationId).update("is_read", true).await()
    }

    open suspend fun markAllAsRead(notificationIds: List<String>): Result<Unit> = runCatching {
        val cleanIds = notificationIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return@runCatching
        val firestore = db ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        val col = notificationsCollection ?: throw IllegalStateException("Layanan Firestore tidak tersedia.")
        // Firestore batch limit is 500 writes
        cleanIds.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.update(col.document(id), "is_read", true)
            }
            batch.commit().await()
        }
    }
}
