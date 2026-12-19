package com.krietiva.feature.contests.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ContestCreatorDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null
)

@Serializable
data class ContestPrizeDto(
    val prizeKr: Double,
    val platformFeeKr: Double,
    val totalChargedKr: Double
)

@Serializable
data class RequiredActionDto(
    val type: String,
    val targetUrl: String? = null,
    val label: String
)

@Serializable
data class ContestDto(
    val id: String,
    val creator: ContestCreatorDto,
    val title: String,
    val description: String,
    val mediaType: String,
    val contestCategory: String,
    val prizeKr: Double,
    val platformFeeKr: Double,
    val totalChargedKr: Double,
    val rules: List<String>,
    val requiredActions: List<RequiredActionDto>,
    val maxWinners: Int,
    val judgingCriteria: String,
    val sponsorName: String? = null,
    val sponsorUrl: String? = null,
    val deadline: String,
    val coverMediaUrl: String? = null,
    val status: String,
    val participantsCount: Int = 0,
    val submissionsCount: Int = 0,
    val isJoined: Boolean = false,
    val createdAt: String,
    // Team Participation Fields (Task 14.1)
    val participationType: String = "INDIVIDUAL_ONLY", // INDIVIDUAL_ONLY, TEAM_ONLY, or BOTH
    val teamSize: Int? = null, // Optional: 2-10 members
    val maxTeams: Int? = null, // Optional: maximum team registration limit
    val registeredTeamsCount: Int = 0 // Current number of registered teams
)

@Serializable
data class ContestListResponseDto(
    val items: List<ContestDto>,
    val nextCursor: String? = null
)

@Serializable
data class ContestSummaryInfoDto(
    val id: String? = null,
    val title: String? = null,
    val prizeTotalKr: Double? = null,
    val status: String? = null
)

@Serializable
data class ContestSubmissionDto(
    val id: String,
    val user: ContestCreatorDto,
    @kotlinx.serialization.SerialName("contest_id") val contestIdSnake: String? = null,
    @kotlinx.serialization.SerialName("contestId") val contestIdCamel: String? = null,
    val contest: ContestSummaryInfoDto? = null,
    @kotlinx.serialization.SerialName("media_url") val mediaUrlSnake: String? = null,
    @kotlinx.serialization.SerialName("mediaUrl") val mediaUrlCamel: String? = null,
    @kotlinx.serialization.SerialName("media_type") val mediaTypeSnake: String? = null,
    @kotlinx.serialization.SerialName("mediaType") val mediaTypeCamel: String? = null,
    @kotlinx.serialization.SerialName("proof_urls") val proofUrls: List<String>? = null,
    val proofScreenshots: List<String> = emptyList(),
    val votes: Int = 0,
    val rank: Int? = null,
    @kotlinx.serialization.SerialName("created_at") val createdAtSnake: String? = null,
    @kotlinx.serialization.SerialName("createdAt") val createdAtCamel: String? = null
) {
    val effectiveContestId: String get() = contestIdSnake ?: contestIdCamel ?: contest?.id ?: ""
    val effectiveMediaUrl: String get() = mediaUrlSnake ?: mediaUrlCamel ?: ""
    val effectiveMediaType: String get() = mediaTypeSnake ?: mediaTypeCamel ?: "VIDEO"
    val effectiveCreatedAt: String get() = createdAtSnake ?: createdAtCamel ?: ""
    val effectiveProofScreenshots: List<String> get() = proofScreenshots.ifEmpty { proofUrls ?: emptyList() }
}

@Serializable
data class SubmissionsResponseDto(
    val items: List<ContestSubmissionDto>,
    val nextCursor: String? = null
)

@Serializable
data class PrizeDistributionDto(
    val rank: Int,
    val percentage: Double
)

@Serializable
data class CreateContestRequestDto(
    val title: String,
    val description: String,
    val mediaType: String,
    val category: String, // Matches backend 'category'
    val prizeTotalKr: Double,
    val requiredActions: List<RequiredActionDto>,
    val maxWinners: Int,
    val prizeDistribution: List<PrizeDistributionDto>, // Matches backend requirement
    val judgingCriteria: String,
    val sponsorName: String? = null,
    val sponsorUrl: String? = null,
    val deadline: String,
    val coverMediaUrl: String? = null,
    // Team Participation Fields (Task 12.1)
    val participationType: String, // INDIVIDUAL_ONLY, TEAM_ONLY, or BOTH
    val teamSize: Int? = null, // Optional: 2-10 members
    val maxTeams: Int? = null // Optional: maximum team registration limit
)

@Serializable
data class CreateContestResponseDto(
    @kotlinx.serialization.SerialName("contest_id")
    val contestId: String? = null,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class SubmitEntryRequestDto(
    val mediaUrl: String,
    val mediaType: String,
    val proofScreenshots: List<String> = emptyList()
)

@Serializable
data class ContestActionDto(
    val id: String,
    val actionType: String,
    val targetUrl: String?,
    val label: String,
    val isVerifiable: Boolean,
    val requiresUpload: Boolean,
    val sortOrder: Int
)

@Serializable
data class ContestRequirementsResponseDto(
    val actions: List<ContestActionDto>,
    val hasSubmitted: Boolean,
    val canSubmit: Boolean
)
