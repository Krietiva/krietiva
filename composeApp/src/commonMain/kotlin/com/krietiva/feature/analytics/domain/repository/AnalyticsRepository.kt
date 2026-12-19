package com.krietiva.feature.analytics.domain.repository

import com.krietiva.com.core.network.NetworkResult
import com.krietiva.feature.analytics.domain.model.CreatorAnalytics

interface AnalyticsRepository {
    suspend fun getCreatorAnalytics(days: Int = 30): NetworkResult<CreatorAnalytics>
}
