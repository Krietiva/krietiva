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

// GET /api/v1/gigs/tasks/:id — Single task detail
router.get('/:id', optionalAuth, async (req: AuthRequest, res: Response) => {
  try {
    const task = await prisma.service_task.findUnique({ where: { id: String(req.params.id) } });
    if (!task) {
      res.status(404).json({ error: 'Service task not found' });
      return;
    }
    const u = await prisma.user.findUnique({
      where: { id: task.creator_id },
      select: { id: true, username: true, display_name: true, avatar_url: true, is_verified: true },
    });
    res.status(200).json({
      id: task.id,
      creatorId: task.creator_id,
      creatorName: u?.display_name || u?.username || 'Creator',
      creatorUsername: u?.username || '',
      creatorAvatarUrl: u?.avatar_url || null,
      title: task.title,
      description: task.description,
      category: task.category,
      priceKr: task.price_kr,
      location: task.location,
      createdAt: task.created_at.toISOString(),
    });
  } catch (e: any) {
    res.status(500).json({ error: e.message || 'Failed to load task' });
  }
});

// POST /api/v1/gigs/tasks/:id/request — Initiate task request & open in-task chat (supports self-request)
router.post('/:id/request', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const taskId = String(req.params.id);
    const requesterId = req.userId!;
    const task = await prisma.service_task.findUnique({ where: { id: taskId } });
    if (!task) {
      res.status(404).json({ error: 'Service task not found' });
      return;
    }
    const proposedKr = Math.max(1, Number(req.body.proposedKr) || task.price_kr);
    const notes = String(req.body.notes || '').trim();
    const isSelf = requesterId === task.creator_id;

    // Find or create direct chat between requester and task creator
    let chat = await prisma.chat.findFirst({
      where: isSelf
        ? {
            type: 'DIRECT',
            AND: [
              { chat_participant: { some: { user_id: requesterId } } },
              { chat_participant: { every: { user_id: requesterId } } },
            ],
          }
        : {
            type: 'DIRECT',
            AND: [
              { chat_participant: { some: { user_id: requesterId } } },
              { chat_participant: { some: { user_id: task.creator_id } } },
            ],
          },
    });

    if (!chat) {
      const participantIds = isSelf ? [requesterId] : [requesterId, task.creator_id];
      chat = await prisma.chat.create({
        data: {
          id: crypto.randomUUID(),
          type: 'DIRECT',
          updated_at: new Date(),
          chat_participant: {
            createMany: {
              data: participantIds.map((uid) => ({ id: crypto.randomUUID(), user_id: uid, role: 'member' })),
            },
          },
        },
      });
    }

    const expiresAt = new Date(Date.now() + 48 * 3600 * 1000);
    const summaryText = `📋 Task Request: "${task.title}"\nProposed Price: ${proposedKr} Kr${notes ? `\nDetails: ${notes}` : ''}\nPayment Window: 48h (30% platform fee, 70% to creator)`;

    await prisma.messages.create({
      data: {
        id: crypto.randomUUID(),
        chat_id: chat.id,
        sender_id: requesterId,
        text: summaryText,
        payload: summaryText,
        status: 'sent',
      },
    });
    await prisma.chat.update({ where: { id: chat.id }, data: { updated_at: new Date() } });

    res.status(201).json({
      success: true,
      chatId: chat.id,
      taskId: task.id,
      proposedKr,
      platformFeeKr: Math.round(proposedKr * 0.3 * 100) / 100,
      creatorNetKr: Math.round(proposedKr * 0.7 * 100) / 100,
      expiresAt: expiresAt.toISOString(),
    });
  } catch (e: any) {
    res.status(400).json({ error: e.message || 'Failed to request task' });
  }
});

// POST /api/v1/gigs/tasks/:id/accept-pay — Upfront escrow payment (30% platform fee / 70% creator)
router.post('/:id/accept-pay', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const taskId = String(req.params.id);
    const requesterId = req.userId!;
    const task = await prisma.service_task.findUnique({ where: { id: taskId } });
    if (!task) {
      res.status(404).json({ error: 'Service task not found' });
      return;
    }

    const agreedKr = Math.max(1, Number(req.body.agreedKr) || task.price_kr);
    const platformFeeKr = Math.round(agreedKr * 0.3 * 100) / 100;
    const creatorNetKr = Math.round((agreedKr - platformFeeKr) * 100) / 100;
    const expiresAt = new Date(Date.now() + 48 * 3600 * 1000);

    const payerWallet = await prisma.wallets.findUnique({ where: { user_id: requesterId } });
    const balance = Number(payerWallet?.kr_balance ?? 0);
    if (!payerWallet || balance < agreedKr) {
      res.status(402).json({
        error: `Insufficient balance. Need ${agreedKr} Kr (you have ${balance} Kr). Top up within 48h to complete this task request.`,
        code: 'INSUFFICIENT_BALANCE',
        requiredKr: agreedKr,
        currentBalanceKr: balance,
        expiresAt: expiresAt.toISOString(),
      });
      return;
    }

    await prisma.$transaction(async (tx) => {
      await tx.wallets.update({
        where: { user_id: requesterId },
        data: { kr_balance: { decrement: agreedKr }, updated_at: new Date() },
      });
      await tx.wallets.upsert({
        where: { user_id: task.creator_id },
        update: { kr_balance: { increment: creatorNetKr }, updated_at: new Date() },
        create: {
          id: crypto.randomUUID(),
          user_id: task.creator_id,
          kr_balance: creatorNetKr,
          updated_at: new Date(),
        },
      });
    });

    res.status(200).json({
      success: true,
      taskId: task.id,
      agreedKr,
      platformFeeKr,
      creatorNetKr,
      message: `Paid ${agreedKr} Kr upfront. ${creatorNetKr} Kr credited to creator (30% platform fee: ${platformFeeKr} Kr).`,
    });
  } catch (e: any) {
    res.status(400).json({ error: e.message || 'Payment failed' });
  }
});

export default router;
