import { Router, Response } from 'express';
import crypto from 'crypto';
import { z } from 'zod';
import { prisma } from '../../config/database.js';
import { authMiddleware, optionalAuth, AuthRequest } from '../../middleware/auth.js';

const router = Router();

const createTaskSchema = z.object({
  title: z.string().min(3).max(120),
  description: z.string().min(5).max(600),
  category: z.string().min(2).max(60).default('Events'),
  priceKr: z.number().positive(),
  location: z.string().min(2).max(100).default('Remote / Any'),
});

// GET /api/v1/gigs/tasks — Browse user service tasks ("I can sing at weddings", "DJ", etc.)
router.get('/', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const category = typeof req.query.category === 'string' && req.query.category.trim() ? req.query.category.trim() : undefined;
    const tasks = await prisma.service_task.findMany({
      where: { is_active: true, ...(category ? { category } : {}) },
      orderBy: { created_at: 'desc' },
      take: 100,
    });
    const creatorIds = Array.from(new Set(tasks.map((t) => t.creator_id)));
    const users = creatorIds.length
      ? await prisma.user.findMany({
          where: { id: { in: creatorIds } },
          select: { id: true, username: true, display_name: true, avatar_url: true, is_verified: true },
        })
      : [];
    const userMap = new Map(users.map((u) => [u.id, u]));

    res.status(200).json({
      items: tasks.map((t) => {
        const u = userMap.get(t.creator_id);
        return {
          id: t.id,
          creatorId: t.creator_id,
          creatorName: u?.display_name || u?.username || 'Creator',
          creatorUsername: u?.username || '',
          creatorAvatarUrl: u?.avatar_url || null,
          title: t.title,
          description: t.description,
          category: t.category,
          priceKr: t.price_kr,
          location: t.location,
          createdAt: t.created_at.toISOString(),
        };
      }),
    });
  } catch (e: any) {
    res.status(500).json({ error: e.message || 'Failed to load service tasks' });
  }
});

// POST /api/v1/gigs/tasks — Post a new service task
router.post('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const data = createTaskSchema.parse(req.body);
    const created = await prisma.service_task.create({
      data: {
        id: crypto.randomUUID(),
        creator_id: req.userId!,
        title: data.title,
        description: data.description,
        category: data.category,
        price_kr: data.priceKr,
        location: data.location,
        is_active: true,
      },
    });
    res.status(201).json({
      id: created.id,
      title: created.title,
      description: created.description,
      category: created.category,
      priceKr: created.price_kr,
      location: created.location,
      createdAt: created.created_at.toISOString(),
    });
  } catch (e: any) {
    res.status(400).json({ error: e.name === 'ZodError' ? 'Validation failed' : e.message });
  }
});

export default router;
