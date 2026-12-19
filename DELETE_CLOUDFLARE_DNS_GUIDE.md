# How to Delete DNS Record in Cloudflare

## Step-by-Step Visual Guide

### Step 1: Log into Cloudflare Dashboard
```
1. Go to: https://dash.cloudflare.com/
2. Log in with your credentials
3. You'll see your domains list
```

### Step 2: Select Your Domain
```
1. Click on: stokika.com
2. This opens the domain management dashboard
```

### Step 3: Navigate to DNS Settings
```
1. On the left sidebar, click: DNS
2. Or look for the top menu tabs and click: DNS
3. You should now see: DNS > Records
```

### Step 4: Find the Problem Record
Look for a record that matches:
```
Type: A, AAAA, or CNAME
Name: media  (or media.stokika.com)
Content/Target: 104.21.92.67 OR 172.67.187.161 OR any IP/hostname
Proxy Status: Orange cloud (Proxied) OR Grey cloud (DNS only)
```

**Visual Example:**
```
┌─────┬──────┬───────────────────┬────────────────┬───────┐
│Type │ Name │ Content           │ Proxy Status   │ TTL   │
├─────┼──────┼───────────────────┼────────────────┼───────┤
│  A  │media │ 104.21.92.67      │ 🟠 Proxied     │ Auto  │  ← DELETE THIS
└─────┴──────┴───────────────────┴────────────────┴───────┘
```

### Step 5: Delete the Record
```
1. Hover over the record row
2. Click the "Delete" button (usually a trash icon on the right)
3. A confirmation dialog appears
4. Click "Delete" again to confirm
```

**Important:** Make sure you're deleting the right record!
- ✅ Delete: `media` subdomain pointing to old IPs
- ❌ Don't delete: `www.media` or any other records

### Step 6: Verify Deletion
After deleting, the record should disappear from the list.

You can verify with PowerShell:
```powershell
nslookup media.stokika.com
```

**Expected result after deletion:**
```
Server:  UnKnown
Address:  192.168.0.1

*** UnKnown can't find media.stokika.com: Non-existent domain
```

---

## Screenshot Locations (What to Look For)

### Cloudflare Dashboard Layout:
```
┌──────────────────────────────────────────────────────┐
│  Cloudflare Logo    [Search]         [Profile Menu]  │
├──────────────────────────────────────────────────────┤
│                                                       │
│  Select a Domain:                                    │
│  ┌────────────────┐                                 │
│  │  stokika.com   │  ← Click here                   │
│  └────────────────┘                                 │
│                                                       │
└──────────────────────────────────────────────────────┘
```

### Domain Dashboard:
```
┌──────────────────────────────────────────────────────┐
│  stokika.com                                         │
├────────────┬─────────────────────────────────────────┤
│            │                                          │
│ Analytics  │  Domain Overview                        │
│ DNS        │  ← Click here                           │
│ SSL/TLS    │                                          │
│ Firewall   │                                          │
│ Speed      │                                          │
│ Caching    │                                          │
│ Workers    │                                          │
│ R2         │                                          │
│            │                                          │
└────────────┴─────────────────────────────────────────┘
```

### DNS Records Page:
```
┌──────────────────────────────────────────────────────┐
│  DNS > Records                        [Add Record]   │
├──────────────────────────────────────────────────────┤
│                                                       │
│  Search records...  [Filter: All]                   │
│                                                       │
│  Type  Name     Content          Proxy    TTL  Edit  │
│  ─────────────────────────────────────────────────── │
│   A    @        104.21.92.67     🟠       Auto   🗑  │
│   A    www      104.21.92.67     🟠       Auto   🗑  │
│   A    media    104.21.92.67     🟠       Auto   🗑 ← │
│   CNAME api     railway.app      🟠       Auto   🗑  │
│                                                       │
└──────────────────────────────────────────────────────┘
                                               Click ↑ here
```

---

## Common Issues

### Issue 1: Can't Find the Record
**Solution:** Use the search box at the top of DNS records page
```
Search for: media
```

### Issue 2: Multiple Records with "media"
You might see:
- `media` (root subdomain) ← Delete this one
- `www.media` (already in use by R2) ← Keep this one
- `api.media` (if exists) ← Check what it's for

### Issue 3: Record is "Locked" or Protected
Some records might have a lock icon. If you can't delete:
1. Check if it's managed by a Cloudflare service (like R2)
2. Contact Cloudflare support
3. Or use a different subdomain

---

## After Deletion: Add R2 Custom Domain

Once the DNS record is deleted, immediately add the R2 custom domain:

### Method 1: Cloudflare Dashboard
```
1. Navigate to: R2 (in left sidebar)
2. Click your bucket: krietiva-media
3. Click: Settings tab
4. Scroll to: Custom Domains
5. Click: Connect Domain
6. Enter: media.stokika.com
7. Click: Connect
```

### Method 2: Wrangler CLI (Alternative)
```bash
wrangler r2 bucket domain add krietiva-media --domain media.stokika.com
```

---

## Verification After Adding R2 Domain

### Check DNS Propagation:
```powershell
nslookup media.stokika.com
```

**Expected result (may take a few minutes):**
```
Name:    media.stokika.com
Addresses:  2606:4700:3033::xxxx:xxxx  (Cloudflare IPv6)
           2606:4700:3034::xxxx:xxxx  (Cloudflare IPv6)
           104.21.x.x                 (Cloudflare IPv4)
           172.67.x.x                 (Cloudflare IPv4)
```

The IPs will be similar, but now they'll route to R2 instead of the old service.

### Test Access:
```bash
# Test if domain is accessible
curl -I https://media.stokika.com/

# Should return Cloudflare headers, potentially 404 (which is fine if no file exists)
```

---

## Rollback Plan (If Something Goes Wrong)

If you need to restore the old DNS record:

1. Go back to DNS > Records
2. Click "Add Record"
3. Fill in:
   ```
   Type: A
   Name: media
   IPv4 address: 104.21.92.67
   Proxy status: Proxied (orange cloud)
   TTL: Auto
   ```
4. Click Save

---

## Important Notes

⚠️ **DNS Propagation Time:**
- Changes can take 5-10 minutes to propagate globally
- Some ISPs cache DNS for up to 24 hours
- You can clear your local DNS cache with: `ipconfig /flushdns`

⚠️ **Downtime Warning:**
- If `media.stokika.com` is currently serving content, there will be a brief moment when the old record is deleted and the new R2 domain hasn't propagated yet
- Recommend doing this during low-traffic hours

⚠️ **Backup:**
- Before deleting, take a screenshot or note down the record details
- This way you can restore if needed

---

## Quick Reference Checklist

- [ ] Log into Cloudflare Dashboard
- [ ] Navigate to stokika.com domain
- [ ] Go to DNS > Records
- [ ] Find the "media" A/AAAA/CNAME record
- [ ] Screenshot the record (for backup)
- [ ] Click Delete (trash icon)
- [ ] Confirm deletion
- [ ] Verify with `nslookup media.stokika.com`
- [ ] Add R2 custom domain immediately
- [ ] Wait 5-10 minutes for propagation
- [ ] Test with `curl -I https://media.stokika.com/`

---

## Need Help?

If you're stuck or unsure, you can:
1. Send me a screenshot of your DNS records page
2. Tell me what you see when you search for "media"
3. I'll guide you through exactly which record to delete

---

**Safety First:** Only delete records you're 100% sure about. When in doubt, ask first!
