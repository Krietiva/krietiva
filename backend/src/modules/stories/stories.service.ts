import { prisma } from '../../config/database.js';
import { StoryPrivacy } from '@prisma/client';
import { HashtagService } from '../../shared/hashtag.service.js';
import { WalletService } from '../wallet/wallet.service.js';
import { Prisma } from '@prisma/client';
import crypto from 'crypto';

export class StoriesService {
  /**
   * Create a new ephemeral story
   */
  static async createStory(
    creatorId: string,
    media_url: string,
    media_type: string,
    text?: string,
    privacy: StoryPrivacy = StoryPrivacy.PUBLIC,
    expiresInHours: number = 24
  ) {
    const expiresAt = new Date();
    expiresAt.setHours(expiresAt.getHours() + expiresInHours);

    const story = await prisma.story.create({
      data: {
        id: crypto.randomUUID(),
        creator_id: creatorId,
        media_url,
        media_type,
        text,
        privacy,
        expires_at: expiresAt,
      },
    });

    if (text) {
      try {
        await HashtagService.processMentions(story.id, 'SHORT', text);
      } catch (err) {
        console.warn('Story mention processing skipped:', err);
      }
    }

    return story;
  }

  /**
   * Fetch active stories for a user based on their social graph and privacy settings
   */
  static async getFeed(userId: string) {
    const now = new Date();

    // Find who the user admires and loves
    const admires = await prisma.admires.findMany({
      where: { admirer_id: userId },
      select: { admired_id: true, is_lovers: true },
    });

    const admiredIds = admires.map((c: any) => c.admired_id);
    const lovedIds = admires.filter((c: any) => c.is_lovers).map((c: any) => c.admired_id);

    // Fetch active stories strictly from self, people the user admires, or lovers
    const allowedCreatorIds = Array.from(new Set([userId, ...admiredIds, ...lovedIds]));
    const activeStories = await prisma.story.findMany({
      where: {
        expires_at: { gt: now },
        creator_id: { in: allowedCreatorIds },
        OR: [
          { creator_id: userId }, // Own stories
          { privacy: StoryPrivacy.PUBLIC, creator_id: { in: [...admiredIds, ...lovedIds] } },
          {
            privacy: StoryPrivacy.ADMIRERS,
            creator_id: { in: admiredIds },
          },
          {
            privacy: StoryPrivacy.LOVERS,
            creator_id: { in: lovedIds },
          },
          // Specific users logic (still restricted to admiring/lovers):
          {
            privacy: StoryPrivacy.SPECIFIC_USERS,
            creator_id: { in: [...admiredIds, ...lovedIds] },
            user: {
              story_viewer_preference: {
                some: { preferredViewerId: userId },
              },
            },
          },
        ],
      },
      include: {
        user: {
          select: { id: true, username: true, display_name: true, avatar_url: true },
        },
        story_view: {
          where: { viewerId: userId },
          select: { id: true },
        },
      },
      orderBy: { created_at: 'desc' },
    });

    // Group stories by creator
    const grouped = activeStories.reduce((acc, story) => {
      const creatorId = story.creator_id;
      if (!acc[creatorId]) {
        acc[creatorId] = {
          creator: {
            id: story.user.id,
            username: story.user.username,
            displayName: story.user.display_name,
            avatarUrl: story.user.avatar_url,
          },
          stories: [],
        };
      }
      
      acc[creatorId].stories.push({
        id: story.id,
        mediaUrl: story.media_url,
        mediaType: story.media_type,
        text: story.text,
        createdAt: story.created_at instanceof Date ? story.created_at.toISOString() : story.created_at,
        expiresAt: story.expires_at instanceof Date ? story.expires_at.toISOString() : story.expires_at,
        isViewed: story.story_view.length > 0,
      });

      return acc;
    }, {} as Record<string, any>);

      return {
        feed: Object.values(grouped)
      };
  }

  /**
   * Get user's own active stories grouped to match FeedResponseDto shape
   */
  static async getMyStories(userId: string) {
    const now = new Date();
    const [user, stories] = await Promise.all([
      prisma.user.findUnique({
        where: { id: userId },
        select: { id: true, username: true, display_name: true, avatar_url: true },
      }),
      prisma.story.findMany({
        where: {
          creator_id: userId,
          expires_at: { gt: now },
        },
        include: {
          _count: { select: { story_view: true } },
        },
        orderBy: { created_at: 'desc' },
      }),
    ]);

    if (!user || stories.length === 0) return [];

    return [
      {
        creator: {
          id: user.id,
          username: user.username,
          displayName: user.display_name,
          avatarUrl: user.avatar_url,
        },
        stories: stories.map((story: any) => ({
          id: story.id,
          mediaUrl: story.media_url,
          mediaType: story.media_type,
          text: story.text,
          createdAt: story.created_at instanceof Date ? story.created_at.toISOString() : story.created_at,
          expiresAt: story.expires_at instanceof Date ? story.expires_at.toISOString() : story.expires_at,
          isViewed: false,
          viewsCount: story._count?.story_view ?? 0,
        })),
      },
    ];
  }

  /**
   * Mark a story as viewed
   */
  static async viewStory(userId: string, storyId: string) {
    return prisma.story_view.upsert({
      where: {
        storyId_viewerId: { storyId, viewerId: userId },
      },
      create: { 
        id: crypto.randomUUID(),
        storyId, 
        viewerId: userId 
      },
      update: { viewedAt: new Date() },
    });
  }

  /**
   * Tip a story creator.
   */
  static async tipStory(
    viewerId: string,
    storyId: string,
    amount_kr: number,
    currency: string
  ) {
    const story = await prisma.story.findUnique({
      where: { id: storyId },
      include: { user: { select: { id: true, display_name: true } } },
    });

    if (!story) throw new Error('Story not found');
    if (story.creator_id === viewerId) throw new Error('Cannot tip your own story');

    // Execute tip
    const tipResult = await WalletService.sendTip(viewerId, story.creator_id, amount_kr, currency);

    // Update story view with tip info
    await prisma.story_view.upsert({
      where: {
        storyId_viewerId: { storyId, viewerId },
      },
      create: {
        id: crypto.randomUUID(),
        storyId,
        viewerId,
        isTipped: true,
        tip_amount: new Prisma.Decimal(amount_kr),
      },
      update: {
        isTipped: true,
        tip_amount: { increment: new Prisma.Decimal(amount_kr) },
      },
    });

    return {
      success: true,
      tipResult,
      creatorName: story.user.display_name,
    };
  }

  /**
   * Delete a story early
   */
  static async deleteStory(userId: string, storyId: string) {
    const story = await prisma.story.findUnique({ where: { id: storyId } });
    if (!story) throw new Error('Story not found');
    if (story.creator_id !== userId) throw new Error('Not authorized to delete this story');

    return prisma.story.delete({ where: { id: storyId } });
  }

  /**
   * Update preferred viewers for SPECIFIC_USERS privacy
   */
  static async setViewerPreferences(userId: string, preferredViewerIds: string[]) {
    await prisma.story_viewer_preference.deleteMany({
      where: { ownerId: userId },
    });

    if (preferredViewerIds.length > 0) {
      await prisma.story_viewer_preference.createMany({
        data: preferredViewerIds.map((id: any) => ({
          id: crypto.randomUUID(),
          ownerId: userId,
          preferredViewerId: id,
        })),
        skipDuplicates: true,
      });
    }

    return { success: true };
  }
}
