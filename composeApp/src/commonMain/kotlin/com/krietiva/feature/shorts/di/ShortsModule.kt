package com.krietiva.feature.shorts.di

import com.krietiva.feature.shorts.data.local.ShortLocalDataSource
import com.krietiva.feature.shorts.data.remote.ShortsApi
import com.krietiva.feature.shorts.data.repository.ShortsRepositoryImpl
import com.krietiva.feature.shorts.domain.repository.ShortsRepository
import com.krietiva.feature.shorts.presentation.viewmodel.ShortsFeedType
import com.krietiva.feature.shorts.presentation.viewmodel.ShortsViewModel
import org.koin.dsl.module

val shortsModule = module {
    single { ShortsApi(get()) }
    single { ShortLocalDataSource(get()) }
    single<ShortsRepository> { ShortsRepositoryImpl(get(), get(), get()) }
    factory { params -> ShortsViewModel(get(), get(), get(), params.getOrNull<ShortsFeedType>() ?: ShortsFeedType.DISCOVER) }
    factory { com.krietiva.feature.shorts.presentation.viewmodel.CreateShortViewModel(get(), get()) }
}
