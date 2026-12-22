package com.krietiva.com.core.di

import com.krietiva.com.core.location.LocationProvider
import com.krietiva.com.core.oauth.IOSOAuthBrowser
import com.krietiva.com.core.oauth.OAuthBrowser
import com.krietiva.com.core.offline.MediaCacheManager
import com.krietiva.com.core.security.DeviceSecurity
import com.krietiva.com.core.security.IosDeviceSecurity
import com.krietiva.com.core.security.IosTokenManager
import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.security.BiometricAuthenticator
import com.krietiva.com.core.security.IosBiometricAuthenticator
import com.krietiva.com.core.security.SecureKeyStorage
import com.krietiva.com.core.security.IosSecureKeyStorage
import com.krietiva.com.security.DeviceSecurityChecker
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<TokenManager> { IosTokenManager() }
    single<DeviceSecurity> { IosDeviceSecurity() }
    single { LocationProvider() }
    single<OAuthBrowser> { IOSOAuthBrowser() }
    single<BiometricAuthenticator> { IosBiometricAuthenticator() }
    single<SecureKeyStorage> { IosSecureKeyStorage() }
    single { DeviceSecurityChecker() }
    single { MediaCacheManager() }
    single { com.krietiva.com.core.upload.VideoCompressor() }
}

actual fun getShareManager(): com.krietiva.com.core.util.ShareManager {
    return com.krietiva.com.core.util.IosShareManager()
}
