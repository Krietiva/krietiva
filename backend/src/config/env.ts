import 'dotenv/config';
import { z } from 'zod';

const envSchema = z.object({
  NODE_ENV: z.enum(['development', 'production', 'test']).default('development'),
  PORT: z.string().default('3000').transform(Number),
  CORS_ORIGIN: z.string().default('*'),

  // Rate Limiting
  RATE_LIMIT_MAX: z.string().default('100').transform(Number),
  RATE_LIMIT_WINDOW_MS: z.string().default('900000').transform(Number),

  // Security
  REQUEST_SIGNING_KEY: z.string().min(16, 'REQUEST_SIGNING_KEY must be at least 16 characters'),
  ENCRYPTION_KEY: z.string().min(32, 'ENCRYPTION_KEY must be at least 32 characters'),

  // Database
  DATABASE_URL: z.string().min(1, 'DATABASE_URL is required'),

  // Redis
  REDIS_URL: z.string().min(1, 'REDIS_URL is required'),

  // JWT
  JWT_ACCESS_SECRET: z.string().min(32, 'JWT_ACCESS_SECRET must be at least 32 characters'),
  JWT_REFRESH_SECRET: z.string().min(32, 'JWT_REFRESH_SECRET must be at least 32 characters'),
  JWT_ACCESS_EXPIRY: z.string().default('30d'),
  JWT_REFRESH_EXPIRY: z.string().default('365d'),

  // Cloudflare R2 Storage (S3 API Compatible)
  R2_ACCOUNT_ID: z.string().trim().default('placeholder-account-id'),
  R2_ACCESS_KEY_ID: z.string().trim().default('placeholder-access-key-id'),
  R2_SECRET_ACCESS_KEY: z.string().trim().default('placeholder-secret-access-key'),
  R2_BUCKET_NAME: z.string().trim().default('runinga-media'),
  R2_PUBLIC_BASE_URL: z.string().trim().default('https://media.stokika.com'),

  // Optional legacy Cloudinary (non-blocking for pre-launch development)
  CLOUDINARY_CLOUD_NAME: z.string().trim().optional(),
  CLOUDINARY_API_KEY: z.string().trim().optional(),
  CLOUDINARY_API_SECRET: z.string().trim().optional(),
  CLOUDINARY_UPLOAD_PRESET: z.string().trim().optional(),

  // PayPal
  PAYPAL_CLIENT_ID: z.string().optional(),
  PAYPAL_CLIENT_SECRET: z.string().optional(),
  PAYPAL_MODE: z.enum(['sandbox', 'live']).default('sandbox'),
  PAYPAL_WEBHOOK_ID: z.string().optional(),

  // Paystack
  PAYSTACK_SECRET_KEY: z.string().optional(),
  PAYSTACK_PUBLIC_KEY: z.string().optional(),

  // M-Pesa (Daraja)
  MPESA_CONSUMER_KEY: z.string().optional(),
  MPESA_CONSUMER_SECRET: z.string().optional(),
  MPESA_SHORTCODE: z.string().optional(),
  MPESA_PASSKEY: z.string().optional(),
  MPESA_ENV: z.enum(['sandbox', 'production']).default('sandbox'),

  // Webhook Security
  SKIP_WEBHOOK_IP_CHECK: z.string().optional().default('false'),
  MPESA_CALLBACK_URL: z.string().optional(),
  MPESA_INITIATOR_NAME: z.string().optional(),
  MPESA_INITIATOR_PASSWORD: z.string().optional(),

  // Payoneer
  PAYONEER_PARTNER_ID: z.string().optional(),
  PAYONEER_API_TOKEN: z.string().optional(),

  // OAuth - Instagram
  INSTAGRAM_CLIENT_ID: z.string().optional(),
  INSTAGRAM_CLIENT_SECRET: z.string().optional(),

  // OAuth - TikTok
  TIKTOK_CLIENT_KEY: z.string().optional(),
  TIKTOK_CLIENT_SECRET: z.string().optional(),

  // OAuth - YouTube
  YOUTUBE_CLIENT_ID: z.string().optional(),
  YOUTUBE_CLIENT_SECRET: z.string().optional(),

  // Exchange Rate API
  EXCHANGE_RATE_BASE_URL: z.string().default(
    'https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies'
  ),

  // Rc Coin Configuration
  // NEW TOKENOMICS: 1 Rc = 1 KES, 1 USD = 135 KES, therefore 1 Rc = 1/135 USD
  RC_TO_USD_RATE: z.string().default('0.00740740741').transform(Number), // 1/135
  RC_PRECISION: z.string().default('1000000').transform(Number),
});

export type Env = z.infer<typeof envSchema>;

function validateEnv(): Env {
  try {
    return envSchema.parse(process.env);
  } catch (error) {
    if (error instanceof z.ZodError) {
      const missing = error.issues.map((i) => i.path.join('.')).join(', ');
      console.error(`❌ Environment validation failed: ${missing}`);
      throw new Error(`Invalid environment variables: ${missing}`);
    }
    throw error;
  }
}

export const env = validateEnv();
