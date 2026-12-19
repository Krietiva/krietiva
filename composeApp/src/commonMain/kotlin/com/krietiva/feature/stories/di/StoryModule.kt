package com.krietiva.feature.stories.di

import com.krietiva.feature.stories.data.remote.StoryApi
import com.krietiva.feature.stories.data.repository.StoryRepositoryImpl
import com.krietiva.feature.stories.domain.repository.StoryRepository
import com.krietiva.feature.stories.presentation.viewmodel.StoriesViewModel
import org.koin.dsl.module

val storiesModule = module {
    single { StoryApi(get()) }
    single<StoryRepository> { StoryRepositoryImpl(get()) }
    
    factory { StoriesViewModel(get()) }
}
