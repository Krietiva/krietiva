import { Router, Response } from 'express';
import { prisma } from '../../config/database.js';
import { WalletController } from './wallet.controller.js';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import { validateWalletOwnership } from '../../middleware/ownership.js';
import { paymentRateLimiter, withdrawalRateLimiter } from '../../middleware/ipRateLimiter.js';
import { sanitizePaymentInput } from '../../middleware/sanitization.js';
import { idempotencyMiddleware } from '../../middleware/idempotency.js';

const router = Router();

// SECURITY: All wallet routes require Authentication and Ownership Validation
router.use(authMiddleware);
router.use(validateWalletOwnership);

router.get('/balance', WalletController.getBalance);

// ─── DUAL WALLETS (Creator Earnings Wallet vs Brand Ad Wallet) ────────
router.get('/dual', async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    const [user, wallet] = await Promise.all([
      prisma.user.findUnique({ where: { id: userId }, select: { account_type: true, is_admin: true } }),
      prisma.wallets.findUnique({ where: { user_id: userId } }),
    ]);
    const accountType = user?.account_type ?? 'CREATOR';
    const isBrandMode = accountType === 'BUSINESS';
    res.status(200).json({
      accountType,
      isAdmin: Boolean(user?.is_admin),
      creatorKrBalance: Number(wallet?.kr_balance ?? 0),
      brandAdKrBalance: Number(wallet?.brand_ad_kr_balance ?? 0),
      canWithdraw: !isBrandMode,
      minWithdrawKr: 500,
    });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

// One-way transfer: Creator Earnings Wallet -> Brand Ad Wallet (NEVER reversible)
router.post('/reinvest', async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.userId!;
    const amountKr = Number(req.body.amountKr);
    if (!Number.isFinite(amountKr) || amountKr <= 0) {
      res.status(400).json({ error: 'Amount must be a positive number in Kr.' });
      return;
    }

    const updated = await prisma.$transaction(async (tx) => {
      const wallet = await tx.wallets.findUnique({ where: { user_id: userId } });
      if (!wallet || Number(wallet.kr_balance) < amountKr) {
        throw Object.assign(new Error('Insufficient Creator Earnings Wallet balance.'), { status: 400 });
      }
      return tx.wallets.update({
        where: { user_id: userId },
        data: {
          kr_balance: { decrement: amountKr },
          brand_ad_kr_balance: { increment: amountKr },
          updated_at: new Date(),
        },
      });
    });

    res.status(200).json({
      success: true,
      creatorKrBalance: Number(updated.kr_balance),
      brandAdKrBalance: Number(updated.brand_ad_kr_balance),
      message: `Transferred ${amountKr} Kr to Brand Ad Wallet (ad spend only, non-withdrawable).`,
    });
  } catch (e: any) {
    res.status(e.status || 400).json({ error: e.message });
  }
});

// SECURITY: Tip endpoint with rate limiting, input sanitization, HMAC verification, and idempotency
router.post('/tip', 
  paymentRateLimiter,
  sanitizePaymentInput,
  idempotencyMiddleware({ ttlSeconds: 86400, autoGenerate: true }),
  WalletController.sendTip
);

router.get('/transactions', WalletController.getTransactions);
router.get('/exchange-rate', WalletController.getExchangeRate);
router.get('/search-users', WalletController.searchUsers);

// SECURITY: Payment endpoints with idempotency, strict rate limiting and input sanitization
router.post('/topup/initiate', 
  paymentRateLimiter,
  sanitizePaymentInput,
  idempotencyMiddleware({ ttlSeconds: 3600, autoGenerate: true }),
  WalletController.initiateTopup
);

router.post('/topup/confirm', 
  idempotencyMiddleware({ ttlSeconds: 3600, autoGenerate: true }),
  WalletController.confirmTopup
);

router.post('/verify-account', WalletController.verifyAccount);
router.get('/banks', WalletController.getBanks);
router.get('/countries', WalletController.getCountries);

export default router;
