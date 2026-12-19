package com.krietiva.feature.feed.di

import com.krietiva.feature.feed.data.remote.FeedApi
import com.krietiva.feature.feed.data.repository.FeedRepositoryImpl
import com.krietiva.feature.feed.domain.repository.FeedRepository
import com.krietiva.feature.feed.presentation.viewmodel.FeedViewModel
import org.koin.dsl.module

val feedModule = module {
    single { FeedApi(get()) }
    single<FeedRepository> { FeedRepositoryImpl(get(), get(), get()) }
    factory { FeedViewModel(get(), get()) }
    factory { com.krietiva.feature.feed.presentation.viewmodel.CreatePostViewModel(get(), get()) }
}
