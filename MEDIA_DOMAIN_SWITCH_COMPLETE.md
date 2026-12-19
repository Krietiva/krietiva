# Media Domain Switch Complete ✅

## Summary: From `www.media.stokika.com` to `media.stokika.com`

**Date:** December 2, 2026  
**Reason:** SSL Certificate Coverage  
**Status:** Backend updated, Railway action required

---

## 🔐 Why We Switched

### The Certificate Problem
Cloudflare's wildcard certificate `*.stokika.com` coverage:
- ✅ **Covers:** `media.stokika.com` (one level: `*.stokika.com`)
- ❌ **Does NOT cover:** `www.media.stokika.com` (two levels: `www` is a subdomain of `media`)

### The Error You Saw
```
This domain is not covered by a certificate.
Wildcard certificates only cover one subdomain level -
for example, *.example.com covers www.example.com but
not api.staging.example.com
```

**Translation:**
- `*.stokika.com` = covers `media.stokika.com` ✅
- `*.stokika.com` ≠ covers `www.media.stokika.com` ❌

---

## ✅ What's Been Done

### 1. R2 Custom Domain
- ✅ Deleted old DNS record for `media.stokika.com`
- ✅ Recreated R2 custom domain: `media.stokika.com`
- ✅ Domain is now active with valid certificate

### 2. Backend Code
- ✅ Updated `backend/.env`: `R2_PUBLIC_BASE_URL=https://media.stokika.com`
- ✅ Updated `backend/src/config/env.ts` default value
- ✅ Committed and pushed to GitHub

### 3. Test Files
- ✅ Already referenced `media.stokika.com` (no www)
- ✅ No changes needed

### 4. Mobile App
- ✅ No hardcoded URLs found
- ✅ Uses backend API responses dynamically
- ✅ No changes or rebuild needed

---

## ⏳ What You Need to Do Next

### **CRITICAL: Update Railway Environment Variable**

Railway still has the old URL and needs to be updated:

#### Quick Steps:
1. Go to: https://railway.app/
2. Select project: `krietiva`
3. Select service: `backend` (or `krietiva-production`)
4. Click: "Variables" tab
5. Find: `R2_PUBLIC_BASE_URL`
6. Update value: `https://media.stokika.com` (remove `www.`)
7. Save (Railway auto-redeploys)
8. Wait 2-5 minutes for deployment

**Detailed Guide:** See `UPDATE_RAILWAY_R2_URL.md`

---

## 🧪 Testing After Railway Update

### 1. Health Check
```bash
curl https://krietiva-production.up.railway.app/api/health/r2
```

**Look for:**
```json
{
  "r2": {
    "publicBaseUrl": "https://media.stokika.com"  ← Should be updated
  }
}
```

### 2. Upload Test
```bash
curl -X POST https://krietiva-production.up.railway.app/api/v1/uploads/presign \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{"contentType":"video/mp4","folder":"entries"}'
```

**Look for:**
```json
{
  "publicUrl": "https://media.stokika.com/entries/..."  ← No www
}
```

### 3. Mobile App Test
- Upload new post/short with media
- Verify media displays correctly
- Check for SSL/certificate errors (should be none)
- Verify existing media still loads

### 4. Certificate Verification
```bash
curl -v https://media.stokika.com/ 2>&1 | grep "certificate"
```

Should show valid Cloudflare certificate.

---

## 📊 Configuration Summary

| Component | Old Value | New Value | Status |
|-----------|-----------|-----------|--------|
| **R2 Custom Domain** | `www.media.stokika.com` | `media.stokika.com` | ✅ Active |
| **Certificate Coverage** | ❌ Not covered | ✅ Covered by `*.stokika.com` | ✅ Valid |
| **Backend .env** | `www.media.stokika.com` | `media.stokika.com` | ✅ Updated |
| **Backend env.ts** | `www.media.stokika.com` | `media.stokika.com` | ✅ Updated |
| **Railway Variable** | `www.media.stokika.com` | `media.stokika.com` | ⏳ **YOU NEED TO UPDATE** |
| **Mobile App** | (No hardcoded URLs) | (No hardcoded URLs) | ✅ No changes needed |
| **Test Files** | `media.stokika.com` | `media.stokika.com` | ✅ Already correct |

---

## 🎯 Why This Is Better

### Before (www.media.stokika.com):
- ❌ Certificate error: "domain not covered"
- ❌ Browsers show security warnings
- ❌ HTTPS connections fail
- ❌ Media won't load securely

### After (media.stokika.com):
- ✅ Valid SSL certificate
- ✅ No security warnings
- ✅ Secure HTTPS connections
- ✅ Media loads properly
- ✅ Covered by wildcard cert

---

## 📝 Git Commits

### Commit: `c263d20`
```
Switch from www.media.stokika.com to media.stokika.com

- Updated R2_PUBLIC_BASE_URL in backend/.env
- Updated default value in backend/src/config/env.ts
- Reason: Wildcard certificate *.stokika.com covers media.stokika.com 
  but not www.media.stokika.com
- R2 custom domain media.stokika.com is now active with valid certificate
```

### Commit: `76e912c`
```
Add Railway R2 URL update guide for media.stokika.com switch
```

---

## 🔄 Rollback Plan (If Needed)

If something goes wrong:

1. **Railway Variable:**
   - Change back to: `https://www.media.stokika.com`

2. **Backend .env:**
   ```bash
   R2_PUBLIC_BASE_URL=https://www.media.stokika.com
   ```

3. **R2 Custom Domain:**
   - Remove `media.stokika.com`
   - Add `www.media.stokika.com`
   - Accept certificate warning (or fix with custom cert)

4. **Git:**
   ```bash
   git revert c263d20
   git push
   ```

---

## 🚀 Next Session Checklist

When you deploy to Railway:

- [ ] Update Railway `R2_PUBLIC_BASE_URL` variable
- [ ] Wait for deployment to complete
- [ ] Run health check: `curl .../api/health/r2`
- [ ] Test upload from mobile app
- [ ] Verify certificate: `curl -v https://media.stokika.com/`
- [ ] Check existing media still loads
- [ ] Verify no CORS errors in logs

---

## 📚 Documentation Created

1. **`UPDATE_RAILWAY_R2_URL.md`** - Step-by-step Railway update guide
2. **`DELETE_CLOUDFLARE_DNS_GUIDE.md`** - How to delete DNS records
3. **`MOBILE_APP_MEDIA_URL_STATUS.md`** - Mobile app analysis
4. **`R2_CUSTOM_DOMAIN_SETUP.md`** - Complete R2 setup guide
5. **`FIX_MEDIA_DOMAIN.md`** - DNS issue explanation
6. **`MEDIA_DOMAIN_SWITCH_COMPLETE.md`** - This summary (you are here)

---

## 💡 Key Takeaways

1. **Wildcard Certificate Limitation**
   - `*.stokika.com` = one level only
   - `media.stokika.com` ✅
   - `www.media.stokika.com` ❌

2. **Mobile App Architecture**
   - No hardcoded URLs = good design ✅
   - Backend controls all media URLs
   - Easy to change domains without app updates

3. **R2 Custom Domains**
   - Each subdomain needs its own setup
   - DNS conflicts must be resolved first
   - Certificate coverage is automatic

4. **Railway Deployment**
   - Environment variables override .env
   - Must be updated manually
   - Triggers auto-redeployment

---

## ✅ Final Status

**Code Changes:** Complete ✅  
**Git Commits:** Pushed ✅  
**R2 Setup:** Active ✅  
**Certificate:** Valid ✅  
**Mobile App:** No changes needed ✅  
**Railway Update:** **⏳ Waiting for you to update the variable**

---

**Once you update Railway, the switch will be 100% complete!** 🎉

**Repository:** https://github.com/Krietiva/krietiva  
**Latest Commit:** 76e912c
