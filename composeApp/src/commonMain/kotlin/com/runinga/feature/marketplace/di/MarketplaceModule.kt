package com.krietiva.feature.marketplace.di

import com.krietiva.feature.marketplace.data.remote.MarketplaceApiService
import com.krietiva.feature.marketplace.data.repository.MarketplaceRepositoryImpl
import com.krietiva.feature.marketplace.domain.repository.MarketplaceRepository
import com.krietiva.feature.marketplace.presentation.viewmodel.*
import org.koin.dsl.module

val marketplaceModule = module {
    single { MarketplaceApiService(get()) }
    single<MarketplaceRepository> { MarketplaceRepositoryImpl(get()) }
    factory { InfluencerSearchViewModel(get()) }
    factory { CampaignListViewModel(get()) }
    factory { CreateCampaignViewModel(get()) }
    factory { CampaignApplicationsViewModel(get()) }
    factory { SponsorContestViewModel(get()) }
    factory { GamificationViewModel(get()) }
    factory { (influencerId: String) -> SocialMediaManagementViewModel(influencerId, get()) }
}
