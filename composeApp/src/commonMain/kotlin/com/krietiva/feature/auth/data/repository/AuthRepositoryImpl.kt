package com.krietiva.feature.auth.data.repository

import com.krietiva.com.core.network.NetworkResult
import com.krietiva.com.core.network.safeApiCall
import com.krietiva.com.core.security.DeviceSecurity
import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.security.UserSession
import com.krietiva.feature.auth.data.remote.AuthApi
import com.krietiva.feature.auth.data.remote.dto.LoginRequestDto
import com.krietiva.feature.auth.data.remote.dto.OauthLoginRequestDto
import com.krietiva.feature.auth.data.remote.dto.RegisterRequestDto
import com.krietiva.feature.auth.domain.model.User
import com.krietiva.feature.auth.domain.repository.AuthRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val tokenManager: TokenManager,
    private val deviceSecurity: DeviceSecurity,
    private val httpClient: HttpClient,
    private val financialSecurity: com.krietiva.com.core.security.FinancialTransactionSecurity,
    private val profileLocalDataSource: com.krietiva.feature.profile.data.local.ProfileLocalDataSource
) : AuthRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUser: Flow<User?> = _currentUser.asStateFlow()

    /**
     * Invalidate Ktor's cached bearer tokens so loadTokens is re-invoked
     * on the next request, picking up the freshly saved tokens.
     */
    private fun invalidateBearerCache() {
        try {
            httpClient.authProvider<BearerAuthProvider>()?.clearToken()
        } catch (_: Exception) { /* Auth plugin not installed — safe to ignore */ }
    }

    private fun mapUser(dto: com.krietiva.feature.auth.data.remote.dto.UserDto): User {
        return User(
            id = dto.id,
            email = dto.email,
            phone = dto.phone,
            username = dto.username,
            firstName = dto.firstName,
            lastName = dto.lastName,
            displayName = dto.displayName,
            avatarUrl = dto.avatarUrl,
            coverPhotoUrl = dto.coverPhotoUrl,
            bio = dto.bio,
            country = dto.country,
            currency = dto.currency,
            accountType = dto.accountType,
            isVerified = dto.isVerified,
            isWalletUnlocked = dto.isWalletUnlocked,
            createdAt = dto.createdAt
        )
    }

    override suspend fun register(request: RegisterRequestDto): NetworkResult<User> {
        return safeApiCall {
            val response = api.register(request)
            
            if (response.error != null) {
                val detailsStr = response.details?.toString() ?: ""
                throw IllegalStateException("${response.error} $detailsStr".trim())
            }

            response.accessToken?.let { tokenManager.saveAccessToken(it) }
            response.refreshToken?.let { tokenManager.saveRefreshToken(it) }
            invalidateBearerCache()
            
            // Initialize financial security with session secret
            if (response.sessionSecret != null && response.secretExpiresAt != null) {
                financialSecurity.initializeSessionSecret(
                    secret = response.sessionSecret,
                    expiresAt = response.secretExpiresAt
                )
            }
            
            val user = response.user?.let { mapUser(it) }
                ?: throw IllegalStateException("Login failed: Invalid server response")
            
            saveInitialUserSessionAndProfile(user)
            
            _currentUser.value = user
            user
        }
    }

    override suspend fun login(request: LoginRequestDto): NetworkResult<User> {
        return safeApiCall {
            val response = api.login(request)
            
            if (response.error != null) {
                val detailsStr = response.details?.toString() ?: ""
                throw IllegalStateException("${response.error} $detailsStr".trim())
            }

            response.accessToken?.let { tokenManager.saveAccessToken(it) }
            response.refreshToken?.let { tokenManager.saveRefreshToken(it) }
            invalidateBearerCache()
            
            // Initialize financial security with session secret
            if (response.sessionSecret != null && response.secretExpiresAt != null) {
                financialSecurity.initializeSessionSecret(
                    secret = response.sessionSecret,
                    expiresAt = response.secretExpiresAt
                )
            }
            
            val user = response.user?.let { mapUser(it) }
                ?: throw IllegalStateException("Login failed: Invalid server response")
            
            saveInitialUserSessionAndProfile(user)
            
            _currentUser.value = user
            user
        }
    }

    override suspend fun oauthLogin(request: OauthLoginRequestDto): NetworkResult<User> {
        return safeApiCall {
            val response = api.oauthLogin(request)
            
            if (response.user == null) {
                throw IllegalArgumentException(
                    response.error ?: "Missing required OAuth parameters"
                )
            }

            response.accessToken?.let { tokenManager.saveAccessToken(it) }
            response.refreshToken?.let { tokenManager.saveRefreshToken(it) }
            invalidateBearerCache()

            // Initialize financial security with session secret
            if (response.sessionSecret != null && response.secretExpiresAt != null) {
                financialSecurity.initializeSessionSecret(
                    secret = response.sessionSecret,
                    expiresAt = response.secretExpiresAt
                )
            }

            val user = mapUser(response.user)
            
            saveInitialUserSessionAndProfile(user)
            
            _currentUser.value = user
            user
        }
    }

    private suspend fun saveInitialUserSessionAndProfile(user: User) {
        val effectiveDisplayName = user.displayName.ifBlank {
            "${user.firstName} ${user.lastName}".trim().ifBlank { user.username }
        }

        tokenManager.saveUserSession(
            UserSession(
                userId = user.id,
                username = user.username,
                displayName = effectiveDisplayName,
                avatarUrl = user.avatarUrl
            )
        )
        
        val initialProfile = com.krietiva.feature.profile.domain.model.UserProfile(
            id = user.id,
            username = user.username,
            firstName = user.firstName,
            lastName = user.lastName,
            avatarUrl = user.avatarUrl,
            coverPhotoUrl = user.coverPhotoUrl,
            bio = user.bio,
            country = user.country,
            currency = user.currency,
            accountType = try {
                com.krietiva.feature.profile.domain.model.AccountType.valueOf(user.accountType)
            } catch (_: Exception) {
                com.krietiva.feature.profile.domain.model.AccountType.CREATOR
            },
            isVerified = user.isVerified,
            isWalletUnlocked = user.isWalletUnlocked,
            bioLinks = emptyList(),
            stats = com.krietiva.feature.profile.domain.model.ProfileStats(0, 0, 0, 0),
            relationshipStatus = com.krietiva.feature.profile.domain.model.RelationshipStatus.NONE,
            createdAt = user.createdAt ?: ""
        )
        
        try {
            profileLocalDataSource.cacheProfile(initialProfile)
            com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel.updateStaticCache(initialProfile)
            println("✅ Cached initial profile for user: ${user.username}")
        } catch (e: Exception) {
            println("⚠️ Failed to cache initial profile: ${e.message}")
        }
    }

    override suspend fun logout(): NetworkResult<Unit> {
        return safeApiCall {
            val refresh = tokenManager.getRefreshToken()
            val deviceId = deviceSecurity.getDeviceId()
            if (refresh != null) {
                try {
                    api.logout(refreshToken = refresh, deviceId = deviceId)
                } catch (_: Exception) {
                    // Force local logout even if server call fails
                }
            }
            clearSession()
            invalidateBearerCache()
            
            // Clear financial security session
            financialSecurity.clearSession()
        }
    }

    override suspend fun refreshToken(): NetworkResult<Unit> {
        return safeApiCall {
            val refresh = tokenManager.getRefreshToken()
                ?: throw IllegalStateException("No refresh token")
            val deviceId = deviceSecurity.getDeviceId()
            val result = api.refreshToken(refreshToken = refresh, deviceId = deviceId)
            
            result.accessToken?.let { tokenManager.saveAccessToken(it) }
            result.refreshToken?.let { tokenManager.saveRefreshToken(it) }
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return tokenManager.getAccessToken() != null
    }

    private suspend fun clearSession() {
        tokenManager.clearTokens()
        _currentUser.value = null
        // Clear in-memory static cache
        com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel.clearStaticCache()
        // Clear all cached profile data
        try {
            profileLocalDataSource.clearCache()
            println("✅ Cleared profile cache on logout")
        } catch (e: Exception) {
            println("⚠️ Failed to clear profile cache: ${e.message}")
        }
    }
}
