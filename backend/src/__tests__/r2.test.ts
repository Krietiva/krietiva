import { extractKeyFromUrl, getExtensionFromMime, generateUploadUrl, generateDualUploadUrl } from '../lib/r2.js';

describe('Cloudflare R2 Storage Helper', () => {
  describe('getExtensionFromMime', () => {
    it('should map standard mime types correctly', () => {
      expect(getExtensionFromMime('video/mp4')).toBe('mp4');
      expect(getExtensionFromMime('image/jpeg')).toBe('jpg');
      expect(getExtensionFromMime('image/png')).toBe('png');
      expect(getExtensionFromMime('image/webp')).toBe('webp');
    });

    it('should fallback gracefully for unknown mime types', () => {
      expect(getExtensionFromMime('application/octet-stream')).toBe('octet-stream');
      expect(getExtensionFromMime('unknown')).toBe('bin');
    });
  });

  describe('extractKeyFromUrl', () => {
    it('should extract object key from R2 CDN URL', () => {
      const url = 'https://media.stokika.com/entries/12345.mp4';
      expect(extractKeyFromUrl(url)).toBe('entries/12345.mp4');
    });

    it('should extract object key from r2.dev dev URL', () => {
      const url = 'https://pub-abc123xyz.r2.dev/stories/images/photo.jpg';
      expect(extractKeyFromUrl(url)).toBe('stories/images/photo.jpg');
    });

    it('should return null for invalid URLs', () => {
      expect(extractKeyFromUrl('not-a-valid-url')).toBeNull();
    });
  });

  describe('generateUploadUrl', () => {
    it('should return valid uploadUrl and publicUrl with clean folder path', async () => {
      const result = await generateUploadUrl('video/mp4', 'entries');
      expect(result.uploadUrl).toBeDefined();
      expect(result.publicUrl).toContain('https://media.stokika.com/entries/');
      expect(result.publicUrl.endsWith('.mp4')).toBe(true);
      expect(result.key.startsWith('entries/')).toBe(true);
      expect(result.expiresInSeconds).toBe(900);
    });
  });

  describe('generateDualUploadUrl', () => {
    it('should generate paired video and thumbnail presigned URLs', async () => {
      const dual = await generateDualUploadUrl('video/mp4', 'image/jpeg', 'entries/media/video');
      expect(dual.video.key.startsWith('entries/media/video/')).toBe(true);
      expect(dual.video.publicUrl.endsWith('.mp4')).toBe(true);
      expect(dual.thumbnail.key.startsWith('entries/media/thumbnails/')).toBe(true);
      expect(dual.thumbnail.publicUrl.endsWith('.jpg')).toBe(true);
    });
  });
});

