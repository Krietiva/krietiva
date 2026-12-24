import { Router, Response } from 'express';
import crypto from 'crypto';
import { prisma } from '../../config/database.js';
import { authMiddleware, optionalAuth, AuthRequest } from '../../middleware/auth.js';
import { validateProfileOwnership, preventSensitiveFieldModification } from '../../middleware/ownership.js';
import { sanitizeProfileUpdate, sanitizeSearchQuery } from '../../middleware/sanitization.js';
import { getQueryString } from '../../utils/queryParams.js';
import { UserService } from './user.service.js';
import { SubscriptionService } from './subscription.service.js';
import { z } from 'zod';


// Helper to safely extract string from query parameter
function getQueryParam(param: string | string[] | undefined): string | undefined {
  if (Array.isArray(param)) return param[0];
  return param;
}
const router = Router();

const updateProfileSchema = z.object({
  first_name: z.string().min(2).max(50).optional(),
  last_name: z.string().min(2).max(50).optional(),
  username: z.string().min(3).max(30).regex(/^[a-zA-Z0-9_]+$/).optional(),
  bio: z.string().max(300).optional(),
  avatar_url: z.string().url().optional().or(z.literal('')).nullable(),
  cover_photo_url: z.string().url().optional().or(z.literal('')).nullable(),
  selectedNiches: z.array(z.string()).max(5).optional(),
  customNiches: z.array(z.string()).max(3).optional()
});


const bioLinksSchema = z.array(z.object({
  label: z.string().min(1).max(30),
  url: z.string().url(),
  icon: z.string().optional()
})).max(5);

const updateTiersSchema = z.array(z.object({
  tier: z.enum(['TOP_FUN', 'REAL_FAN', 'TRUE_FAN', 'SUPER_FAN']),
  krAmount: z.number().positive(),
  benefits: z.string().min(1).max(500),
  isEnabled: z.boolean()
})).min(1).max(4);

const subscribeSchema = z.object({
  tier: z.enum(['TOP_FUN', 'REAL_FAN', 'TRUE_FAN', 'SUPER_FAN'])
});

// ─── PROFILE ──────────────────────────────────────

// GET /api/v1/users/me
router.get('/me', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const profile = await UserService.getProfile(req.userId!, req.userId!);
    res.status(200).json(profile);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// PUT /api/v1/users/me
router.put('/me', authMiddleware, preventSensitiveFieldModification, sanitizeProfileUpdate, async (req: AuthRequest, res: Response) => {
  try {
    const data = updateProfileSchema.parse(req.body);
    await UserService.updateProfile(req.userId!, data);
    const fullProfile = await UserService.getProfile(req.userId!, req.userId!);
    res.status(200).json(fullProfile);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(400).json({ error: error.message });
    }
  }
});

// DELETE /api/v1/users/me — Permanently delete authenticated user's account
router.delete('/me', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    await prisma.user.delete({ where: { id: userId } });
    res.status(200).json({ success: true, message: 'Account deleted permanently' });
  } catch (error: any) {
    res.status(500).json({ error: error.message || 'Failed to delete account' });
  }
});

// PUT /api/v1/users/me/bio-links
router.put('/me/bio-links', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const links = bioLinksSchema.parse(req.body) as { label: string; url: string; icon?: string; }[];
    const result = await UserService.updateBioLinks(req.userId!, links);
    res.status(200).json(result);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

// GET /api/v1/users/me/settings
router.get('/me/settings', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    const [user, prefs] = await Promise.all([
      prisma.user.findUnique({
        where: { id: userId },
        select: { account_type: true, is_admin: true, email: true },
      }),
      prisma.user_preferences.findUnique({
        where: { user_id: userId },
      }),
    ]);
    res.status(200).json({
      pushNotifications: prefs?.push_notifications ?? true,
      autoplayVideos: prefs?.autoplay_videos ?? true,
      dataSaver: prefs?.data_saver ?? false,
      accountType: user?.account_type ?? 'CREATOR',
      isAdmin: user?.is_admin ?? false,
      email: user?.email ?? null,
    });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// PATCH /api/v1/users/me/settings
router.patch('/me/settings', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    const existing = await prisma.user_preferences.findUnique({ where: { user_id: userId } });
    const pushNotifications = typeof req.body.pushNotifications === 'boolean'
      ? req.body.pushNotifications
      : (existing?.push_notifications ?? true);
    const autoplayVideos = typeof req.body.autoplayVideos === 'boolean'
      ? req.body.autoplayVideos
      : (existing?.autoplay_videos ?? true);
    const dataSaver = typeof req.body.dataSaver === 'boolean'
      ? req.body.dataSaver
      : (existing?.data_saver ?? false);

    await prisma.user_preferences.upsert({
      where: { user_id: userId },
      update: {
        push_notifications: pushNotifications,
        autoplay_videos: autoplayVideos,
        data_saver: dataSaver,
      },
      create: {
        user_id: userId,
        push_notifications: pushNotifications,
        autoplay_videos: autoplayVideos,
        data_saver: dataSaver,
      },
    });

    let accountType: string | undefined;
    if (req.body.accountType === 'CREATOR' || req.body.accountType === 'BUSINESS') {
      const u = await prisma.user.update({
        where: { id: userId },
        data: { account_type: req.body.accountType },
        select: { account_type: true },
      });
      accountType = u.account_type;
    } else {
      const u = await prisma.user.findUnique({
        where: { id: userId },
        select: { account_type: true },
      });
      accountType = u?.account_type;
    }

    res.status(200).json({ pushNotifications, autoplayVideos, dataSaver, accountType });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/me/judging-access
// Shows Judging Portal only to Admin, users with active/past items to judge, or invited judges.
router.get('/me/judging-access', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    const [user, ownedContests, invitedJudges, ownedGigs] = await Promise.all([
      prisma.user.findUnique({ where: { id: userId }, select: { is_admin: true, account_type: true } }),
      prisma.contest.count({ where: { creator_id: userId } }),
      prisma.contest_judges.count({ where: { user_id: userId } }),
      prisma.gig.count({ where: { brand_id: userId } }).catch(() => 0),
    ]);
    const hasAccess = Boolean(user?.is_admin) || ownedContests > 0 || invitedJudges > 0 || ownedGigs > 0;
    res.status(200).json({
      hasAccess,
      isAdmin: Boolean(user?.is_admin),
      accountType: user?.account_type ?? 'CREATOR',
      counts: { challenges: ownedContests, invitedChallenges: invitedJudges, gigs: ownedGigs },
    });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/me/profile-views
router.get('/me/profile-views', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const targetUserId = req.userId!;
    const [totalViews, rawViews] = await Promise.all([
      prisma.profile_view.count({ where: { target_user_id: targetUserId } }),
      prisma.profile_view.findMany({
        where: { target_user_id: targetUserId },
        orderBy: { viewed_at: 'desc' },
        take: 50,
      }),
    ]);
    const uniqueViewerIds = Array.from(new Set(rawViews.map((v) => v.viewer_id)));
    const viewers = uniqueViewerIds.length
      ? await prisma.user.findMany({
          where: { id: { in: uniqueViewerIds } },
          select: { id: true, username: true, display_name: true, avatar_url: true, is_verified: true },
        })
      : [];
    const viewerMap = new Map(viewers.map((v: any) => [v.id, v]));
    const items = rawViews
      .map((v) => {
        const u = viewerMap.get(v.viewer_id);
        return u
          ? {
              viewerId: u.id,
              username: u.username,
              displayName: u.display_name,
              avatarUrl: u.avatar_url,
              isVerified: u.is_verified,
              viewedAt: v.viewed_at.toISOString(),
            }
          : null;
      })
      .filter(Boolean);
    res.status(200).json({ totalViews, items });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/:id
router.get('/:id', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const targetId = String(req.params.id);
    if (req.userId && req.userId !== targetId) {
      await prisma.profile_view.create({
        data: {
          id: crypto.randomUUID(),
          target_user_id: targetId,
          viewer_id: req.userId,
        },
      }).catch(() => {});
    }
    const profile = await UserService.getProfile(targetId, req.userId);
    res.status(200).json(profile);
  } catch (error: any) {
    res.status(404).json({ error: 'User not found' });
  }
});

// ─── ADMIRE / LOVER ───────────────────────────────

// POST /api/v1/users/:id/admire
router.post('/:id/admire', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await UserService.admire(req.userId!, String(req.params.id));
    res.status(200).json(result);
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// DELETE /api/v1/users/:id/admire
router.delete('/:id/admire', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await UserService.unadmire(req.userId!, String(req.params.id));
    res.status(200).json(result);
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// DELETE /api/v1/users/:id/love — Unlove: remove mutual Lovers status but keep Admiring
router.delete('/:id/love', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await UserService.unlove(req.userId!, String(req.params.id));
    res.status(200).json(result);
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

// GET /api/v1/users/:id/admirers
router.get('/:id/admirers', async (req: AuthRequest, res: Response) => {
  try {
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const result = await UserService.getAdmirers(String(req.params.id), cursor);
    res.status(200).json(result);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/:id/admiring
router.get('/:id/admiring', async (req: AuthRequest, res: Response) => {
  try {
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const result = await UserService.getAdmiring(String(req.params.id), cursor);
    res.status(200).json(result);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/:id/lovers
router.get('/:id/lovers', async (req: AuthRequest, res: Response) => {
  try {
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const result = await UserService.getLovers(String(req.params.id), cursor);
    res.status(200).json(result);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/users/search/creators
router.get('/search/creators', sanitizeSearchQuery, async (req: AuthRequest, res: Response) => {
  try {
    const minAdmirers = req.query.minAdmirers ? parseInt(getQueryString(req.query.minAdmirers) || '') : undefined;
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const result = await UserService.searchCreatorsByAdmireCount(minAdmirers, cursor);
    res.status(200).json(result);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// ─── MILESTONES ───────────────────────────────────

// GET /api/v1/users/me/milestones
router.get('/me/milestones', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const progress = await UserService.getUserMilestoneProgress(req.userId!);
    res.status(200).json(progress);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/milestones (mounted separately or here)
router.get('/milestones', async (_req: AuthRequest, res: Response) => {
  try {
    const milestones = await UserService.getMilestones();
    res.status(200).json(milestones);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// ─── SUBSCRIPTIONS ────────────────────────────────

// GET /api/v1/users/me/subscription-tiers
router.get('/me/subscription-tiers', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const tiers = await SubscriptionService.getCreatorTiers(req.userId!);
    res.status(200).json(tiers);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// PUT /api/v1/users/me/subscription-tiers
router.put('/me/subscription-tiers', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const tiers = updateTiersSchema.parse(req.body) as { tier: string; krAmount: number; benefits: string; isEnabled: boolean; }[];
    const result = await SubscriptionService.updateTiers(req.userId!, tiers);
    res.status(200).json(result);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

// GET /api/v1/users/:id/subscription-tiers
router.get('/:id/subscription-tiers', async (req: AuthRequest, res: Response) => {
  try {
    const tiers = await SubscriptionService.getAvailableTiers(String(req.params.id));
    res.status(200).json(tiers);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

// POST /api/v1/users/:id/subscribe
router.post('/:id/subscribe', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const { tier } = subscribeSchema.parse(req.body);
    const subscription = await SubscriptionService.subscribe(req.userId!, String(req.params.id), tier);
    res.status(200).json(subscription);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(400).json({ error: error.message });
    }
  }
});

// DELETE /api/v1/users/:id/subscribe
router.delete('/:id/subscribe', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await SubscriptionService.unsubscribe(req.userId!, String(req.params.id));
    res.status(200).json(result);
  } catch (error: any) {
    res.status(400).json({ error: error.message });
  }
});

export default router;
