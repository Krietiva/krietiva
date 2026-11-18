import cron from 'node-cron';
import { prisma } from '../config/database.js';
import { deleteExpiredMedia } from '../config/r2.js';

/**
 * Cron job to delete expired stories from Cloudflare R2 and database.
 * Runs every hour.
 */
export function startStoryCleanupWorker() {
  cron.schedule('0 * * * *', async () => {
    try {
      const now = new Date();

      // 1. Delete expired media from Cloudflare R2 first
      const r2Result = await deleteExpiredMedia();

      // 2. Delete expired records from database
      const dbResult = await prisma.story.deleteMany({
        where: {
          expires_at: { lt: now },
        },
      });

      console.log(`[CRON] Story Cleanup finished: ${dbResult.count} db records, ${r2Result.deleted || 0} R2 objects removed.`);
    } catch (error: any) {
      console.error('[CRON] Story Cleanup failed:', error.message);
    }
  });
}
