package com.krietiva.com.core.di

import com.krietiva.com.core.location.LocationProvider
import com.krietiva.com.core.oauth.AndroidOAuthBrowser
import com.krietiva.com.core.oauth.OAuthBrowser
import com.krietiva.com.core.offline.MediaCacheManager
import com.krietiva.com.core.security.AndroidDeviceSecurity
import com.krietiva.com.core.security.AndroidTokenManager
import com.krietiva.com.core.security.DeviceSecurity
import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.security.BiometricAuthenticator
import com.krietiva.com.core.security.AndroidBiometricAuthenticator
import com.krietiva.com.core.security.SecureKeyStorage
import com.krietiva.com.core.security.AndroidSecureKeyStorage
import com.krietiva.com.security.DeviceSecurityChecker
import com.krietiva.db.KrietivaDatabase
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import android.content.Context
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    // SQLDelight Database
    single<KrietivaDatabase> { 
        KrietivaDatabase(
            driver = AndroidSqliteDriver(
                schema = KrietivaDatabase.Schema,
                context = androidContext(),
                name = "krietiva.db"
            )
        )
    }
    
    single<TokenManager> { AndroidTokenManager(androidContext()) }
    single<DeviceSecurity> { AndroidDeviceSecurity(androidContext()) }
    single { LocationProvider(androidContext()) }
    single<OAuthBrowser> { AndroidOAuthBrowser(androidContext()) }
    single<BiometricAuthenticator> { AndroidBiometricAuthenticator(androidContext()) }
    single<SecureKeyStorage> { AndroidSecureKeyStorage(androidContext()) }
    single { DeviceSecurityChecker(androidContext()) }
    single { MediaCacheManager(androidContext()) }
    single { com.krietiva.com.core.upload.VideoCompressor(androidContext()) }
}

actual fun getShareManager(): com.krietiva.com.core.util.ShareManager {
    return com.krietiva.com.core.util.AndroidShareManager(org.koin.core.context.GlobalContext.get().get())
}
