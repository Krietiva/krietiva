# CORRECT CLOUDINARY FOLDER STRUCTURE

## Folder Naming Convention

**RULE**: Parent module folders use **Capital Letters**, subfolders (Images/Videos) are inside the parent module.

```
Krietiva/
├── ModuleName/          ← Capital letter
│   ├── Images/          ← Inside module folder
│   └── Videos/          ← Inside module folder
```

---

## Complete Folder Structure

```
Krietiva/
├── Profile/
│   ├── Images/          # Profile photos
│   └── Videos/          # Profile videos
│
├── Shorts/              # TikTok-like permanent content
│   ├── Images/          # Short photos/thumbnails
│   └── Videos/          # Short videos
│
├── Stories/             # WhatsApp-like 24h ephemeral status
│   ├── Images/          # Story photos (24h)
│   └── Videos/          # Story videos (24h)
│
├── Contests/
│   ├── Images/          # Contest photos
│   └── Videos/          # Contest videos
│
├── Drips/               # Feed posts
│   └── Images/          # Feed photos
│
├── Shop/
│   └── Images/          # Product images
│
├── Chats/
│   ├── Direct/
│   │   ├── Images/      # Direct chat images
│   │   └── Videos/      # Direct chat videos
│   ├── Group/
│   │   ├── Images/      # Normal group images
│   │   └── Videos/      # Normal group videos
│   ├── Chama/
│   │   ├── Images/      # Chama group images
│   │   └── Videos/      # Chama group videos
│   └── GroupAvatar/
│       └── Images/      # All group avatars
│
└── Chama/
    └── Receipts/        # Chama receipts
```

---

## Backend Configuration

### cloudinary.ts
```typescript
export const CLOUDINARY_FOLDERS = {
  // Profiles
  PROFILE_IMAGES: 'Krietiva/Profile/Images',
  PROFILE_VIDEOS: 'Krietiva/Profile/Videos',
  
  // Shorts (TikTok-like - permanent)
  SHORTS_VIDEOS: 'Krietiva/Shorts/Videos',
  SHORTS_IMAGES: 'Krietiva/Shorts/Images',
  
  // Contests
  CONTESTS_IMAGES: 'Krietiva/Contests/Images',
  CONTESTS_VIDEOS: 'Krietiva/Contests/Videos',
  
  // Feed (Drips)
  DRIPS_IMAGES: 'Krietiva/Drips/Images',
  
  // Shop
  SHOP_IMAGES: 'Krietiva/Shop/Images',
  
  // Chat - Direct
  CHAT_DIRECT_IMAGES: 'Krietiva/Chats/Direct/Images',
  CHAT_DIRECT_VIDEOS: 'Krietiva/Chats/Direct/Videos',
  
  // Chat - Normal Groups
  CHAT_GROUP_IMAGES: 'Krietiva/Chats/Group/Images',
  CHAT_GROUP_VIDEOS: 'Krietiva/Chats/Group/Videos',
  
  // Chat - Chama Groups
  CHAT_CHAMA_IMAGES: 'Krietiva/Chats/Chama/Images',
  CHAT_CHAMA_VIDEOS: 'Krietiva/Chats/Chama/Videos',
  
  // Chat - Group Avatars
  CHAT_GROUP_AVATAR_IMAGES: 'Krietiva/Chats/GroupAvatar/Images',
  
  // Stories (WhatsApp-like status - 24h ephemeral)
  STORIES_IMAGES: 'Krietiva/Stories/Images',
  STORIES_VIDEOS: 'Krietiva/Stories/Videos',
} as const;
```

### media.routes.ts (Signature Schema)
```typescript
const signatureSchema = z.object({
  folder: z.enum([
    'Krietiva/Profile/Images',
    'Krietiva/Profile/Videos',
    'Krietiva/Shorts/Videos',
    'Krietiva/Shorts/Images',
    'Krietiva/Contests/Images',
    'Krietiva/Contests/Videos',
    'Krietiva/Drips/Images',
    'Krietiva/Shop/Images',
    'Krietiva/Chats/Direct/Images',
    'Krietiva/Chats/Direct/Videos',
    'Krietiva/Chats/Group/Images',
    'Krietiva/Chats/Group/Videos',
    'Krietiva/Chats/Chama/Images',
    'Krietiva/Chats/Chama/Videos',
    'Krietiva/Chats/GroupAvatar/Images',
    'Krietiva/Stories/Images',
    'Krietiva/Stories/Videos',
  ]),
  resourceType: z.enum(['image', 'video', 'raw']).optional()
});
```

---

## Frontend Configuration

### ApiConstants.kt
```kotlin
object CloudinaryFolders {
    const val PROFILE_PHOTO = "Krietiva/Profile/Images"
    const val PROFILE_VIDEO = "Krietiva/Profile/Videos"
    
    const val SHORTS_VIDEO = "Krietiva/Shorts/Videos"
    const val SHORTS_PHOTO = "Krietiva/Shorts/Images"
    
    const val STORIES_IMAGE = "Krietiva/Stories/Images"
    const val STORIES_VIDEO = "Krietiva/Stories/Videos"
    
    const val CONTESTS_PHOTO = "Krietiva/Contests/Images"
    const val CONTESTS_VIDEO = "Krietiva/Contests/Videos"
    
    const val FEED_PHOTO = "Krietiva/Drips/Images"
    const val SHOP_PHOTO = "Krietiva/Shop/Images"
    
    const val CHAT_PHOTO = "Krietiva/Chats/Images"
    const val CHAT_VIDEO = "Krietiva/Chats/Videos"
    const val CHAT_AUDIO = "Krietiva/Chats/Audio"
    
    const val CHAMA_RECEIPTS = "Krietiva/Chama/Receipts"
}
```

### UploadApi.kt
```kotlin
object CloudinaryFolders {
    const val PROFILE_IMAGES = "Krietiva/Profile/Images"
    const val SHORTS_VIDEOS = "Krietiva/Shorts/Videos"
    const val SHORTS_IMAGES = "Krietiva/Shorts/Images"
    const val CONTESTS_IMAGES = "Krietiva/Contests/Images"
    const val CONTESTS_VIDEOS = "Krietiva/Contests/Videos"
    const val DRIPS_IMAGES = "Krietiva/Drips/Images"
    const val SHOP_IMAGES = "Krietiva/Shop/Images"
    const val CHAT_DIRECT_IMAGES = "Krietiva/Chats/Direct/Images"
    const val CHAT_DIRECT_VIDEOS = "Krietiva/Chats/Direct/Videos"
    const val CHAT_GROUP_IMAGES = "Krietiva/Chats/Group/Images"
    const val CHAT_GROUP_VIDEOS = "Krietiva/Chats/Group/Videos"
    const val CHAT_CHAMA_IMAGES = "Krietiva/Chats/Chama/Images"
    const val CHAT_CHAMA_VIDEOS = "Krietiva/Chats/Chama/Videos"
    const val CHAT_GROUP_AVATAR_IMAGES = "Krietiva/Chats/GroupAvatar/Images"
    const val STORIES_IMAGES = "Krietiva/Stories/Images"
    const val STORIES_VIDEOS = "Krietiva/Stories/Videos"
}
```

---

## Upload Implementation

### Shorts Upload (UploadWorker.kt)
```kotlin
UploadType.SHORT -> {
    cloudinaryUploader.uploadMedia(
        ApiConstants.CloudinaryFolders.SHORTS_VIDEO,  // Krietiva/Shorts/Videos
        filePath, 
        isVideo = true
    )
}
```

### Stories Upload (UploadWorker.kt)
```kotlin
UploadType.STORY -> {
    val isVideo = mediaType == "video"
    val folder = if (isVideo) 
        ApiConstants.CloudinaryFolders.STORIES_VIDEO  // Krietiva/Stories/Videos
    else 
        ApiConstants.CloudinaryFolders.STORIES_IMAGE  // Krietiva/Stories/Images
    
    cloudinaryUploader.uploadMedia(folder, filePath, isVideo = isVideo)
}
```

---

## Feature Comparison

| Feature | Type | Duration | Folders |
|---------|------|----------|---------|
| **Shorts** | TikTok-like | Permanent | `Krietiva/Shorts/Images`<br>`Krietiva/Shorts/Videos` |
| **Stories** | WhatsApp-like | 24 hours | `Krietiva/Stories/Images`<br>`Krietiva/Stories/Videos` |

---

## Key Points

1. ✅ **Parent folders use Capital letters**: `Shorts/`, `Stories/`, `Profile/`, etc.
2. ✅ **Subfolders are inside parent**: `Krietiva/Shorts/Videos` not `Krietiva/shorts/Videos`
3. ✅ **Shorts and Stories are separate**: Different folders, different purposes
4. ✅ **Stories are ephemeral**: Tagged with 24h expiration, auto-deleted by cron
5. ✅ **Shorts are permanent**: No expiration tags

---

## Testing Checklist

### Shorts
- [ ] Upload short video → Check `Krietiva/Shorts/Videos`
- [ ] Upload short photo → Check `Krietiva/Shorts/Images`
- [ ] Verify no expiration tags
- [ ] Verify permanent storage

### Stories
- [ ] Upload story photo → Check `Krietiva/Stories/Images`
- [ ] Upload story video → Check `Krietiva/Stories/Videos`
- [ ] Verify ephemeral tags present
- [ ] Verify 24h expiration context
- [ ] Verify auto-deletion after 24h
