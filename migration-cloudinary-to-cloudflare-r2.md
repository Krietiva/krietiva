# Migration Plan & Verification: Cloudinary to Cloudflare R2

## Status: COMPLETE (100%)

### Summary of Completed Work

1. **Backend Dependencies & Environment**:
   - Installed `@aws-sdk/client-s3` and `@aws-sdk/s3-request-presigner` via npm.
   - Removed `cloudinary` dependency from `backend/package.json`.
   - Updated `backend/src/config/env.ts` with Cloudflare R2 variables
     (`R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`,
     `R2_BUCKET_NAME`, `R2_PUBLIC_BASE_URL`).
   - Configured `.env` and `.env.example` with parameterized public URL
     (`https://media.stokika.com` / `https://pub-<id>.r2.dev`).

2. **R2 Core Client & Helpers**:
   - Implemented `backend/src/lib/r2.ts` with S3Client targeted at
     `https://${R2_ACCOUNT_ID}.r2.cloudflarestorage.com`.
   - Added `generateUploadUrl(fileType, folder)` generating 15-minute presigned
     PUT URLs with cache-control headers.
   - Added `generateDualUploadUrl(videoFileType, thumbnailFileType, folder)`
     returning paired presigned URLs for video + poster thumbnail.
   - Added `deleteR2Object(key)` and `deleteR2Objects(keys)` batch deletion.
   - Added `extractKeyFromUrl(url)` helper.
   - Created `backend/src/config/r2.ts` standardizing storage folders and
     implementing `deleteExpiredMedia()` for ephemeral stories.
   - Maintained `backend/src/config/cloudinary.ts` as a backward-compatible
     facade re-exporting R2 helpers.

3. **Backend Middleware, Security & Workers**:
   - Updated `backend/src/workers/storyCleanupWorker.ts` to delete expired story
     objects from R2 before deleting DB records.
   - Updated `backend/src/config/security.ts` CSP directives (`imgSrc`,
     `connectSrc`, `mediaSrc`) to authorize `R2_PUBLIC_BASE_URL`, `*.r2.dev`,
     and `*.r2.cloudflarestorage.com`.
   - Updated `backend/src/utils/media-validator.ts` to allow R2 storage hosts
     while keeping `cloudinary.com` in read-only mode so test seeds don't break.
   - Updated `backend/src/modules/chat/chat-media.controller.ts` to support R2
     presigned signatures.
   - Removed `cloudinary-webhook.routes.ts` and unmounted its route in
     `index.ts`.

4. **API Endpoints**:
   - Created `POST /api/uploads/presign` (and `/api/v1/uploads/presign`) in
     `backend/src/modules/uploads/uploads.routes.ts`.
     - Supports single upload presign.
     - Supports dual upload presign (`withThumbnail: true`).
     - Enforces max 40 MB video cap and 10 MB image cap.
   - Created `POST /api/entries` and `GET /api/entries` in
     `backend/src/modules/entries/entries.routes.ts`.
     - Persists contest submissions (`contest_submission`) and short videos
       (`shorts`) in Prisma database.
     - Validates URLs and security constraints.
   - Maintained `GET /api/v1/media/upload-signature` and
     `POST /api/v1/media/presign` in
     `backend/src/modules/media/media.routes.ts`.
   - Mounted all routes in `backend/src/index.ts`.

5. **Kotlin Multiplatform (KMP) Direct Upload via Ktor**:
   - Implemented `R2Uploader.kt` in
     `composeApp/src/commonMain/kotlin/com/krietiva/com/core/network/`:
     - Top-level
       `uploadVideoToR2(httpClient, presignedUrl, videoBytes, mimeType)` using
       Ktor Client HTTP PUT.
     - `uploadMedia(folder, filePath, isVideo)` with 40 MB video size
       protection.
     - `uploadVideoWithThumbnail(folder, videoPath, thumbnailPath)` for paired
       video & poster thumbnail uploads.
     - `saveEntry(mediaUrl, thumbnailUrl, caption, contestId)` calling
       `POST /api/entries`.
   - Refactored `CloudinaryUploader.kt` to delegate to `R2Uploader` ensuring
     seamless backward compatibility.
   - Updated `KtorClient.kt` to omit `Authorization` headers on direct S3 / R2
     presigned PUT uploads.
   - Updated `ApiConstants.kt` with `UPLOADS_PRESIGN`, `ENTRIES`, and
     `StorageFolders`.
   - Registered `R2Uploader` in Koin DI (`AppModule.kt`).
   - Updated `UploadApi.kt` and `ChatMediaUploadService.kt`.

6. **Automated Test Verification & Final Cleanups**:
   - `npx tsc --noEmit` passed with 0 type errors across the entire TypeScript
     backend.
   - `src/__tests__/r2.test.ts` passed (7 of 7 unit tests).
   - `src/__tests__/routes.test.ts` passed (3 of 3 integration tests).
   - Updated `EditProfileViewModel.kt` to use
     `ApiConstants.StorageFolders.PROFILE_PHOTO` and `PROFILE_BANNER`.
   - Updated `UploadApi.kt` `CloudinaryFolders` constants to delegate directly
     to `ApiConstants.StorageFolders`.
   - Fixed `backend/.gitignore` rule (`uploads/` -> `/uploads/`) so
     `backend/src/modules/uploads/` is properly tracked by Git.
   - Refactored `chat-media.controller.ts` to directly consume `R2_FOLDERS` and
     async signed URLs.
