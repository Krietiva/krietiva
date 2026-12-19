package com.krietiva.com.core.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable
data class JwtPayload(
    @SerialName("user_id") val userId: String = "",
    @SerialName("userId") val altUserId: String = "",
    val deviceId: String? = null,
    val isAdmin: Boolean? = null,
    val isWalletUnlocked: Boolean? = null,
    val accountType: String? = null,
    val exp: Long? = null,
    val iat: Long? = null
)

object JwtDecoder {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    
    @OptIn(ExperimentalEncodingApi::class)
    fun decodePayload(token: String): JwtPayload? {
        return try {
            val parts = token.split(".")
            if (parts.size != 3) return null
            
            val payload = parts[1]
            val decodedBytes = Base64.UrlSafe.decode(payload)
            val decodedString = decodedBytes.decodeToString()
            
            json.decodeFromString<JwtPayload>(decodedString)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    fun getUserId(token: String): String? {
        val payload = decodePayload(token)
        val uid = payload?.userId?.ifEmpty { payload.altUserId }
        if (!uid.isNullOrEmpty()) return uid
        
        // Manual string parsing fallback
        return try {
            val parts = token.split(".")
            if (parts.size == 3) {
                @OptIn(ExperimentalEncodingApi::class)
                val decoded = Base64.UrlSafe.decode(parts[1]).decodeToString()
                if (decoded.contains("\"user_id\":")) {
                    decoded.substringAfter("\"user_id\":\"").substringBefore("\"")
                } else if (decoded.contains("\"userId\":")) {
                    decoded.substringAfter("\"userId\":\"").substringBefore("\"")
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
