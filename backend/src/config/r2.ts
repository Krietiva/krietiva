import { env } from './env.js';
import {
  generateUploadUrl,
  generateDualUploadUrl,
  deleteR2Objects,
  extractKeyFromUrl,
  r2,
  PresignedUrlResult,
  DualPresignedUrlResult,
} from '../lib/r2.js';
import { prisma } from './database.js';

// Standardized folder structure for organizing uploads in Cloudflare R2
// Hierarchical pattern: {module}/media/{mediaType}
export const R2_FOLDERS = {
  // Profiles
  PROFILE_AVATAR: 'profile/media/photo',
  PROFILE_BANNER: 'profile/media/banner',
  PROFILE_GIF: 'profile/media/gif',
  PROFILE_VIDEOS: 'profile/media/video',
  PROFILE_IMAGES: 'profile/media/photo',

  // Entries (Contests / Submissions)
  ENTRIES_VIDEOS: 'entries/media/video',
  ENTRIES_THUMBNAILS: 'entries/media/thumbnails',
  ENTRIES_IMAGES: 'entries/media/image',

  // Shorts (TikTok-like - permanent)
  SHORTS_VIDEOS: 'shorts/media/video',
  SHORTS_IMAGES: 'shorts/media/image',

  // Contests
  CONTESTS_IMAGES: 'contests/media/image',
  CONTESTS_VIDEOS: 'contests/media/video',

  // Shop
  SHOP_IMAGES: 'shop/media/image',

  // Chat
  CHAT_DIRECT_IMAGES: 'chats/direct/media/image',
  CHAT_DIRECT_VIDEOS: 'chats/direct/media/video',
  CHAT_GROUP_IMAGES: 'chats/group/media/image',
  CHAT_GROUP_VIDEOS: 'chats/group/media/video',
  CHAT_GROUP_AVATAR_IMAGES: 'chats/group/media/avatar',

  // Stories (24h ephemeral)
  STORIES_IMAGES: 'stories/media/image',
  STORIES_VIDEOS: 'stories/media/video',

  // Thumbnails
  THUMBNAILS: 'thumbnails',
} as const;

export type R2Folder = (typeof R2_FOLDERS)[keyof typeof R2_FOLDERS];

// Backward compatibility map for legacy folder strings (deprecated - for reference only)
const LEGACY_FOLDER_MAP = {
  PROFILE_IMAGES: 'Krietiva/Profile/Images',
  PROFILE_VIDEOS: 'Krietiva/Profile/Videos',
  SHORTS_VIDEOS: 'Krietiva/Shorts/Videos',
  SHORTS_IMAGES: 'Krietiva/Shorts/Images',
  CONTESTS_IMAGES: 'Krietiva/Contests/Images',
  CONTESTS_VIDEOS: 'Krietiva/Contests/Videos',
  SHOP_IMAGES: 'Krietiva/Shop/Images',
  CHAT_DIRECT_IMAGES: 'Krietiva/Chats/Direct/Images',
  CHAT_DIRECT_VIDEOS: 'Krietiva/Chats/Direct/Videos',
  CHAT_GROUP_IMAGES: 'Krietiva/Chats/Group/Images',
  CHAT_GROUP_VIDEOS: 'Krietiva/Chats/Group/Videos',
  CHAT_GROUP_AVATAR_IMAGES: 'Krietiva/Chats/GroupAvatar/Images',
  STORIES_IMAGES: 'Krietiva/Stories/Images',
  STORIES_VIDEOS: 'Krietiva/Stories/Videos',
} as const;

/**
 * Normalizes any legacy or custom folder path to standard R2 folder hierarchy:
 * {module}/media/{mediaType}
 */
export function normalizeFolder(folder: string, fileType = 'video/mp4'): string {
  const lower = folder.toLowerCase().replace(/^\/+|\/+$/g, '');
  const isVideo = fileType.startsWith('video/');
  const isGif = fileType.includes('gif');

  // If already structured with /media/, keep it clean
  if (lower.includes('/media/')) {
    return lower;
  }

  // Profile module
  if (lower.includes('profile')) {
    if (lower.includes('banner')) return 'profile/media/banner';
    if (isGif || lower.includes('gif')) return 'profile/media/gif';
    if (isVideo || lower.includes('video')) return 'profile/media/video';
    return 'profile/media/photo';
  }

  // Contests module
  if (lower.includes('contest')) {
    return isVideo || lower.includes('video')
      ? 'contests/media/video'
      : 'contests/media/image';
  }

  // Entries module
  if (lower.includes('entry') || lower.includes('entries')) {
    if (lower.includes('thumb')) return 'entries/media/thumbnails';
    return isVideo ? 'entries/media/video' : 'entries/media/image';
  }

  // Shorts module
  if (lower.includes('short')) {
    return isVideo || lower.includes('video')
      ? 'shorts/media/video'
      : 'shorts/media/image';
  }

  // Stories module
  if (lower.includes('storie') || lower.includes('story')) {
    return isVideo || lower.includes('video')
      ? 'stories/media/video'
      : 'stories/media/image';
  }

  // Chats module
  if (lower.includes('chat')) {
    const sub = lower.includes('group') ? 'chats/group' : 'chats/direct';
    if (lower.includes('avatar')) return `${sub}/media/avatar`;
    if (isVideo) return `${sub}/media/video`;
    if (fileType.startsWith('audio/')) return `${sub}/media/audio`;
    return `${sub}/media/image`;
  }

  // Shop module
  if (lower.includes('shop')) {
    return 'shop/media/image';
  }

  // Thumbnails
  if (lower.includes('thumb')) {
    return 'thumbnails';
  }

  // Fallback: {folder}/media/{image|video}
  const typePart = isVideo ? 'video' : isGif ? 'gif' : 'image';
  return `${lower}/media/${typePart}`;
}

/**
 * Legacy signature generator shim — returns R2 presigned parameters
 * so older client versions can upload smoothly without breaking.
 */
export async function generateUploadSignature(
  folder: string,
  resourceType: 'image' | 'video' | 'raw' = 'image'
) {
  const fileType = resourceType === 'video' ? 'video/mp4' : 'image/jpeg';
  const r2Folder = normalizeFolder(folder, fileType);
  const result = await generateUploadUrl(fileType, r2Folder);

  return {
    uploadUrl: result.uploadUrl,
    publicUrl: result.publicUrl,
    key: result.key,
    folder: r2Folder,
    resourceType,
    // Legacy placeholders
    signature: 'r2_presigned',
    timestamp: Math.round(Date.now() / 1000),
    apiKey: env.R2_ACCESS_KEY_ID,
    cloudName: 'cloudflare-r2',
  };
}

/**
 * Validate upload folder
 */
export function validateUploadFolder(folder: string): boolean {
  return typeof folder === 'string' && folder.length > 0 && !folder.includes('..');
}

/**
 * Delete expired ephemeral content (stories) from Cloudflare R2.
 * Called by storyCleanupWorker cron job.
 */
export async function deleteExpiredMedia() {
  try {
    const now = new Date();

    // Query expired stories from database to extract their media keys
    const expiredStories = await prisma.story.findMany({
      where: {
        expires_at: { lt: now },
      },
      select: {
        id: true,
        media_url: true,
      },
    });

    if (expiredStories.length === 0) {
      return { deleted: 0, message: 'No expired stories found in database' };
    }

    const keysToDelete = expiredStories
      .map((s) => extractKeyFromUrl(s.media_url))
      .filter((k): k is string => Boolean(k));

    let deletedCount = 0;
    if (keysToDelete.length > 0) {
      deletedCount = await deleteR2Objects(keysToDelete);
    }

    return {
      deleted: deletedCount,
      publicIds: keysToDelete,
      message: `Deleted ${deletedCount} expired story files from R2`,
    };
  } catch (error: any) {
    console.error('[R2] Error deleting expired media:', error.message);
    return { deleted: 0, error: error.message };
  }
}

export { r2, generateUploadUrl, generateDualUploadUrl, deleteR2Objects, extractKeyFromUrl };

