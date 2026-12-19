# Fix media.stokika.com DNS Issue

## Current Problem

`media.stokika.com` has existing DNS records pointing to:
- **IPv4**: 104.21.92.67, 172.67.187.161
- **IPv6**: 2606:4700:3033::ac43:bba1, 2606:4700:3034::6815:5c43

These are Cloudflare proxy IPs, but they're pointing to the **wrong service** (probably old Hostpinnacle setup), which is why R2 can't add its custom domain.

---

## Quick Fix: Delete the Old DNS Record

### Step 1: Go to Cloudflare DNS Settings
```
1. Open Cloudflare Dashboard
2. Click on your domain: stokika.com
3. Navigate to: DNS → Records
```

### Step 2: Find and Delete the Record
Look for a record that looks like:
```
Type: A or CNAME
Name: media
Target/Content: (some IP or hostname)
Proxy status: Proxied (orange cloud) or DNS only (grey cloud)
```

**Delete this record** by clicking the trash/delete icon.

### Step 3: Try Adding R2 Custom Domain Again
```
1. Go to R2 Dashboard
2. Open bucket: krietiva-media
3. Settings → Custom Domains → Connect Domain
4. Enter: media.stokika.com
5. Click Connect
```

This time it should work because the conflicting DNS record is gone.

---

## Alternative: Keep Using `www.media.stokika.com`

**Your current setup with `www.media.stokika.com` is already working perfectly!**

You don't actually need to fix `media.stokika.com` unless you specifically want the URL without "www".

### Current Working Configuration:
- ✅ Domain: `www.media.stokika.com`
- ✅ Backend: Already configured correctly
- ✅ R2: Active and accessible
- ✅ CORS: Configured
- ✅ TLS: Enabled

---

## Decision Matrix

| Option | Pros | Cons | Effort |
|--------|------|------|--------|
| **Keep `www.media.stokika.com`** | Already working, no changes needed | URL has "www" prefix | None |
| **Switch to `media.stokika.com`** | Shorter URL, no "www" prefix | Requires DNS cleanup, backend update, redeployment | Medium |

---

## My Recommendation

**Keep using `www.media.stokika.com`** because:

1. It's already working
2. No downtime or configuration changes needed
3. Backend is correctly configured
4. Mobile app won't need updates
5. The "www" prefix doesn't matter for media URLs

**Only switch to `media.stokika.com` if:**
- You have a strong branding preference
- You want shorter URLs
- You're willing to update and test everything

---

## If You Still Want to Switch

### Complete Steps:

1. **Delete DNS Record in Cloudflare**
   - Go to DNS settings
   - Find and delete the "media" A/CNAME record

2. **Add R2 Custom Domain**
   - R2 → krietiva-media → Custom Domains
   - Add: media.stokika.com

3. **Update Backend .env**
   ```bash
   R2_PUBLIC_BASE_URL=https://media.stokika.com
   ```

4. **Update Railway Variables**
   - R2_PUBLIC_BASE_URL = https://media.stokika.com

5. **Commit and Deploy**
   ```bash
   git add backend/.env
   git commit -m "Switch to media.stokika.com without www"
   git push
   ```

6. **Test Everything**
   - Test health endpoint: `/api/health/r2`
   - Test upload endpoint: `/api/upload/presigned-url`
   - Upload a test file from mobile app
   - Verify media loads correctly

---

## What I'll Do for You

If you want me to help you switch to `media.stokika.com`, just say:
- "Delete the DNS record and switch to media.stokika.com"

Or if you're happy with the current setup:
- "Keep www.media.stokika.com as is"

Let me know which you prefer! 🚀
