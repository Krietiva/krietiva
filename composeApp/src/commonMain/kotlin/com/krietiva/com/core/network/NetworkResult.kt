package com.krietiva.com.core.network

import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText

sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val code: Int? = null, val message: String) : NetworkResult<Nothing>()
    data object Loading : NetworkResult<Nothing>()
}

val <T> NetworkResult<T>.isSuccess get() = this is NetworkResult.Success
val <T> NetworkResult<T>.isError get() = this is NetworkResult.Error
val <T> NetworkResult<T>.isLoading get() = this is NetworkResult.Loading

fun <T> NetworkResult<T>.getOrNull(): T? = when (this) {
    is NetworkResult.Success -> data
    else -> null
}

fun <T> NetworkResult<T>.getOrThrow(): T = when (this) {
    is NetworkResult.Success -> data
    is NetworkResult.Error -> throw RuntimeException("API Error ($code): $message")
    is NetworkResult.Loading -> throw IllegalStateException("Result is still loading")
}

inline fun <T, R> NetworkResult<T>.map(transform: (T) -> R): NetworkResult<R> = when (this) {
    is NetworkResult.Success -> NetworkResult.Success(transform(data))
    is NetworkResult.Error -> this
    is NetworkResult.Loading -> this
}

suspend inline fun <T> safeApiCall(crossinline block: suspend () -> T): NetworkResult<T> {
    return try {
        NetworkResult.Success(block())
    } catch (e: io.ktor.client.plugins.ClientRequestException) {
        println("❌ ClientRequestException (${e.response.status.value}): ${e.message}")
        
        // Try to extract error message from response body
        val errorMessage = try {
            val responseBody = e.response.bodyAsText()
            println("❌ Response body: $responseBody")
            
            // Try to parse as JSON to extract error field
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val errorResponse = json.decodeFromString<Map<String, kotlinx.serialization.json.JsonElement>>(responseBody)
            
            when {
                errorResponse.containsKey("validationErrors") -> {
                    val first = errorResponse["validationErrors"]?.let { elem ->
                        (elem as? kotlinx.serialization.json.JsonArray)?.firstOrNull()
                            as? kotlinx.serialization.json.JsonObject
                    }
                    val field = first?.get("field")?.toString()?.trim('"').orEmpty()
                    val msg = first?.get("message")?.toString()?.trim('"').orEmpty()
                    if (field.isNotBlank() && msg.isNotBlank()) "$field: $msg"
                    else errorResponse["message"]?.toString()?.trim('"') ?: errorResponse["error"]?.toString()?.trim('"') ?: e.message
                }
                errorResponse.containsKey("error") -> {
                    val error = errorResponse["error"]?.toString()?.trim('"') ?: e.message
                    if (errorResponse.containsKey("details")) {
                        val details = errorResponse["details"].toString()
                        "$error\n$details"
                    } else {
                        error
                    }
                }
                errorResponse.containsKey("message") -> {
                    errorResponse["message"]?.toString()?.trim('"') ?: e.message
                }
                else -> e.message
            }
        } catch (parseError: Exception) {
            println("❌ Failed to parse error response: ${parseError.message}")
            e.message
        }
        
        when (e.response.status.value) {
            400 -> NetworkResult.Error(400, errorMessage)
            401 -> {
                val msg = errorMessage.trim()
                val isCredentialError = msg.isNotBlank() &&
                    !msg.startsWith("Client request") &&
                    !msg.contains("token", ignoreCase = true) &&
                    !msg.contains("expired", ignoreCase = true)
                NetworkResult.Error(
                    401,
                    if (isCredentialError) msg else "Your session has expired. Please log in again."
                )
            }
            403 -> NetworkResult.Error(403, "Access denied. You don't have permission to view this.")
            404 -> NetworkResult.Error(404, "The requested resource was not found.")
            429 -> NetworkResult.Error(
                429,
                errorMessage.takeIf { it.isNotBlank() && !it.startsWith("Client request") }
                    ?: "Too many requests. Please wait a moment and try again."
            )
            else -> NetworkResult.Error(e.response.status.value, errorMessage)
        }
    } catch (e: io.ktor.client.plugins.ServerResponseException) {
        println("❌ ServerResponseException (${e.response.status.value}): ${e.message}")
        NetworkResult.Error(e.response.status.value, "Server error. Please try again later.")
    } catch (e: io.ktor.client.plugins.RedirectResponseException) {
        println("❌ RedirectResponseException: ${e.message}")
        NetworkResult.Error(e.response.status.value, "Unexpected redirect. Please try again.")
    } catch (e: kotlinx.io.IOException) {
        println("❌ IOException: ${e.message}")
        println("❌ Full exception: ${e}")
        val errorMessage = when {
            e.message?.contains("Unable to resolve host", ignoreCase = true) == true -> 
                "Cannot reach server. Please check your internet connection."
            e.message?.contains("timeout", ignoreCase = true) == true -> 
                "Connection timeout. Please check your internet connection."
            e.message?.contains("Connection refused", ignoreCase = true) == true -> 
                "Server is not responding. Please try again later."
            else -> "Network error: ${e.message ?: "Unknown error"}"
        }
        NetworkResult.Error(message = errorMessage)
    } catch (e: kotlinx.serialization.SerializationException) {
        println("❌ SerializationException: ${e.message}")
        println("❌ This usually means the API response doesn't match the expected DTO")
        NetworkResult.Error(message = "Unable to process server response. Please try again.")
    } catch (e: IllegalStateException) {
        println("❌ IllegalStateException: ${e.message}")
        NetworkResult.Error(message = e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again.")
    } catch (e: Exception) {
        println("❌ Unexpected Exception: ${e::class.simpleName} - ${e.message}")
        NetworkResult.Error(message = e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again.")
    }
}
