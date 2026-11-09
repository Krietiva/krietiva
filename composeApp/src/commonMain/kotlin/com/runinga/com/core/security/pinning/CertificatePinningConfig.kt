package com.runinga.com.core.security.pinning

/**
 * Certificate Pinning Configuration
 * 
 * IMPORTANT: Update these pins before production deployment!
 * 
 * To get production certificate pins:
 *   cd backend
 *   node scripts/get-certificate-pins.js api.runinga.com
 * 
 * Current configuration is for OLD Railway setup (appu-app-production.up.railway.app)
 * You MUST update this when deploying to your new production server.
 */
object CertificatePinningConfig {
    
    /**
     * Production API hostname
     * Update this to match your production domain (e.g., "api.runinga.com")
     */
    const val API_HOSTNAME = "appu-app-production.up.railway.app"
    
    /**
     * Certificate pins (SHA-256 hashes of public keys)
     * 
     * Updated for current Railway deployment (appu-app-production.up.railway.app)
     * Generated on: 2026-11-09
     * 
     * Best practice: Pin at least 2 certificates
     * - Leaf certificate (your domain)
     * - Intermediate CA (backup for rotation)
     * - Root CA (emergency backup)
     * 
     * Format: "sha256/BASE64_ENCODED_HASH"
     */
    val CERTIFICATE_PINS = listOf(
        "sha256/MR4Uzp29vHVhAYSeAaJoVTf6CfcJr9Nyd3GTAXVWB0g=",  // *.up.railway.app (leaf certificate)
        "sha256/uVnyjs8i8IbTN0j/dhQYuoLYVYfhIa0bczhBt2SP4GQ=",  // YE2 (Let's Encrypt intermediate)
        "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M="   // ISRG Root X1 (root CA - long-lived backup)
    )
    
    /**
     * Enable/disable certificate pinning
     * 
     * Set to 'true' for production
     * Set to 'false' only in emergency situations (certificate mismatch)
     */
    const val PINNING_ENABLED = true
    
    /**
     * Allow user-installed certificates
     * 
     * Set to 'false' for production (more secure)
     * Set to 'true' only for development/debugging with proxy tools
     */
    const val ALLOW_USER_CERTIFICATES = false
    
    /**
     * Certificate expiry monitoring (manual tracking)
     * Update this date when you rotate certificates
     */
    const val CERTIFICATE_EXPIRY_NOTE = "Railway Let's Encrypt cert - Updated 2026-11-09, expires ~90 days"
}
