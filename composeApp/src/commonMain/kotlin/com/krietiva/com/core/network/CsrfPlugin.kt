package com.krietiva.com.core.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpMethod

/**
 * Non-blocking async CSRF token interceptor plugin.
 * Adds X-CSRF-Token header to state-changing requests without blocking threads.
 */
val CsrfPlugin = createClientPlugin("CsrfPlugin", ::CsrfPluginConfig) {
    val csrfManager = pluginConfig.csrfManager
    
    onRequest { request, _ ->
        val requiresCsrf = request.method in listOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete)
        val path = request.url.buildString()
        val isCsrfEndpoint = path.contains("/csrf-token")
        val isAuthRoute = path.contains("/auth/")
        
        if (requiresCsrf && !isCsrfEndpoint && !isAuthRoute) {
            val csrfToken = csrfManager.getCsrfToken(this@createClientPlugin.client)
            if (csrfToken != null) {
                request.headers.append("X-CSRF-Token", csrfToken)
                println("🔒 Added CSRF token asynchronously to ${request.method.value} $path")
            } else {
                println("⚠️ Could not fetch CSRF token for ${request.method.value} $path")
            }
        }
    }
}

class CsrfPluginConfig {
    lateinit var csrfManager: CsrfTokenManager
}
