# Mobile App Media URL Status

## ✅ Good News: No Updates Needed!

The mobile app **does NOT have any hardcoded media URLs**. All media URLs come dynamically from the backend API.

---

## How It Works

### 1. Media Upload Flow
```
Mobile App → Backend API → R2 Presigned URL → Mobile App → R2 Storage
                     ↓
            Returns public URL with domain
```

### 2. Backend Controls the Domain
The backend returns media URLs using `R2_PUBLIC_BASE_URL` from `.env`:
```bash
R2_PUBLIC_BASE_URL=https://www.media.stokika.com
```

When files are uploaded, the backend generates public URLs like:
```
https://www.media.stokika.com/entries/abc123.mp4
https://www.media.stokika.com/profile/media/photo/xyz789.jpg
```

### 3. Mobile App Just Uses Whatever URL the Backend Provides
The mobile app has **NO hardcoded media domain**. It just:
1. Requests a presigned URL from backend
2. Uploads to that URL
3. Uses the public URL returned by backend
4. Displays media from that URL

---

## Code Evidence

### Mobile App Network Client (`KtorClient.kt`)
```kotlin
val isExternalStorage = host.contains("r2.cloudflarestorage.com") ||
                        host.contains("r2.dev") ||
                        host.contains("stokika.com") ||  // ← Generic check
                        host.contains("cloudinary.com")
```

This checks if a URL is external storage (to skip auth headers), but it's **not hardcoding a specific domain**.

The check `host.contains("stokika.com")` matches:
- ✅ `media.stokika.com`
- ✅ `www.media.stokika.com`
- ✅ Any subdomain of stokika.com

---

## What This Means

### ✅ No Mobile App Changes Needed
- Mobile app works with `www.media.stokika.com` already
- Mobile app will work with `media.stokika.com` if you switch
- No code changes required
- No recompilation needed
- No app store update needed

### ✅ Backend Controls Everything
To change the media domain, you only need to:
1. Update `R2_PUBLIC_BASE_URL` in backend `.env`
2. Update Railway environment variable
3. Redeploy backend
4. Mobile app automatically uses new URLs

---

## Current Configuration

### Backend (.env)
```bash
R2_PUBLIC_BASE_URL=https://www.media.stokika.com  ✅ Correct
```

### Mobile App
```kotlin
// No hardcoded URL - uses backend API responses
val presignedResponse = api.getPresignedUrl(folder)
val publicUrl = presignedResponse.publicUrl  // ← From backend
```

---

## If You Switch to `media.stokika.com`

### Backend Changes Required:
```bash
# backend/.env
R2_PUBLIC_BASE_URL=https://media.stokika.com  # Remove "www"
```

### Railway Changes Required:
```
Variable: R2_PUBLIC_BASE_URL
Value: https://media.stokika.com
```

### Mobile App Changes Required:
**NONE** ✅

---

## Testing Checklist

After any domain change, test these flows:

### Upload Test
1. Open mobile app
2. Create a new post/short with media
3. Verify upload succeeds
4. Check that media displays correctly

### Existing Media Test
1. View older posts/shorts
2. Verify existing media still loads
3. Check profile pictures display

### Backend Health Check
```bash
curl https://krietiva-production.up.railway.app/api/health/r2

# Should return:
{
  "status": "healthy",
  "r2": {
    "accessible": true,
    "publicBaseUrl": "https://www.media.stokika.com",  # Or your new domain
    ...
  }
}
```

---

## Summary

| Item | Status | Notes |
|------|--------|-------|
| **Hardcoded URLs in Mobile App** | ✅ None found | App uses backend API responses |
| **Domain Configuration** | ✅ Backend only | Centralized in `.env` |
| **Current Domain** | ✅ `www.media.stokika.com` | Active and working |
| **Network Client** | ✅ Future-proof | Generic `stokika.com` check |
| **Changes Needed** | ✅ None | Backend handles everything |

---

## Recommendation

**Keep using `www.media.stokika.com`** because:
1. It's already working
2. Mobile app requires NO changes
3. Backend is correctly configured
4. No deployment or testing needed

**If you switch to `media.stokika.com`:**
1. Only backend `.env` and Railway variables need updating
2. Mobile app automatically adapts
3. No app recompilation needed

---

**Conclusion:** Your mobile app is **perfectly configured** and will work with either domain choice!
