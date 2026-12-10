package com.sudutcorp.sudutbulat.data.repository

import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.remote.NotificationRemoteDataSource
import kotlinx.coroutines.flow.Flow

open class NotificationRepository(
    private val remoteDataSource: NotificationRemoteDataSource = NotificationRemoteDataSource()
) {
    open fun getNotificationsFlow(): Flow<List<AppNotification>> =
        remoteDataSource.getNotificationsFlow()

    open suspend fun getRecentNotificationsOnce(): Result<List<AppNotification>> =
        remoteDataSource.getRecentNotificationsOnce()

    open suspend fun createNotification(notification: AppNotification): Result<String> =
        remoteDataSource.createNotification(notification)

    open suspend fun createNotifications(notifications: List<AppNotification>): Result<Unit> =
        remoteDataSource.createNotifications(notifications)

    open suspend fun markAsRead(notificationId: String): Result<Unit> =
        remoteDataSource.markAsRead(notificationId)

    open suspend fun markAllAsRead(notificationIds: List<String>): Result<Unit> =
        remoteDataSource.markAllAsRead(notificationIds)
}
