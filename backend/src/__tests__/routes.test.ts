import request from 'supertest';
import express from 'express';
import uploadsRoutes from '../modules/uploads/uploads.routes.js';
import entriesRoutes from '../modules/entries/entries.routes.js';

// Mock auth middleware for testing
jest.mock('../middleware/auth.js', () => ({
  authMiddleware: (req: any, _res: any, next: any) => {
    req.user = { id: 'test-user-id', email: 'test@example.com' };
    req.userId = 'test-user-id';
    next();
  },
}));

describe('Uploads & Entries Routes', () => {
  let app: express.Express;

  beforeEach(() => {
    app = express();
    app.use(express.json());
    app.use('/api/uploads', uploadsRoutes);
    app.use('/api/entries', entriesRoutes);
  });

  describe('POST /api/uploads/presign', () => {
    it('should return presigned URL for valid video upload request', async () => {
      const response = await request(app)
        .post('/api/uploads/presign')
        .send({
          fileType: 'video/mp4',
          folder: 'entries',
        });

      expect(response.status).toBe(200);
      expect(response.body.uploadUrl).toBeDefined();
      expect(response.body.publicUrl).toContain('https://media.stokika.com/entries/');
      expect(response.body.key.endsWith('.mp4')).toBe(true);
    });

    it('should return paired URLs when withThumbnail is true', async () => {
      const response = await request(app)
        .post('/api/uploads/presign')
        .send({
          fileType: 'video/mp4',
          folder: 'entries',
          withThumbnail: true,
        });

      expect(response.status).toBe(200);
      expect(response.body.uploadUrl).toBeDefined();
      expect(response.body.thumbnailUploadUrl).toBeDefined();
      expect(response.body.thumbnailPublicUrl).toContain('entries/media/thumbnails');
    });

    it('should reject file sizes exceeding the 40MB limit', async () => {
      const response = await request(app)
        .post('/api/uploads/presign')
        .send({
          fileType: 'video/mp4',
          folder: 'entries',
          fileSizeBytes: 50 * 1024 * 1024, // 50 MB
        });

      expect(response.status).toBe(400);
      expect(response.body.error).toContain('exceeds allowed maximum');
    });
  });
});

