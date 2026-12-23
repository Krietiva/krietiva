import crypto from 'crypto';

/**
 * Canonical Krietiva Business Rules & FX Ledger Engine
 * Single source of truth for Campaigns (ex-Contests), Boosts (PPV), and Gigs (ex-Campaigns).
 */
export const KRIETIVA_RULES = {
  BIO_VERIFICATION_PREFIX: 'KRTV-',

  // Fee & Pool Split
  PLATFORM_FEE_RATE: 0.30, // 30% upfront platform & escrow fee
  CREATOR_POOL_RATE: 0.70, // 70% creator escrow pool

  // Minimums (in Kr; 1 Kr = 1 KES)
  CAMPAIGN_MIN_DEPOSIT_KR: 2_000,
  BOOST_MIN_DEPOSIT_KR: 2_500,
  GIG_MIN_DEPOSIT_KR: 10_000,
  MIN_WITHDRAWAL_KR: 500,

  // Boost PPV Constants
  BOOST_RATE_PER_1K_VIEWS_KR: 200,
  BOOST_VIEW_CAP: 2_000,
  BOOST_MAX_PAYOUT_PER_CREATOR_KR: 400,
  BOOST_SLOT_CLAIM_HOURS: 24,
  BOOST_BRAND_REVIEW_HOURS: 72, // 72h brand review window
  BOOST_MAX_REVISIONS: 0,       // No brand revisions on Boosts (brand supplies the media)
  CLEARANCE_HOLD_HOURS: 72,     // Strict 72h clearance hold
  CLEARANCE_HOLD_MIN_HOURS: 72,
  CLEARANCE_HOLD_MAX_HOURS: 72,

  // Campaign Scoring Weights
  CAMPAIGN_VOTE_WEIGHT: 0.20,
  CAMPAIGN_TASK_WEIGHT: 0.30,
  CAMPAIGN_JUDGE_WEIGHT: 0.50,
  CAMPAIGN_JUDGING_AUTO_FINALIZE_HOURS: 72,
  CAMPAIGN_MAX_FREE_REVISIONS: 2,
  CAMPAIGN_AUTO_FINALIZE_REQUIRES_ADMIN_APPROVAL: true,

  // Gig Scoring Weights (community voting disabled = 0%)
  GIG_BRIEF_WEIGHT: 0.40,
  GIG_AV_QUALITY_WEIGHT: 0.30,
  GIG_POSTING_RIGHTS_WEIGHT: 0.30,
  GIG_MAX_FREE_REVISIONS: 1,

  // Whitelisted Boost platforms
  BOOST_WHITELISTED_PLATFORMS: [
    'tiktok.com',
    'vm.tiktok.com',
    'instagram.com',
    'youtube.com',
    'youtu.be',
    'facebook.com',
    'fb.watch',
    'x.com',
    'twitter.com',
    'whatsapp.com',
    'wa.me',
  ],

  // Blocked YouTube engagement-gate phrases
  BLOCKED_COMPLIANCE_PHRASES: [
    'subscribe to qualify',
    'subscribe to enter',
    'subscribe to win',
    'watch video to enter',
    'watch full video to qualify',
    'like and subscribe to qualify',
  ],
} as const;

export function generateBioVerificationCode(): string {
  const digits = crypto.randomInt(1000, 10000);
  return `${KRIETIVA_RULES.BIO_VERIFICATION_PREFIX}${digits}`;
}

export function generateBoostTrackingId(boostId: string, creatorId: string): string {
  const hash = crypto
    .createHash('sha256')
    .update(`${boostId}:${creatorId}`)
    .digest('hex')
    .slice(0, 6)
    .toUpperCase();
  return `${KRIETIVA_RULES.BIO_VERIFICATION_PREFIX}B-${hash}`;
}

export function calculateEscrowSplit(grossDepositKr: number) {
  const platformFeeKr = Math.round(grossDepositKr * KRIETIVA_RULES.PLATFORM_FEE_RATE * 100) / 100;
  const creatorPoolKr = Math.round((grossDepositKr - platformFeeKr) * 100) / 100;
  return { grossDepositKr, platformFeeKr, creatorPoolKr };
}

export function getCampaignWinnerCap(grossDepositKr: number): { min: number; max: number } {
  if (grossDepositKr < 5_000) return { min: 1, max: 1 };
  if (grossDepositKr < 15_000) return { min: 2, max: 3 };
  return { min: 1, max: 10 };
}

export function calculateBoostMaxSlots(creatorPoolKr: number): number {
  return Math.floor(creatorPoolKr / KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR);
}

/**
 * Strict 1,000-view block payout rule:
 *   < 1,000 views       -> 0 Kr
 *   1,000 - 1,999 views -> 200 Kr
 *   2,000+ views        -> 400 Kr (hard cap)
 */
export function calculateBoostMilestonePayout(verifiedViews: number): {
  milestoneViews: 0 | 1000 | 2000;
  payoutKr: number;
  unpaidReturnedKr: number;
} {
  if (verifiedViews >= 2_000) {
    return { milestoneViews: 2000, payoutKr: 400, unpaidReturnedKr: 0 };
  }
  if (verifiedViews >= 1_000) {
    return { milestoneViews: 1000, payoutKr: 200, unpaidReturnedKr: 200 };
  }
  return { milestoneViews: 0, payoutKr: 0, unpaidReturnedKr: 400 };
}

export function isWhitelistedBoostPlatform(postUrl: string): boolean {
  try {
    const host = new URL(postUrl).hostname.toLowerCase();
    return KRIETIVA_RULES.BOOST_WHITELISTED_PLATFORMS.some(
      (domain) => host === domain || host.endsWith(`.${domain}`)
    );
  } catch {
    return false;
  }
}

export function checkComplianceGuardrails(text: string): { valid: boolean; matchedPhrase?: string } {
  const lower = text.toLowerCase();
  const matched = KRIETIVA_RULES.BLOCKED_COMPLIANCE_PHRASES.find((phrase) =>
    lower.includes(phrase)
  );
  return matched ? { valid: false, matchedPhrase: matched } : { valid: true };
}

export function calculateCampaignWeightedScore(params: {
  normalizedVoteScore0to100: number;
  taskCompletion0to100: number;
  brandJudgeScore0to50: number;
}): number {
  const votePoints = Math.min(100, Math.max(0, params.normalizedVoteScore0to100)) * KRIETIVA_RULES.CAMPAIGN_VOTE_WEIGHT;
  const taskPoints = Math.min(100, Math.max(0, params.taskCompletion0to100)) * KRIETIVA_RULES.CAMPAIGN_TASK_WEIGHT;
  const judgePoints = Math.min(50, Math.max(0, params.brandJudgeScore0to50)); // already 0..50 (50% max)
  return Math.round((votePoints + taskPoints + judgePoints) * 100) / 100;
}

/**
 * Campaign auto-finalization NEVER pays winners directly.
 * It always routes to Platform Admin for approve/reject and explicitly flags
 * whether the brand completed its judgement within the 72h window.
 */
export function buildCampaignFinalizationRecord(params: {
  campaignId: string;
  brandJudged: boolean;
  finalizedBy: 'BRAND' | 'AUTO_TIMER_72H';
  combinedScore: number;
}) {
  return {
    campaignId: params.campaignId,
    status: 'PENDING_ADMIN_APPROVAL' as const,
    requiresAdminApproval: true,
    directPayoutBlocked: true,
    brandJudged: params.brandJudged,
    judgementStatusLabel: params.brandJudged
      ? 'Judged by brand/business'
      : 'Not judged by brand/business (auto-finalized after 72h)',
    finalizedBy: params.finalizedBy,
    combinedScore: params.combinedScore,
    clearanceHoldHours: KRIETIVA_RULES.CLEARANCE_HOLD_HOURS,
    maxFreeRevisions: KRIETIVA_RULES.CAMPAIGN_MAX_FREE_REVISIONS,
    finalizedAt: new Date().toISOString(),
  };
}

export function calculateGigDeliverableScore(params: {
  briefAdherence0to100: number;
  avQuality0to100: number;
  postingAndRights0to100: number;
}): number {
  const total =
    Math.min(100, Math.max(0, params.briefAdherence0to100)) * KRIETIVA_RULES.GIG_BRIEF_WEIGHT +
    Math.min(100, Math.max(0, params.avQuality0to100)) * KRIETIVA_RULES.GIG_AV_QUALITY_WEIGHT +
    Math.min(100, Math.max(0, params.postingAndRights0to100)) * KRIETIVA_RULES.GIG_POSTING_RIGHTS_WEIGHT;
  return Math.round(total * 100) / 100;
}

/**
 * FX Snapshot Ledger Rules:
 * Lock exact rate, fee, and split at deposit time so currency fluctuations
 * NEVER erode Krietiva's 30% platform margin.
 */
export interface LedgerFxSnapshot {
  direction: 'DEPOSIT' | 'WITHDRAWAL';
  currency: string;
  fiatAmount: number;
  krToFiatRateUsed: number;
  marginPct: number;
  flatFeeFiat: number;
  grossKr: number;
  platformFeeKr: number;
  netCreatorPoolKr: number;
  capturedAtIso: string;
}

export function createDepositFxSnapshot(params: {
  currency: string;
  fiatAmount: number;
  krToFiatRate: number;
  marginPct: number;
  flatFeeFiat: number;
}): LedgerFxSnapshot {
  const netFiat = Math.max(0, params.fiatAmount - params.flatFeeFiat);
  const effectiveBuyRate = params.krToFiatRate * (1 + params.marginPct);
  const grossKr = Math.round((netFiat / effectiveBuyRate) * 100) / 100;
  const { platformFeeKr, creatorPoolKr } = calculateEscrowSplit(grossKr);

  return {
    direction: 'DEPOSIT',
    currency: params.currency.toUpperCase(),
    fiatAmount: params.fiatAmount,
    krToFiatRateUsed: params.krToFiatRate,
    marginPct: params.marginPct,
    flatFeeFiat: params.flatFeeFiat,
    grossKr,
    platformFeeKr,
    netCreatorPoolKr: creatorPoolKr,
    capturedAtIso: new Date().toISOString(),
  };
}
