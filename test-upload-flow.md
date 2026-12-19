# Test R2 Upload Flow Without Mobile App

## Prerequisites
You need a JWT token. Get one by:
1. Login via your app or API
2. Copy the access token

## Step 1: Request Presigned URL

```bash
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN_HERE" \
  -d '{
    "fileType": "image/jpeg",
    "folder": "profile",
    "fileSizeBytes": 100000
  }'
```

**Expected Response:**
```json
{
  "uploadUrl": "https://3f67d17da26fb4704c5713c0f9d293f3.r2.cloudflarestorage.com/krietiva-media/profile/media/photo/[uuid].jpg?X-Amz-Algorithm=...",
  "publicUrl": "https://media.stokika.com/profile/media/photo/[uuid].jpg",
  "key": "profile/media/photo/[uuid].jpg",
  "expiresInSeconds": 900
}
```

## Step 2: Upload a Test Image

Save the `uploadUrl` from step 1, then:

```bash
curl -X PUT "PASTE_UPLOAD_URL_HERE" \
  -H "Content-Type: image/jpeg" \
  --data-binary "@path/to/your/test-image.jpg"
```

**Expected:** Empty response with HTTP 200 status

## Step 3: Verify Public Access

```bash
curl -I "PASTE_PUBLIC_URL_HERE"
```

**Expected:** HTTP 200 and image headers

## If You Get CORS Errors

If step 2 fails with 403 or CORS error, update R2 CORS:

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

## PowerShell Version (Windows)

```powershell
# Step 1: Get presigned URL
$headers = @{
    "Content-Type" = "application/json"
    "Authorization" = "Bearer YOUR_JWT_TOKEN_HERE"
}
$body = @{
    fileType = "image/jpeg"
    folder = "profile"
    fileSizeBytes = 100000
} | ConvertTo-Json

$response = Invoke-RestMethod -Uri "https://krietiva-production.up.railway.app/api/v1/uploads/presign" -Method Post -Headers $headers -Body $body

# Step 2: Upload file
$uploadUrl = $response.uploadUrl
$publicUrl = $response.publicUrl

Invoke-RestMethod -Uri $uploadUrl -Method Put -InFile "C:\path\to\test-image.jpg" -ContentType "image/jpeg"

# Step 3: Verify
Write-Host "File uploaded to: $publicUrl"
Invoke-RestMethod -Uri $publicUrl -Method Head
```
