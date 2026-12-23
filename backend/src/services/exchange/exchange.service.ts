import axios from 'axios';
import { env } from '../../config/env.js';
import { pubClient as redis } from '../../shared/gateway/redis.js';

// In-memory cache fallback if Redis isn't available
const rateCache = new Map<string, { rate: number; expiresAt: number }>();
const CACHE_TTL_SECONDS = 3600; // 1 hour
const CACHE_TTL_MS = CACHE_TTL_SECONDS * 1000;

// ─── CANONICAL TOKENOMICS (SINGLE SOURCE OF TRUTH) ───────
// 1 Kr = 1 KES (anchored dynamically to live USD/KES market rate)
export const FALLBACK_USD_TO_KES = 135;
export const TOPUP_MARGIN = 0.045;    // 4.5% buy spread applied to unit rate
export const TOPUP_FX_FEE_KES = 20;   // Flat fee deducted ONCE from top-up total (never per Kr)
export const WITHDRAWAL_FEE_KES = 1;  // Flat KES withdrawal fee

export interface TopupQuote {
  fiatAmount: number;
  currency: string;
  flatFeeFiat: number;
  netFiat: number;
  buyRate: number;
  krAmount: number;
  marginPct: number;
}

export class ExchangeService {
  /**
   * Fetches the raw market exchange rate from USD → localCurrency.
   * Cached in Redis for 1 hour with in-memory fallback.
   */
  static async getRate(localCurrency: string): Promise<number> {
    const currency = localCurrency.toLowerCase();
    const cacheKey = `exchange_rate:usd:${currency}`;

    try {
      const cachedRate = await redis.get(cacheKey);
      if (cachedRate) {
        return parseFloat(cachedRate);
      }
    } catch {
      const cached = rateCache.get(currency);
      if (cached && cached.expiresAt > Date.now()) {
        return cached.rate;
      }
    }

    try {
      const url = `${env.EXCHANGE_RATE_BASE_URL}/usd.json`;
      const response = await axios.get(url, { timeout: 5000 });
      const rates = response.data.usd;
      if (!rates || !rates[currency]) {
        throw new Error(`Currency ${currency} not supported`);
      }

      const rawRate = rates[currency];
      try {
        await redis.setex(cacheKey, CACHE_TTL_SECONDS, rawRate.toString());
      } catch {
        rateCache.set(currency, { rate: rawRate, expiresAt: Date.now() + CACHE_TTL_MS });
      }
      return rawRate;
    } catch (error) {
      console.error('[ExchangeService] Failed to fetch exchange rate:', error);

      try {
        const staleRedisRate = await redis.get(cacheKey);
        if (staleRedisRate) return parseFloat(staleRedisRate);
      } catch {
        // Ignore Redis error
      }

      const stale = rateCache.get(currency);
      if (stale) return stale.rate;

      throw new Error(`Failed to fetch exchange rate for ${currency} and no cached data available`);
    }
  }

  /**
   * Alias for getRate(). Returns USD → localCurrency market rate.
   */
  static async getExchangeRate(localCurrency: string): Promise<number> {
    return this.getRate(localCurrency);
  }

  /**
   * Returns live USD → KES rate, falling back to FALLBACK_USD_TO_KES only if unreachable.
   */
  static async getKesPerUsd(): Promise<number> {
    try {
      return await this.getRate('KES');
    } catch {
      return FALLBACK_USD_TO_KES;
    }
  }

  /**
   * Pure market rate for 1 Kr → localCurrency (anchored to 1 Kr = 1 KES).
   * For KES this is ALWAYS exactly 1.0.
   */
  static async getKrToFiatRate(localCurrency: string): Promise<number> {
    const code = localCurrency.toUpperCase();
    if (code === 'KES' || code === 'KR') return 1.0;

    const [usdToFiat, usdToKes] = await Promise.all([
      this.getRate(code),
      this.getKesPerUsd(),
    ]);
    return usdToFiat / usdToKes;
  }

  /**
   * Synchronous fallback helpers for legacy callers (using base 1 USD = 135 KES = 135 Kr).
   */
  static getKrFromUSD(usdAmount: number): number {
    return usdAmount * FALLBACK_USD_TO_KES;
  }

  static getUSDFromKr(krAmount: number): number {
    return krAmount / FALLBACK_USD_TO_KES;
  }

  /**
   * Returns the per-Kr rate in localCurrency:
   * - 'buy'  (top-ups): krToFiatRate * (1 + 4.5% spread). Flat fees are NEVER added to the unit rate.
   * - 'sell' (withdrawals, tips, display): exact krToFiatRate (0% spread).
   */
  static async getTransactionRate(localCurrency: string, type: 'buy' | 'sell'): Promise<number> {
    const krToFiatRate = await this.getKrToFiatRate(localCurrency);
    if (type === 'buy') {
      return krToFiatRate * (1 + TOPUP_MARGIN);
    }
    return krToFiatRate;
  }

  /**
   * Converts the flat KES 20 top-up fee into the user's local currency.
   * Subtracted ONCE per transaction total.
   */
  static async getTopupFlatFeeInLocal(localCurrency: string): Promise<number> {
    const krToFiatRate = await this.getKrToFiatRate(localCurrency);
    return TOPUP_FX_FEE_KES * krToFiatRate;
  }

  /**
   * Canonical top-up conversion shared by M-Pesa, PayPal, Paystack, and client previews.
   *   netFiat  = max(0, fiatAmount - flatFeeFiat)
   *   krAmount = netFiat / (krToFiatRate * (1 + TOPUP_MARGIN))
   */
  static async calculateKrFromTopup(fiatAmount: number, localCurrency: string): Promise<TopupQuote> {
    const currency = localCurrency.toUpperCase();
    const krToFiatRate = await this.getKrToFiatRate(currency);
    const buyRate = krToFiatRate * (1 + TOPUP_MARGIN);
    const flatFeeFiat = TOPUP_FX_FEE_KES * krToFiatRate;
    const netFiat = Math.max(0, fiatAmount - flatFeeFiat);
    const krAmount = Math.round((netFiat / buyRate) * 100) / 100;

    return {
      fiatAmount,
      currency,
      flatFeeFiat,
      netFiat,
      buyRate,
      krAmount,
      marginPct: TOPUP_MARGIN,
    };
  }

  /**
   * Transparent Kr → localCurrency display rate (no hidden downward manipulation).
   */
  static async getDisplayRate(localCurrency: string): Promise<number> {
    return this.getKrToFiatRate(localCurrency);
  }

  /**
   * Flat KES 1 withdrawal fee in Kr (1 Kr = 1 KES → 1 Kr).
   */
  static async getWithdrawalFeeKr(): Promise<number> {
    return WITHDRAWAL_FEE_KES;
  }

  /**
   * Flat KES 20 top-up fee in Kr (1 Kr = 1 KES → 20 Kr).
   */
  static async getTopupFeeKr(_fiatAmount: number, _localCurrency: string): Promise<number> {
    return TOPUP_FX_FEE_KES;
  }
}
