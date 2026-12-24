package com.krietiva.com.core.network

import com.krietiva.com.core.security.AppConfig

object ApiConstants {
    // Railway backend base URL securely passed via local.properties
    val BASE_URL = run {
        val railwayUrl = AppConfig.RAILWAY_URL
        println("🔧 Configuring BASE_URL with RAILWAY_URL: $railwayUrl")
        
        when {
            railwayUrl.startsWith("http://") || railwayUrl.startsWith("https://") -> {
                println("✅ Using URL as-is: $railwayUrl")
                railwayUrl
            }
            railwayUrl.contains("10.0.2.2") || railwayUrl.contains("localhost") || railwayUrl.contains("127.0.0.1") -> {
                val url = "http://$railwayUrl"
                println("✅ Local development URL: $url")
                url
            }
            else -> {
                val url = "https://$railwayUrl"
                println("✅ Production URL: $url")
                url
            }
        }
    }
    const val API_VERSION = "/api/v1"

    // Auth
    const val AUTH_REGISTER = "$API_VERSION/auth/register"
    const val AUTH_LOGIN = "$API_VERSION/auth/login"
    const val AUTH_REFRESH = "$API_VERSION/auth/refresh"
    const val AUTH_VERIFY_OTP = "$API_VERSION/auth/verify-otp"
    const val AUTH_LOGOUT = "$API_VERSION/auth/logout"
    const val AUTH_BIOMETRIC = "$API_VERSION/auth/biometric"

    // Wallet
    const val WALLET_BALANCE = "$API_VERSION/wallet/balance"
    const val WALLET_TOPUP_INITIATE = "$API_VERSION/wallet/topup/initiate"
    const val WALLET_WITHDRAW_INITIATE = "$API_VERSION/wallet/withdraw/initiate"
    const val WALLET_TRANSACTIONS = "$API_VERSION/wallet/transactions"
    const val WALLET_TIP = "$API_VERSION/wallet/tip"
    const val WALLET_EXCHANGE_RATE = "$API_VERSION/wallet/exchange-rate"
    const val WALLET_SEARCH_USERS = "$API_VERSION/wallet/search-users"

    // Users / Profile
    const val USERS = "$API_VERSION/users"
    const val USERS_ME = "$API_VERSION/users/me"
    const val USERS_ME_MILESTONES = "$API_VERSION/users/me/milestones"
    const val USERS_ME_SUBSCRIPTION_TIERS = "$API_VERSION/users/me/subscription-tiers"
    const val MILESTONES = "$API_VERSION/milestones"

    // Shorts
    const val SHORTS = "$API_VERSION/shorts"
    const val SHORTS_FEED = "$API_VERSION/shorts/feed"
    const val SHORTS_UPLOAD_SIGNATURE = "$API_VERSION/shorts/upload-signature"
    const val SHORTS_COLLECTIONS = "$API_VERSION/shorts/collections"

    // Feed
    const val FEED = "$API_VERSION/feed"

    // Challenges (open competitions)
    const val CONTESTS = "$API_VERSION/challenges"
    const val CONTESTS_MY_CONTESTS = "$API_VERSION/challenges/my-contests"
    const val CONTESTS_MY_ENTRIES = "$API_VERSION/challenges/my-entries"
    const val CHALLENGES = "$API_VERSION/challenges"

    // Amplify (Pay-Per-View media distribution under Gigs Hub)
    const val AMPLIFY = "$API_VERSION/amplify"
    const val BOOSTS = "$API_VERSION/amplify"
    const val GIGS = "$API_VERSION/gigs"
    const val SERVICE_TASKS = "$API_VERSION/gigs/tasks"

    // Campaigns (Custom UGC brand deals)
    const val CAMPAIGNS = "$API_VERSION/campaigns"

    // Shop
    const val SHOP_PRODUCTS = "$API_VERSION/shop/products"
    const val SHOP_BASE = "$API_VERSION/shop"

    // Analytics
    const val ANALYTICS = "$API_VERSION/analytics"

    // Chat
    const val CHAT = "$API_VERSION/chat"

    // Stories
    const val STORIES = "$API_VERSION/stories"

    // Cloudflare R2 Uploads & Entries
    const val UPLOADS_PRESIGN = "$API_VERSION/uploads/presign"
    const val UPLOADS_MULTIPART_INIT = "$API_VERSION/uploads/multipart/init"
    const val UPLOADS_MULTIPART_COMPLETE = "$API_VERSION/uploads/multipart/complete"
    const val UPLOADS_MULTIPART_ABORT = "$API_VERSION/uploads/multipart/abort"
    const val ENTRIES = "$API_VERSION/entries"

    // Storage folder paths (Cloudflare R2) - Hierarchical: {module}/media/{type}
    object StorageFolders {
        const val PROFILE_PHOTO = "profile/media/photo"
        const val PROFILE_AVATAR = "profile/media/photo"
        const val PROFILE_BANNER = "profile/media/banner"
        const val PROFILE_GIF = "profile/media/gif"
        const val PROFILE_VIDEO = "profile/media/video"

        const val ENTRIES_VIDEO = "entries/media/video"
        const val ENTRIES_THUMBNAIL = "entries/media/thumbnails"
        const val THUMBNAILS = "thumbnails"

        const val SHORTS_VIDEO = "shorts/media/video"
        const val SHORTS_PHOTO = "shorts/media/image"

        const val CONTESTS_PHOTO = "contests/media/image"
        const val CONTESTS_VIDEO = "contests/media/video"

        const val STORIES_IMAGE = "stories/media/image"
        const val STORIES_VIDEO = "stories/media/video"

        const val FEED_PHOTO = "feed/media/image"
        const val SHOP_PHOTO = "shop/media/image"

        const val CHAT_PHOTO = "chats/direct/media/image"
        const val CHAT_VIDEO = "chats/direct/media/video"
        const val CHAT_AUDIO = "chats/direct/media/audio"
        const val CHAT_GROUP_PHOTO = "chats/group/media/image"
        const val CHAT_GROUP_VIDEO = "chats/group/media/video"
        const val CHAT_GROUP_AVATAR = "chats/group/media/avatar"
    }

    // Backward compatibility alias for legacy references
    object CloudinaryFolders {
        const val PROFILE_PHOTO = StorageFolders.PROFILE_PHOTO
        const val PROFILE_VIDEO = StorageFolders.PROFILE_VIDEO
        const val SHORTS_VIDEO = StorageFolders.SHORTS_VIDEO
        const val SHORTS_PHOTO = StorageFolders.SHORTS_PHOTO
        const val STORIES_IMAGE = StorageFolders.STORIES_IMAGE
        const val STORIES_VIDEO = StorageFolders.STORIES_VIDEO
        const val CONTESTS_PHOTO = StorageFolders.CONTESTS_PHOTO
        const val CONTESTS_VIDEO = StorageFolders.CONTESTS_VIDEO
        const val FEED_PHOTO = StorageFolders.FEED_PHOTO
        const val SHOP_PHOTO = StorageFolders.SHOP_PHOTO
        const val CHAT_PHOTO = StorageFolders.CHAT_PHOTO
        const val CHAT_VIDEO = StorageFolders.CHAT_VIDEO
        const val CHAT_AUDIO = StorageFolders.CHAT_AUDIO
        const val CHAT_GROUP_AVATAR_IMAGES = StorageFolders.CHAT_GROUP_AVATAR
    }
}
