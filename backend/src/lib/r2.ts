import {
  S3Client,
  PutObjectCommand,
  DeleteObjectCommand,
  DeleteObjectsCommand,
  CreateMultipartUploadCommand,
  UploadPartCommand,
  CompleteMultipartUploadCommand,
  AbortMultipartUploadCommand,
} from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';
import crypto from 'crypto';
import { env } from '../config/env.js';

export const r2 = new S3Client({
  region: 'auto',
  endpoint: `https://${env.R2_ACCOUNT_ID}.r2.cloudflarestorage.com`,
  credentials: {
    accessKeyId: env.R2_ACCESS_KEY_ID,
    secretAccessKey: env.R2_SECRET_ACCESS_KEY,
  },
});

export interface PresignedUrlResult {
  uploadUrl: string;
  publicUrl: string;
  key: string;
  expiresInSeconds: number;
}

export interface DualPresignedUrlResult {
  video: PresignedUrlResult;
  thumbnail: PresignedUrlResult;
}

const MIME_EXTENSION_MAP: Record<string, string> = {
  'video/mp4': 'mp4',
  'video/webm': 'webm',
  'video/quicktime': 'mov',
  'image/jpeg': 'jpg',
  'image/png': 'png',
  'image/webp': 'webp',
  'image/gif': 'gif',
};

export function getExtensionFromMime(mimeType: string): string {
  if (MIME_EXTENSION_MAP[mimeType]) {
    return MIME_EXTENSION_MAP[mimeType];
  }
  const parts = mimeType.split('/');
  return parts[1] || 'bin';
}

/**
 * Generate a 15-minute temporary presigned upload URL for direct client PUT to Cloudflare R2.
 * @param fileType MIME type (e.g. video/mp4, image/jpeg)
 * @param folder Target folder prefix in bucket (e.g. contests/media/video, profile/media/banner)
 * @param bucketName Optional bucket override (defaults to env.R2_BUCKET_NAME)
 */
export async function generateUploadUrl(
  fileType: string,
  folder = 'entries/media/video',
  bucketName?: string
): Promise<PresignedUrlResult> {
  const extension = getExtensionFromMime(fileType);
  const cleanFolder = folder.replace(/^\/+|\/+$/g, '');
  const key = `${cleanFolder}/${crypto.randomUUID()}.${extension}`;
  const targetBucket = bucketName || env.R2_BUCKET_NAME;

  const command = new PutObjectCommand({
    Bucket: targetBucket,
    Key: key,
    ContentType: fileType,
    CacheControl: 'public, max-age=31536000, immutable',
  });

  // URL expires in 15 minutes (900 seconds)
  const expiresInSeconds = 900;
  const uploadUrl = await getSignedUrl(r2, command, { expiresIn: expiresInSeconds });
  const baseUrl = env.R2_PUBLIC_BASE_URL.replace(/\/+$/, '');
  const publicUrl = `${baseUrl}/${key}`;

  return {
    uploadUrl,
    publicUrl,
    key,
    expiresInSeconds,
  };
}

/**
 * Generate paired presigned URLs for video and its poster thumbnail.
 */
export async function generateDualUploadUrl(
  videoFileType = 'video/mp4',
  thumbnailFileType = 'image/jpeg',
  folder = 'entries/media/video',
  bucketName?: string
): Promise<DualPresignedUrlResult> {
  // If folder already has /media/video or similar, place thumbnails under /media/thumbnails
  const baseModule = folder.includes('/media') ? folder.split('/media')[0] : folder;
  const thumbnailFolder = `${baseModule}/media/thumbnails`;

  const [video, thumbnail] = await Promise.all([
    generateUploadUrl(videoFileType, folder, bucketName),
    generateUploadUrl(thumbnailFileType, thumbnailFolder, bucketName),
  ]);

  return { video, thumbnail };
}

/**
 * Extract R2 object key from a public URL.
 */
export function extractKeyFromUrl(url: string): string | null {
  try {
    const parsed = new URL(url);
    // Pathname starts with '/', strip leading slash
    return parsed.pathname.replace(/^\/+/, '');
  } catch {
    return null;
  }
}

/**
 * Delete a single object from Cloudflare R2 bucket.
 */
export async function deleteR2Object(key: string): Promise<boolean> {
  try {
    await r2.send(
      new DeleteObjectCommand({
        Bucket: env.R2_BUCKET_NAME,
        Key: key,
      })
    );
    return true;
  } catch (error: any) {
    console.error(`[R2] Failed to delete object ${key}:`, error.message);
    return false;
  }
}

/**
 * Delete multiple objects from Cloudflare R2 bucket in a single batch.
 */
export async function deleteR2Objects(keys: string[]): Promise<number> {
  if (keys.length === 0) return 0;
  try {
    const response = await r2.send(
      new DeleteObjectsCommand({
        Bucket: env.R2_BUCKET_NAME,
        Delete: {
          Objects: keys.map((Key) => ({ Key })),
          Quiet: true,
        },
      })
    );
    return keys.length - (response.Errors?.length || 0);
  } catch (error: any) {
    console.error(`[R2] Batch deletion failed:`, error.message);
    return 0;
  }
}

export interface MultipartPartUrl {
  partNumber: number;
  uploadUrl: string;
}

export interface MultipartInitResult {
  uploadId: string;
  key: string;
  publicUrl: string;
  parts: MultipartPartUrl[];
  expiresInSeconds: number;
}

/**
 * Initialize a Cloudflare R2 multipart upload and generate presigned URLs for every part.
 */
export async function createMultipartUploadWithUrls(
  fileType: string,
  folder = 'shorts/media/video',
  totalParts: number,
  bucketName?: string
): Promise<MultipartInitResult> {
  const extension = getExtensionFromMime(fileType);
  const cleanFolder = folder.replace(/^\/+|\/+$/g, '');
  const key = `${cleanFolder}/${crypto.randomUUID()}.${extension}`;
  const targetBucket = bucketName || env.R2_BUCKET_NAME;

  const initRes = await r2.send(
    new CreateMultipartUploadCommand({
      Bucket: targetBucket,
      Key: key,
      ContentType: fileType,
      CacheControl: 'public, max-age=31536000, immutable',
    })
  );

  const uploadId = initRes.UploadId;
  if (!uploadId) {
    throw new Error('Failed to initialize multipart upload in R2');
  }

  const expiresInSeconds = 3600; // 1 hour for large multi-chunk uploads
  const partNumbers = Array.from({ length: totalParts }, (_, i) => i + 1);
  const parts: MultipartPartUrl[] = await Promise.all(
    partNumbers.map(async (partNumber) => {
      const cmd = new UploadPartCommand({
        Bucket: targetBucket,
        Key: key,
        UploadId: uploadId,
        PartNumber: partNumber,
      });
      const uploadUrl = await getSignedUrl(r2, cmd, { expiresIn: expiresInSeconds });
      return { partNumber, uploadUrl };
    })
  );

  const baseUrl = env.R2_PUBLIC_BASE_URL.replace(/\/+$/, '');
  return {
    uploadId,
    key,
    publicUrl: `${baseUrl}/${key}`,
    parts,
    expiresInSeconds,
  };
}

/**
 * Complete a Cloudflare R2 multipart upload after all chunks have been uploaded.
 */
export async function completeMultipartUpload(
  key: string,
  uploadId: string,
  parts: { partNumber: number; eTag: string }[],
  bucketName?: string
): Promise<{ publicUrl: string; key: string }> {
  const targetBucket = bucketName || env.R2_BUCKET_NAME;
  const sortedParts = [...parts]
    .sort((a, b) => a.partNumber - b.partNumber)
    .map((p) => ({
      PartNumber: p.partNumber,
      ETag: p.eTag.replace(/^"|"$/g, ''),
    }));

  await r2.send(
    new CompleteMultipartUploadCommand({
      Bucket: targetBucket,
      Key: key,
      UploadId: uploadId,
      MultipartUpload: { Parts: sortedParts },
    })
  );

  const baseUrl = env.R2_PUBLIC_BASE_URL.replace(/\/+$/, '');
  return { publicUrl: `${baseUrl}/${key}`, key };
}

/**
 * Abort a failed Cloudflare R2 multipart upload so partial chunks do not linger.
 */
export async function abortMultipartUpload(
  key: string,
  uploadId: string,
  bucketName?: string
): Promise<void> {
  const targetBucket = bucketName || env.R2_BUCKET_NAME;
  await r2.send(
    new AbortMultipartUploadCommand({
      Bucket: targetBucket,
      Key: key,
      UploadId: uploadId,
    })
  );
}

