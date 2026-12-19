package com.krietiva.com.core.di

import com.krietiva.com.core.location.UserCurrencyProvider
import com.krietiva.com.core.network.KtorClientFactory
import com.krietiva.com.core.offline.MediaCacheManager
import com.krietiva.com.core.offline.OfflineActionQueue
import com.krietiva.com.core.offline.OfflineModeGuard
import com.krietiva.com.core.security.DatabaseEncryption
import com.krietiva.com.core.security.DataIntegrityChecker
import com.krietiva.com.core.security.FinancialTransactionSecurity
import com.krietiva.com.core.security.SecurityManager
import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.security.DeviceSecurity
import com.krietiva.com.core.session.SessionManager
import com.krietiva.feature.auth.di.authModule
import com.krietiva.feature.contests.di.contestsModule
import com.krietiva.feature.feed.di.feedModule
import com.krietiva.feature.shorts.di.shortsModule
import com.krietiva.feature.wallet.di.walletModule
import com.krietiva.feature.profile.di.profileModule
import com.krietiva.feature.shop.di.shopModule
import com.krietiva.feature.analytics.di.analyticsModule
import com.krietiva.feature.comments.di.commentsModule
import com.krietiva.feature.marketplace.di.marketplaceModule
import com.krietiva.feature.explore.di.exploreModule
import com.krietiva.com.core.network.WebSocketService
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module

expect fun platformModule(): Module
expect fun getShareManager(): com.krietiva.com.core.util.ShareManager

val coreModule = module {
    single<HttpClient> { KtorClientFactory.create(get<TokenManager>(), get<DeviceSecurity>(), get<SessionManager>()) }
    single { WebSocketService(get(), get()) }
    single { com.krietiva.com.core.network.R2Uploader(get()) }
    single { com.krietiva.com.core.network.R2MediaUploader(get()) }
    single<com.krietiva.com.core.upload.UploadApi> { com.krietiva.com.core.upload.UploadApiImpl(get()) }
    single { SessionManager() }
    single { UserCurrencyProvider(get(), get()) }
    single<com.krietiva.com.core.util.ShareManager> { getShareManager() }
    
    // Offline support
    single { CoroutineScope(SupervisorJob()) }
    single { OfflineModeGuard() }
    single<OfflineActionQueue> { OfflineActionQueue(get(), get(), get()) }
    
    // Security
    single { DatabaseEncryption(get()) }
    single { DataIntegrityChecker(get()) }
    single { FinancialTransactionSecurity() }
    single { SecurityManager(get(), get(), get(), get()) }
}

val appModules: List<Module>
    get() = listOf(
        platformModule(),  // LocationProvider lives here (platform-specific)
        walletModule,      // WalletRepository must be available before coreModule's UserCurrencyProvider
        coreModule,
        authModule,
        shortsModule,
        feedModule,
        contestsModule,
        profileModule,
        shopModule,
        analyticsModule,
        commentsModule,
        exploreModule,
        com.krietiva.feature.chat.di.chatModule,
        com.krietiva.feature.stories.di.storiesModule,
        com.krietiva.feature.sponsored.di.sponsoredModule,
        marketplaceModule,
    )
