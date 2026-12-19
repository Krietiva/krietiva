package com.krietiva.feature.analytics.di

import com.krietiva.feature.analytics.data.remote.AnalyticsApi
import com.krietiva.feature.analytics.data.repository.AnalyticsRepositoryImpl
import com.krietiva.feature.analytics.domain.repository.AnalyticsRepository
import com.krietiva.feature.analytics.presentation.viewmodel.AnalyticsViewModel
import org.koin.dsl.module

val analyticsModule = module {
    single { AnalyticsApi(get()) }
    single<AnalyticsRepository> { AnalyticsRepositoryImpl(get()) }
    factory { AnalyticsViewModel(get()) }
}
