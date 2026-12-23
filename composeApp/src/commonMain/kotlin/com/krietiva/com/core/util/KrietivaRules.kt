package com.krietiva.com.core.util

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Single source of truth for Krietiva's 3 earning engines:
 * - Campaign (ex-Contests)
 * - Boost (Pay-Per-View media distribution)
 * - Gig (ex-Campaigns / custom UGC deals)
 */
object KrietivaRules {
    const val BIO_VERIFICATION_PREFIX = "KRTV-"

    // Escrow & Fee Split
    const val PLATFORM_FEE_RATE = 0.30
    const val CREATOR_POOL_RATE = 0.70

    // Minimum deposits & payouts (1 Kr = 1 KES)
    const val CAMPAIGN_MIN_DEPOSIT_KR = 2_000.0
    const val BOOST_MIN_DEPOSIT_KR = 2_500.0
    const val GIG_MIN_DEPOSIT_KR = 10_000.0
    const val MIN_WITHDRAWAL_KR = 500.0

    // Boost PPV Math
    const val BOOST_RATE_PER_1K_VIEWS_KR = 200.0
    const val BOOST_MAX_PAYOUT_PER_CREATOR_KR = 400.0
    const val BOOST_VIEW_CAP = 2_000
    const val BOOST_SLOT_CLAIM_HOURS = 24
    const val BOOST_BRAND_REVIEW_HOURS = 72
    const val BOOST_MAX_REVISIONS = 0
    const val CLEARANCE_HOLD_HOURS = 72

    // Campaign Weights (20% Votes / 30% Tasks / 50% Brand Judge)
    // Auto-finalization after 72h routes to Platform Admin for approve/reject (never pays winners directly)
    const val CAMPAIGN_VOTE_WEIGHT = 0.20
    const val CAMPAIGN_TASK_WEIGHT = 0.30
    const val CAMPAIGN_JUDGE_WEIGHT = 0.50
    const val CAMPAIGN_JUDGING_AUTO_FINALIZE_HOURS = 72
    const val CAMPAIGN_MAX_FREE_REVISIONS = 2
    const val CAMPAIGN_AUTO_FINALIZE_REQUIRES_ADMIN_APPROVAL = true

    // Gig Deliverable Checklist Weights (0% voting)
    const val GIG_BRIEF_WEIGHT = 0.40
    const val GIG_AV_QUALITY_WEIGHT = 0.30
    const val GIG_POSTING_RIGHTS_WEIGHT = 0.30
    const val GIG_MAX_FREE_REVISIONS = 1

    val BOOST_WHITELISTED_DOMAINS = listOf(
        "tiktok.com", "instagram.com", "youtube.com", "youtu.be",
        "facebook.com", "fb.watch", "x.com", "twitter.com", "whatsapp.com", "wa.me"
    )

    val BLOCKED_COMPLIANCE_PHRASES = listOf(
        "subscribe to qualify",
        "subscribe to enter",
        "subscribe to win",
        "watch video to enter",
        "watch full video to qualify",
        "like and subscribe to qualify"
    )

    fun generateBioVerificationCode(): String {
        val code = Random.nextInt(1000, 10000)
        return "$BIO_VERIFICATION_PREFIX$code"
    }

    data class EscrowSplit(
        val grossDepositKr: Double,
        val platformFeeKr: Double,
        val creatorPoolKr: Double
    )

    fun calculateEscrowSplit(grossDepositKr: Double): EscrowSplit {
        val fee = (grossDepositKr * PLATFORM_FEE_RATE * 100).roundToInt() / 100.0
        val pool = ((grossDepositKr - fee) * 100).roundToInt() / 100.0
        return EscrowSplit(grossDepositKr, fee, pool)
    }

    fun getCampaignWinnerBracket(grossDepositKr: Double): IntRange = when {
        grossDepositKr < 5_000.0 -> 1..1
        grossDepositKr < 15_000.0 -> 2..3
        else -> 1..10
    }

    fun calculateBoostMaxSlots(creatorPoolKr: Double): Int =
        floor(creatorPoolKr / BOOST_MAX_PAYOUT_PER_CREATOR_KR).toInt()

    fun calculateBoostPayoutKr(verifiedViews: Int): Double = when {
        verifiedViews >= 2_000 -> 400.0
        verifiedViews >= 1_000 -> 200.0
        else -> 0.0
    }

    fun checkComplianceError(text: String): String? {
        val lower = text.lowercase()
        val hit = BLOCKED_COMPLIANCE_PHRASES.firstOrNull { lower.contains(it) } ?: return null
        return "Blocked engagement-gate phrase detected: \"$hit\" (YouTube/platform policy)."
    }

    fun isWhitelistedBoostUrl(url: String): Boolean {
        val lower = url.lowercase()
        return BOOST_WHITELISTED_DOMAINS.any { lower.contains(it) }
    }
}
