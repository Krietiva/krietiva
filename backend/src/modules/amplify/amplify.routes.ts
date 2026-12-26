import { Router, Response } from 'express';
import crypto from 'crypto';
import { z } from 'zod';
import { prisma } from '../../config/database.js';
import { authMiddleware, optionalAuth, AuthRequest } from '../../middleware/auth.js';
import {
  KRIETIVA_RULES,
  calculateBoostMaxSlots,
  calculateBoostMilestonePayout,
  calculateEscrowSplit,
  checkComplianceGuardrails,
  generateBoostTrackingId,
  isWhitelistedBoostPlatform,
} from '../../config/krietivaRules.js';

const router = Router();

const normalizeUrl = (val: unknown) => {
  if (typeof val !== 'string') return val;
  const trimmed = val.trim();
  if (!trimmed) return trimmed;
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  return `https://${trimmed}`;
};

const createBoostSchema = z.object({
  title: z.string().min(3).max(120),
  mediaUrl: z.preprocess(normalizeUrl, z.string().url()),
  mediaType: z.enum(['video', 'image', 'audio']).default('video'),
  mandatoryCaption: z.string().min(5).max(500),
  ctaLink: z.preprocess(normalizeUrl, z.string().url()),
  niches: z.array(z.string()).default([]),
  location: z.string().min(2).max(200),
  grossDepositKr: z.number().min(KRIETIVA_RULES.BOOST_MIN_DEPOSIT_KR),
  // Hyper-local & demographic targeting (foreground approximate ~500m-1km only; no continuous house-level GPS)
  targetCountries: z.array(z.string()).default([]),
  targetCities: z.array(z.string()).default([]),
  targetTowns: z.array(z.string()).default([]),
  targetPinLabel: z.string().max(160).optional(),
  targetRadiusKm: z.number().min(0).max(5000).optional(),
  targetAgeMin: z.number().int().min(13).max(99).optional(),
  targetAgeMax: z.number().int().min(13).max(99).optional(),
  targetGender: z.enum(['ALL', 'FEMALE', 'MALE', 'NON_BINARY']).default('ALL'),
});

const submitProofSchema = z.object({
  postUrl: z.string().url(),
  analyticsRecordingUrl: z.string().url(),
  claimedViews: z.number().int().min(0).default(0),
});

const brandReviewSchema = z.object({
  action: z.enum(['APPROVE', 'FLAG_VIOLATION']),
  note: z.string().max(400).optional(),
  verifiedViews: z.number().int().min(0).optional(),
});

function serializeBoost(b: any) {
  return {
    id: b.id,
    brandId: b.brand_id,
    title: b.title,
    mediaUrl: b.media_url,
    mediaType: b.media_type,
    mandatoryCaption: b.mandatory_caption,
    ctaLink: b.cta_link,
    niches: b.niches,
    location: b.location,
    grossDepositKr: b.gross_deposit_kr,
    platformFeeKr: b.platform_fee_kr,
    creatorPoolKr: b.creator_pool_kr,
    remainingPoolKr: b.remaining_pool_kr,
    maxConcurrentSlots: b.max_concurrent_slots,
    status: b.status,
    createdAt: b.created_at instanceof Date ? b.created_at.toISOString() : b.created_at,
    slots: (b.slots || []).map(serializeSlot),
  };
}

function serializeSlot(s: any) {
  return {
    id: s.id,
    gigId: s.gig_id,
    creatorId: s.creator_id,
    trackingId: s.tracking_id,
    reservedKr: s.reserved_kr,
    status: s.status,
    claimedAt: s.claimed_at instanceof Date ? s.claimed_at.toISOString() : s.claimed_at,
    expiresAt: s.expires_at instanceof Date ? s.expires_at.toISOString() : s.expires_at,
    postUrl: s.post_url,
    analyticsRecordingUrl: s.analytics_recording_url,
    verifiedViews: s.verified_views,
    payoutKr: s.payout_kr,
    brandReviewNote: s.brand_review_note,
    brandReviewDeadline: s.brand_review_deadline instanceof Date ? s.brand_review_deadline.toISOString() : s.brand_review_deadline,
    clearanceReleaseAt: s.clearance_release_at instanceof Date ? s.clearance_release_at.toISOString() : s.clearance_release_at,
  };
}

// GET /api/v1/gigs — List live Gigs from Postgres
router.get('/', optionalAuth, async (_req: AuthRequest, res: Response) => {
  try {
    const gigs = await prisma.gig.findMany({
      include: { slots: true },
      orderBy: { created_at: 'desc' },
    });
    res.status(200).json({ items: gigs.map(serializeBoost), rules: KRIETIVA_RULES });
  } catch (error: any) {
    res.status(500).json({ error: error.message || 'Failed to load Gigs' });
  }
});

// GET /api/v1/gigs/rules — Canonical rules for client sync
router.get('/rules', (_req: AuthRequest, res: Response) => {
  res.status(200).json(KRIETIVA_RULES);
});

// POST /api/v1/gigs — Brand/Business or Admin only; deducts from Brand Ad Wallet (Admin bypasses Kr balance check)
router.post('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const data = createBoostSchema.parse(req.body);
    const guard = checkComplianceGuardrails(`${data.title} ${data.mandatoryCaption} ${data.ctaLink}`);
    if (!guard.valid) {
      res.status(400).json({
        error: `Blocked engagement-gate phrase detected: "${guard.matchedPhrase}"`,
        code: 'COMPLIANCE_VIOLATION',
      });
      return;
    }

    const user = await prisma.user.findUnique({
      where: { id: req.userId! },
      select: {
        id: true,
        account_type: true,
        is_admin: true,
        wallets: { select: { kr_balance: true, brand_ad_kr_balance: true } },
      },
    });

    if (!user) {
      res.status(404).json({ error: 'User not found' });
      return;
    }

    // Role Matrix: only Brand/Business or Admin can launch Gigs
    if (!user.is_admin && user.account_type !== 'BUSINESS') {
      res.status(403).json({
        error: 'Gigs are available only to Brand/Business accounts. Switch to Brand Mode in Settings.',
        code: 'BRAND_ROLE_REQUIRED',
      });
      return;
    }

    // Dual Wallet: Brand accounts spend strictly from brand_ad_kr_balance; Admin can create with Kr. 0
    const brandBalanceKr = Number(user.wallets?.brand_ad_kr_balance ?? 0);
    if (!user.is_admin && brandBalanceKr < data.grossDepositKr) {
      res.status(402).json({
        error: `Insufficient Brand Ad Wallet balance (${brandBalanceKr} Kr). Need ${data.grossDepositKr} Kr to launch this Gig. Top up or reinvest Creator earnings.`,
        code: 'INSUFFICIENT_BALANCE',
      });
      return;
    }

    const split = calculateEscrowSplit(data.grossDepositKr);
    const maxConcurrentSlots = calculateBoostMaxSlots(split.creatorPoolKr);

    const created = await prisma.$transaction(async (tx) => {
      if (!user.is_admin) {
        await tx.wallets.update({
          where: { user_id: user.id },
          data: { brand_ad_kr_balance: { decrement: data.grossDepositKr } },
        });
      }
      return tx.gig.create({
        data: {
          id: crypto.randomUUID(),
          brand_id: req.userId!,
          title: data.title,
          media_url: data.mediaUrl,
          media_type: data.mediaType,
          mandatory_caption: data.mandatoryCaption,
          cta_link: data.ctaLink,
          niches: data.niches,
          location: data.location,
          gross_deposit_kr: split.grossDepositKr,
          platform_fee_kr: split.platformFeeKr,
          creator_pool_kr: split.creatorPoolKr,
          remaining_pool_kr: split.creatorPoolKr,
          max_concurrent_slots: maxConcurrentSlots,
          status: 'LIVE',
        },
        include: { slots: true },
      });
    });

    res.status(201).json(serializeBoost(created));
  } catch (error: any) {
    res.status(400).json({ error: error.name === 'ZodError' ? 'Validation failed' : error.message, details: error.errors });
  }
});

// POST /api/v1/gigs/:id/claim — Claim a 400 Kr slot (24h timer) atomically in Postgres
router.post('/:id/claim', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const gigId = String(req.params.id);
    const userId = req.userId!;

    const result = await prisma.$transaction(async (tx) => {
      const gig = await tx.gig.findUnique({
        where: { id: gigId },
        include: { slots: true },
      });
      if (!gig) {
        throw Object.assign(new Error('Gig not found'), { status: 404 });
      }

      // Hard Anti-Collusion Rule: block claiming a Gig funded by your own account
      if (gig.brand_id === userId) {
        throw Object.assign(
          new Error('Anti-collusion policy: you cannot claim a Gig slot on your own Gig.'),
          { status: 403 }
        );
      }

      const now = new Date();
      let freedKr = 0;
      for (const s of gig.slots) {
        if (s.status === 'CLAIMED' && s.expires_at < now) {
          await tx.gig_slot.update({
            where: { id: s.id },
            data: { status: 'EXPIRED', reserved_kr: 0 },
          });
          freedKr += s.reserved_kr;
        }
      }

      const remainingPool = gig.remaining_pool_kr + freedKr;
      const activeSlot = gig.slots.find(
        (s: any) =>
          s.creator_id === userId &&
          !['EXPIRED', 'REJECTED'].includes(s.status) &&
          !(s.status === 'CLAIMED' && s.expires_at < now)
      );
      if (activeSlot) {
        throw Object.assign(new Error('You already have an active slot on this Gig'), { status: 400 });
      }

      if (remainingPool < KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR) {
        throw Object.assign(new Error('All slots are currently reserved. Please check back soon.'), { status: 409 });
      }

      const trackingId = generateBoostTrackingId(gig.id, userId);
      const expiresAt = new Date(now.getTime() + KRIETIVA_RULES.BOOST_SLOT_CLAIM_HOURS * 3600 * 1000);

      const slot = await tx.gig_slot.create({
        data: {
          id: crypto.randomUUID(),
          gig_id: gig.id,
          creator_id: userId,
          tracking_id: trackingId,
          reserved_kr: KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR,
          status: 'CLAIMED',
          claimed_at: now,
          expires_at: expiresAt,
        },
      });

      await tx.gig.update({
        where: { id: gig.id },
        data: { remaining_pool_kr: remainingPool - KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR },
      });

      return { gig, slot };
    });

    res.status(201).json({
      slot: serializeSlot(result.slot),
      watermarkedCaption: `${result.gig.mandatory_caption} #${result.slot.tracking_id}`,
      ctaLink: result.gig.cta_link,
      mediaUrl: result.gig.media_url,
    });
  } catch (error: any) {
    res.status(error.status || 400).json({ error: error.message });
  }
});

// POST /api/v1/gigs/:id/slots/:slotId/submit-proof — Whitelisted platform check + 5s analytics recording
router.post('/:id/slots/:slotId/submit-proof', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const gigId = String(req.params.id);
    const slotId = String(req.params.slotId);
    const slot = await prisma.gig_slot.findFirst({
      where: { id: slotId, gig_id: gigId, creator_id: req.userId! },
    });
    if (!slot) {
      res.status(404).json({ error: 'Gig slot not found' });
      return;
    }

    const data = submitProofSchema.parse(req.body);
    if (!isWhitelistedBoostPlatform(data.postUrl)) {
      res.status(400).json({
        error: 'Only TikTok, Instagram, YouTube Shorts, Facebook Reels, X, and WhatsApp links are allowed.',
        code: 'PLATFORM_NOT_WHITELISTED',
      });
      return;
    }

    // 72h brand review window
    const brandReviewDeadline = new Date(
      Date.now() + KRIETIVA_RULES.BOOST_BRAND_REVIEW_HOURS * 3600 * 1000
    );

    const updated = await prisma.gig_slot.update({
      where: { id: slot.id },
      data: {
        post_url: data.postUrl,
        analytics_recording_url: data.analyticsRecordingUrl,
        verified_views: data.claimedViews,
        status: 'PENDING_ADMIN_CHECK',
        brand_review_deadline: brandReviewDeadline,
      },
    });

    res.status(200).json({ slot: serializeSlot(updated) });
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// POST /api/v1/gigs/:id/slots/:slotId/review — Brand 72h Review (Approve / Flag Violation; NO revisions)
router.post('/:id/slots/:slotId/review', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const gigId = String(req.params.id);
    const slotId = String(req.params.slotId);

    if (req.body?.action === 'REQUEST_REVISION') {
      res.status(400).json({
        error: 'Brand revisions are not applicable on Gigs because the brand supplies the media.',
        code: 'REVISIONS_DISABLED_FOR_GIGS',
      });
      return;
    }

    const data = brandReviewSchema.parse(req.body);

    const result = await prisma.$transaction(async (tx) => {
      const gig = await tx.gig.findUnique({ where: { id: gigId } });
      if (!gig || gig.brand_id !== req.userId!) {
        throw Object.assign(new Error('Only the brand owner can review this Gig submission'), { status: 403 });
      }
      const slot = await tx.gig_slot.findFirst({ where: { id: slotId, gig_id: gigId } });
      if (!slot) {
        throw Object.assign(new Error('Slot not found'), { status: 404 });
      }

      if (data.action === 'FLAG_VIOLATION') {
        const updatedSlot = await tx.gig_slot.update({
          where: { id: slot.id },
          data: { status: 'REJECTED', brand_review_note: data.note, reserved_kr: 0 },
        });
        const updatedGig = await tx.gig.update({
          where: { id: gig.id },
          data: { remaining_pool_kr: { increment: slot.reserved_kr } },
        });
        return { slot: updatedSlot, payout: null, remainingPoolKr: updatedGig.remaining_pool_kr };
      }

      // APPROVE — strict 1,000-view block payout + 72h clearance hold
      const views = data.verifiedViews ?? slot.verified_views ?? 0;
      const payout = calculateBoostMilestonePayout(views);
      const clearanceReleaseAt = new Date(
        Date.now() + KRIETIVA_RULES.CLEARANCE_HOLD_HOURS * 3600 * 1000
      );

      const updatedSlot = await tx.gig_slot.update({
        where: { id: slot.id },
        data: {
          verified_views: views,
          payout_kr: payout.payoutKr,
          status: 'APPROVED',
          brand_review_note: data.note,
          clearance_release_at: clearanceReleaseAt,
          reserved_kr: payout.payoutKr,
        },
      });

      const updatedGig = await tx.gig.update({
        where: { id: gig.id },
        data: { remaining_pool_kr: { increment: payout.unpaidReturnedKr } },
      });

      return { slot: updatedSlot, payout, remainingPoolKr: updatedGig.remaining_pool_kr };
    });

    res.status(200).json({
      slot: serializeSlot(result.slot),
      payout: result.payout,
      remainingPoolKr: result.remainingPoolKr,
    });
  } catch (error: any) {
    res.status(error.status || 400).json({ error: error.message });
  }
});

export default router;
