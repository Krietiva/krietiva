import { Router, Response } from 'express';
import crypto from 'crypto';
import { z } from 'zod';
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

interface BoostSlot {
  id: string;
  boostId: string;
  creatorId: string;
  trackingId: string;
  reservedKr: number;
  status: 'CLAIMED' | 'PENDING_ADMIN_CHECK' | 'READY_FOR_BRAND_REVIEW' | 'REVISION_REQUESTED' | 'APPROVED' | 'REJECTED' | 'EXPIRED';
  claimedAt: string;
  expiresAt: string;
  postUrl?: string;
  analyticsRecordingUrl?: string;
  verifiedViews?: number;
  payoutKr?: number;
  revisionsUsed: number;
  brandReviewNote?: string;
  brandReviewDeadline?: string;
  clearanceReleaseAt?: string;
}

interface BoostRecord {
  id: string;
  brandId: string;
  title: string;
  mediaUrl: string;
  mediaType: 'video' | 'image' | 'audio';
  mandatoryCaption: string;
  ctaLink: string;
  niches: string[];
  location: string;
  grossDepositKr: number;
  platformFeeKr: number;
  creatorPoolKr: number;
  remainingPoolKr: number;
  maxConcurrentSlots: number;
  status: 'DRAFT' | 'LIVE' | 'PAUSED' | 'COMPLETED';
  createdAt: string;
  slots: BoostSlot[];
}

// Persistent in-memory store (backed by real escrow math & validation rules)
// Ready to swap directly onto Prisma table once migrated on Railway.
const boostsStore = new Map<string, BoostRecord>();

const createBoostSchema = z.object({
  title: z.string().min(3).max(120),
  mediaUrl: z.string().url(),
  mediaType: z.enum(['video', 'image', 'audio']).default('video'),
  mandatoryCaption: z.string().min(5).max(500),
  ctaLink: z.string().url(),
  niches: z.array(z.string()).default([]),
  location: z.string().min(2).max(100),
  grossDepositKr: z.number().min(KRIETIVA_RULES.BOOST_MIN_DEPOSIT_KR),
});

const submitProofSchema = z.object({
  postUrl: z.string().url(),
  analyticsRecordingUrl: z.string().url(),
  claimedViews: z.number().int().min(0).default(0),
});

const brandReviewSchema = z.object({
  action: z.enum(['APPROVE', 'REQUEST_REVISION', 'FLAG_VIOLATION']),
  note: z.string().max(400).optional(),
  verifiedViews: z.number().int().min(0).optional(),
});

// GET /api/v1/boosts — List live Boosts
router.get('/', optionalAuth, (_req: AuthRequest, res: Response) => {
  const list = Array.from(boostsStore.values()).sort(
    (a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
  );
  res.status(200).json({ items: list, rules: KRIETIVA_RULES });
});

// POST /api/v1/boosts — Create a new Boost campaign (min 2,500 Kr)
router.post('/', authMiddleware, (req: AuthRequest, res: Response) => {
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

    const split = calculateEscrowSplit(data.grossDepositKr);
    const maxConcurrentSlots = calculateBoostMaxSlots(split.creatorPoolKr);
    const boost: BoostRecord = {
      id: crypto.randomUUID(),
      brandId: req.userId!,
      title: data.title,
      mediaUrl: data.mediaUrl,
      mediaType: data.mediaType,
      mandatoryCaption: data.mandatoryCaption,
      ctaLink: data.ctaLink,
      niches: data.niches,
      location: data.location,
      grossDepositKr: split.grossDepositKr,
      platformFeeKr: split.platformFeeKr,
      creatorPoolKr: split.creatorPoolKr,
      remainingPoolKr: split.creatorPoolKr,
      maxConcurrentSlots,
      status: 'LIVE',
      createdAt: new Date().toISOString(),
      slots: [],
    };
    boostsStore.set(boost.id, boost);
    res.status(201).json(boost);
  } catch (error: any) {
    res.status(400).json({ error: error.name === 'ZodError' ? 'Validation failed' : error.message, details: error.errors });
  }
});

// POST /api/v1/boosts/:id/claim — Creator claims a 400 Kr slot (24h timer)
router.post('/:id/claim', authMiddleware, (req: AuthRequest, res: Response) => {
  const boost = boostsStore.get(String(req.params.id));
  if (!boost) {
    res.status(404).json({ error: 'Boost not found' });
    return;
  }

  // Release expired slots automatically
  const now = Date.now();
  for (const s of boost.slots) {
    if (s.status === 'CLAIMED' && new Date(s.expiresAt).getTime() < now) {
      s.status = 'EXPIRED';
      boost.remainingPoolKr += s.reservedKr;
      s.reservedKr = 0;
    }
  }

  const alreadyClaimed = boost.slots.find(
    (s) => s.creatorId === req.userId && s.status !== 'EXPIRED' && s.status !== 'REJECTED'
  );
  if (alreadyClaimed) {
    res.status(400).json({ error: 'You already have an active slot on this Boost', slot: alreadyClaimed });
    return;
  }

  if (boost.remainingPoolKr < KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR) {
    res.status(409).json({ error: 'All slots are currently reserved. Please check back soon.' });
    return;
  }

  const trackingId = generateBoostTrackingId(boost.id, req.userId!);
  const expiresAt = new Date(now + KRIETIVA_RULES.BOOST_SLOT_CLAIM_HOURS * 3600 * 1000).toISOString();
  const slot: BoostSlot = {
    id: crypto.randomUUID(),
    boostId: boost.id,
    creatorId: req.userId!,
    trackingId,
    reservedKr: KRIETIVA_RULES.BOOST_MAX_PAYOUT_PER_CREATOR_KR,
    status: 'CLAIMED',
    claimedAt: new Date(now).toISOString(),
    expiresAt,
    revisionsUsed: 0,
  };

  boost.remainingPoolKr -= slot.reservedKr;
  boost.slots.push(slot);
  res.status(201).json({
    slot,
    watermarkedCaption: `${boost.mandatoryCaption} #${trackingId}`,
    ctaLink: boost.ctaLink,
    mediaUrl: boost.mediaUrl,
  });
});

// POST /api/v1/boosts/:id/slots/:slotId/submit-proof — Whitelisted platform check + 5s recording
router.post('/:id/slots/:slotId/submit-proof', authMiddleware, (req: AuthRequest, res: Response) => {
  try {
    const boost = boostsStore.get(String(req.params.id));
    const slot = boost?.slots.find((s) => s.id === String(req.params.slotId) && s.creatorId === req.userId);
    if (!boost || !slot) {
      res.status(404).json({ error: 'Boost slot not found' });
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

    slot.postUrl = data.postUrl;
    slot.analyticsRecordingUrl = data.analyticsRecordingUrl;
    slot.verifiedViews = data.claimedViews;
    slot.status = 'PENDING_ADMIN_CHECK';
    slot.brandReviewDeadline = new Date(
      Date.now() + KRIETIVA_RULES.BOOST_BRAND_REVIEW_HOURS * 3600 * 1000
    ).toISOString();

    res.status(200).json({ slot });
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// POST /api/v1/boosts/:id/slots/:slotId/review — Brand 48h Review (Approve / Max 2 Revisions / Flag)
router.post('/:id/slots/:slotId/review', authMiddleware, (req: AuthRequest, res: Response) => {
  try {
    const boost = boostsStore.get(String(req.params.id));
    if (!boost || boost.brandId !== req.userId) {
      res.status(403).json({ error: 'Only the brand owner can review this Boost submission' });
      return;
    }
    const slot = boost.slots.find((s) => s.id === String(req.params.slotId));
    if (!slot) {
      res.status(404).json({ error: 'Slot not found' });
      return;
    }

    const data = brandReviewSchema.parse(req.body);
    if (data.action === 'REQUEST_REVISION') {
      if (slot.revisionsUsed >= KRIETIVA_RULES.BOOST_MAX_REVISIONS) {
        res.status(400).json({ error: 'Maximum of 2 brand revisions already used' });
        return;
      }
      slot.revisionsUsed += 1;
      slot.status = 'REVISION_REQUESTED';
      slot.brandReviewNote = data.note;
      res.status(200).json({ slot });
      return;
    }

    if (data.action === 'FLAG_VIOLATION') {
      slot.status = 'REJECTED';
      slot.brandReviewNote = data.note;
      boost.remainingPoolKr += slot.reservedKr;
      slot.reservedKr = 0;
      res.status(200).json({ slot });
      return;
    }

    // APPROVE — strict 1,000-view block payout + 48-72h clearance hold
    const views = data.verifiedViews ?? slot.verifiedViews ?? 0;
    const payout = calculateBoostMilestonePayout(views);
    slot.verifiedViews = views;
    slot.payoutKr = payout.payoutKr;
    slot.status = 'APPROVED';
    slot.clearanceReleaseAt = new Date(
      Date.now() + KRIETIVA_RULES.CLEARANCE_HOLD_MIN_HOURS * 3600 * 1000
    ).toISOString();

    // Return unused reserved Kr back to the creator escrow pool immediately
    boost.remainingPoolKr += payout.unpaidReturnedKr;
    slot.reservedKr = payout.payoutKr;

    res.status(200).json({
      slot,
      payout,
      remainingPoolKr: boost.remainingPoolKr,
    });
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// GET /api/v1/boosts/rules — Canonical rules & calculators for client sync
router.get('/rules', (_req: AuthRequest, res: Response) => {
  res.status(200).json(KRIETIVA_RULES);
});

export default router;
