/**
 * Cloudinary to Cloudflare R2 Migration Facade.
 * Re-exports R2 storage functions to maintain full backward compatibility
 * across all existing TypeScript modules.
 */
export * from './r2.js';
export { r2 as cloudinary } from './r2.js';
