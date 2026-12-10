package com.sudutcorp.sudutbulat.core.notification

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.sudutcorp.sudutbulat.SudutBulatApplication
import com.sudutcorp.sudutbulat.data.DefaultAppContainer
import com.sudutcorp.sudutbulat.data.auth.SessionVerificationResult
import com.sudutcorp.sudutbulat.feature.notification.buildToastScopeKey
import com.sudutcorp.sudutbulat.feature.notification.evaluateCriticalPushes
import com.sudutcorp.sudutbulat.feature.notification.filterNotificationsForContext
import java.util.concurrent.TimeUnit

/**
 * Periodic background sync (15-min Android minimum) for Spark Plan push notifications
 * when the app process is closed.
 * shortcut: relies on WorkManager 15-min polling; upgrade to FCM + Cloud Functions if Blaze Plan is enabled.
 */
class CriticalNotificationSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!CriticalPushNotifier.canPostNotifications(applicationContext)) {
            return Result.success()
        }

        runCatching { FirebaseApp.initializeApp(applicationContext) }

        val container = (applicationContext as? SudutBulatApplication)?.container
            ?: DefaultAppContainer(applicationContext)

        if (!container.authRepository.isUserLoggedIn()) {
            return Result.success()
        }

        val session = container.authRepository.verifyActiveSession()
        val authenticated = session as? SessionVerificationResult.Authenticated
            ?: return Result.success()

        val notifications = container.notificationRepository.getRecentNotificationsOnce()
            .getOrElse { e ->
                Log.w(TAG, "Gagal memuat notifikasi di background", e)
                return Result.retry()
            }

        val users = container.userRepository.getAllUsers().getOrDefault(emptyList())
        val currentUser = users.firstOrNull {
            !authenticated.email.isNullOrBlank() &&
                it.email.equals(authenticated.email, ignoreCase = true)
        }

        val filtered = filterNotificationsForContext(
            notifications = notifications,
            role = authenticated.role,
            currentUser = currentUser
        )

        val scopeKey = buildToastScopeKey(authenticated.email, authenticated.role)
        val pushStore = container.pushNotificationStore
        val alreadyPushedIds = pushStore.getPushedIds(scopeKey)
        val anomalyState = pushStore.getAnomalyAlertState(scopeKey)

        val evaluation = evaluateCriticalPushes(
            filteredNotifications = filtered,
            role = authenticated.role,
            alreadyPushedIds = alreadyPushedIds,
            anomalyAlertState = anomalyState
        )

        if (evaluation.directPushes.isNotEmpty()) {
            pushStore.markPushed(scopeKey, evaluation.directPushes.map { it.id }.toSet())
        }
        if (evaluation.nextAnomalyAlertState != anomalyState) {
            pushStore.saveAnomalyAlertState(scopeKey, evaluation.nextAnomalyAlertState)
        }
        if (evaluation.hasPushToDispatch) {
            val notifier = container.criticalPushNotifier ?: CriticalPushNotifier(applicationContext)
            notifier.dispatch(evaluation)
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "CriticalNotifWorker"
    }
}

object CriticalNotificationWorkScheduler {
    private const val UNIQUE_WORK_NAME = "sudutbulat_critical_notification_sync"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<CriticalNotificationSyncWorker>(
            15,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
