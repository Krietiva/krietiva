# Cloudflare R2 Setup Guide

This document explains how to configure Cloudflare R2 for direct client uploads via presigned URLs.

## Overview

Runinga uses Cloudflare R2 (S3-compatible storage) for all media uploads including:
- Profile avatars and banners
- Contest media (videos and images)
- Shop product listings
- Status updates and shorts
- Entry media (videos and thumbnails)

To enable direct client uploads from mobile and web applications, R2 bucket CORS (Cross-Origin Resource Sharing) must be configured to allow PUT requests from any origin.

## One-Time CORS Setup Requirement

**This setup is required once per R2 bucket** before clients can upload media via presigned URLs.

### Prerequisites

Ensure your `.env` file contains valid R2 credentials:
```env
R2_ACCOUNT_ID=your-cloudflare-account-id
R2_ACCESS_KEY_ID=your-r2-access-key-id
R2_SECRET_ACCESS_KEY=your-r2-secret-access-key
R2_BUCKET_NAME=runinga-media
R2_PUBLIC_BASE_URL=https://media.stokika.com
```

### Option 1: Automated Script (Recommended)

Run the setup script from the backend directory:

```bash
cd backend
npm run setup:r2-cors
```

Expected output:
```
🔧 Configuring R2 bucket CORS...
✅ R2 bucket CORS configured successfully
   Bucket: runinga-media
   Allowed methods: PUT, POST, GET, HEAD
   Allowed origins: * (all origins)
   Max age: 3600 seconds
```

### Option 2: Manual Configuration via Cloudflare Dashboard

1. Log in to [Cloudflare Dashboard](https://dash.cloudflare.com/)
2. Navigate to R2 → Select your bucket (`runinga-media`)
3. Go to Settings → CORS Policy
4. Add the following CORS rule:

```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["PUT", "POST", "GET", "HEAD"],
    "AllowedHeaders": ["Content-Type", "Content-Length", "x-amz-*"],
    "MaxAgeSeconds": 3600
  }
]
```

5. Save the configuration

## CORS Configuration Explanation

- **AllowedOrigins: `["*"]`** - Allows uploads from any domain (mobile apps, web clients)
- **AllowedMethods: `["PUT", "POST", "GET", "HEAD"]`** - Permits file uploads (PUT), retrieval (GET), and preflight checks (HEAD/OPTIONS)
- **AllowedHeaders: `["Content-Type", "Content-Length", "x-amz-*"]`** - Allows necessary AWS S3 headers for presigned URL uploads
- **MaxAgeSeconds: `3600`** - Browsers cache CORS preflight responses for 1 hour

## Verification

### 1. Test CORS Script Execution

```bash
cd backend
npm run setup:r2-cors
```

Should complete without errors.

### 2. Test Presigned URL Generation

Request a presigned URL from the backend API:

```bash
curl -X POST http://localhost:4000/api/v1/uploads/presign \
  -H 'Authorization: Bearer YOUR_AUTH_TOKEN' \
  -H 'Content-Type: application/json' \
  -d '{"fileType":"image/jpeg","folder":"profile"}'
```

Expected response:
```json
{
  "uploadUrl": "https://...r2.cloudflarestorage.com/runinga-media/profile/...",
  "publicUrl": "https://media.stokika.com/profile/...",
  "key": "profile/uuid.jpg",
  "expiresInSeconds": 900
}
```

### 3. Test CORS Preflight Request

Using the presigned URL from step 2, test the CORS preflight:

```bash
curl -X OPTIONS 'PRESIGNED_URL_FROM_STEP_2' \
  -H 'Origin: http://localhost:3000' \
  -H 'Access-Control-Request-Method: PUT' \
  -H 'Access-Control-Request-Headers: Content-Type' \
  -v
```

Expected response headers:
```
HTTP/1.1 200 OK
Access-Control-Allow-Origin: *
Access-Control-Allow-Methods: PUT, POST, GET, HEAD
Access-Control-Allow-Headers: Content-Type, Content-Length, x-amz-*
Access-Control-Max-Age: 3600
```

### 4. Test Actual Upload

Upload a test file using the presigned URL:

```bash
curl -X PUT 'PRESIGNED_URL_FROM_STEP_2' \
  -H 'Content-Type: image/jpeg' \
  --data-binary '@/path/to/test-image.jpg' \
  -v
```

Expected response:
```
HTTP/1.1 200 OK
```

If the upload returns `403 Forbidden` or CORS errors, verify CORS is properly configured.

## Troubleshooting

### Error: "Missing or invalid environment variables"

Check your `.env` file contains all required R2 credentials without placeholder values.

### Error: "403 Forbidden" on OPTIONS request

CORS is not configured. Run `npm run setup:r2-cors` or manually configure via Cloudflare dashboard.

### Error: "No 'Access-Control-Allow-Origin' header present"

The CORS configuration did not apply. Wait 1-2 minutes for propagation, then retry.

### Error: "SignatureDoesNotMatch" on PUT upload

Presigned URL may have expired (15-minute lifetime). Request a new presigned URL from the backend.

## Security Notes

- **Public Read Access**: The R2 bucket must allow public read access for media URLs to work. Configure this in Cloudflare dashboard under R2 bucket settings.
- **Presigned URL Expiry**: Upload URLs expire after 15 minutes (900 seconds) to prevent abuse.
- **Rate Limiting**: The backend API applies rate limits to presigned URL requests to prevent DoS attacks.
- **Authentication Required**: All presigned URL endpoints require valid JWT authentication.

## Production Deployment

After deploying to Railway or other production environments:

1. Ensure production `.env` has valid R2 credentials
2. Run `npm run setup:r2-cors` once in production environment
3. Verify uploads work using production API endpoints
4. Monitor R2 usage and configure lifecycle policies in Cloudflare dashboard if needed

## Support

For issues related to:
- **CORS errors**: Check this document's verification steps
- **R2 credentials**: Contact Cloudflare support or check your R2 API token permissions
- **Backend API errors**: Check backend logs and ensure database migrations are applied
