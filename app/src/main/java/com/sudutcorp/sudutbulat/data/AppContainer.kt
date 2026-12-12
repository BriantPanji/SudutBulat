package com.sudutcorp.sudutbulat.data

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sudutcorp.sudutbulat.BuildConfig
import com.sudutcorp.sudutbulat.core.notification.CriticalPushNotifier
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.local.AiChatLocalStore
import com.sudutcorp.sudutbulat.data.local.DataStoreNotificationToastStore
import com.sudutcorp.sudutbulat.data.local.DataStorePushNotificationStore
import com.sudutcorp.sudutbulat.data.local.FileAiChatLocalStore
import com.sudutcorp.sudutbulat.data.local.InMemoryAiChatLocalStore
import com.sudutcorp.sudutbulat.data.local.InMemoryNotificationToastStore
import com.sudutcorp.sudutbulat.data.local.InMemoryPushNotificationStore
import com.sudutcorp.sudutbulat.data.local.NotificationToastStore
import com.sudutcorp.sudutbulat.data.local.PushNotificationStore
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.remote.DailyReportRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.MaterialCategoryRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.MaterialDistributionRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.MaterialRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.NotificationRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.OutletRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.ProductRemoteDataSource
import com.sudutcorp.sudutbulat.data.remote.UserRemoteDataSource
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialCategoryRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.ProductRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import com.sudutcorp.sudutbulat.feature.aichat.AiAnalyticsEngine
import com.sudutcorp.sudutbulat.feature.aichat.AiChatAssistantClient
import com.sudutcorp.sudutbulat.feature.aichat.AiChatViewModel
import com.sudutcorp.sudutbulat.feature.aichat.FirestoreBusinessSnapshotProvider
import com.sudutcorp.sudutbulat.feature.aichat.GeminiAiChatClient
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseViewModel
import com.sudutcorp.sudutbulat.feature.notification.NotificationViewModel
import com.sudutcorp.sudutbulat.feature.outlet.OutletViewModel
import com.sudutcorp.sudutbulat.feature.owner.OwnerViewModel
import com.sudutcorp.sudutbulat.feature.profile.ProfileViewModel
import com.sudutcorp.sudutbulat.feature.stock.CatalogViewModel
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Dependency container providing single-point manual dependency injection.
 */
interface AppContainer {
    val authRepository: AuthRepository
    val userRepository: UserRepository
    val outletRepository: OutletRepository
    val materialCategoryRepository: MaterialCategoryRepository
    val materialRepository: MaterialRepository
    val productRepository: ProductRepository
    val materialDistributionRepository: MaterialDistributionRepository
    val dailyReportRepository: DailyReportRepository
    val notificationRepository: NotificationRepository
    val notificationToastStore: NotificationToastStore
    val pushNotificationStore: PushNotificationStore
    val criticalPushNotifier: CriticalPushNotifier?
    val aiChatLocalStore: AiChatLocalStore
    val viewModelFactory: ViewModelProvider.Factory
}

/**
 * Default implementation of [AppContainer] that instantiates remote data sources
 * and injects them into repositories.
 */
class DefaultAppContainer(
    private val context: Context? = null
) : AppContainer {
    // Remote Data Sources (lazy loaded)
    private val userRemoteDataSource by lazy { UserRemoteDataSource() }
    private val outletRemoteDataSource by lazy { OutletRemoteDataSource() }
    private val materialCategoryRemoteDataSource by lazy { MaterialCategoryRemoteDataSource() }
    private val materialRemoteDataSource by lazy { MaterialRemoteDataSource() }
    private val productRemoteDataSource by lazy { ProductRemoteDataSource() }
    private val materialDistributionRemoteDataSource by lazy { MaterialDistributionRemoteDataSource() }
    private val dailyReportRemoteDataSource by lazy { DailyReportRemoteDataSource() }
    private val notificationRemoteDataSource by lazy { NotificationRemoteDataSource() }
    private val cloudinaryMediaUploader by lazy { CloudinaryMediaUploader() }

    // Repositories
    override val authRepository: AuthRepository by lazy {
        AuthRepository()
    }

    override val userRepository: UserRepository by lazy {
        UserRepository(userRemoteDataSource)
    }

    override val outletRepository: OutletRepository by lazy {
        OutletRepository(outletRemoteDataSource)
    }

    override val materialCategoryRepository: MaterialCategoryRepository by lazy {
        MaterialCategoryRepository(materialCategoryRemoteDataSource)
    }

    override val materialRepository: MaterialRepository by lazy {
        MaterialRepository(materialRemoteDataSource)
    }

    override val productRepository: ProductRepository by lazy {
        ProductRepository(productRemoteDataSource)
    }

    override val materialDistributionRepository: MaterialDistributionRepository by lazy {
        MaterialDistributionRepository(materialDistributionRemoteDataSource)
    }

    override val dailyReportRepository: DailyReportRepository by lazy {
        DailyReportRepository(dailyReportRemoteDataSource)
    }

    override val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(notificationRemoteDataSource)
    }

    override val notificationToastStore: NotificationToastStore by lazy {
        if (context != null) {
            DataStoreNotificationToastStore(context)
        } else {
            InMemoryNotificationToastStore()
        }
    }

    override val pushNotificationStore: PushNotificationStore by lazy {
        if (context != null) {
            DataStorePushNotificationStore(context)
        } else {
            InMemoryPushNotificationStore()
        }
    }

    override val criticalPushNotifier: CriticalPushNotifier? by lazy {
        context?.let { CriticalPushNotifier(it) }
    }

    override val aiChatLocalStore: AiChatLocalStore by lazy {
        if (context != null) {
            FileAiChatLocalStore(context)
        } else {
            InMemoryAiChatLocalStore()
        }
    }

    private val aiChatAssistantClient: AiChatAssistantClient by lazy {
        val snapshotProvider = FirestoreBusinessSnapshotProvider(
            outletRepository = outletRepository,
            materialRepository = materialRepository,
            productRepository = productRepository,
            dailyReportRepository = dailyReportRepository,
            distributionRepository = materialDistributionRepository
        )
        GeminiAiChatClient(
            apiKey = BuildConfig.GEMINI_API_KEY,
            snapshotProvider = snapshotProvider,
            analyticsEngine = AiAnalyticsEngine()
        )
    }

    private val streamComputeDispatcher: CoroutineContext =
        if (context != null) Dispatchers.Default else EmptyCoroutineContext

    override val viewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                OwnerViewModel(
                    outletRepository = outletRepository,
                    userRepository = userRepository,
                    dailyReportRepository = dailyReportRepository,
                    materialRepository = materialRepository,
                    productRepository = productRepository,
                    materialDistributionRepository = materialDistributionRepository,
                    authRepository = authRepository,
                    notificationRepository = notificationRepository,
                    mediaUploader = cloudinaryMediaUploader,
                    computeDispatcher = streamComputeDispatcher
                )
            }
            initializer {
                WarehouseViewModel(
                    outletRepository = outletRepository,
                    materialRepository = materialRepository,
                    distributionRepository = materialDistributionRepository,
                    userRepository = userRepository,
                    authRepository = authRepository,
                    notificationRepository = notificationRepository,
                    computeDispatcher = streamComputeDispatcher
                )
            }
            initializer {
                CatalogViewModel(
                    materialRepository = materialRepository,
                    materialCategoryRepository = materialCategoryRepository,
                    productRepository = productRepository,
                    mediaUploader = cloudinaryMediaUploader
                )
            }
            initializer {
                OutletViewModel(
                    outletRepository = outletRepository,
                    userRepository = userRepository,
                    materialRepository = materialRepository,
                    productRepository = productRepository,
                    distributionRepository = materialDistributionRepository,
                    dailyReportRepository = dailyReportRepository,
                    authRepository = authRepository,
                    mediaUploader = cloudinaryMediaUploader,
                    notificationRepository = notificationRepository,
                    computeDispatcher = streamComputeDispatcher
                )
            }
            initializer {
                ProfileViewModel(
                    userRepository = userRepository,
                    authRepository = authRepository,
                    mediaUploader = cloudinaryMediaUploader
                )
            }
            initializer {
                NotificationViewModel(
                    notificationRepository = notificationRepository,
                    userRepository = userRepository,
                    authRepository = authRepository,
                    toastStore = notificationToastStore,
                    pushStore = pushNotificationStore,
                    onDispatchCriticalPush = { evaluation ->
                        criticalPushNotifier?.dispatch(evaluation)
                    }
                )
            }
            initializer {
                AiChatViewModel(
                    assistantClient = aiChatAssistantClient,
                    localStore = aiChatLocalStore
                )
            }
        }
    }
}
