package com.krietiva.feature.explore.di

import com.krietiva.feature.explore.data.repository.ExploreRepositoryImpl
import com.krietiva.feature.explore.domain.repository.ExploreRepository
import com.krietiva.feature.explore.presentation.viewmodel.ExploreViewModel
import org.koin.dsl.module

val exploreModule = module {
    single<ExploreRepository> { ExploreRepositoryImpl(get()) }
    factory { ExploreViewModel(get()) }
}
