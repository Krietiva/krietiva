import { Response, NextFunction } from 'express';
import { AuthRequest } from '../../middleware/auth.js';
import { StoriesService } from './stories.service.js';

export class StoriesController {
  static async createStory(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const media_url = req.body.media_url ?? req.body.mediaUrl ?? '';
      const media_type = req.body.media_type ?? req.body.mediaType ?? 'text';
      const { text, privacy, expiresInHours } = req.body;
      const story = await StoriesService.createStory(userId, media_url, media_type, text, privacy, expiresInHours);
      res.status(201).json({
        success: true,
        story: {
          ...story,
          mediaUrl: story.media_url,
          mediaType: story.media_type,
          createdAt: story.created_at.toISOString(),
          expiresAt: story.expires_at.toISOString(),
        },
      });
    } catch (error) {
      next(error);
    }
  }

  static async getFeed(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const result = await StoriesService.getFeed(userId);
      res.json({ success: true, ...result });
    } catch (error) {
      next(error);
    }
  }

  static async getMyStories(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const stories = await StoriesService.getMyStories(userId);
      res.json({ success: true, feed: stories });
    } catch (error) {
      next(error);
    }
  }

  static async viewStory(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const storyId = String(req.params.storyId);
      await StoriesService.viewStory(userId, storyId);
      res.json({ success: true });
    } catch (error) {
      next(error);
    }
  }

  static async deleteStory(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const storyId = String(req.params.storyId);
      await StoriesService.deleteStory(userId, storyId);
      res.json({ success: true, message: 'Story deleted' });
    } catch (error) {
      next(error);
    }
  }

  static async setViewerPreferences(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const { preferredViewerIds } = req.body;
      const result = await StoriesService.setViewerPreferences(userId, preferredViewerIds);
      res.json(result);
    } catch (error) {
      next(error);
    }
  }

  static async tipStory(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const storyId = String(req.params.storyId);
      const { amount_kr, currency } = req.body;
      const result = await StoriesService.tipStory(userId, storyId, Number(amount_kr), currency);
      res.json(result);
    } catch (error) {
      next(error);
    }
  }
}
