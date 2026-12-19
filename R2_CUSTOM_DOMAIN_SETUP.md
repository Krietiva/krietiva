# R2 Custom Domain Setup - Complete Guide

## Current Status ✅

### What's Working
- ✅ **Custom Domain**: `www.media.stokika.com`
- ✅ **Status**: Active in R2
- ✅ **Access**: Enabled
- ✅ **TLS**: Minimum 1.0 (consider upgrading to 1.2+)
- ✅ **Backend Configuration**: Already using `https://www.media.stokika.com`

### What's NOT Working
- ❌ **Root Domain**: `media.stokika.com` 
- **Error**: "DNS record for this domain already exists on zone"

---

## Why `media.stokika.com` Fails

The error means there's already a DNS record for `media.stokika.com` in your Cloudflare DNS settings. This could be:

1. **A record** pointing to another IP
2. **CNAME record** pointing to another service (like Hostpinnacle)
3. **AAAA record** (IPv6)
4. **Proxied record** that conflicts with R2's requirements

### R2 Custom Domain Requirements
When you add a custom domain to R2, Cloudflare needs to:
- Create a special CNAME record pointing to R2's infrastructure
- Remove any existing conflicting DNS records for that domain

Since you mentioned earlier that `media.stokika.com` was pointing to Hostpinnacle DNS, that record needs to be **deleted first**.

---

## Solution: Two Options

### **Option A: Use `www.media.stokika.com` (RECOMMENDED - Already Working!)**

**Pros:**
✅ Already configured and active  
✅ No DNS conflicts  
✅ Backend already uses this URL  
✅ No changes needed  

**What to Update:**
1. **Mobile App** - Update any hardcoded URLs
2. **Documentation** - Reference `www.media.stokika.com`
3. **(Optional)** Set up redirect from `media.stokika.com` → `www.media.stokika.com`

---

### **Option B: Fix `media.stokika.com` (Requires DNS Cleanup)**

**Steps:**

#### 1. Delete Existing DNS Record
```
1. Go to Cloudflare Dashboard
2. Select your domain: stokika.com
3. Go to DNS → Records
4. Find the record for "media"
5. Click Delete (or the trash icon)
6. Confirm deletion
```

**Warning:** Make sure this subdomain isn't being used by another active service!

#### 2. Add Custom Domain to R2
```
1. Go to R2 Dashboard
2. Click your bucket: krietiva-media
3. Settings → Custom Domains
4. Click "Connect Domain"
5. Enter: media.stokika.com
6. Click Connect
```

Cloudflare will automatically create the correct DNS record.

#### 3. Update Backend Configuration

**File: `backend/.env`**
```bash
# Change from:
R2_PUBLIC_BASE_URL=https://www.media.stokika.com

# To:
R2_PUBLIC_BASE_URL=https://media.stokika.com
```

#### 4. Redeploy Backend
```bash
# Push to Railway or your deployment platform
git add backend/.env
git commit -m "Update R2 public URL to media.stokika.com"
git push
```

#### 5. Update Railway Environment Variables
```
1. Go to Railway Dashboard
2. Select your backend service
3. Go to Variables tab
4. Update: R2_PUBLIC_BASE_URL = https://media.stokika.com
5. Redeploy
```

---

## DNS Record Check

### How to Check What DNS Records Exist

**Command Line (PowerShell):**
```powershell
# Check A records
nslookup media.stokika.com

# Check CNAME records
nslookup -type=CNAME media.stokika.com

# Check all records
nslookup -type=ANY media.stokika.com
```

**Or Use Cloudflare Dashboard:**
```
1. Cloudflare Dashboard → stokika.com
2. DNS → Records
3. Search for "media"
4. See what records exist
```

---

## Recommendation: Stick with `www.media.stokika.com` ✅

Since `www.media.stokika.com` is already working and your backend is configured correctly, **I recommend keeping it as is** unless you have a strong preference for the root subdomain.

### Benefits of `www.media.stokika.com`:
1. **Already working** - No changes needed
2. **No DNS conflicts** - Cleanly set up
3. **SEO neutral** - Search engines treat www/non-www equally
4. **Professional** - Major services use www (e.g., www.assets.example.com)

### If You Prefer `media.stokika.com`:
You'll need to:
1. Delete the existing DNS record
2. Reconfigure R2 custom domain
3. Update backend .env and Railway variables
4. Redeploy
5. Test all uploads/downloads

---

## Security: Upgrade TLS to 1.2+

Your current setting is "Minimum TLS 1.0" which is **deprecated** and insecure.

**To Upgrade:**
```
1. R2 Dashboard → krietiva-media bucket
2. Settings → Custom Domains
3. Click on www.media.stokika.com
4. Change Minimum TLS Version: 1.2 (or 1.3)
5. Save
```

**Why?**
- TLS 1.0 and 1.1 are **deprecated** since 2020
- Modern browsers show warnings
- Security vulnerabilities exist in old TLS versions
- TLS 1.2+ is the industry standard

---

## Testing Your Current Setup

### Test Upload Flow
```bash
# Test from your backend
curl https://krietiva-production.up.railway.app/api/health/r2

# Expected response:
{
  "status": "healthy",
  "r2": {
    "accessible": true,
    "bucketName": "krietiva-media",
    "corsConfigured": true,
    "publicBaseUrl": "https://www.media.stokika.com",
    "timestamp": "2026-12-02T..."
  }
}
```

### Test Direct Access
```bash
# Test accessing a file (if you have one uploaded)
curl -I https://www.media.stokika.com/test.txt

# Should return:
# HTTP/2 200 OK
# Or HTTP/2 404 if file doesn't exist (which is fine)
```

---

## Summary of Current Configuration

| Setting | Value |
|---------|-------|
| **R2 Bucket** | krietiva-media |
| **Custom Domain** | www.media.stokika.com ✅ |
| **Domain Status** | Active |
| **Backend .env** | R2_PUBLIC_BASE_URL=https://www.media.stokika.com ✅ |
| **Railway Variable** | (Should match .env) |
| **CORS** | Configured ✅ |
| **TLS Version** | 1.0 (⚠️ should upgrade to 1.2+) |

---

## Action Items

### Immediate (High Priority)
1. ✅ **Keep using `www.media.stokika.com`** (already working)
2. ⚠️ **Upgrade TLS to 1.2+** (security fix)
3. 📱 **Update mobile app** (if any hardcoded URLs need changing)

### Optional (If You Want Root Domain)
4. 🔧 **Delete DNS record** for `media.stokika.com` in Cloudflare
5. 🔄 **Reconfigure R2** to use `media.stokika.com`
6. 🚀 **Update & redeploy** backend configuration

### Low Priority
7. 📝 **Set up redirect** (Optional): `media.stokika.com` → `www.media.stokika.com`

---

**Last Updated**: December 2, 2026  
**Status**: ✅ **Working** - `www.media.stokika.com` is active and configured correctly  
**Recommendation**: Keep current setup and upgrade TLS version
