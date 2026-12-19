package com.krietiva.feature.shop.di

import com.krietiva.com.core.security.AppConfig
import com.krietiva.feature.shop.data.local.ProductLocalDataSource
import com.krietiva.feature.shop.data.remote.ShopApi
import com.krietiva.feature.shop.data.remote.ShopWebSocketManager
import com.krietiva.feature.shop.data.repository.ShopRepositoryImpl
import com.krietiva.feature.shop.domain.repository.ShopRepository
import com.krietiva.feature.shop.presentation.viewmodel.CreateListingViewModel
import com.krietiva.feature.shop.presentation.viewmodel.ProductDetailViewModel
import com.krietiva.feature.shop.presentation.viewmodel.ShopListViewModel
import org.koin.dsl.module

val shopModule = module {
    single { ShopApi(get()) }
    single { ProductLocalDataSource(get()) }
    single { ShopWebSocketManager(get(), "http://${AppConfig.RAILWAY_URL}") }
    single<ShopRepository> { ShopRepositoryImpl(get(), get(), get()) }

    factory { ShopListViewModel(get(), get()) }
    factory { (productId: String) -> ProductDetailViewModel(productId, get()) }
    factory { CreateListingViewModel(get(), get(), get()) }
}
