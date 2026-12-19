# Push to New GitHub Repository (Krietiva)

## Problem
Git is using cached credentials from your old account (vitupoa) and getting "Permission denied" when trying to push to the new repository.

## Solution Options

### Option 1: Use Personal Access Token (Recommended)

1. **Create a Personal Access Token on GitHub:**
   - Go to https://github.com/settings/tokens
   - Click "Generate new token" → "Generate new token (classic)"
   - Give it a name: "Krietiva Project"
   - Select scopes: Check "repo" (full control of private repositories)
   - Click "Generate token"
   - **Copy the token immediately** (you won't see it again!)

2. **Push with token in URL:**
   ```bash
   cd c:\Users\ADMIN\Krietiva
   git push https://YOUR_TOKEN@github.com/Krietiva/krietiva.git main
   ```

3. **Set the remote URL with token (for future pushes):**
   ```bash
   git remote set-url krietiva https://YOUR_TOKEN@github.com/Krietiva/krietiva.git
   ```

### Option 2: Clear Git Credentials and Re-authenticate

1. **Clear cached credentials:**
   ```powershell
   # Remove Git credential helper cache
   git config --global --unset credential.helper
   cmdkey /delete:git:https://github.com
   ```

2. **Try pushing again:**
   ```bash
   git push -u krietiva main
   ```
   
   Git will prompt for username and password. Use:
   - Username: `Krietiva` (your new GitHub username)
   - Password: Your Personal Access Token (not your GitHub password!)

### Option 3: Use SSH Instead of HTTPS

1. **Generate SSH key (if you don't have one):**
   ```powershell
   ssh-keygen -t ed25519 -C "krietagroupltd@gmail.com"
   ```
   
   Press Enter to accept default location, optionally set a passphrase.

2. **Copy SSH public key:**
   ```powershell
   Get-Content ~/.ssh/id_ed25519.pub | Set-Clipboard
   ```

3. **Add SSH key to GitHub:**
   - Go to https://github.com/settings/keys
   - Click "New SSH key"
   - Title: "Krietiva Development"
   - Paste the key
   - Click "Add SSH key"

4. **Change remote to use SSH:**
   ```bash
   git remote set-url krietiva git@github.com:Krietiva/krietiva.git
   ```

5. **Push:**
   ```bash
   git push -u krietiva main
   ```

## Quick Command Reference

### Current remotes
```bash
git remote -v
```

### Add new remote
```bash
git remote add krietiva https://github.com/Krietiva/krietiva.git
```

### Remove remote (if needed)
```bash
git remote remove krietiva
```

### Push to specific remote
```bash
git push krietiva main
```

### Set upstream for future pushes
```bash
git push -u krietiva main
```

## Recommended: Use Option 1 (Personal Access Token)

It's the fastest and most secure method for HTTPS access.

**Steps:**
1. Create token at: https://github.com/settings/tokens
2. Copy the token
3. Run: `git push https://YOUR_TOKEN@github.com/Krietiva/krietiva.git main`
4. Run: `git remote set-url krietiva https://YOUR_TOKEN@github.com/Krietiva/krietiva.git`

Then all future pushes will work with just: `git push krietiva main`
