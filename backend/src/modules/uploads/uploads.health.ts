import { generateUploadUrl } from '../../lib/r2.js';
import { env } from '../../config/env.js';

export interface R2HealthStatus {
  status: 'healthy' | 'unhealthy';
  r2Connected: boolean;
  bucketName: string;
  corsConfigured: boolean;
  publicBaseUrl: string;
  error?: string;
}

/**
 * Check R2 connectivity and configuration health
 * Generates a test presigned URL to validate R2 client connectivity
 */
export async function checkR2Health(): Promise<R2HealthStatus> {
  try {
    // Attempt to generate a test presigned URL
    const testResult = await generateUploadUrl('image/jpeg', 'health-check');

    // Validate URL format
    const isValidUrl = testResult.uploadUrl.startsWith('https://') && 
                       testResult.uploadUrl.includes(env.R2_ACCOUNT_ID);

    if (!isValidUrl) {
      return {
        status: 'unhealthy',
        r2Connected: false,
        bucketName: env.R2_BUCKET_NAME,
        corsConfigured: false,
        publicBaseUrl: env.R2_PUBLIC_BASE_URL,
        error: 'Invalid presigned URL format generated',
      };
    }

    // Check if CORS is likely configured by validating public base URL
    const corsConfigured = env.R2_PUBLIC_BASE_URL.startsWith('https://');

    return {
      status: 'healthy',
      r2Connected: true,
      bucketName: env.R2_BUCKET_NAME,
      corsConfigured,
      publicBaseUrl: env.R2_PUBLIC_BASE_URL,
    };
  } catch (error: any) {
    console.error('[R2 Health Check] Failed:', error.message);
    return {
      status: 'unhealthy',
      r2Connected: false,
      bucketName: env.R2_BUCKET_NAME,
      corsConfigured: false,
      publicBaseUrl: env.R2_PUBLIC_BASE_URL,
      error: error.message || 'Unknown error during R2 health check',
    };
  }
}
