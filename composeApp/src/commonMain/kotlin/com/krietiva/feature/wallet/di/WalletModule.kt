package com.krietiva.feature.wallet.di

import com.krietiva.com.core.location.LocationProvider
import com.krietiva.feature.wallet.data.remote.WalletApi
import com.krietiva.feature.wallet.data.repository.WalletRepositoryImpl
import com.krietiva.feature.wallet.domain.repository.WalletRepository
import com.krietiva.feature.wallet.presentation.viewmodel.TopupViewModel
import com.krietiva.feature.wallet.presentation.viewmodel.WalletViewModel
import com.krietiva.feature.wallet.presentation.viewmodel.WithdrawViewModel
import org.koin.dsl.module

val walletModule = module {
    single { WalletApi(get()) }
    single<WalletRepository> { WalletRepositoryImpl(get(), get(), get(), get()) }

    factory { WalletViewModel(get(), get()) }
    factory {
        val locationProvider = get<LocationProvider>()
        TopupViewModel(get(), locationProvider.getCurrentCurrency())
    }
    factory {
        com.krietiva.feature.wallet.presentation.viewmodel.WithdrawViewModel(
            walletRepository = get(),
            userCurrency = get<LocationProvider>().getCurrentCurrency(),
            biometricAuthenticator = get(),
            secureKeyStorage = get(),
            tokenManager = get()
        )
    }
    factory {
        com.krietiva.feature.wallet.presentation.withdraw.WithdrawViewModel(
            repository = get(),
            deviceSecurityChecker = get()
        )
    }
}
