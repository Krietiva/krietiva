import { z } from 'zod';

export const topupInitiateSchema = z.object({
  fiatAmount: z.number().int('Amount must be a whole number').positive('Amount must be positive'),
  currency: z.string().length(3),
  provider: z.enum(['mpesa', 'finoq', 'paystack', 'google_play', 'apple_iap']),
  phoneNumber: z.string().optional(),
  email: z.string().email('Invalid email address').optional(),
  receiptToken: z.string().optional(),
  productId: z.string().optional(),
});

export const withdrawInitiateSchema = z.object({
  krAmount: z.number().positive('Amount must be positive'),
  fiatAmount: z.number().int('Amount must be a whole number').positive('Amount must be positive'),
  currency: z.string().length(3),
  provider: z.enum(['mpesa', 'finoq', 'paystack', 'bank']),
  destinationAccount: z.string().min(1, 'Destination account details required'),
  phoneNumber: z.string().optional(),
  email: z.string().email('Invalid email address').optional(),
  accountNumber: z.string().optional(),
  bankCode: z.string().optional(),
  accountName: z.string().optional(),
  country: z.string().optional(),
});

export const tipSchema = z.object({
  recipient_id: z.string().uuid('Invalid recipient ID'),
  krAmount: z.number().positive('Tip must be positive').min(5, 'Minimum tip is 5 Rc'),
  currency: z.string().length(3),
  // MITM protection fields
  signature: z.string().min(1, 'Transaction signature required'),
  timestamp: z.number().int().positive('Timestamp required'),
  nonce: z.string().min(1, 'Nonce required'),
});

export const exchangeRateSchema = z.object({
  currency: z.string().length(3).optional(), // Defaults to user currency if missing
});
