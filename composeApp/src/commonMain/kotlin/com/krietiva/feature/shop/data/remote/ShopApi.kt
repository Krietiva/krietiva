package com.krietiva.feature.shop.data.remote

import com.krietiva.com.core.network.ApiConstants
import com.krietiva.feature.shop.data.remote.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ShopApi(private val client: HttpClient) {

    suspend fun listProducts(
        category: String? = null,
        query: String? = null,
        sellerId: String? = null,
        cursor: String? = null,
        limit: Int = 20
    ): ProductListResponseDto {
        return client.get(ApiConstants.SHOP_PRODUCTS) {
            category?.let { parameter("category", it) }
            query?.let { parameter("q", it) }
            sellerId?.let { parameter("sellerId", it) }
            cursor?.let { parameter("cursor", it) }
            parameter("limit", limit)
        }.body()
    }

    suspend fun getProduct(productId: String): ProductDto {
        return client.get("${ApiConstants.SHOP_PRODUCTS}/$productId").body()
    }

    suspend fun getMyProducts(): List<ProductDto> {
        return client.get("${ApiConstants.SHOP_PRODUCTS}/mine").body()
    }

    suspend fun createProduct(request: CreateProductRequestDto): ProductDto {
        val response = client.post(ApiConstants.SHOP_PRODUCTS) {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            val rawBody = response.bodyAsText()
            val extracted = try {
                val obj = Json { ignoreUnknownKeys = true }.parseToJsonElement(rawBody).jsonObject
                val validationMsg = obj["validationErrors"]?.jsonArray?.firstOrNull()?.jsonObject?.let { err ->
                    val field = err["field"]?.jsonPrimitive?.content ?: ""
                    val msg = err["message"]?.jsonPrimitive?.content ?: ""
                    if (field.isNotBlank()) "$field: $msg" else msg
                }
                validationMsg
                    ?: obj["message"]?.jsonPrimitive?.content
                    ?: obj["error"]?.jsonPrimitive?.content
                    ?: rawBody
            } catch (_: Exception) {
                rawBody.ifBlank { "HTTP ${response.status.value}" }
            }
            throw IllegalStateException(extracted)
        }
        return response.body()
    }

    suspend fun updateProduct(productId: String, request: UpdateProductRequestDto): ProductDto {
        return client.put("${ApiConstants.SHOP_PRODUCTS}/$productId") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    suspend fun deleteProduct(productId: String) {
        client.delete("${ApiConstants.SHOP_PRODUCTS}/$productId")
    }

    suspend fun getProductReviews(productId: String, cursor: String? = null, limit: Int = 20): ReviewListResponseDto {
        return client.get("${ApiConstants.SHOP_PRODUCTS}/$productId/reviews") {
            cursor?.let { parameter("cursor", it) }
            parameter("limit", limit)
        }.body()
    }

    suspend fun createReview(request: CreateReviewRequestDto): ProductReviewDto {
        return client.post("${ApiConstants.SHOP_BASE}/reviews") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    suspend fun deleteReview(reviewId: String) {
        client.delete("${ApiConstants.SHOP_BASE}/reviews/$reviewId")
    }
}
