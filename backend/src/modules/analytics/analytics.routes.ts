import { Router, Response } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import { AnalyticsService } from './analytics.service.js';


// Helper to safely extract string from query parameter
function getQueryParam(param: string | string[] | undefined): string | undefined {
  if (Array.isArray(param)) return param[0];
  return param;
}
const router = Router();

// GET /api/v1/analytics — Creator analytics dashboard data
router.get('/', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const period = typeof req.query.period === 'string' ? req.query.period : undefined;
    const daysParam = req.query.days ? parseInt(req.query.days as string) : undefined;
    const days = daysParam ?? (
      period === 'daily' ? 1 :
      period === 'weekly' ? 7 :
      period === 'monthly' ? 30 :
      period === '90d' ? 90 :
      period === 'yearly' ? 365 :
      period === 'all' ? 3650 :
      30
    );
    const analytics = await AnalyticsService.getCreatorAnalytics(req.userId!, { days });
    res.status(200).json({ ...analytics, selectedPeriod: period ?? `${days}d` });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

export default router;
