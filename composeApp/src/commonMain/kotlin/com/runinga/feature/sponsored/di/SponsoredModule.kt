package com.krietiva.feature.sponsored.di

import com.krietiva.feature.sponsored.data.remote.SponsoredApi
import com.krietiva.feature.sponsored.presentation.SponsoredContentManager
import com.krietiva.feature.sponsored.presentation.viewmodel.BrandDashboardViewModel
import com.krietiva.feature.sponsored.presentation.viewmodel.CampaignAnalyticsViewModel
import com.krietiva.feature.sponsored.presentation.viewmodel.CreateCampaignViewModel
import org.koin.dsl.module

val sponsoredModule = module {
    single { SponsoredApi(get()) }
    single { SponsoredContentManager(get()) }
    factory { BrandDashboardViewModel(get()) }
    factory { (campaignId: String) -> CampaignAnalyticsViewModel(get(), campaignId) }
    factory { CreateCampaignViewModel(get(), get()) }
}
