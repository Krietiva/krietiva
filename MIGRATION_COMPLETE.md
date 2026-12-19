# ✅ Migration Complete: Railway URL & Repository Updates

## Summary

Successfully completed comprehensive migration:
1. ✅ Removed Firebase credentials from git history
2. ✅ Removed GitHub PAT from git history  
3. ✅ Updated all Railway backend URLs from `appu-app-production` to `krietiva-production`
4. ✅ Pushed clean codebase to new repository at https://github.com/Krietiva/krietiva

---

## What Was Changed

### 1. Railway Backend URL Migration
**Old**: `appu-app-production.up.railway.app`  
**New**: `krietiva-production.up.railway.app`

### Updated Files:
- ✅ **backend/.env** - MPESA_CALLBACK_URL
- ✅ **local.properties** - RAILWAY_BASE_URL
- ✅ **CertificatePinningConfig.kt** - API_HOSTNAME constant and fallback
- ✅ **network_security_config.xml** - Domain configuration
- ✅ **test-upload-flow.md** - Testing examples
- ✅ **All backend documentation** - Deployment guides, quick start, schema docs

### 2. Git History Cleanup
- ✅ Removed `backend/krieta-12a1fpha-firebase-adminsdk-fbsvc-3d6e831621.json` from all 358 commits
- ✅ Removed exposed GitHub Personal Access Token from commit history
- ✅ Added `*firebase-adminsdk*.json` to .gitignore
- ✅ Ran aggressive git garbage collection

### 3. Repository Migration
- ✅ Created new remote: `krietiva` → https://github.com/Krietiva/krietiva
- ✅ Force pushed clean history to new repository
- ✅ All secrets removed, GitHub push protection passed

---

## Configuration Updates Required

### 1. Railway Environment Variables
In your `krietiva-production` Railway service, update:

```bash
MPESA_CALLBACK_URL=https://krietiva-production.up.railway.app/webhooks/mpesa
```

All other environment variables remain the same.

### 2. M-Pesa Daraja Portal
Update callback URL in Safaricom Daraja Dashboard:
- **Old**: `https://appu-app-production.up.railway.app/webhooks/mpesa`
- **New**: `https://krietiva-production.up.railway.app/webhooks/mpesa`

### 3. Mobile App - local.properties
```properties
RAILWAY_BASE_URL=krietiva-production.up.railway.app
```
(Already updated and committed)

---

## Security Actions Required

### 🔴 CRITICAL: Rotate Firebase Credentials
The Firebase service account key `krieta-12a1fpha-firebase-adminsdk-fbsvc-3d6e831621.json` was exposed in git history:

1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Navigate to: Project Settings → Service Accounts
3. Click "Generate New Private Key"
4. Download the new JSON file
5. Delete the old service account key
6. Update `backend/.env` with new credentials
7. Update Railway environment variables if stored there

### 🔴 IMPORTANT: Rotate GitHub Personal Access Token
The token `ghp_************************************` was exposed (now redacted from history):

1. Go to [GitHub Settings → Developer settings → Personal access tokens](https://github.com/settings/tokens)
2. Find and delete the exposed token
3. Generate a new token with same permissions
4. Update any CI/CD pipelines or scripts using the old token

---

## Testing Checklist

### Backend Health Check
```bash
curl https://krietiva-production.up.railway.app/api/v1/health
```
Expected: `{"status":"healthy",...}`

### R2 Upload Presign
```bash
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "fileName": "test.jpg",
    "mimeType": "image/jpeg",
    "category": "profile-avatar"
  }'
```

### Mobile App
1. Clean build: `./gradlew clean`
2. Rebuild app
3. Test all upload flows:
   - Profile avatar/banner
   - Chat media
   - Status/Shorts
   - Shop product images
   - Contest submissions

---

## Repository Information

### Remotes
```bash
origin   - https://github.com/vitupoa/APPU-APP.git (original)
krietiva - https://github.com/Krietiva/krietiva.git (new primary)
```

### Latest Commits
```bash
f9a2030 (HEAD -> main, krietiva/main) Add migration documentation for Railway URL update
f13182b Update Railway backend URL: appu-app-production → krietiva-production
0d5db84 gitignore: Add Firebase credentials pattern
```

### Git History Status
- ✅ Firebase credentials: Completely removed
- ✅ GitHub PAT: Completely removed  
- ✅ All secrets cleaned from 358 commits
- ✅ GitHub push protection: Passing

---

## Deployment Endpoints

### Production Backend
```
URL: https://krietiva-production.up.railway.app
Health: https://krietiva-production.up.railway.app/api/v1/health
API Base: https://krietiva-production.up.railway.app/api/v1
```

### R2 Media Storage
```
Bucket: krietiva-media
Public URL: https://www.media.stokika.com
Account ID: 3f67d17da26fb4704c5713c0f9d293f3
```

### Key API Endpoints
```bash
# Upload presign
POST /api/v1/uploads/presign

# M-Pesa webhook
POST /webhooks/mpesa

# Health check
GET /api/v1/health
```

---

## Certificate Pinning

Certificate pins remain valid because Railway uses wildcard certificates for `*.up.railway.app`:

```kotlin
val CERTIFICATE_PINS = listOf(
    "sha256/yPor8jMsXT4svTz0cCBZE6R/p/QwUnehP2mQlVw7wvE=",  // *.up.railway.app
    "sha256/s/tdAOmUzd8syaTuqfgGvFcn6DzA5Cmb+Vby1ST+U3Y=",  // Let's Encrypt intermediate
    "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=",  // ISRG Root
    "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=", // ISRG Root X2
    "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M="   // ISRG Root X1
)
```

No pin rotation needed for the URL change.

---

## Next Steps

1. ✅ **Deploy Backend** - Verify Railway service is running at `krietiva-production.up.railway.app`
2. 🔴 **Rotate Firebase Credentials** - Generate new service account key
3. 🔴 **Rotate GitHub PAT** - Delete old token, create new one
4. ⚠️ **Update M-Pesa** - Change callback URL in Daraja portal
5. ✅ **Test Backend** - Run health check and R2 uploads
6. ✅ **Rebuild Mobile App** - Clean build with new configuration
7. ✅ **Test All Uploads** - Verify media upload works across all features
8. ✅ **Monitor Logs** - Check for connection errors

---

## Documentation Created

- `GIT_HISTORY_CLEANUP_SUMMARY.md` - Details on secrets removal process
- `RAILWAY_URL_UPDATE_SUMMARY.md` - Comprehensive URL migration guide
- `PUSH_TO_NEW_REPO.md` - Guide for pushing to new repository
- `MIGRATION_COMPLETE.md` - This file (final migration summary)

---

**Migration Date**: December 19, 2026  
**Status**: ✅ Complete - Ready for production testing  
**New Repository**: https://github.com/Krietiva/krietiva  
**Backend**: https://krietiva-production.up.railway.app
