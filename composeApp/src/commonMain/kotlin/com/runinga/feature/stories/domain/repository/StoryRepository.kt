package com.krietiva.feature.stories.domain.repository

import com.krietiva.com.core.network.NetworkResult
import com.krietiva.feature.stories.domain.model.StoryGroup
import com.krietiva.feature.stories.domain.model.StoryPrivacy

interface StoryRepository {
    suspend fun getFeed(): NetworkResult<List<StoryGroup>>
    
    suspend fun getMyStories(): NetworkResult<List<StoryGroup>>
    
    suspend fun createStory(
        mediaUrl: String,
        mediaType: String,
        text: String?,
        privacy: StoryPrivacy,
        expiresInHours: Int
    ): NetworkResult<Unit>
    
    suspend fun viewStory(storyId: String): NetworkResult<Unit>
    
    suspend fun deleteStory(storyId: String): NetworkResult<Unit>
}
