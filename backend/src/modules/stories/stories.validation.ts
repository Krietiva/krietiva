import { z } from 'zod';
import { StoryPrivacy } from '@prisma/client';

export const createStorySchema = z.object({
  body: z.object({
    media_url: z.string().optional(),
    mediaUrl: z.string().optional(),
    media_type: z.enum(['image', 'video', 'text']).optional(),
    mediaType: z.enum(['image', 'video', 'text']).optional(),
    text: z.string().optional(),
    privacy: z.nativeEnum(StoryPrivacy).optional().default(StoryPrivacy.PUBLIC),
    expiresInHours: z.number().int().min(1).max(168).optional().default(24),
  }).refine(
    (b) => Boolean(b.media_url || b.mediaUrl || (b.text && b.text.trim().length > 0)),
    { message: 'Provide media or text for your story.' }
  ),
});

export const updateViewerPreferencesSchema = z.object({
  body: z.object({
    preferredViewerIds: z.array(z.string().uuid()),
  }),
});
