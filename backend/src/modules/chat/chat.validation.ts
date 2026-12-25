import { z } from 'zod';

export const createDirectChatSchema = z.object({
  body: z.object({
    recipient_id: z.string().uuid('Invalid recipient ID'),
  }),
});

export const createGroupChatSchema = z.object({
  body: z.object({
    name: z.string().min(1, 'Group name is required').max(100),
    description: z.string().min(1, 'Description is required'),
    participantIds: z.array(z.string().uuid()).min(1).max(1000),
  }),
});

export const sendMessageSchema = z.object({
  body: z.object({
    payload: z.string().min(1, 'Message cannot be empty').max(10000, 'Message too long'),
    media_url: z.string().url().optional(),
    mediaUrl: z.string().url().optional(),
    media_type: z.enum(['image', 'video', 'document']).optional(),
    mediaType: z.enum(['image', 'video', 'document']).optional(),
    replyToId: z.string().uuid().optional(),
  }).refine(
    (data) => {
      const url = data.media_url ?? data.mediaUrl;
      const type = data.media_type ?? data.mediaType;
      if (url && !type) return false;
      if (type && !url) return false;
      return true;
    },
    {
      message: 'Both media_url and media_type must be provided together',
    }
  ),
});

export const mediaUploadSignatureSchema = z.object({
  body: z.object({
    media_type: z.enum(['image', 'video', 'document']).optional(),
    mediaType: z.enum(['image', 'video', 'document']).optional(),
    resourceType: z.enum(['image', 'video', 'raw']),
  }).refine((d) => Boolean(d.media_type ?? d.mediaType), {
    message: 'media_type is required',
  }),
});

export const validateMediaSchema = z.object({
  body: z.object({
    media_url: z.string().url('Invalid media URL').optional(),
    mediaUrl: z.string().url('Invalid media URL').optional(),
    media_type: z.enum(['image', 'video', 'document']).optional(),
    mediaType: z.enum(['image', 'video', 'document']).optional(),
  }).refine((d) => Boolean(d.media_url ?? d.mediaUrl) && Boolean(d.media_type ?? d.mediaType), {
    message: 'media_url and media_type are required',
  }),
});

export const validateLinkSchema = z.object({
  body: z.object({
    url: z.string().url('Invalid URL'),
  }),
});

export const updateGroupChatSchema = z.object({
  body: z.object({
    name: z.string().min(1).max(100).optional(),
    description: z.string().optional(),
    avatar_url: z.string().url().optional().nullable(),
    avatarUrl: z.string().url().optional().nullable(),
  }),
});

export const manageMemberSchema = z.object({
  body: z.object({
    user_id: z.string().uuid('Invalid user ID').optional(),
    userId: z.string().uuid('Invalid user ID').optional(),
    action: z.enum(['promote', 'demote', 'kick']),
  }).refine((d) => Boolean(d.user_id ?? d.userId), {
    message: 'user_id is required',
    path: ['user_id'],
  }),
});

export const transferOwnershipSchema = z.object({
  body: z.object({
    newOwnerId: z.string().uuid('Invalid user ID'),
  }),
});
