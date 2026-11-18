import { Router, Response } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import { prisma } from '../../config/database.js';
import { validateMediaUrl } from '../../utils/media-validator.js';
import { z } from 'zod';
import crypto from 'crypto';

const router = Router();

const createEntrySchema = z.object({
  contestId: z.string().optional(),
  mediaUrl: z.string().url(),
  thumbnailUrl: z.string().url().optional(),
  mediaType: z.string().default('VIDEO'),
  caption: z.string().max(1000).optional(),
  proofUrls: z.array(z.string().url()).optional(),
});

/**
 * POST /api/entries (also mounted at /api/v1/entries)
 * Saves the final public R2 URL and metadata in Prisma database
 */
router.post('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.user?.id;
    if (!userId) {
      res.status(401).json({ error: 'Unauthorized' });
      return;
    }

    const data = createEntrySchema.parse(req.body);

    // Validate media URL domain security
    const mediaValidation = validateMediaUrl(data.mediaUrl);
    if (!mediaValidation.isValid) {
      res.status(400).json({ error: mediaValidation.error || 'Invalid media URL' });
      return;
    }

    if (data.thumbnailUrl) {
      const thumbValidation = validateMediaUrl(data.thumbnailUrl);
      if (!thumbValidation.isValid) {
        res.status(400).json({ error: thumbValidation.error || 'Invalid thumbnail URL' });
        return;
      }
    }

    // 1. Contest submission entry
    if (data.contestId) {
      const contest = await prisma.contest.findUnique({
        where: { id: data.contestId },
      });

      if (!contest) {
        res.status(404).json({ error: 'Contest not found' });
        return;
      }

      if (contest.status !== 'ACTIVE') {
        res.status(400).json({ error: 'Contest is not currently accepting submissions' });
        return;
      }

      // Ensure participant record exists
      await prisma.contest_participants.upsert({
        where: {
          contest_id_user_id: {
            contest_id: data.contestId,
            user_id: userId,
          },
        },
        create: {
          id: crypto.randomUUID(),
          contest_id: data.contestId,
          user_id: userId,
        },
        update: {},
      });

      const entryId = crypto.randomUUID();
      const proofUrls = data.proofUrls || (data.thumbnailUrl ? [data.thumbnailUrl] : []);

      const [submission] = await prisma.$transaction([
        prisma.contest_submission.upsert({
          where: {
            contest_id_user_id: {
              contest_id: data.contestId,
              user_id: userId,
            },
          },
          create: {
            id: entryId,
            contest_id: data.contestId,
            user_id: userId,
            media_url: data.mediaUrl,
            media_type: data.mediaType,
            proof_urls: proofUrls,
            submitted_at: new Date(),
          },
          update: {
            media_url: data.mediaUrl,
            media_type: data.mediaType,
            proof_urls: proofUrls,
            submitted_at: new Date(),
          },
        }),
        prisma.contest.update({
          where: { id: data.contestId },
          data: { total_submissions: { increment: 1 } },
        }),
      ]);

      res.status(201).json({
        id: submission.id,
        contestId: submission.contest_id,
        userId: submission.user_id,
        mediaUrl: submission.media_url,
        thumbnailUrl: data.thumbnailUrl || (submission.proof_urls[0] ?? null),
        mediaType: submission.media_type,
        submittedAt: submission.submitted_at,
        votesCount: submission.votes_count,
      });
      return;
    }

    // 2. Non-contest entry (Short / Video Feed Entry)
    const shortId = crypto.randomUUID();
    const short = await prisma.shorts.create({
      data: {
        id: shortId,
        user_id: userId,
        video_url: data.mediaUrl,
        thumbnail_url: data.thumbnailUrl || null,
        caption: data.caption || '',
        media_type: data.mediaType,
        media_urls: [data.mediaUrl],
        created_at: new Date(),
      },
    });

    res.status(201).json({
      id: short.id,
      userId: short.user_id,
      mediaUrl: short.video_url,
      thumbnailUrl: short.thumbnail_url,
      caption: short.caption,
      createdAt: short.created_at,
    });
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

/**
 * GET /api/entries
 * Retrieves current user's contest submissions & video entries
 */
router.get('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.user?.id;
    if (!userId) {
      res.status(401).json({ error: 'Unauthorized' });
      return;
    }

    const [contestEntries, videoEntries] = await Promise.all([
      prisma.contest_submission.findMany({
        where: { user_id: userId },
        orderBy: { submitted_at: 'desc' },
        include: {
          contest: {
            select: { id: true, title: true, status: true },
          },
        },
      }),
      prisma.shorts.findMany({
        where: { user_id: userId },
        orderBy: { created_at: 'desc' },
        take: 20,
      }),
    ]);

    res.status(200).json({
      contestEntries,
      videoEntries,
    });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

export default router;

