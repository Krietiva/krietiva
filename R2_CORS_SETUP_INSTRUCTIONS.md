# Cloudflare R2 CORS Configuration Instructions

## Problem
Media uploads are failing because the R2 bucket lacks CORS configuration. When the mobile app or web client tries to upload directly using presigned URLs, the browser/HTTP client blocks the request due to CORS policy.

## Solution
Configure CORS rules through the Cloudflare Dashboard (API access requires elevated permissions).

## Steps to Configure CORS

### 1. Log into Cloudflare Dashboard
1. Go to https://dash.cloudflare.com/
2. Log in with your Cloudflare account

### 2. Navigate to R2
1. Click on **R2** in the left sidebar
2. Find and click on your bucket: **`krietiva-media`**

### 3. Configure CORS Settings
1. Click on the **Settings** tab
2. Scroll down to **CORS Policy**
3. Click **Add CORS Policy** or **Edit CORS Policy**
4. Add the following configuration:

```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["GET", "PUT", "POST", "HEAD"],
    "AllowedHeaders": ["Content-Type", "Content-Length", "x-amz-*", "*"],
    "ExposeHeaders": ["ETag"],
    "MaxAgeSeconds": 3600
  }
]
```

### 4. Save and Verify
1. Click **Save** or **Apply**
2. Wait a few seconds for propagation
3. Test an upload from your mobile app

## Alternative: Using Cloudflare Wrangler CLI

If you prefer command-line configuration:

```bash
# Install Wrangler (if not already installed)
npm install -g wrangler

# Login to Cloudflare
wrangler login

# Configure CORS for your bucket
wrangler r2 bucket cors set krietiva-media --cors-config cors-config.json
```

Create `cors-config.json`:
```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["GET", "PUT", "POST", "HEAD"],
    "AllowedHeaders": ["Content-Type", "Content-Length", "x-amz-*", "*"],
    "ExposeHeaders": ["ETag"],
    "MaxAgeSeconds": 3600
  }
]
```

## Security Note

The current configuration uses `AllowedOrigins: ["*"]` which allows uploads from any origin. For production, consider restricting to specific origins:

```json
"AllowedOrigins": [
  "https://krietiva.com",
  "https://www.krietiva.com",
  "https://app.krietiva.com",
  "capacitor://localhost",
  "ionic://localhost"
]
```

## Verification

After configuration, test the upload:
1. Open your mobile app
2. Try to upload a profile picture, contest entry, or any media
3. Check the app logs for success messages
4. Verify the media appears correctly

## Troubleshooting

If uploads still fail after CORS configuration:
1. Check R2 credentials in backend `.env` are correct
2. Verify bucket name matches: `krietiva-media`
3. Check public URL is correct: `https://media.stokika.com`
4. Clear app cache and restart
5. Check backend logs for presigned URL generation errors
