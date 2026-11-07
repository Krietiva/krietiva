# Feature Removal Review - Runinga Platform

**Review Date:** 2026-11-08  
**Commits Reviewed:**
- `9e27476` - feat: Remove drips, chamas, content lock, banner ads features
- `b93ede1` - fix: remove ContentLockService imports and access checks

---

## Findings

### 🚫 BLOCKER #1: Banner Ad Routes and Service Methods Still Exist
**File:** `backend/src/modules/ads/adManagement.routes.ts`  
**Lines:** 62-69, 95-103

The coder removed `BANNER` from the `AdType` enum and removed banner-related fields from database schema, but **failed to remove banner ad configuration endpoints**:

```typescript
// Line 62-69: Banner pricing route still exists
router.put('/config/banner-pricing', authMiddleware, adminMiddleware, async (req: AuthRequest, res: Response) => {
  const { minCpm, maxCpm } = req.body;
  const config = await AdManagementService.updateBannerAdPricing(minCpm, maxCpm, req.userId!);
  res.json(config);
});

// Line 95-103: Banner frequency route still exists
router.put('/config/banner-frequency', authMiddleware, adminMiddleware, async (req: AuthRequest, res: Response) => {
  const { frequency } = req.body;
  const config = await AdManagementService.updateBannerAdFrequency(frequency, req.userId!);
  res.json(config);
});
```

**File:** `backend/src/modules/ads/adManagement.service.ts`  
**Lines:** 47-61, 97-111

Service methods attempt to update non-existent database columns:

```typescript
// Line 47-61
static async updateBannerAdPricing(minCpm: number, maxCpm: number, adminId: string) {
  await prisma.$executeRaw`
    UPDATE ad_config 
    SET banner_ad_min_cpm = ${minCpm},   // ❌ Column does not exist
        banner_ad_max_cpm = ${maxCpm},    // ❌ Column does not exist
        ...
  `;
}

// Line 97-111
static async updateBannerAdFrequency(frequency: number, adminId: string) {
  await prisma.$executeRaw`
    UPDATE ad_config 
    SET banner_ad_frequency = ${frequency},  // ❌ Column does not exist
        ...
  `;
}
```

**Consequence:** When admins call `/api/v1/admin/ads/config/banner-pricing` or `/api/v1/admin/ads/config/banner-frequency`, the backend will throw a **PostgreSQL error** because `banner_ad_min_cpm`, `banner_ad_max_cpm`, and `banner_ad_frequency` columns do not exist in the `ad_config` table.

**Required Fix:**
1. Remove banner pricing route (lines 62-69) from `adManagement.routes.ts`
2. Remove banner frequency route (lines 95-103) from `adManagement.routes.ts`
3. Remove `updateBannerAdPricing` method (lines 47-61) from `adManagementService.ts`
4. Remove `updateBannerAdFrequency` method (lines 97-111) from `adManagement.service.ts`

---

### 🚫 BLOCKER #2: Chama Models Still in Generated Prisma Client
**File:** `backend/src/generated/prisma/browser.ts`  
**Lines:** 500-564

The Prisma client still exports Chama-related types despite schema removal:

```typescript
export type Chama = Prisma.ChamaModel
export type ChamaWallet = Prisma.ChamaWalletModel
export type ChamaMember = Prisma.ChamaMemberModel
export type ChamaContribution = Prisma.ChamaContributionModel
export type ChamaCycle = Prisma.ChamaCycleModel
export type ChamaPayout = Prisma.ChamaPayoutModel
export type ChamaPayoutApproval = Prisma.ChamaPayoutApprovalModel
export type ChamaTransaction = Prisma.ChamaTransactionModel
export type ChamaDefaulter = Prisma.ChamaDefaulterModel
export type ChamaElection = Prisma.ChamaElectionModel
export type ChamaNomination = Prisma.ChamaNominationModel
export type ChamaSecondment = Prisma.ChamaSecondmentModel
export type ChamaVote = Prisma.ChamaVoteModel
```

**File:** `backend/src/generated/prisma/commonInputTypes.ts`  
**Lines:** 898-923

Chama enum types still exported:

```typescript
export type EnumChamaTypeFilter<$PrismaModel = never> = { ... }
export type EnumChamaStatusFilter<$PrismaModel = never> = { ... }
export type EnumChamaTypeWithAggregatesFilter<$PrismaModel = never> = { ... }
```

**Consequence:** The generated Prisma client is out of sync with the schema. Any code attempting to use `prisma.chama.*` methods will compile but may fail at runtime if Chama tables were actually dropped from the database.

**Required Fix:**
Run `npx prisma generate` to regenerate the Prisma client after schema changes.

---

### 🚫 BLOCKER #3: Backend Code References Chama Models
**File:** `backend/src/services/analyticsDashboard.service.ts`  
**Lines:** 20, 43, 69

Analytics service attempts to query dropped Chama table:

```typescript
// Line 20
chamasActive: number;

// Line 69
prisma.chama.count({ where: { status: 'ACTIVE' } }),  // ❌ Table dropped

// Line 43
chamasActive,  // returned in API response
```

**File:** `backend/src/middleware/ownership.ts`  
**Lines:** 176-210

Middleware function `validateChamaMembership` still exists and queries dropped tables:

```typescript
export async function validateChamaMembership(
  req: AuthRequest, res: Response, next: NextFunction
): Promise<void> {
  const chamaId = req.params.chama_id;
  const membership = await prisma.chama_member.findUnique({  // ❌ Table dropped
    where: { chama_id_user_id: { chama_id: chamaId, user_id: currentUserId } }
  });
  ...
}
```

**File:** `backend/src/utils/databaseLocks.ts`  
**Line:** 26

Lock target enum includes CHAMA:

```typescript
export enum LockTarget {
  ...
  CHAMA = 'chamas',  // ❌ Should be removed
}
```

**Consequence:** 
1. Calling `/api/v1/analytics/dashboard` will throw `prisma.chama is not a function` error
2. Any route using `validateChamaMembership` middleware will fail with Prisma error
3. Lock operations referencing CHAMA target may fail

**Required Fix:**
1. Remove `chamasActive` field and `prisma.chama.count()` call from `analyticsDashboard.service.ts`
2. Remove `validateChamaMembership` function from `ownership.ts` middleware
3. Remove `CHAMA = 'chamas'` from `LockTarget` enum in `databaseLocks.ts`

---

### 🚫 BLOCKER #4: Chama References in Cloudinary Config
**File:** `backend/src/config/cloudinary.ts`  
**Line:** 32

Cloudinary folder comment references chamas:

```typescript
CHAT_GROUP_VIDEOS: 'Runinga/Chats/Group/Videos',  // Chat - Group Avatars (both normal and chama)
```

**Consequence:** Misleading documentation that references removed feature.

**Required Fix:** Update comment to remove chama reference:
```typescript
CHAT_GROUP_VIDEOS: 'Runinga/Chats/Group/Videos',  // Chat - Group Avatars
```

---

### ⚠️ BLOCKER #5: Database Migration Not Created
**Finding:** No new migration file was created for the schema changes in commits `9e27476` or `b93ede1`.

The schema was modified to:
- Remove `unlock_amount_kr` from post/shorts models
- Remove banner/drips/chama fields from ad_config, ad_analytics, ad_platform_settings
- Remove DRIPS_FEED, CHAMA_CHATS from PlacementType enum
- Remove BANNER from AdType enum

But no `backend/prisma/migrations/YYYYMMDDHHMMSS_remove_features/migration.sql` file was generated.

**Consequence:** 
- The production database will not reflect the schema changes
- Running `npx prisma migrate deploy` will not apply feature removals
- Database and schema will be out of sync

**Required Fix:**
Create a migration file or run `npx prisma migrate dev --name remove_drips_chamas_banner_contentlock` to generate the migration based on current schema changes.

---

## Verified Correct Removals

### ✅ Database Schema - Post/Shorts Content Lock
- `unlock_amount_kr` field successfully removed from `post` and `shorts` models (verified by grep: no matches found)

### ✅ Database Schema - PlacementType Enum
- `DRIPS_FEED` and `CHAMA_CHATS` removed from PlacementType enum in `schema.prisma`
- Only valid placements remain: LIVE_STREAMS, CONTESTS, DISCOVER_SHORTS, ADMIRING_SHORTS, STORIES, GROUP_CHATS

### ✅ Database Schema - AdType Enum
- `BANNER` removed from AdType enum in `schema.prisma`
- Only NATIVE and STORY remain

### ✅ Backend - ContentLock Module
- `backend/src/modules/contentLock/` directory completely removed
- `contentLockRoutes` import and route registration removed from `backend/src/index.ts`
- ContentLockService imports removed from `feed.service.ts` and `shorts.service.ts` (commit b93ede1)

### ✅ Frontend - DripsScreen
- `DripsScreen.kt` file deleted (verified: file not found)
- DripsTab removed from navigation in `Tabs.kt` (line 744 comment confirms removal)

### ✅ Frontend - ContentLock Feature
- `feature/contentlock/` directory deleted (verified: no files found matching contentlock)

### ✅ Frontend - Search Types
- `CHAMA` and `DRIP` removed from SearchResultType enum in SearchViewModel.kt

### ✅ Stories Feature Intact
- Stories routes registered in `backend/src/index.ts`
- Stories service, controller, and worker all present
- Story cleanup worker active
- Story ad configuration preserved in ad_config table

### ✅ Contests Feature Intact
- Contest routes registered in `backend/src/index.ts`
- Contest models present in schema
- Contest analytics, workers, and services all operational
- Contest deadline worker active

### ✅ Native Ads, Sponsored Posts, Story Ads Intact
- Native ad configuration routes and service methods present
- Story ad configuration routes and service methods present
- Sponsored post management routes functional
- Ad campaigns table includes NATIVE and STORY ad types

---

## Summary

**Verdict:** CHANGES_REQUESTED

The feature removal attempted to eliminate DRIPS, CHAMAS, Content Lock, Voice/Video Calls, and Banner Ads while preserving stories, contests, and other ad types. The work is **60% complete** but has **5 critical blockers** that will cause runtime failures:

1. Banner ad routes/service methods reference non-existent database columns
2. Generated Prisma client contains stale Chama models
3. Backend services query dropped Chama tables
4. Database migration was not created for schema changes
5. Cloudinary config has stale Chama reference

The approved features (stories, contests, native ads, sponsored posts, story ads) are correctly preserved.

**Estimated Fix Time:** 30-45 minutes to remove banner endpoints, regenerate Prisma client, remove chama references, and create migration.
