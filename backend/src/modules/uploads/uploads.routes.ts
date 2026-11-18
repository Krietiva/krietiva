import { Router, Response, Request } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import {
  generateUploadUrl,
  generateDualUploadUrl,
  normalizeFolder,
  R2_FOLDERS,
} from '../../config/r2.js';
import { z } from 'zod';
import rateLimit from 'express-rate-limit';
import { checkR2Health } from './uploads.health.js';

const router = Router();

// Rate limiter for upload presign requests
const uploadPresignLimiter = rateLimit({
  windowMs: 15 * 60 * 1000, // 15 minutes
  max: 100, // 100 requests per 15 minutes
  message: { error: 'Too many upload presign requests' },
  validate: { trustProxy: false },
});

// Max file sizes
const MAX_VIDEO_SIZE_BYTES = 40 * 1024 * 1024; // 40 MB
const MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB

const presignSchema = z.object({
  fileType: z.string().default('video/mp4'),
  folder: z.string().default('entries'),
  withThumbnail: z.boolean().default(false),
  thumbnailFileType: z.string().default('image/jpeg'),
  fileSizeBytes: z.number().int().positive().optional(),
});

/**
 * GET /api/uploads/health (also mounted at /api/v1/uploads/health)
 * Check R2 connectivity and configuration health (no auth required)
 */
router.get('/health', async (req: Request, res: Response) => {
  try {
    const healthStatus = await checkR2Health();
    const statusCode = healthStatus.status === 'healthy' ? 200 : 503;
    res.status(statusCode).json(healthStatus);
  } catch (error: any) {
    res.status(503).json({
      status: 'unhealthy',
      r2Connected: false,
      bucketName: 'unknown',
      corsConfigured: false,
      publicBaseUrl: 'unknown',
      error: error.message || 'Health check failed',
    });
  }
});

/**
 * POST /api/uploads/presign (also mounted at /api/v1/uploads/presign)
 * Generate a 15-minute temporary presigned URL for direct client PUT to Cloudflare R2
 */
router.post(
  '/presign',
  authMiddleware,
  uploadPresignLimiter,
  async (req: AuthRequest, res: Response) => {
    try {
      const data = presignSchema.parse(req.body);

      // Enforce file size limit if provided by client
      if (data.fileSizeBytes) {
        const isVideo = data.fileType.startsWith('video/');
        const limit = isVideo ? MAX_VIDEO_SIZE_BYTES : MAX_IMAGE_SIZE_BYTES;
        if (data.fileSizeBytes > limit) {
          res.status(400).json({
            error: 'File size exceeds allowed maximum',
            maxAllowedBytes: limit,
            providedBytes: data.fileSizeBytes,
          });
          return;
        }
      }

      const folder = normalizeFolder(data.folder, data.fileType);

      if (data.withThumbnail) {
        // Dual presigned URL for video + poster thumbnail
        const dual = await generateDualUploadUrl(
          data.fileType,
          data.thumbnailFileType,
          folder
        );

        res.status(200).json({
          // Primary video upload
          uploadUrl: dual.video.uploadUrl,
          publicUrl: dual.video.publicUrl,
          key: dual.video.key,
          // Thumbnail upload
          thumbnailUploadUrl: dual.thumbnail.uploadUrl,
          thumbnailPublicUrl: dual.thumbnail.publicUrl,
          thumbnailKey: dual.thumbnail.key,
          expiresInSeconds: dual.video.expiresInSeconds,
        });
        return;
      }

      // Single file upload presign
      const result = await generateUploadUrl(data.fileType, folder);

      res.status(200).json({
        uploadUrl: result.uploadUrl,
        publicUrl: result.publicUrl,
        key: result.key,
        expiresInSeconds: result.expiresInSeconds,
      });
    } catch (error: any) {
      if (error.name === 'ZodError') {
        res.status(400).json({ error: 'Validation failed', details: error.errors });
      } else {
        res.status(500).json({ error: error.message });
      }
    }
  }
);

export default router;

