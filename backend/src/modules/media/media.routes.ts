import { Router, Response } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import {
  generateUploadSignature,
  generateUploadUrl,
  generateDualUploadUrl,
  normalizeFolder,
  R2_FOLDERS,
} from '../../config/r2.js';
import { z } from 'zod';
import rateLimit from 'express-rate-limit';

const router = Router();

const uploadRateLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  message: { error: 'Too many upload requests' },
  validate: { trustProxy: false },
});

const presignSchema = z.object({
  fileType: z.string().default('video/mp4'),
  folder: z.string().default('entries'),
  withThumbnail: z.boolean().default(false),
  thumbnailFileType: z.string().default('image/jpeg'),
  fileSizeBytes: z.number().int().positive().optional(),
});

/**
 * POST /api/v1/media/presign
 * Direct presigned URL endpoint for R2
 */
router.post('/presign', authMiddleware, uploadRateLimiter, async (req: AuthRequest, res: Response) => {
  try {
    const data = presignSchema.parse(req.body);
    const folder = normalizeFolder(data.folder, data.fileType);

    if (data.withThumbnail) {
      const dual = await generateDualUploadUrl(data.fileType, data.thumbnailFileType, folder);
      res.status(200).json({
        uploadUrl: dual.video.uploadUrl,
        publicUrl: dual.video.publicUrl,
        key: dual.video.key,
        thumbnailUploadUrl: dual.thumbnail.uploadUrl,
        thumbnailPublicUrl: dual.thumbnail.publicUrl,
        thumbnailKey: dual.thumbnail.key,
        expiresInSeconds: dual.video.expiresInSeconds,
      });
      return;
    }

    const result = await generateUploadUrl(data.fileType, folder);
    res.status(200).json(result);
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

/**
 * GET /api/v1/media/upload-signature
 * Legacy signature generator shim — returns R2 presigned parameters so existing clients don't break.
 */
router.get('/upload-signature', authMiddleware, uploadRateLimiter, async (req: AuthRequest, res: Response) => {
  try {
    const folder = (req.query.folder as string) || 'entries';
    const resourceType = (req.query.resourceType as 'image' | 'video' | 'raw') || 'image';

    const signatureData = await generateUploadSignature(folder, resourceType);
    res.status(200).json(signatureData);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

export default router;
