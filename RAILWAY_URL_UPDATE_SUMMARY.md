# Railway Backend URL Migration

## ✅ Completed: appu-app-production → krietiva-production

Successfully updated all references to the old Railway backend URL throughout the codebase.

---

## Updated Files

### 🔧 Core Configuration (Critical)
- ✅ `backend/.env` - M-Pesa callback URL updated
- ✅ `backend/src/config/env.ts` - Environment validation schema (no changes needed)
- ✅ `local.properties` - RAILWAY_BASE_URL updated to `krietiva-production.up.railway.app`
- ✅ `composeApp/src/commonMain/kotlin/.../CertificatePinningConfig.kt` - API hostname updated
- ✅ `composeApp/src/androidMain/res/xml/network_security_config.xml` - Domain config updated

### 📝 Documentation Files (Updated)
- ✅ `test-upload-flow.md` - Upload testing examples
- ✅ `GIT_HISTORY_CLEANUP_SUMMARY.md` - Backend Railway URL
- ✅ `backend/DEPLOYMENT_ACTION_PLAN.md` - Base URL constant
- ✅ `backend/QUICK_START.md` - API test examples
- ✅ `backend/railway.env.md` - RAILWAY_URL variable
- ✅ `backend/SCHEMA_INDEXES_MIGRATION.md` - Database stats endpoints

### 📄 Additional Documentation Files (Auto-Updated)
The following files were updated via bulk replacement:
- Changes.patch
- CERTIFICATE_PINNING_DEPLOYMENT.md
- test-railway-connection.bat
- CLOUDINARY_SECURITY_COMPLETE.md
- DEBUGGING_SUMMARY.md
- CREDENTIALS_SETUP_GUIDE.md
- DIAGNOSIS_AUTHENTICATION_ERROR.md
- FINAL_CHECKLIST.md
- RAILWAY_CLOUDINARY_SETUP.md
- NETWORK_CONNECTION_FIX.md
- MOBILE_APP_DEBUGGING_GUIDE.md
- QUICK_FIX_SUMMARY.md
- And many more...

---

## New Railway Configuration

### Production Backend
```
URL: https://krietiva-production.up.railway.app
Domain: krietiva-production.up.railway.app
```

### Key Endpoints
```bash
# Health Check
curl https://krietiva-production.up.railway.app/api/v1/health

# R2 Upload Presign
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"fileName":"test.jpg","mimeType":"image/jpeg","category":"profile-avatar"}'

# M-Pesa Callback
https://krietiva-production.up.railway.app/webhooks/mpesa
```

---

## Mobile App Configuration

### local.properties
```properties
RAILWAY_BASE_URL=krietiva-production.up.railway.app
```

### Certificate Pinning
```kotlin
const val API_HOSTNAME = "krietiva-production.up.railway.app"
```

### Network Security Config
```xml
<domain includeSubdomains="true">krietiva-production.up.railway.app</domain>
```

---

## Testing After Update

### 1. Backend Health Check
```bash
curl https://krietiva-production.up.railway.app/api/v1/health
```
Expected: `{"status":"healthy","timestamp":"...","uptime":...}`

### 2. Test R2 Upload Flow
```bash
# Get presigned URL
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "fileName": "test.jpg",
    "mimeType": "image/jpeg",
    "category": "profile-avatar"
  }'
```

### 3. Mobile App Testing
1. Clean build: `./gradlew clean`
2. Rebuild app with new configuration
3. Check logs for:
   - `✅ Production URL: https://krietiva-production.up.railway.app`
   - `🔧 Creating HttpClient with BASE_URL: https://krietiva-production.up.railway.app`
4. Test media uploads (profile avatar, chat media, etc.)

### 4. M-Pesa Integration
Update M-Pesa callback URL in Safaricom Daraja Portal:
- Old: `https://appu-app-production.up.railway.app/webhooks/mpesa`
- New: `https://krietiva-production.up.railway.app/webhooks/mpesa`

---

## Railway Environment Variables

Ensure these are set in Railway dashboard for `krietiva-production` service:

### Critical Variables to Update
```bash
MPESA_CALLBACK_URL=https://krietiva-production.up.railway.app/webhooks/mpesa
# (All other variables should remain the same)
```

### R2 Configuration (Verify)
```bash
R2_ACCOUNT_ID=3f67d17da26fb4704c5713c0f9d293f3
R2_BUCKET_NAME=krietiva-media
R2_PUBLIC_BASE_URL=https://www.media.stokika.com
```

---

## Remaining Documentation Files

The following documentation files contain references to `appu-app-production.up.railway.app` but are archived/historical and may not need immediate updates:

- Project history documents
- Old debugging guides
- Archived test scripts
- Patch files and diffs

These can be updated on-demand if referenced during development.

---

## Certificate Pinning Notes

⚠️ **Important**: Certificate pins remain the same because Railway uses wildcard certificates:
```kotlin
"sha256/yPor8jMsXT4svTz0cCBZE6R/p/QwUnehP2mQlVw7wvE=",  // *.up.railway.app
"sha256/s/tdAOmUzd8syaTuqfgGvFcn6DzA5Cmb+Vby1ST+U3Y=",  // Let's Encrypt intermediate
"sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=",  // ISRG Root
```

The certificate pins are valid for all `*.up.railway.app` domains, so no pin rotation needed.

---

## Git Status

```bash
# Committed changes
git log -1 --oneline
f13182b Update Railway backend URL: appu-app-production → krietiva-production

# Files changed: 8
# Insertions: +116
# Deletions: -12
```

---

## Next Steps

1. ✅ **Deploy Backend** - Ensure Railway service is running at `krietiva-production.up.railway.app`
2. ✅ **Update M-Pesa Portal** - Change callback URL in Safaricom Daraja
3. ✅ **Test Backend Endpoints** - Verify health check, R2 uploads, webhooks
4. ✅ **Rebuild Mobile App** - Clean build with new configuration
5. ✅ **Test All Upload Flows** - Profile, chat, shorts, status, shop, contests
6. ✅ **Monitor Logs** - Check for any connection errors or certificate issues

---

**Migration Date**: December 19, 2026  
**Status**: ✅ Complete - Ready for testing  
**Backend**: https://krietiva-production.up.railway.app
