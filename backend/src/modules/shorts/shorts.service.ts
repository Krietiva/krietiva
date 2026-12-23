import { prisma } from '../../config/database.js';
import { Prisma, SubscriptionTierType } from '@prisma/client';
import { emitLikeUpdate } from '../../shared/gateway/events.js';
import { HashtagService } from '../../shared/hashtag.service.js';
import { contentDistributionService } from '../recommendation/services/contentDistribution.service.js';
import { BookmarkService } from '../bookmarks/bookmarks.service.js';
import crypto from 'crypto';

export class ShortsService {
  /**
   * Get shorts feed based on type
   * 
   * ADMIRING TAB:
   * - Shows shorts from creators YOU admire who DON'T admire you back (one-way, is_lovers: false)
   * - Does NOT include lovers (they're in Lovers tab)
   * 
   * LOVERS TAB:
   * - Shows shorts from mutual admirers ONLY (both users admire each other, is_lovers: true)
   * 
   * DISCOVER TAB:
   * - Shows shorts from creators you don't admire + YOUR OWN SHORTS/POSTS
   * - Excludes creators YOU admire (who belong in Admiring or Lovers tabs)
   * - Includes your own published shorts so your content appears in your feed
   */
  static async getFeed(type: string, cursor?: string, limit = 20, userId?: string) {
    let whereClause: any = {};
    let orderByClause: any = { created_at: 'desc' };

    if (userId) {
      if (type === 'lovers') {
        // Get mutual lovers by checking BOTH directions have is_lovers: true
        const myAdmires = await prisma.admires.findMany({
          where: { admirer_id: userId, is_lovers: true },
          select: { admired_id: true }
        });
        
        const mutualAdmires = await prisma.admires.findMany({
          where: {
            admirer_id: { in: myAdmires.map(a => a.admired_id) },
            admired_id: userId,
            is_lovers: true
          },
          select: { admirer_id: true }
        });
        
        const loversIds = mutualAdmires.map((a: { admirer_id: string }) => a.admirer_id);

        if (loversIds.length > 0) {
          whereClause.user_id = { in: loversIds };
        } else {
          whereClause.id = 'impossible-id-no-lovers';
        }
      } else if (type === 'admiring') {
        const admiringList = await prisma.admires.findMany({
          where: { admirer_id: userId },
          select: { admired_id: true, is_lovers: true }
        });
        
        // Filter out lovers (they appear in Lovers tab) - only one-way admirers you follow
        const nonMutualIds = admiringList
          .filter((a: { admired_id: string; is_lovers: boolean }) => !a.is_lovers)
          .map((a: { admired_id: string }) => a.admired_id);

        if (nonMutualIds.length > 0) {
          whereClause.user_id = { in: nonMutualIds };
        } else {
          whereClause.id = 'impossible-id-no-admiring';
        }
      } else if (type === 'discover') {
        // Exclude creators YOU are admiring or loving (they belong in Admiring or Lovers tabs)
        // BUT ALWAYS KEEP user's own shorts (user_id = userId) AND other non-admired creators!
        const admiringList = await prisma.admires.findMany({
          where: { admirer_id: userId },
          select: { admired_id: true }
        });
        const admiringIds = admiringList
          .map((a: { admired_id: string }) => a.admired_id)
          .filter((id: string) => id !== userId);

        if (admiringIds.length > 0) {
          whereClause.user_id = { notIn: admiringIds };
        }

        // Order by most recent so newly uploaded shorts (including the user's own)
        // and recent shorts from discoverable creators appear at the top.
        orderByClause = [
          { created_at: 'desc' }
        ];
      }
    } else {
      // Guest mode (unauthenticated users have no lovers or admiring subscriptions)
      if (type === 'lovers' || type === 'admiring') {
        whereClause.id = 'impossible-id-unauthenticated';
      } else {
        orderByClause = [
          { created_at: 'desc' }
        ];
      }
    }

    const shorts = await prisma.shorts.findMany({
      where: whereClause,
      take: limit + 1,
      ...(cursor ? { cursor: { id: cursor }, skip: 1 } : {}),
      orderBy: orderByClause,
      include: { user: {
          select: {
            id: true,
            username: true,
            display_name: true,
            avatar_url: true,
            is_verified: true
          }
        },
        products: {
          select: {
            id: true,
            title: true,
            price_kr: true,
            image_urls: true
          }
        }
      }
    });

    const hasMore = shorts.length > limit;
    const items = hasMore ? shorts.slice(0, limit) : shorts;

    // Check if user has liked each short
    const likedIds = new Set<string>();
    if (userId) {
      const likes = await prisma.short_likes.findMany({
        where: {
          user_id: userId,
          short_id: { in: items.map((s: any) => s.id) }
        },
        select: { short_id: true }
      });
      likes.forEach((l: { short_id: string }) => likedIds.add(l.short_id));
    }

    // All content is freely accessible (content lock feature removed)

    // Check bookmark status
    const bookmarkChecks = userId ? await Promise.all(
      items.map(s => BookmarkService.isBookmarked(userId, s.id, 'SHORT'))
    ) : [];
    const bookmarkMap = new Map(items.map((s, i) => [s.id, bookmarkChecks[i] || false]));

    return {
      items: items.map((s: any) => {
        const isBookmarked = bookmarkMap.get(s.id) || false;
        
        return {
          id: s.id,
          creator: {
            id: s.user.id,
            username: s.user.username,
            displayName: s.user.display_name,
            avatarUrl: s.user.avatar_url,
            isVerified: s.user.is_verified
          },
          videoUrl: s.video_url,
          thumbnailUrl: s.thumbnail_url,
          media_type: s.media_type,
          aspectRatio: s.aspect_ratio,
          mediaUrls: s.media_urls,
          caption: s.caption || '',
          musicTrack: s.music_title ? `${s.music_title}${s.music_artist ? ' - ' + s.music_artist : ''}` : null,
          likesCount: s.likes_count,
          commentsCount: s.comments_count,
          isLiked: likedIds.has(s.id),
          isBookmarked: isBookmarked,
          commentsEnabled: s.commentsEnabled ?? true,
          linkedProduct: s.products ? {
            id: s.products.id,
            title: s.products.title,
            priceKr: Number(s.products.price_kr),
            imageUrl: s.products.image_urls[0] || null
          } : null,
          createdAt: s.created_at.toISOString()
        };
      }),
      nextCursor: hasMore ? items[items.length - 1].id : null
    };
  }

  /**
   * Get shorts uploaded by a specific user (for profile Videos tab)
   */
  static async getUserShorts(targetUserId: string, cursor?: string, limit = 30, viewerUserId?: string) {
    const shorts = await prisma.shorts.findMany({
      where: { user_id: targetUserId },
      take: limit + 1,
      ...(cursor ? { cursor: { id: cursor }, skip: 1 } : {}),
      orderBy: { created_at: 'desc' },
      include: {
        user: {
          select: {
            id: true,
            username: true,
            display_name: true,
            avatar_url: true,
            is_verified: true
          }
        },
        products: {
          select: {
            id: true,
            title: true,
            price_kr: true,
            image_urls: true
          }
        }
      }
    });

    const hasMore = shorts.length > limit;
    const items = hasMore ? shorts.slice(0, limit) : shorts;

    const likedIds = new Set<string>();
    if (viewerUserId && items.length > 0) {
      const likes = await prisma.short_likes.findMany({
        where: {
          user_id: viewerUserId,
          short_id: { in: items.map((s: any) => s.id) }
        },
        select: { short_id: true }
      });
      likes.forEach((l: { short_id: string }) => likedIds.add(l.short_id));
    }

    const bookmarkChecks = viewerUserId && items.length > 0 ? await Promise.all(
      items.map(s => BookmarkService.isBookmarked(viewerUserId, s.id, 'SHORT'))
    ) : [];
    const bookmarkMap = new Map(items.map((s, i) => [s.id, bookmarkChecks[i] || false]));

    return {
      items: items.map((s: any) => ({
        id: s.id,
        creator: {
          id: s.user.id,
          username: s.user.username,
          displayName: s.user.display_name,
          avatarUrl: s.user.avatar_url,
          isVerified: s.user.is_verified
        },
        videoUrl: s.video_url,
        thumbnailUrl: s.thumbnail_url,
        media_type: s.media_type,
        aspectRatio: s.aspect_ratio,
        mediaUrls: s.media_urls,
        caption: s.caption || '',
        musicTrack: s.music_title ? `${s.music_title}${s.music_artist ? ' - ' + s.music_artist : ''}` : null,
        likesCount: s.likes_count,
        commentsCount: s.comments_count,
        views: s.views,
        isLiked: likedIds.has(s.id),
        isBookmarked: bookmarkMap.get(s.id) || false,
        commentsEnabled: s.commentsEnabled ?? true,
        linkedProduct: s.products ? {
          id: s.products.id,
          title: s.products.title,
          priceKr: Number(s.products.price_kr),
          imageUrl: s.products.image_urls[0] || null
        } : null,
        createdAt: s.created_at.toISOString()
      })),
      nextCursor: hasMore ? items[items.length - 1].id : null
    };
  }

  /**
   * Create a new short
   */
  static async createShort(data: {
    creator_id: string;
    videoUrl: string;
    thumbnailUrl?: string;
    mediaType?: string;
    aspectRatio?: number;
    mediaUrls?: string[];
    caption?: string;
    musicTrack?: string;
    linkedProductId?: string;
  }) {
    // Parse musicTrack into title and artist
    let musicTitle: string | undefined;
    let musicArtist: string | undefined;
    if (data.musicTrack) {
      const parts = data.musicTrack.split(' - ');
      musicTitle = parts[0];
      musicArtist = parts[1];
    }

    const short = await prisma.shorts.create({
      data: {
        id: crypto.randomUUID(),
        user_id: data.creator_id,
        video_url: data.videoUrl,
        thumbnail_url: data.thumbnailUrl,
        media_type: data.mediaType || 'VIDEO',
        aspect_ratio: data.aspectRatio,
        media_urls: data.mediaUrls || [],
        caption: data.caption,
        music_title: musicTitle,
        music_artist: musicArtist,
        linked_product_id: data.linkedProductId
      } as any,
      include: { user: {
          select: {
            id: true,
            username: true,
            display_name: true,
            avatar_url: true,
            is_verified: true,
            country: true
          }
        }
      }
    });
    
    // Process hashtags and mentions from caption (fire-and-forget)
    if (short.caption) {
      HashtagService.processContent(short.id, 'SHORT', short.caption).catch(() => {});
    }

    // Initialize content distribution (fire-and-forget)
    const hashtags = short.caption ? ShortsService.extractHashtags(short.caption) : [];
    contentDistributionService.initializeDistribution(
      short.id,
      'SHORT',
      data.creator_id,
      { hashtags, location: short.user.country }
    ).catch(err => console.error('Failed to initialize distribution:', err));

    return {
      id: short.id,
      creator: {
        id: short.user.id,
        username: short.user.username,
        displayName: short.user.display_name,
        avatarUrl: short.user.avatar_url,
        isVerified: short.user.is_verified
      },
      videoUrl: short.video_url,
      thumbnailUrl: short.thumbnail_url,
      media_type: short.media_type,
      aspectRatio: short.aspect_ratio,
      mediaUrls: short.media_urls,
      caption: short.caption,
      musicTrack: short.music_title ? `${short.music_title}${short.music_artist ? ' - ' + short.music_artist : ''}` : null,
      likesCount: 0,
      commentsCount: 0,
      isLiked: false,
      createdAt: short.created_at.toISOString()
    };
  }

  /**
   * Extract hashtags from text
   */
  private static extractHashtags(text: string): string[] {
    const hashtagRegex = /#[\w]+/g;
    const matches = text.match(hashtagRegex);
    return matches ? matches.map((tag: any) => tag.substring(1).toLowerCase()) : [];
  }

  /**
   * Toggle like on a short
   */
  static async toggleLike(userId: string, shortId: string) {
    const short = await prisma.shorts.findUniqueOrThrow({ where: { id: shortId } });

    return prisma.$transaction(async (tx) => {
      const existingLike = await tx.short_likes.findUnique({
        where: {
          short_id_user_id: {
            user_id: userId,
            short_id: shortId
          }
        }
      });

      if (existingLike) {
        // Unlike
        await tx.short_likes.delete({ where: { id: existingLike.id } });
        await tx.shorts.update({
          where: { id: shortId },
          data: { likes_count: { decrement: 1 } }
        });
        
        const newCount = short.likes_count - 1;
        emitLikeUpdate(shortId, 'SHORT', newCount);
        
        return { liked: false, likesCount: newCount };
      } else {
        // Like
        await tx.short_likes.create({
          data: {
            id: crypto.randomUUID(),
            user_id: userId,
            short_id: shortId
          }
        });
        await tx.shorts.update({
          where: { id: shortId },
          data: { likes_count: { increment: 1 } }
        });
        
        const newCount = short.likes_count + 1;
        emitLikeUpdate(shortId, 'SHORT', newCount);
        
        return { liked: true, likesCount: newCount };
      }
    });
  }

  /**
   * Delete a short owned by the authenticated user.
   */
  static async deleteShort(userId: string, shortId: string) {
    const short = await prisma.shorts.findUnique({ where: { id: shortId } });
    if (!short) {
      throw new Error('Short not found');
    }
    if (short.user_id !== userId) {
      throw new Error('You can only delete your own shorts');
    }
    await prisma.shorts.delete({ where: { id: shortId } });
    return { success: true, id: shortId };
  }

  /**
   * Increment view count
   */
  static async incrementView(shortId: string, userId?: string) {
    await prisma.shorts.update({
      where: { id: shortId },
      data: { views: { increment: 1 } }
    });
  }
}
