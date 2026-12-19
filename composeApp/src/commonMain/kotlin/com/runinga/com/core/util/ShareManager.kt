package com.krietiva.com.core.util

interface ShareManager {
    suspend fun share(text: String, url: String? = null)
}
