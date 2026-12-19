package com.krietiva.feature.auth.di

import com.krietiva.feature.auth.data.remote.AuthApi
import com.krietiva.feature.auth.data.repository.AuthRepositoryImpl
import com.krietiva.feature.auth.domain.repository.AuthRepository
import com.krietiva.feature.auth.presentation.viewmodel.AuthViewModel
import com.krietiva.feature.auth.presentation.viewmodel.RegisterViewModel
import org.koin.dsl.module

val authModule = module {
    single { AuthApi(get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get(), get(), get(), get()) }
    
    // ViewModels (in Koin Core for Voyager, we define as factory)
    factory { AuthViewModel(get()) }
    factory { RegisterViewModel(get(), get()) }
}
