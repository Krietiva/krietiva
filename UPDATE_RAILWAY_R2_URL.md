# Update Railway R2_PUBLIC_BASE_URL

## 🎯 Action Required: Update Railway Environment Variable

You've successfully switched from `www.media.stokika.com` to `media.stokika.com` because:
- ✅ Wildcard certificate `*.stokika.com` covers `media.stokika.com`
- ❌ Wildcard certificate does NOT cover `www.media.stokika.com` (two levels deep)
- ✅ R2 custom domain `media.stokika.com` is now active

---

## Step 1: Update Railway Environment Variable

### Via Railway Dashboard:

1. **Go to Railway Dashboard**
   ```
   URL: https://railway.app/
   ```

2. **Select Your Project**
   - Find project: `krietiva` (or your project name)
   - Click on it

3. **Select Backend Service**
   - Click on your backend service
   - Usually named: `backend` or `krietiva-production`

4. **Go to Variables Tab**
   - Click on the "Variables" tab in the top menu

5. **Find R2_PUBLIC_BASE_URL**
   - Search for: `R2_PUBLIC_BASE_URL`
   - Current value: `https://www.media.stokika.com`

6. **Update the Value**
   ```
   Variable Name: R2_PUBLIC_BASE_URL
   New Value: https://media.stokika.com
   ```
   
7. **Save Changes**
   - Click "Add" or "Update"
   - Railway will automatically trigger a redeployment

---

## Step 2: Verify Deployment

### Check Deployment Status:
1. Go to "Deployments" tab
2. Wait for the new deployment to complete (usually 2-5 minutes)
3. Look for ✅ "Success" status

### Check Logs:
1. Click on the latest deployment
2. View logs for any errors
3. Look for startup messages confirming R2 configuration

---

## Step 3: Test the New URL

### Test Health Endpoint:
```bash
curl https://krietiva-production.up.railway.app/api/health/r2
```

**Expected Response:**
```json
{
  "status": "healthy",
  "r2": {
    "accessible": true,
    "bucketName": "krietiva-media",
    "corsConfigured": true,
    "publicBaseUrl": "https://media.stokika.com",  ← Should be updated
    "timestamp": "2026-12-02T..."
  }
}
```

### Test Upload:
```bash
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "contentType": "video/mp4",
    "folder": "entries"
  }'
```

**Expected Response:**
```json
{
  "uploadUrl": "https://3f78fef522f76b25fb79a0b09b3f84d3.r2.cloudflarestorage.com/...",
  "publicUrl": "https://media.stokika.com/entries/abc123.mp4",  ← Updated!
  "key": "entries/abc123.mp4"
}
```

---

## Alternative: Railway CLI

If you prefer using the CLI:

### Install Railway CLI:
```bash
npm i -g @railway/cli
```

### Login:
```bash
railway login
```

### Link to Project:
```bash
cd backend
railway link
```

### Update Variable:
```bash
railway variables --set R2_PUBLIC_BASE_URL=https://media.stokika.com
```

### Trigger Deployment:
```bash
railway up
```

---

## Changes Summary

| Item | Old Value | New Value | Status |
|------|-----------|-----------|--------|
| **Backend .env** | `https://www.media.stokika.com` | `https://media.stokika.com` | ✅ Updated |
| **Backend env.ts** | `https://www.media.stokika.com` | `https://media.stokika.com` | ✅ Updated |
| **Railway Variable** | `https://www.media.stokika.com` | `https://media.stokika.com` | ⏳ **Action Required** |
| **R2 Custom Domain** | `www.media.stokika.com` | `media.stokika.com` | ✅ Active |
| **Certificate** | ❌ Not covered | ✅ Covered by `*.stokika.com` | ✅ Working |

---

## What Changed in Code

### Backend .env (Local)
```diff
- R2_PUBLIC_BASE_URL=https://www.media.stokika.com
+ R2_PUBLIC_BASE_URL=https://media.stokika.com
```

### Backend env.ts (Default)
```diff
- R2_PUBLIC_BASE_URL: z.string().trim().default('https://www.media.stokika.com'),
+ R2_PUBLIC_BASE_URL: z.string().trim().default('https://media.stokika.com'),
```

### Railway Environment (Production)
```diff
- R2_PUBLIC_BASE_URL = https://www.media.stokika.com
+ R2_PUBLIC_BASE_URL = https://media.stokika.com
```

---

## Mobile App Status

**No changes needed!** ✅

The mobile app:
- Gets media URLs from backend API responses
- Has no hardcoded domains
- Will automatically use new URLs from backend
- Already handles `stokika.com` domain generically

---

## Testing Checklist

After Railway deployment completes:

### Backend Tests:
- [ ] Health endpoint returns correct `publicBaseUrl`
- [ ] Presigned URL endpoint returns `media.stokika.com` URLs
- [ ] Upload test succeeds
- [ ] No CORS errors in logs

### Mobile App Tests:
- [ ] Upload new media (post/short/story)
- [ ] Verify new media displays correctly
- [ ] Check existing media still loads
- [ ] Profile pictures display correctly
- [ ] No certificate errors

### Certificate Verification:
```bash
# Check certificate
curl -v https://media.stokika.com/ 2>&1 | grep -i "certificate"

# Should show valid Cloudflare certificate
```

---

## Troubleshooting

### Issue: Railway Variable Not Updating
**Solution:** 
1. Delete the old variable
2. Add a new variable with the same name
3. Trigger manual redeployment

### Issue: Old URLs Still Appearing
**Solution:**
1. Check Railway deployment logs
2. Verify environment variable is set correctly
3. Restart the service manually

### Issue: Certificate Errors
**Solution:**
```bash
# Test certificate validity
openssl s_client -connect media.stokika.com:443 -servername media.stokika.com

# Should show valid Cloudflare certificate
```

---

## Rollback Plan

If you need to revert:

1. **Railway Variable:**
   ```
   R2_PUBLIC_BASE_URL = https://www.media.stokika.com
   ```

2. **Backend .env:**
   ```bash
   R2_PUBLIC_BASE_URL=https://www.media.stokika.com
   ```

3. **R2 Custom Domain:**
   - Delete `media.stokika.com`
   - Re-add `www.media.stokika.com`
   - Wait for DNS propagation

---

## Git Status

**Committed:**
- ✅ `backend/src/config/env.ts` - Default value updated

**Not Committed (Gitignored):**
- ⚠️ `backend/.env` - You updated it locally, but it's gitignored
- ℹ️ This is correct - `.env` files should never be committed
- ⏳ You need to manually update Railway's environment variable

---

## Next Steps

1. ✅ Update Railway `R2_PUBLIC_BASE_URL` variable
2. ✅ Wait for redeployment to complete
3. ✅ Test health endpoint
4. ✅ Test upload from mobile app
5. ✅ Verify certificate is working

---

**Estimated Time:** 5-10 minutes (including deployment)  
**Downtime:** None (old URLs will continue working until cache expires)  
**Risk Level:** Low (easy to rollback if needed)
