/**
 * FinoQ (formerly PayHero Africa) Payment & Disbursement Service.
 *
 * Covers African mobile money collections & automated B2C payouts across 35+ African markets
 * where Paystack does not operate (plus Kenyan local bank accounts, Paybills & Tills).
 */

export interface FinoqCollectionRequest {
  phoneNumber: string;
  amount: number;
  currency: string;
  reference: string;
  description?: string;
}

export interface FinoqPayoutRequest {
  destinationType: 'MOBILE_MONEY' | 'BANK' | 'PAYBILL' | 'TILL';
  destination: string;
  amount: number;
  currency: string;
  reference: string;
  bankCode?: string;
  accountName?: string;
}

// African ISO country codes NOT natively covered by Paystack
export const FINOQ_AFRICA_COUNTRIES = new Set([
  'TZ', 'UG', 'RW', 'BI', 'ET', 'SO', 'SS', 'SD', 'DJ', 'ER',
  'ZM', 'ZW', 'MW', 'MZ', 'AO', 'NA', 'BW', 'LS', 'SZ', 'MG',
  'CD', 'CG', 'GA', 'CM', 'TD', 'CF', 'GQ', 'GN', 'GW', 'ML',
  'BF', 'NE', 'BJ', 'TG', 'SL', 'LR', 'MR', 'GM', 'CV', 'ST',
  'DZ', 'MA', 'TN', 'LY', 'EG',
]);

// Countries where Paystack supports collections / transfers
export const PAYSTACK_AFRICA_COUNTRIES = new Set(['NG', 'GH', 'ZA', 'KE', 'CI']);

export class FinoqService {
  private static get baseUrl(): string {
    return process.env.FINOQ_BASE_URL || 'https://backend.payhero.co.ke/api/v2';
  }

  private static get authHeader(): string {
    const apiKey = process.env.FINOQ_API_KEY || process.env.PAYHERO_API_KEY || '';
    const apiSecret = process.env.FINOQ_API_SECRET || process.env.PAYHERO_API_SECRET || '';
    if (!apiKey || !apiSecret) return '';
    return `Basic ${Buffer.from(`${apiKey}:${apiSecret}`).toString('base64')}`;
  }

  static isCountrySupported(countryCode?: string | null): boolean {
    if (!countryCode) return false;
    const upper = countryCode.toUpperCase();
    return upper === 'KE' || FINOQ_AFRICA_COUNTRIES.has(upper);
  }

  /**
   * Initiate a mobile money collection via FinoQ
   */
  static async initiateCollection(req: FinoqCollectionRequest) {
    if (!this.authHeader) {
      return {
        provider: 'finoq',
        status: 'pending_configuration',
        reference: req.reference,
        instructions: 'FinoQ API credentials are not yet configured. Please set FINOQ_API_KEY and FINOQ_API_SECRET.',
      };
    }

    const res = await fetch(`${this.baseUrl}/payments`, {
      method: 'POST',
      headers: {
        Authorization: this.authHeader,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        amount: req.amount,
        phone_number: req.phoneNumber,
        channel_id: process.env.FINOQ_CHANNEL_ID ? Number(process.env.FINOQ_CHANNEL_ID) : undefined,
        provider: 'm-pesa',
        external_reference: req.reference,
        callback_url: process.env.FINOQ_CALLBACK_URL || '',
      }),
    });

    const data = (await res.json().catch(() => ({}))) as any;
    if (!res.ok) {
      throw new Error(data?.message || data?.error || 'FinoQ collection initiation failed');
    }

    return {
      provider: 'finoq',
      reference: req.reference,
      externalId: data?.reference || data?.id || null,
      instructions: 'Confirm the payment prompt on your mobile money phone to complete your Kr top-up.',
    };
  }

  /**
   * Automated B2C disbursement (mobile money / bank / paybill / till) via FinoQ
   */
  static async initiatePayout(req: FinoqPayoutRequest) {
    if (!this.authHeader) {
      return {
        provider: 'finoq',
        status: 'pending_configuration',
        reference: req.reference,
        message: 'FinoQ payout queued (configure FINOQ_API_KEY and FINOQ_API_SECRET to disburse automatically).',
      };
    }

    const res = await fetch(`${this.baseUrl}/withdraw`, {
      method: 'POST',
      headers: {
        Authorization: this.authHeader,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        external_reference: req.reference,
        amount: req.amount,
        phone_number: req.destinationType === 'MOBILE_MONEY' ? req.destination : undefined,
        account_number: req.destinationType !== 'MOBILE_MONEY' ? req.destination : undefined,
        network_code: req.bankCode || undefined,
        channel: req.destinationType === 'BANK' ? 'bank' : req.destinationType === 'PAYBILL' ? 'paybill' : req.destinationType === 'TILL' ? 'till' : 'mobile',
        callback_url: process.env.FINOQ_PAYOUT_CALLBACK_URL || '',
      }),
    });

    const data = (await res.json().catch(() => ({}))) as any;
    if (!res.ok) {
      throw new Error(data?.message || data?.error || 'FinoQ payout failed');
    }

    return {
      provider: 'finoq',
      reference: req.reference,
      status: data?.status || 'processing',
      externalId: data?.id || data?.reference || null,
    };
  }
}
