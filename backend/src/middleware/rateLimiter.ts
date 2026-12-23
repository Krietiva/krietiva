import rateLimit from 'express-rate-limit';

import { env } from '../config/env.js';

export const rateLimiter = rateLimit({
  windowMs: 60 * 1000, // 1 minute window
  max: Math.max(env.RATE_LIMIT_MAX || 0, 300), // Generous 300 req/min for normal mobile app browsing
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req: any) => {
    // Prefer authenticated user id when available, fallback to real client IP
    const authHeader = req.headers?.authorization as string | undefined;
    if (authHeader && authHeader.startsWith('Bearer ') && req.userId) {
      return `user:${req.userId}`;
    }
    const forwarded = req.headers?.['x-forwarded-for'] as string | undefined;
    const realIp = forwarded ? forwarded.split(',')[0].trim() : req.ip;
    return `ip:${realIp || 'unknown'}`;
  },
  skip: (req: any) => req.path === '/health' || req.path.startsWith('/api/v1/uploads'),
  message: { error: 'Too many requests, please try again later' },
  validate: { trustProxy: false, xForwardedForHeader: false },
});

// Stricter limits for auth endpoints (scoped per real IP)
export const authRateLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 20,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Too many authentication attempts' },
  validate: { trustProxy: false, xForwardedForHeader: false },
});

// Stricter limits for payment endpoints
export const paymentRateLimiter = rateLimit({
  windowMs: 60 * 1000,       // 1 minute
  max: 5,
  message: { error: 'Too many payment requests' },
  validate: { trustProxy: false },
});

// Stricter limits for voting endpoints
export const votingRateLimiter = rateLimit({
  windowMs: 60 * 1000,       // 1 minute
  max: 10,
  message: { error: 'Too many voting requests' },
  validate: { trustProxy: false },
});