import { Response, NextFunction } from 'express';
import { AuthRequest } from '../../middleware/auth.js';
import { generateUploadSignature, CLOUDINARY_FOLDERS } from '../../config/cloudinary.js';
import { validateMediaUrl, validateExternalLink } from '../../utils/media-validator.js';
import { prisma } from '../../config/database.js';

export class ChatMediaController {
  /**
   * Generate signed upload parameters for chat media
   * POST /api/v1/chat/:chatId/media/signature
   */
  static async getUploadSignature(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const chatId = String(req.params.chatId);
      const { media_type, resourceType } = req.body;

      // Verify user is participant in chat
      const participant = await prisma.chat_participant.findUnique({
        where: { chatId_userId: { chat_id: chatId, user_id: userId } },
      });

      if (!participant) {
        res.status(403).json({ 
          success: false, 
          error: 'Not authorized to upload media in this chat' 
        });
        return;
      }

      // Get chat type to determine folder
      const chat = await prisma.chat.findUnique({
        where: { id: chatId },
        select: { type: true },
      });

      if (!chat) {
        res.status(404).json({ success: false, error: 'Chat not found' });
        return;
      }

      // Determine Cloudinary folder based on chat type and media type
      let folder: string;
      
      if (chat.type === 'DIRECT') {
        folder = resourceType === 'video' 
          ? CLOUDINARY_FOLDERS.CHAT_DIRECT_VIDEOS 
          : CLOUDINARY_FOLDERS.CHAT_DIRECT_IMAGES;
      } else if (chat.type === 'GROUP') {
        folder = resourceType === 'video'
          ? CLOUDINARY_FOLDERS.CHAT_GROUP_VIDEOS
          : CLOUDINARY_FOLDERS.CHAT_GROUP_IMAGES;
      } else {
        // GROUP type - default to group folders
        folder = resourceType === 'video'
          ? CLOUDINARY_FOLDERS.CHAT_GROUP_VIDEOS
          : CLOUDINARY_FOLDERS.CHAT_GROUP_IMAGES;
      }

      // Generate signed upload parameters
      const uploadParams = generateUploadSignature(
        folder as any,
        resourceType === 'video' ? 'video' : 'image'
      );

      res.json({
        success: true,
        uploadParams,
      });
    } catch (error) {
      next(error);
    }
  }

  /**
   * Validate uploaded media URL before sending message
   * POST /api/v1/chat/media/validate
   */
  static async validateMedia(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const { media_url, media_type } = req.body;

      // Validate media URL
      const validation = validateMediaUrl(media_url);

      if (!validation.isValid) {
        res.status(400).json({
          success: false,
          error: validation.error,
        });
        return;
      }

      // Additional validation: Check if URL is from allowed Cloudinary folders
      const allowedFolders = [
        CLOUDINARY_FOLDERS.CHAT_DIRECT_IMAGES,
        CLOUDINARY_FOLDERS.CHAT_DIRECT_VIDEOS,
        CLOUDINARY_FOLDERS.CHAT_GROUP_IMAGES,
        CLOUDINARY_FOLDERS.CHAT_GROUP_VIDEOS,
        CLOUDINARY_FOLDERS.CHAT_CHAMA_IMAGES,
        CLOUDINARY_FOLDERS.CHAT_CHAMA_VIDEOS,
      ];

      const isFromAllowedFolder = allowedFolders.some(folder => 
        media_url.includes(folder.replace('Runinga/', ''))
      );

      if (!isFromAllowedFolder) {
        res.status(400).json({
          success: false,
          error: 'Media must be uploaded to chat folders',
        });
        return;
      }

      res.json({
        success: true,
        sanitizedUrl: validation.sanitizedUrl,
        media_type,
      });
    } catch (error) {
      next(error);
    }
  }

  /**
   * Validate external link before sending
   * POST /api/v1/chat/link/validate
   */
  static async validateLink(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const { url } = req.body;

      const validation = validateExternalLink(url);

      if (!validation.isValid) {
        res.status(400).json({
          success: false,
          error: validation.error,
        });
        return;
      }

      res.json({
        success: true,
        sanitizedUrl: validation.sanitizedUrl,
      });
    } catch (error) {
      next(error);
    }
  }

  /**
   * Generate signature for group avatar upload
   * POST /api/v1/chat/:chatId/avatar/signature
   */
  static async getAvatarUploadSignature(req: AuthRequest, res: Response, next: NextFunction) {
    try {
      const userId = req.userId!;
      const chatId = String(req.params.chatId);

      // Verify user is admin of the group
      const chat = await prisma.chat.findUnique({
        where: { id: chatId },
        include: { chat_participant: true },
      });

      if (!chat || chat.type !== 'GROUP') {
        res.status(404).json({ success: false, error: 'Group not found' });
        return;
      }

      const participant = chat.chat_participant.find((p: any) => p.user_id === userId);
      if (!participant || participant.role !== 'admin') {
        res.status(403).json({ 
          success: false, 
          error: 'Only admins can update group avatar' 
        });
        return;
      }

      // Generate signed upload parameters for group avatar
      const uploadParams = generateUploadSignature(
        CLOUDINARY_FOLDERS.CHAT_GROUP_AVATAR_IMAGES,
        'image'
      );

      res.json({
        success: true,
        uploadParams,
      });
    } catch (error) {
      next(error);
    }
  }
}
