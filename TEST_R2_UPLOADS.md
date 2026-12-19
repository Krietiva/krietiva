# Testing R2 Upload Functionality

## Prerequisites
1. ✅ R2 CORS configured (see R2_CORS_SETUP_INSTRUCTIONS.md)
2. ✅ Backend running with correct R2 credentials
3. ✅ Mobile app built with latest code

## Backend Health Check

### Test R2 Configuration
```bash
cd backend
npm run dev
```

Then test the health endpoint:
```bash
curl http://localhost:4000/api/v1/uploads/health
```

Expected response:
```json
{
  "status": "healthy",
  "r2Connected": true,
  "bucketName": "krietiva-media",
  "corsConfigured": true,
  "publicBaseUrl": "https://media.stokika.com"
}
```

### Test Presigned URL Generation
```bash
# Replace YOUR_JWT_TOKEN with actual auth token
curl -X POST http://localhost:4000/api/v1/uploads/presign \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -d '{
    "fileType": "image/jpeg",
    "folder": "profile",
    "fileSizeBytes": 1048576
  }'
```

Expected response:
```json
{
  "uploadUrl": "https://3f67d17da26fb4704c5713c0f9d293f3.r2.cloudflarestorage.com/krietiva-media/profile/media/photo/[uuid].jpg?...",
  "publicUrl": "https://media.stokika.com/profile/media/photo/[uuid].jpg",
  "key": "profile/media/photo/[uuid].jpg",
  "expiresInSeconds": 900
}
```

## Mobile App Testing

### Profile Upload Test
1. Open app and go to Profile
2. Tap Edit Profile
3. Try to upload profile picture
4. Try to upload banner image
5. ✅ Both should upload successfully

### Contest Entry Test
1. Navigate to Contests
2. Select an active contest
3. Try to submit an entry with video
4. ✅ Video should upload successfully

### Shorts Upload Test
1. Go to Create Short
2. Select a video from gallery
3. ✅ Video should upload successfully

### Stories Upload Test
1. Go to Stories
2. Create a story with image or video
3. ✅ Media should upload successfully

### Shop Product Test
1. Go to Shop (seller view)
2. Create new product listing
3. Add product images
4. ✅ Images should upload successfully

### Chat Media Test
1. Open any chat conversation
2. Try to send an image
3. Try to send a video
4. ✅ Both should upload successfully

## Troubleshooting Upload Failures

### CORS Errors
**Symptom**: HTTP 403 or 0 status code, "CORS error detected" in logs

**Solution**: 
- Verify R2 CORS is configured (see R2_CORS_SETUP_INSTRUCTIONS.md)
- Check AllowedOrigins includes "*" or your specific domain
- Verify AllowedMethods includes "PUT"
- Wait 30 seconds after CORS config for propagation

### Authentication Errors
**Symptom**: HTTP 401 or "Not authorized" errors

**Solution**:
- Verify user is logged in
- Check JWT token is valid and not expired
- Verify Authorization header is included in requests

### File Size Errors
**Symptom**: "File size exceeds limit" error

**Solution**:
- Images: Max 10 MB
- Videos: Max 40 MB
- Compress files before uploading

### Presigned URL Errors
**Symptom**: "Failed to get R2 presigned URL"

**Solution**:
- Check R2 credentials in backend .env file
- Verify R2_ACCOUNT_ID, R2_ACCESS_KEY_ID, R2_SECRET_ACCESS_KEY are correct
- Check R2_BUCKET_NAME matches actual bucket name
- Restart backend after .env changes

### Invalid URL Errors
**Symptom**: "Media URL host is not authorized"

**Solution**:
- Verify R2_PUBLIC_BASE_URL in backend .env matches your R2 public domain
- Check uploaded URL matches the expected domain
- Ensure no typos in domain configuration

## Monitoring Upload Success

### Backend Logs
Watch for these log patterns:
```
✅ R2StorageHttp: Upload successful
✅ Presigned URL generated for folder: [folder-name]
```

### Mobile App Logs
Watch for these log patterns:
```
✅ R2StorageHttp: Response status: 200
✅ Upload successful
✅ Media URL: https://media.stokika.com/...
```

### Error Patterns to Watch
```
❌ R2StorageHttp: CORS error detected
❌ R2StorageHttp: HTTP 403 Forbidden
❌ Failed to upload to R2: Check logs for CORS errors
❌ Failed to get R2 presigned URL
```

## Production Checklist

Before deploying to production:

- [ ] R2 CORS configured properly
- [ ] Backend environment variables set correctly
- [ ] R2_PUBLIC_BASE_URL points to custom domain (not .r2.dev)
- [ ] Custom domain has valid SSL certificate
- [ ] File size limits appropriate for production traffic
- [ ] Rate limiting configured for upload endpoints
- [ ] All upload types tested successfully
- [ ] Error handling works correctly
- [ ] Upload progress tracking works in mobile app
- [ ] Image compression working for chat/profile uploads
- [ ] Video thumbnails generating correctly

## Performance Optimization

### Recommended Settings
- Enable compression for images in mobile app
- Use WebP format for images where possible
- Generate video thumbnails before upload
- Implement upload queuing for multiple files
- Show progress indicators during upload
- Cache presigned URLs (valid for 15 minutes)

### Monitoring Metrics
Track these metrics in production:
- Upload success rate
- Average upload time
- Failed upload reasons
- File size distribution
- CORS error frequency
- R2 bandwidth usage
