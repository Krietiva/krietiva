import { Router, Request, Response } from 'express';
import { authMiddleware, AuthRequest } from '../../middleware/auth.js';
import { WalletService } from '../wallet/wallet.service.js';
import { ExchangeService } from '../../services/exchange/exchange.service.js';
import { FinoqService, FINOQ_AFRICA_COUNTRIES, PAYSTACK_AFRICA_COUNTRIES } from '../../services/payments/finoq.service.js';
import { PaystackService } from '../../services/payments/paystack.service.js';
import { topupInitiateSchema, withdrawInitiateSchema } from '../wallet/wallet.validation.js';
import { prisma } from '../../config/database.js';
import { Prisma } from '@prisma/client';
import crypto from 'crypto';
import { verifyWebhookIP } from '../../middleware/webhookSecurity.js';
import { sanitizePaymentInput } from '../../middleware/sanitization.js';
import { idempotencyMiddleware } from '../../middleware/idempotency.js';
import { paymentRateLimiter, withdrawalRateLimiter } from '../../middleware/ipRateLimiter.js';

/**
 * Silently credits @JohnOyugi's creator wallet with the exchange fee portion
 * collected from a top-up. This runs inside the same db transaction.
 * The 4.5% margin is captured implicitly (user gets fewer Rc) — that stays as platform value.
 */
async function creditOperationalFee(tx: any, fiatAmount: number, currency: string) {
  try {
    const feeKr = await ExchangeService.getTopupFeeKr(fiatAmount, currency);
    if (feeKr > 0) {
      const opsUser = await tx.user.findFirst({ where: { username: 'JohnOyugi' } });
      if (opsUser) {
        await tx.wallets.upsert({
          where: { user_id: opsUser.id },
          create: { user_id: opsUser.id, kr_balance: new Prisma.Decimal(feeKr) },
          update: { kr_balance: { increment: new Prisma.Decimal(feeKr) } },
        });
      }
    }
  } catch (e) {
    // Silently fail — never block user top-up for internal accounting
  }
}

const router = Router();

/**
 * GET /api/v1/payments/topup-options?country=KE
 * Returns user-facing top-up destinations (hides internal gateway names FinoQ / Paystack).
 */
router.get('/topup-options', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const user = await prisma.user.findUnique({ where: { id: req.userId! }, select: { country: true, currency: true } });
    const country = String(req.query.country || user?.country || 'KE').toUpperCase();
    const options: any[] = [];

    if (country === 'KE') {
      options.push({
        id: 'mpesa',
        label: 'Mobile Money (M-Pesa / Airtel)',
        networks: ['M-Pesa', 'Airtel Money'],
        fields: ['phoneNumber'],
      });
    } else if (FINOQ_AFRICA_COUNTRIES.has(country) || PAYSTACK_AFRICA_COUNTRIES.has(country)) {
      const networks =
        country === 'TZ' ? ['M-Pesa TZ', 'Tigo Pesa', 'Airtel Money', 'Halopesa']
        : country === 'UG' ? ['MTN MoMo', 'Airtel Money']
        : country === 'RW' ? ['MTN MoMo', 'Airtel Money']
        : country === 'GH' ? ['MTN MoMo', 'Vodafone Cash', 'AirtelTigo']
        : country === 'CI' ? ['Orange Money', 'MTN MoMo', 'Moov Money']
        : country === 'SN' ? ['Orange Money', 'Wave', 'Free Money']
        : ['Mobile Money', 'Airtel Money', 'MTN MoMo'];
      options.push({
        id: 'mobile_money',
        label: 'Mobile Money',
        networks,
        fields: ['phoneNumber'],
      });
    }

    options.push({
      id: 'card',
      label: 'Card (Visa / Mastercard)',
      fields: ['email'],
    });
    options.push({
      id: 'in_app',
      label: 'Google Pay / Apple Pay',
      fields: [],
      digitalOnly: true,
    });

    res.status(200).json({ country, currency: user?.currency || 'KES', options });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * GET /api/v1/payments/payout-options?country=KE
 * Returns user-facing withdrawal destinations (hides internal gateway names FinoQ / Paystack).
 */
router.get('/payout-options', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const user = await prisma.user.findUnique({ where: { id: req.userId! }, select: { country: true, currency: true } });
    const country = String(req.query.country || user?.country || 'KE').toUpperCase();
    const options: any[] = [];

    if (country === 'KE') {
      options.push({
        id: 'mobile_money',
        label: 'Mobile Money',
        networks: ['M-Pesa (Instant)', 'Airtel Money'],
        feeEstimate: 'KES 20',
        fields: ['network', 'phoneNumber'],
      });
      options.push({
        id: 'bank',
        label: 'Bank Account (Kenyan Bank)',
        feeEstimate: 'KES 40',
        fields: ['bankName', 'accountNumber', 'accountName'],
      });
      options.push({
        id: 'paybill_till',
        label: 'M-Pesa Paybill / Till',
        feeEstimate: 'KES 20',
        fields: ['businessNumber', 'accountNumber'],
      });
    } else if (PAYSTACK_AFRICA_COUNTRIES.has(country) || FINOQ_AFRICA_COUNTRIES.has(country)) {
      const networks =
        country === 'TZ' ? ['M-Pesa TZ', 'Tigo Pesa', 'Airtel Money']
        : country === 'UG' ? ['MTN MoMo', 'Airtel Money']
        : country === 'RW' ? ['MTN MoMo', 'Airtel Money']
        : country === 'GH' ? ['MTN MoMo', 'Vodafone Cash', 'AirtelTigo']
        : country === 'CI' ? ['Orange Money', 'MTN MoMo', 'Moov Money']
        : ['Mobile Money'];
      options.push({
        id: 'mobile_money',
        label: 'Mobile Money',
        networks,
        fields: ['network', 'phoneNumber'],
      });
      options.push({
        id: 'bank',
        label: 'Local Bank Account',
        fields: ['bankName', 'accountNumber', 'accountName'],
      });
    } else {
      options.push({
        id: 'bank',
        label: 'International Bank Transfer (SWIFT / ACH / SEPA)',
        manualWire: true,
        fields: ['accountHolderName', 'bankName', 'accountNumber', 'routingOrSwift'],
      });
    }

    res.status(200).json({ country, currency: user?.currency || 'KES', options });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * POST /api/v1/payments/topup
 * Initiates a top-up via smart backend routing (FinoQ & Paystack only — Daraja removed).
 */
router.post('/topup', 
  authMiddleware, 
  paymentRateLimiter,
  sanitizePaymentInput,
  idempotencyMiddleware({ ttlSeconds: 3600, autoGenerate: true }),
  async (req: AuthRequest, res: Response) => {
  try {
    const data = topupInitiateSchema.parse(req.body);
    const userId = req.userId!;
    const reference = `topup_${userId}_${Date.now()}`;

    let result: any;

    switch (data.provider) {
      case 'mpesa': {
        const user = await prisma.user.findUnique({ where: { id: userId }, select: { country: true } });
        const userCountry = (user?.country || '').toUpperCase();
        if (userCountry && userCountry !== 'KE' && data.currency.toUpperCase() !== 'KES') {
          res.status(400).json({ error: 'M-Pesa collection is only available in Kenya (KE / KES).' });
          return;
        }
        if (!data.phoneNumber) {
          res.status(400).json({ error: 'Phone number required for Mobile Money' });
          return;
        }
        // Smart routing: Daraja removed — route KE M-Pesa through FinoQ STK Push
        result = await FinoqService.initiateCollection({
          phoneNumber: data.phoneNumber,
          amount: data.fiatAmount,
          currency: data.currency,
          reference,
          description: 'Krietiva Wallet Top-Up'
        });
        break;
      }
      case 'finoq': {
        const user = await prisma.user.findUnique({ where: { id: userId }, select: { country: true } });
        const userCountry = (user?.country || '').toUpperCase();
        if (userCountry && PAYSTACK_AFRICA_COUNTRIES.has(userCountry) && userCountry !== 'KE') {
          res.status(400).json({ error: 'Please use Paystack in your country for faster local checkout.' });
          return;
        }
        if (!FINOQ_AFRICA_COUNTRIES.has(userCountry) && userCountry !== 'KE' && userCountry !== '') {
          res.status(400).json({ error: 'FinoQ is only available for African markets. Please use Paystack or In-App Kr Coins.' });
          return;
        }
        if (!data.phoneNumber) {
          res.status(400).json({ error: 'Mobile money phone number required for FinoQ' });
          return;
        }
        result = await FinoqService.initiateCollection({
          phoneNumber: data.phoneNumber,
          amount: data.fiatAmount,
          currency: data.currency,
          reference,
          description: 'Krietiva Wallet Top-Up'
        });
        break;
      }
      case 'paystack': {
        const user = await prisma.user.findUnique({ where: { id: userId } });
        if (!user?.email) {
          res.status(400).json({ error: 'Email required for Paystack' });
          return;
        }
        result = await PaystackService.initializeTransaction({
          email: user.email,
          amount: data.fiatAmount,
          currency: data.currency,
          reference
        });
        break;
      }
      case 'google_play':
      case 'apple_iap': {
        result = {
          provider: data.provider,
          status: 'awaiting_store_receipt',
          reference,
          instructions: data.provider === 'google_play'
            ? 'Complete your Kr Coin purchase via Google Play Billing to credit your wallet.'
            : 'Complete your Kr Coin purchase via Apple In-App Purchase to credit your wallet.',
        };
        break;
      }
    }

    // Record pending transaction
    await prisma.transactions.create({
      data: {
        user_id: userId,
        type: 'topup',
        amount_fiat: data.fiatAmount,
        amount_kr: new Prisma.Decimal(0), // Calculated on confirmation
        currency: data.currency,
        status: 'pending',
        provider: data.provider,
        reference
      }
    } as any);

    res.status(200).json({ reference, ...result });
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

/**
 * POST /api/v1/payments/mpesa/callback
 * Deprecated: Direct Daraja API removed. Mobile money callbacks are now handled by /finoq/callback.
 */
router.post('/mpesa/callback', (_req: Request, res: Response) => {
  res.status(200).json({ ResultCode: 0, ResultDesc: 'Use /finoq/callback' });
});

/**
 * POST /api/v1/payments/finoq/callback
 * FinoQ (formerly PayHero Africa) calls this after mobile money collection completes.
 */
router.post('/finoq/callback', async (req: Request, res: Response) => {
  try {
    const externalRef = String(req.body?.response?.ExternalReference || req.body?.external_reference || '');
    const success = req.body?.status === true || req.body?.response?.Status === 'Success';
    const amount = Number(req.body?.response?.Amount || req.body?.amount || 0);

    if (externalRef && success && amount > 0) {
      const tx = await prisma.transactions.findFirst({
        where: { reference: externalRef, provider: 'finoq', status: 'pending' },
      });
      if (tx) {
        const quote = await ExchangeService.calculateKrFromTopup(amount, tx.currency || 'KES');
        const krAmount = new Prisma.Decimal(quote.krAmount);
        await prisma.$transaction(async (dbTx) => {
          await dbTx.transactions.update({
            where: { id: tx.id },
            data: { status: 'completed', amount_kr: krAmount },
          });
          await dbTx.wallets.upsert({
            where: { user_id: tx.user_id },
            create: { id: crypto.randomUUID(), user_id: tx.user_id, kr_balance: krAmount, updated_at: new Date() },
            update: { kr_balance: { increment: krAmount } },
          });
          await dbTx.user.update({
            where: { id: tx.user_id },
            data: { is_wallet_unlocked: true },
          });
          await creditOperationalFee(dbTx, amount, tx.currency || 'KES');
        });
      }
    }
    res.status(200).json({ received: true });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * POST /api/v1/payments/iap/verify
 * Verifies Google Play Billing (Android) or Apple IAP (iOS) receipt tokens for in-app Kr Coins.
 */
router.post('/iap/verify', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const { platform, productId, receiptToken, amountKr } = req.body || {};
    if (!platform || !productId || !receiptToken) {
      res.status(400).json({ error: 'platform, productId, and receiptToken are required' });
      return;
    }
    const normalizedPlatform = String(platform).toLowerCase() === 'ios' ? 'apple_iap' : 'google_play';
    res.status(200).json({
      success: true,
      status: 'pending_store_verification',
      provider: normalizedPlatform,
      productId,
      amountKr: Number(amountKr) || 0,
      message: 'Receipt received. Store server-to-server verification will credit your Kr Coins once store credentials are configured.',
    });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * POST /api/v1/payments/paystack/webhook
 * Paystack calls this on payment events.
 */
router.post('/paystack/webhook', verifyWebhookIP('paystack'), async (req: Request, res: Response) => {
  try {
    // Verify signature
    const signature = req.headers['x-paystack-signature'] as string;
    const rawBody = JSON.stringify(req.body);
    if (!PaystackService.verifyWebhookSignature(rawBody, signature)) {
      res.status(401).json({ error: 'Invalid signature' });
      return;
    }

    const parsed = PaystackService.parseWebhook(req.body);

    if (parsed.event === 'charge.success') {
      const tx = await prisma.transactions.findFirst({
        where: { reference: parsed.reference, status: 'pending' }
      });

      if (tx) {
        const quote = await ExchangeService.calculateKrFromTopup(parsed.amount, parsed.currency);
        const krAmount = new Prisma.Decimal(quote.krAmount);

        await prisma.$transaction(async (dbTx) => {
          await dbTx.transactions.update({
            where: { id: tx.id },
            data: { status: 'completed', amount_kr: krAmount }
          });

          await dbTx.wallets.upsert({
            where: { user_id: tx.user_id },
            create: { id: crypto.randomUUID(), user_id: tx.user_id, kr_balance: krAmount, updated_at: new Date() },
            update: { kr_balance: { increment: krAmount } }
          });

          await dbTx.user.update({
            where: { id: tx.user_id },
            data: { is_wallet_unlocked: true }
          });

          // Credit platform revenue wallet with exchange fee
          await creditOperationalFee(dbTx, parsed.amount, parsed.currency);
        });
      }
    }

    res.status(200).json({ status: 'ok' });
  } catch (error: any) {
    console.error('Paystack webhook error:', error.message);
    res.status(200).json({ status: 'ok' });
  }
});

/**
 * POST /api/v1/payments/withdraw
 * Initiates a withdrawal to user's chosen provider.
 */
router.post('/withdraw', 
  authMiddleware, 
  withdrawalRateLimiter,
  sanitizePaymentInput,
  idempotencyMiddleware({ ttlSeconds: 3600, autoGenerate: true }),
  async (req: AuthRequest, res: Response) => {
  try {
    const data = withdrawInitiateSchema.parse(req.body);
    const userId = req.userId!;
    const reference = `withdraw_${userId}_${Date.now()}`;

    // Brand / Business accounts cannot withdraw Kr as cash (prevents card-to-cash cycling).
    const account = await prisma.user.findUnique({
      where: { id: userId },
      select: { account_type: true },
    });
    if (account?.account_type === 'BUSINESS') {
      res.status(403).json({
        error: 'Brand / Business accounts cannot withdraw Kr as cash. Unused escrow may only be refunded to the original deposit source or spent on platform campaigns. Switch to Creator Mode to withdraw creator earnings.',
        code: 'BRAND_WITHDRAWAL_BLOCKED',
      });
      return;
    }

    // Check wallet balance
    const wallet = await prisma.wallets.findUnique({ where: { user_id: userId } });
    if (!wallet || wallet.kr_balance.lessThan(data.krAmount)) {
      res.status(400).json({ error: 'Insufficient balance' });
      return;
    }

    // Convert Rc to fiat
    const rate = await ExchangeService.getTransactionRate(data.currency, 'sell');
    const fiatAmount = Number(data.krAmount) * rate;

    let result: any;

    switch (data.provider) {
      case 'mpesa': {
        if (!data.phoneNumber && !data.destinationAccount) {
          res.status(400).json({ error: 'Phone number required for Mobile Money' });
          return;
        }
        // Smart routing: Daraja removed — route M-Pesa B2C payout through FinoQ
        result = await FinoqService.initiatePayout({
          destinationType: 'MOBILE_MONEY',
          destination: data.phoneNumber || data.destinationAccount,
          amount: fiatAmount,
          currency: data.currency,
          reference,
          accountName: data.accountName,
        });
        break;
      }
      case 'finoq': {
        if (!data.phoneNumber && !data.accountNumber && !data.destinationAccount) {
          res.status(400).json({ error: 'Mobile money phone or bank account required for FinoQ' });
          return;
        }
        result = await FinoqService.initiatePayout({
          destinationType: data.bankCode ? 'BANK' : 'MOBILE_MONEY',
          destination: data.accountNumber || data.phoneNumber || data.destinationAccount,
          amount: fiatAmount,
          currency: data.currency,
          reference,
          bankCode: data.bankCode,
          accountName: data.accountName,
        });
        break;
      }
      case 'bank': {
        if (!data.accountNumber && !data.destinationAccount) {
          res.status(400).json({ error: 'Bank account details required' });
          return;
        }
        if (data.country && PAYSTACK_AFRICA_COUNTRIES.has(data.country.toUpperCase()) && data.bankCode) {
          result = await PaystackService.initiateTransfer({
            accountNumber: data.accountNumber || data.destinationAccount,
            bankCode: data.bankCode,
            amount: fiatAmount,
            currency: data.currency,
            reference,
            reason: 'Krietiva Bank Withdrawal',
            recipientName: data.accountName || 'Creator',
            country: data.country,
          });
        } else {
          result = await FinoqService.initiatePayout({
            destinationType: 'BANK',
            destination: data.accountNumber || data.destinationAccount,
            amount: fiatAmount,
            currency: data.currency,
            reference,
            bankCode: data.bankCode,
            accountName: data.accountName,
          });
        }
        break;
      }
      case 'paystack': {
        if (!data.accountNumber || !data.bankCode) {
          res.status(400).json({ error: 'Account details required for Paystack' });
          return;
        }
        result = await PaystackService.initiateTransfer({
          accountNumber: data.accountNumber,
          bankCode: data.bankCode,
          amount: fiatAmount,
          currency: data.currency,
          reference,
          reason: 'Krietiva Withdrawal',
          recipientName: data.accountName || 'user',
          country: data.country // Pass country code (NG, GH, ZA, KE)
        });
        break;
      }
    }

    // Create withdrawal request
    await prisma.withdrawal_requests.create({
      data: {
        user_id: userId,
        amount_kr: new Prisma.Decimal(data.krAmount),
        amount_fiat: fiatAmount,
        currency: data.currency,
        provider: data.provider,
        account_name: data.accountName || '',
        account_details: data,
        status: 'PENDING',
        updated_at: new Date()
      }
    } as any);

    // Deduct from wallet
    await prisma.wallets.update({
      where: { user_id: userId },
      data: { kr_balance: { decrement: new Prisma.Decimal(data.krAmount) } }
    });

    res.status(200).json({ reference, ...result });
  } catch (error: any) {
    if (error.name === 'ZodError') {
      res.status(400).json({ error: 'Validation failed', details: error.errors });
    } else {
      res.status(500).json({ error: error.message });
    }
  }
});

/**
 * POST /api/v1/payments/verify-account
 * Verifies account name for withdrawal.
 */
router.post('/verify-account', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const { provider, phoneNumber, email, accountNumber, bankCode, country } = req.body;

    let result: any;

    switch (provider) {
      case 'mpesa':
        result = { verified: Boolean(phoneNumber), provider: 'finoq', accountName: req.body.accountName || '' };
        break;
      case 'finoq':
        result = { verified: Boolean(phoneNumber || accountNumber), provider: 'finoq', accountName: req.body.accountName || '' };
        break;
      case 'bank':
        result = { verified: Boolean(accountNumber), provider: 'bank', accountName: req.body.accountName || '' };
        break;
      case 'paystack':
        if (!accountNumber || !bankCode) {
          res.status(400).json({ error: 'Account details required' });
          return;
        }
        result = await PaystackService.verifyAccountName({ 
          accountNumber, 
          bankCode,
          country // Pass country code for proper verification
        });
        break;
      default:
        res.status(400).json({ error: 'Invalid provider' });
        return;
    }

    res.status(200).json(result);
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * GET /api/v1/payments/banks
 * Lists supported banks for Paystack.
 */
router.get('/banks', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const country = (req.query.country as string) || 'NG';
    const banks = await PaystackService.listBanks(country);
    res.status(200).json({ banks });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * GET /api/v1/payments/paystack/countries
 * Lists supported countries for Paystack transfers.
 */
router.get('/paystack/countries', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const countries = PaystackService.getSupportedCountries();
    res.status(200).json({ countries });
  } catch (error: any) {
    res.status(500).json({ error: error.message });
  }
});

/**
 * POST /api/v1/payments/mpesa/b2c/result
 * M-Pesa B2C result callback.
 */
router.post('/mpesa/b2c/result', verifyWebhookIP('mpesa'), async (req: Request, res: Response) => {
  try {
    const result = req.body?.Result;
    if (!result) {
      res.status(200).json({ ResultCode: 0, ResultDesc: 'Accepted' });
      return;
    }

    const reference = result.TransactionID;
    const resultCode = result.ResultCode;

    const withdrawal = await prisma.withdrawal_requests.findFirst({
      where: { provider: 'mpesa', status: 'PENDING' },
      orderBy: { created_at: 'desc' }
    });

    if (withdrawal) {
      await prisma.withdrawal_requests.update({
        where: { id: withdrawal.id },
        data: {
          status: resultCode === 0 ? 'COMPLETED' : 'FAILED'
        }
      });

      // If failed, refund to wallet
      if (resultCode !== 0) {
        await prisma.wallets.update({
          where: { user_id: withdrawal.user_id },
          data: { kr_balance: { increment: withdrawal.amount_kr } }
        });
      }
    }

    res.status(200).json({ ResultCode: 0, ResultDesc: 'Accepted' });
  } catch (error: any) {
    console.error('M-Pesa B2C result error:', error.message);
    res.status(200).json({ ResultCode: 0, ResultDesc: 'Accepted' });
  }
});

export default router;
