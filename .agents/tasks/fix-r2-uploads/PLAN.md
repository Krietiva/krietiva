# Implementation Plan: Fix R2 Media Upload Failures

## Root Causes Identified

### 1. **Missing R2 Bucket CORS Configuration** (PRIMARY ISSUE)
The Cloudflare R2 bucket `runinga-media` lacks CORS rules to allow direct browser/mobile client PUT requests. When the Kotlin app or web client attempts to upload using the presigned URL, the browser/HTTP client blocks the request due to CORS policy.

**Evidence:**
- No CORS configuration code found in backend
- R2 requires explicit CORS rules for presigned URL uploads from web/mobile clients
- Backend routes exist and are properly mounted (`/api/v1/uploads/presign`)
- Client code (R2Uploader.kt) correctly requests presigned URLs and attempts direct upload

### 2. **CloudinaryUploader Facade Already Migrated**
The `CloudinaryUploader` class in the Kotlin app is already a facade that delegates all calls to `R2Uploader`, so client code doesn't need changes. The upload flow is correct:
1. Client → Backend `/api/v1/uploads/presign` (✅ Working)
2. Backend → Generates R2 presigned URL (✅ Working)
3. Client → Direct PUT to R2 (❌ **Blocked by CORS**)
4. Client → Backend `/api/v1/entries` to save URL (✅ Would work if step 3 succeeds)

### 3. **All Upload Types Affected**
Every upload type fails because they all use the same R2 presigned URL flow:
- Profile avatars/banners (via `EditProfileViewModel`)
- Contest submissions (via `R2Uploader.saveEntry`)
- Shop product images (via `CreateListingViewModel`)
- Shorts videos (via `CreateShortViewModel` / `UploadWorker`)
- Stories/Status (via `StoryRepository` / `UploadWorker`)
- Feed posts (via `CreatePostViewModel`)

## Implementation Plan

### ✅ Prerequisites Verified
- [x] Backend R2 credentials configured in `.env`
- [x] Backend presign endpoints exist and are mounted
- [x] Client R2Uploader implementation exists
- [x] Folder normalization function exists (`normalizeFolder`)
- [x] All upload types use the R2 flow

---

### Feature 1: Configure R2 Bucket CORS Rules

**Description:**  
Configure Cloudflare R2 bucket CORS policy to allow direct PUT uploads from mobile and web clients using presigned URLs.

**Files:**
- Create: `backend/scripts/setup-r2-cors.ts`
- Document: Update backend README or create `R2_SETUP.md`

**Steps:**
1. Create a Node.js script that uses AWS SDK S3 client to configure CORS on the R2 bucket
2. CORS rules must allow:
   - **Origins:** `*` (or specific app origins if known)
   - **Methods:** `PUT`, `POST`, `GET`, `HEAD`
   - **Headers:** `Content-Type`, `Content-Length`, `x-amz-*`
   - **MaxAgeSeconds:** `3600` (1 hour cache)
3. Use `PutBucketCorsCommand` from `@aws-sdk/client-s3`
4. Add script to package.json as `npm run setup:r2-cors`
5. Document the one-time setup requirement in backend README

**Verification:**
```bash
cd backend
npm run setup:r2-cors
# Should output: "✅ R2 bucket CORS configured successfully"
```

Test with curl:
```bash
# Request presigned URL from backend
curl -X POST http://localhost:4000/api/v1/uploads/presign \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"fileType":"image/jpeg","folder":"profile"}'

# Extract uploadUrl from response and test PUT with OPTIONS first
curl -X OPTIONS "<presigned-url>" -v
# Should return 200 with Access-Control-Allow-Origin header
```

---

### Feature 2: Add R2 Upload Health Check Endpoint

**Description:**  
Create a health check endpoint that validates R2 connectivity, presigned URL generation, and CORS configuration.

**Files:**
- Create: `backend/src/modules/uploads/uploads.health.ts`
- Modify: `backend/src/modules/uploads/uploads.routes.ts`

**Steps:**
1. Create health check function that:
   - Generates a test presigned URL
   - Validates URL format and expiry
   - Checks R2 bucket accessibility
   - Returns diagnostic information (CORS status, credentials validity)
2. Add `GET /api/v1/uploads/health` endpoint (admin-only or development-only)
3. Returns JSON with status, R2 connection, bucket name, public URL base

**Verification:**
```bash
cd backend
npm run dev &
curl http://localhost:4000/api/v1/uploads/health
# Expected output:
# {
#   "status": "healthy",
#   "r2Connected": true,
#   "bucketName": "runinga-media",
#   "corsConfigured": true,
#   "publicBaseUrl": "https://media.stokika.com"
# }
```

---

### Feature 3: Enhance Client-Side Error Handling and Logging

**Description:**  
Improve error messages in R2Uploader to help diagnose CORS and network issues during upload.

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/runinga/com/core/network/R2Uploader.kt`

**Steps:**
1. Add detailed error logging in `uploadVideoToR2` function:
   - Log the HTTP status code from R2 response
   - Log response headers if available
   - Detect CORS errors (status 0 or 403 with CORS message)
   - Provide user-friendly error messages
2. Add retry logic for transient network errors (not for CORS errors)
3. Log presigned URL domain (without query params) for debugging
4. Add timeout handling with clear messages

**Verification:**
Test in Android Studio:
1. Run app in emulator
2. Attempt profile avatar upload
3. Check Logcat for detailed error messages:
   ```
   R2StorageHttp: PUT request to *.r2.cloudflarestorage.com
   R2StorageHttp: Response status: 403
   R2StorageHttp: CORS error detected - bucket may lack CORS configuration
   ```

---

### Feature 4: Add Upload Integration Tests

**Description:**  
Create end-to-end tests for the complete upload flow to prevent regressions.

**Files:**
- Create: `backend/src/__tests__/uploads.integration.test.ts`

**Steps:**
1. Test presign endpoint returns valid URLs for all upload types:
   - Profile photos/banners
   - Contest media
   - Shop images
   - Stories videos/images
   - Shorts videos with thumbnails
2. Test folder normalization for all module types
3. Test file size limit enforcement (10MB images, 40MB videos)
4. Test dual upload (video + thumbnail) presign generation
5. Mock R2 client to avoid actual uploads in CI
6. Add test for entries endpoint saving URLs

**Verification:**
```bash
cd backend
npm test -- uploads.integration.test.ts
# All tests should pass
```

---

### Feature 5: Document Upload Flow and Troubleshooting

**Description:**  
Create comprehensive documentation for the R2 upload architecture and troubleshooting guide.

**Files:**
- Create: `backend/docs/R2_UPLOAD_FLOW.md`
- Create: `backend/docs/TROUBLESHOOTING_UPLOADS.md`

**Steps:**
1. Document the complete upload flow with sequence diagram
2. List all upload types and their folder mappings
3. Document CORS requirements and setup
4. Create troubleshooting guide for common issues:
   - CORS errors (403, preflight failures)
   - Credential errors (403, invalid signature)
   - Network timeouts
   - File size limit errors
5. Add instructions for testing uploads with curl
6. Document environment variable requirements

**Verification:**
- Review documentation for completeness
- Verify all links and code examples work
- Share with team for feedback

---

## Verification Digest

### Files to Modify

| File | Lines | Change | Test Coverage |
|------|-------|--------|---------------|
| **(New)** `backend/scripts/setup-r2-cors.ts` | N/A | Create CORS setup script | Manual: Run script and verify with curl |
| `backend/src/modules/uploads/uploads.routes.ts` | 17-78 | Add health check endpoint | Unit: Test health endpoint returns correct status |
| `composeApp/.../R2Uploader.kt` | 138-165 | Enhance error logging in `uploadMedia` | Manual: Test upload failure shows detailed error |
| **(New)** `backend/src/__tests__/uploads.integration.test.ts` | N/A | Create integration tests | Automated: `npm test` |
| **(New)** `backend/docs/R2_UPLOAD_FLOW.md` | N/A | Upload flow documentation | Review: Documentation completeness |

### Existing Tests
- `backend/src/__tests__/routes.test.ts` - Tests presign endpoint (lines 25-67)
- `backend/src/__tests__/r2.test.ts` - Tests R2 utility functions (lines 34-50)

### Build & Test Commands
- **Build backend:** `cd backend && npm install`
- **Run backend tests:** `cd backend && npm test`
- **Run backend:** `cd backend && npm run dev`
- **Build Kotlin app:** `cd composeApp && ./gradlew :composeApp:assembleDebug` (Windows: `.\gradlew.bat`)
- **Run Android app:** Open in Android Studio and run

### What I Verified
- ✅ Backend has correct R2 credentials in `.env`
- ✅ Backend presign routes exist at `/api/v1/uploads/presign` and `/api/uploads/presign`
- ✅ R2 client initialization uses correct endpoint and credentials
- ✅ Kotlin app `R2Uploader` correctly requests presigned URLs
- ✅ `CloudinaryUploader` is a facade that delegates to `R2Uploader`
- ✅ All upload ViewModels use `CloudinaryUploader`
- ✅ Folder normalization function exists and handles all upload types
- ❌ **No R2 bucket CORS configuration code found** (root cause)
- ✅ Backend security config allows R2 domains in CSP
- ✅ Backend CORS config allows all origins in development

### Critical Finding
**The R2 bucket `runinga-media` needs CORS rules configured directly in Cloudflare R2.** The backend code is correct, but R2 requires bucket-level CORS configuration to allow presigned URL uploads from browsers and mobile HTTP clients. This is a one-time infrastructure setup that must be done via:
1. Cloudflare R2 dashboard (manual)
2. AWS SDK S3 API `PutBucketCorsCommand` (automated script - recommended)
3. Wrangler CLI (if available)

After CORS is configured, all upload types will work without code changes.

---

## Summary

**Root Cause:** Missing CORS configuration on Cloudflare R2 bucket `runinga-media`

**Affected Upload Types:** ALL (profile, contests, shop, stories, shorts, feed posts)

**Fix Approach:** 
1. Configure R2 bucket CORS rules to allow PUT/POST from client origins
2. Add health check endpoint for monitoring
3. Improve client error handling for better diagnostics
4. Add comprehensive tests and documentation

**Impact:** Once CORS is configured (Feature 1), all uploads will work immediately. Features 2-5 improve reliability, monitoring, and maintainability.
