import { Router, Response, Request } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import {
  generateUploadUrl,
  generateDualUploadUrl,
  normalizeFolder,
  R2_FOLDERS,
} from '../../config/r2.js';
import {
  createMultipartUploadWithUrls,
  completeMultipartUpload,
  abortMultipartUpload,
} from '../../lib/r2.js';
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
const MAX_VIDEO_SIZE_BYTES = 500 * 1024 * 1024; // 500 MB (chunked multipart upload supported)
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

const multipartInitSchema = z.object({
  fileType: z.string().default('video/mp4'),
  folder: z.string().default('shorts/media/video'),
  fileSizeBytes: z.number().int().positive(),
  partSizeBytes: z.number().int().min(5 * 1024 * 1024).default(8 * 1024 * 1024),
});

const multipartCompleteSchema = z.object({
  key: z.string().min(1),
  uploadId: z.string().min(1),
  parts: z.array(
    z.object({
      partNumber: z.number().int().positive(),
      eTag: z.string().min(1),
    })
  ).min(1),
});

const multipartAbortSchema = z.object({
  key: z.string().min(1),
  uploadId: z.string().min(1),
});

/**
 * POST /api/v1/uploads/multipart/init
 * Initialize a chunked multipart upload to Cloudflare R2 and return presigned part URLs.
 */
router.post(
  '/multipart/init',
  authMiddleware,
  uploadPresignLimiter,
  async (req: AuthRequest, res: Response) => {
    try {
      const data = multipartInitSchema.parse(req.body);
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

      const totalParts = Math.ceil(data.fileSizeBytes / data.partSizeBytes);
      const folder = normalizeFolder(data.folder, data.fileType);
      const result = await createMultipartUploadWithUrls(data.fileType, folder, totalParts);

      res.status(200).json({
        uploadId: result.uploadId,
        key: result.key,
        publicUrl: result.publicUrl,
        parts: result.parts,
        partSizeBytes: data.partSizeBytes,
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

/**
 * POST /api/v1/uploads/multipart/complete
 * Assemble all uploaded chunks into the final object in Cloudflare R2.
 */
router.post(
  '/multipart/complete',
  authMiddleware,
  async (req: AuthRequest, res: Response) => {
    try {
      const data = multipartCompleteSchema.parse(req.body);
      const result = await completeMultipartUpload(
        data.key,
        data.uploadId,
        data.parts as { partNumber: number; eTag: string }[]
      );
      res.status(200).json(result);
    } catch (error: any) {
      if (error.name === 'ZodError') {
        res.status(400).json({ error: 'Validation failed', details: error.errors });
      } else {
        res.status(500).json({ error: error.message });
      }
    }
  }
);

/**
 * POST /api/v1/uploads/multipart/abort
 * Abort an incomplete multipart upload so orphaned chunks are removed.
 */
router.post(
  '/multipart/abort',
  authMiddleware,
  async (req: AuthRequest, res: Response) => {
    try {
      const data = multipartAbortSchema.parse(req.body);
      await abortMultipartUpload(data.key, data.uploadId);
      res.status(200).json({ aborted: true });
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

