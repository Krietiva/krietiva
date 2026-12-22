package com.krietiva.feature.profile.presentation.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.krietiva.com.core.network.NetworkResult
import com.krietiva.feature.profile.domain.model.RelationshipStatus
import com.krietiva.feature.profile.domain.model.SubscriptionTier
import com.krietiva.feature.profile.domain.model.UserProfile
import com.krietiva.feature.profile.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.krietiva.feature.auth.domain.repository.AuthRepository

data class ProfileState(
    val profile: UserProfile? = null,
    val tiers: List<SubscriptionTier> = emptyList(),
    val isLoading: Boolean = true,
    val isRelationshipLoading: Boolean = false,
    val error: String? = null
)

class ProfileViewModel(
    private val userId: String?,  // null = my own profile
    private val repository: ProfileRepository,
    private val authRepository: AuthRepository
) : ScreenModel {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    private val _navigationEvents = MutableSharedFlow<NavigationEvent>(extraBufferCapacity = 1)
    val navigationEvents: SharedFlow<NavigationEvent> = _navigationEvents.asSharedFlow()

    val isOwnProfile: Boolean get() = userId == null

    sealed class NavigationEvent {
        data class OpenChat(val chatId: String) : NavigationEvent()
        data class ShowError(val message: String) : NavigationEvent()
    }

    companion object {
        // Kept only so ProfileRepositoryImpl can call updateStaticCache without compile error
        // No longer used for serving data — always load from network
        fun updateStaticCache(profile: UserProfile) { /* no-op */ }
        fun clearStaticCache() { /* no-op */ }
    }

    init {
        loadProfile()
        observeProfileUpdates()
    }

    private fun observeProfileUpdates() {
        screenModelScope.launch {
            repository.profileUpdates.collectLatest { updatedProfile ->
                if (isOwnProfile && updatedProfile.id.isNotBlank() && updatedProfile.username.isNotBlank()) {
                    _state.value = _state.value.copy(profile = updatedProfile)
                }
            }
        }
    }

    fun logout(onSuccess: () -> Unit) {
        screenModelScope.launch {
            authRepository.logout()
            _state.value = ProfileState(isLoading = false)
            onSuccess()
        }
    }

    fun wipeCache(onSuccess: () -> Unit) {
        screenModelScope.launch {
            authRepository.logout()
            _state.value = ProfileState(isLoading = false)
            onSuccess()
        }
    }

    fun toggleAdmire() {
        val profile = _state.value.profile ?: return
        screenModelScope.launch {
            _state.value = _state.value.copy(isRelationshipLoading = true)
            when (profile.relationshipStatus) {
                RelationshipStatus.NONE, RelationshipStatus.ADMIRED_BY -> {
                    when (val result = repository.admire(profile.id)) {
                        is NetworkResult.Success -> {
                            val isLovers = result.data
                            _state.value = _state.value.copy(
                                isRelationshipLoading = false,
                                profile = profile.copy(
                                    relationshipStatus = if (isLovers) RelationshipStatus.LOVERS else RelationshipStatus.ADMIRING,
                                    stats = profile.stats.copy(admirers = profile.stats.admirers + 1)
                                )
                            )
                        }
                        is NetworkResult.Loading -> {}
                        is NetworkResult.Error -> {
                            _state.value = _state.value.copy(isRelationshipLoading = false, error = result.message)
                        }
                    }
                }
                RelationshipStatus.ADMIRING -> {
                    when (val result = repository.unadmire(profile.id)) {
                        is NetworkResult.Success -> {
                            _state.value = _state.value.copy(
                                isRelationshipLoading = false,
                                profile = profile.copy(
                                    relationshipStatus = RelationshipStatus.NONE,
                                    stats = profile.stats.copy(admirers = maxOf(0, profile.stats.admirers - 1))
                                )
                            )
                        }
                        is NetworkResult.Loading -> {}
                        is NetworkResult.Error -> {
                            _state.value = _state.value.copy(isRelationshipLoading = false, error = result.message)
                        }
                    }
                }
                RelationshipStatus.LOVERS -> {
                    when (val result = repository.unlove(profile.id)) {
                        is NetworkResult.Success -> {
                            _state.value = _state.value.copy(
                                isRelationshipLoading = false,
                                profile = profile.copy(relationshipStatus = RelationshipStatus.ADMIRING)
                            )
                        }
                        is NetworkResult.Loading -> {}
                        is NetworkResult.Error -> {
                            _state.value = _state.value.copy(isRelationshipLoading = false, error = result.message)
                        }
                    }
                }
            }
        }
    }

    fun subscribe(tier: String) {
        val profile = _state.value.profile ?: return
        screenModelScope.launch {
            when (repository.subscribe(profile.id, tier)) {
                is NetworkResult.Success -> loadProfile()
                is NetworkResult.Loading -> {}
                is NetworkResult.Error -> {}
            }
        }
    }

    fun initiateChat(chatRepository: com.krietiva.feature.chat.domain.repository.ChatRepository) {
        val profile = _state.value.profile ?: return
        screenModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            when (val result = chatRepository.createDirectChat(profile.id)) {
                is NetworkResult.Success -> {
                    _state.value = _state.value.copy(isLoading = false)
                    _navigationEvents.tryEmit(NavigationEvent.OpenChat(result.data.id))
                }
                is NetworkResult.Error -> {
                    _state.value = _state.value.copy(isLoading = false)
                    _navigationEvents.tryEmit(NavigationEvent.ShowError(result.message ?: "Failed to create chat"))
                }
                is NetworkResult.Loading -> {}
            }
        }
    }

    fun refreshProfile() { loadProfile() }

    private fun loadProfile() {
        screenModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)

            if (isOwnProfile) {
                val isAuthenticated = authRepository.isAuthenticated()
                if (!isAuthenticated) {
                    _state.value = ProfileState(isLoading = false, error = "Your session has expired. Please log in again.")
                    return@launch
                }
            }

            val profileResult = if (isOwnProfile) repository.getMyProfile()
                                else repository.getProfile(userId!!)

            when (profileResult) {
                is NetworkResult.Success -> {
                    val profile = profileResult.data
                    val tiers = if (!isOwnProfile) {
                        when (val t = repository.getUserSubscriptionTiers(profile.id)) {
                            is NetworkResult.Success -> t.data
                            else -> emptyList()
                        }
                    } else emptyList()
                    _state.value = ProfileState(profile = profile, tiers = tiers, isLoading = false)
                }
                is NetworkResult.Loading -> {}
                is NetworkResult.Error -> {
                    _state.value = ProfileState(isLoading = false, error = profileResult.message)
                }
            }
        }
    }
}
