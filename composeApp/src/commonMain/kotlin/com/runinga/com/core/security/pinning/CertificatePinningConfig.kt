package com.krietiva.com.core.security.pinning

import com.krietiva.com.core.security.AppConfig

/**
 * Dynamic Certificate Pinning Configuration with Fallback Support
 */
object CertificatePinningConfig {

    /**
     * Dynamically resolve the active API hostname from AppConfig / Railway URL
     */
    val apiHostname: String
        get() {
            val url = AppConfig.RAILWAY_URL
            return try {
                url.replace("https://", "")
                   .replace("http://", "")
                   .split("/")[0]
                   .split(":")[0]
            } catch (e: Exception) {
                "krietiva-production.up.railway.app"
            }
        }

    /**
     * Backward compatibility fallback for API_HOSTNAME property
     */
    const val API_HOSTNAME = "krietiva-production.up.railway.app"

    /**
     * Mutable list of active SHA-256 certificate pins.
     * Supports dynamic rotation and backup root CAs.
     */
    private val dynamicPins = mutableListOf(
        "sha256/yPor8jMsXT4svTz0cCBZE6R/p/QwUnehP2mQlVw7wvE=",  // *.up.railway.app (leaf certificate)
        "sha256/s/tdAOmUzd8syaTuqfgGvFcn6DzA5Cmb+Vby1ST+U3Y=",  // YE2 (Let's Encrypt intermediate)
        "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=",  // Root YE (ISRG)
        "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=", // ISRG Root X2
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M="   // ISRG Root X1 (root CA - long-lived backup)
    )

    val CERTIFICATE_PINS: List<String>
        get() = dynamicPins.toList()

    /**
     * Enable/disable certificate pinning.
     * Automatically disabled for local development environments (localhost/10.0.2.2/HTTP).
     */
    val PINNING_ENABLED: Boolean
        get() {
            val host = apiHostname
            val isLocal = host.contains("localhost") ||
                          host.contains("127.0.0.1") ||
                          host.contains("10.0.2.2") ||
                          AppConfig.RAILWAY_URL.startsWith("http://")
            return !isLocal
        }

    /**
     * Allow user-installed certificates.
     * Set to 'false' for production (more secure).
     */
    const val ALLOW_USER_CERTIFICATES = false

    /**
     * Dynamic fallback registration for certificate rotation without app store updates.
     */
    fun addDynamicPin(pin: String) {
        if (pin.isNotBlank() && !dynamicPins.contains(pin)) {
            dynamicPins.add(pin)
        }
    }
}
