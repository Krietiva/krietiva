package com.krietiva.com.core.network


import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.security.DeviceSecurity
import com.krietiva.com.core.security.pinning.createCertificatePinner
import com.krietiva.com.core.session.SessionManager
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.ktor.http.HttpStatusCode

object KtorClientFactory {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = false
        encodeDefaults = true
        coerceInputValues = true
        explicitNulls = false
    }
    
    private val csrfTokenManager = CsrfTokenManager()

    fun create(tokenManager: TokenManager, deviceSecurity: DeviceSecurity? = null, sessionManager: SessionManager): HttpClient {
        val certificatePinner = createCertificatePinner()
        
        println("🔧 Creating HttpClient with BASE_URL: ${ApiConstants.BASE_URL}")
        
        return HttpClient {
            // Ensure non-2xx responses (400, 401, 403, 404, 429, 5xx) throw ResponseException
            // so safeApiCall extracts {"error": "..."} instead of failing DTO deserialization.
            expectSuccess = true

            certificatePinner.configurePinning(this)
            
            install(CsrfPlugin) {
                csrfManager = csrfTokenManager
            }
            
            install(ContentNegotiation) {
                json(json)
            }

            install(WebSockets) {
                contentConverter = KotlinxWebsocketSerializationConverter(json)
                pingIntervalMillis = 20_000L
            }

            install(Auth) {
                bearer {
                    loadTokens {
                        val access = tokenManager.getAccessToken()
                        val refresh = tokenManager.getRefreshToken()
                        if (access != null && refresh != null) {
                            BearerTokens(access, refresh)
                        } else null
                    }
                    refreshTokens {
                        val refresh = tokenManager.getRefreshToken() ?: return@refreshTokens null
                        val deviceId = deviceSecurity?.getDeviceId() ?: "UNKNOWN_DEVICE"
                        
                        println("🔄 Token refresh triggered - attempting to refresh access token")
                        
                        try {
                            val response = client.post(ApiConstants.AUTH_REFRESH) {
                                setBody(
                                    mapOf(
                                        "refreshToken" to refresh,
                                        "refresh_token" to refresh,
                                        "deviceId" to deviceId,
                                        "device_id" to deviceId
                                    )
                                )
                            }
                            
                            if (response.status.value == 200) {
                                val tokens = response.body<com.krietiva.feature.auth.data.remote.dto.AuthResponseDto>()
                                if (tokens.accessToken != null && tokens.refreshToken != null) {
                                    println("✅ Token refresh successful - new tokens saved")
                                    tokenManager.saveAccessToken(tokens.accessToken)
                                    tokenManager.saveRefreshToken(tokens.refreshToken)
                                    return@refreshTokens BearerTokens(tokens.accessToken, tokens.refreshToken)
                                } else {
                                    println("❌ Token refresh failed - invalid response structure")
                                }
                            } else {
                                println("❌ Token refresh failed - status: ${response.status.value}")
                            }
                            null
                        } catch (e: Exception) {
                            println("❌ Token refresh exception: ${e.message}")
                            CoroutineScope(Dispatchers.Main).launch {
                                tokenManager.clearTokens()
                                sessionManager.notifySessionExpired()
                            }
                            
                            // Check if it's a 401 error
                            if (e is ResponseException && e.response.status == HttpStatusCode.Unauthorized) {
                                println("❌ 401 during refresh - session expired")
                            }
                            null
                        }
                    }
                    sendWithoutRequest { request ->
                        val path = request.url.encodedPath
                        val host = request.url.host
                        
                        val isExternalStorage = host.contains("r2.cloudflarestorage.com") ||
                                                host.contains("r2.dev") ||
                                                host.contains("stokika.com") ||
                                                host.contains("cloudinary.com")
                        val isAuthRoute = path.contains("/auth/login") || 
                                          path.contains("/auth/register") || 
                                          path.contains("/auth/refresh")
                                          
                        // Send auth eagerly ONLY if it's NOT an external storage upload and NOT an auth route
                        !isExternalStorage && !isAuthRoute
                    }
                }
            }

            install(HttpTimeout) {
                connectTimeoutMillis = 30_000  // Increased from 15s to 30s
                requestTimeoutMillis = 60_000  // Increased from 30s to 60s
                socketTimeoutMillis = 60_000   // Increased from 30s to 60s
            }

            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) {
                        // Debug-only logging — stripped in release via R8
                        println("KtorHttp: $message")
                    }
                }
                level = LogLevel.ALL
            }

            defaultRequest {
                url(ApiConstants.BASE_URL)
                contentType(ContentType.Application.Json)
            }
        }
    }
}
