import { Router, Response } from 'express';
import { authMiddleware, optionalAuth, AuthRequest } from '../../middleware/auth.js';
import { ShortsService } from './shorts.service.js';
import { z } from 'zod';
import { SubscriptionTierType } from '@prisma/client';


// Helper to safely extract string from query parameter
function getQueryParam(param: string | string[] | undefined): string | undefined {
  if (Array.isArray(param)) return param[0];
  return param;
}
const router = Router();

const createShortSchema = z.object({
  videoUrl: z.string().url(),
  caption: z.string().max(500).optional(),
  musicTrack: z.string().max(200).optional(),
  linkedProductId: z.string().uuid().optional(),
  isLocked: z.boolean().optional(),
  requiredTier: z.nativeEnum(SubscriptionTierType).optional(),
  unlockAmountKr: z.number().positive().optional()
});

// GET /api/v1/shorts - Get shorts feed (default endpoint)
router.get('/', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const type = (req.query.type || req.query.tab) as string || 'discover';
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const limit = req.query.limit ? parseInt(req.query.limit as string) : 20;
    
    if (!['discover', 'lovers', 'admiring'].includes(type)) {
      return res.status(400).json({ error: 'Invalid feed type. Must be "discover", "lovers", or "admiring"' });
    }

    const result = await ShortsService.getFeed(type, cursor, limit, req.userId);
    return res.status(200).json(result);
  } catch (error: any) {
    return res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/shorts/feed
router.get('/feed', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const type = (req.query.type || req.query.tab) as string || 'discover';
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const limit = req.query.limit ? parseInt(req.query.limit as string) : 20;
    
    if (!['discover', 'lovers', 'admiring'].includes(type)) {
      return res.status(400).json({ error: 'Invalid feed type. Must be "discover", "lovers", or "admiring"' });
    }

    const result = await ShortsService.getFeed(type, cursor, limit, req.userId);
    return res.status(200).json(result);
  } catch (error: any) {
    return res.status(500).json({ error: error.message });
  }
});

// GET /api/v1/shorts/user/:userId - Get shorts uploaded by a specific user
router.get('/user/:userId', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const targetUserId = String(req.params.userId);
    const cursor = typeof req.query.cursor === 'string' ? req.query.cursor : undefined;
    const limit = req.query.limit ? parseInt(req.query.limit as string) : 30;

    const result = await ShortsService.getUserShorts(targetUserId, cursor, limit, req.userId);
    return res.status(200).json(result);
  } catch (error: any) {
    return res.status(500).json({ error: error.message });
  }
});

// POST /api/v1/shorts
router.post('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const data = createShortSchema.parse(req.body);
    const short = await ShortsService.createShort({
      creator_id: req.userId!,
      ...(data as any)
    });
    return res.status(201).json(short);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      return res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      return res.status(400).json({ error: error.message });
    }
  }
});

// POST /api/v1/shorts/:id/like
router.post('/:id/like', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await ShortsService.toggleLike(req.userId!, String(req.params.id));
    return res.status(200).json(result);
  } catch (error: any) {
    return res.status(400).json({ error: error.message });
  }
});

// DELETE /api/v1/shorts/:id - Delete own short
router.delete('/:id', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const result = await ShortsService.deleteShort(req.userId!, String(req.params.id));
    return res.status(200).json(result);
  } catch (error: any) {
    return res.status(error.message?.includes('not found') ? 404 : 403).json({ error: error.message });
  }
});

// POST /api/v1/shorts/:id/view
router.post('/:id/view', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    await ShortsService.incrementView(String(req.params.id), req.userId);
    return res.status(200).json({ success: true });
  } catch (error: any) {
    return res.status(500).json({ error: error.message });
  }
});

export default router;
