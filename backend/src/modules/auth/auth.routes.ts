import { Router, Response } from 'express';
import bcrypt from 'bcrypt';
import { prisma } from '../../config/database.js';
import { AuthController } from './auth.controller.js';
import { authMiddleware, AuthRequest, optionalAuth } from '../../middleware/auth.js';

const router = Router();

// Public routes
router.post('/register', AuthController.register);
router.post('/login', AuthController.login);
router.post('/oauth/login', AuthController.oauthLogin);
router.post('/refresh', AuthController.refreshToken);
router.post('/logout', AuthController.logout);

// Optional: check username availability during typing
router.get('/check-username', AuthController.checkUsername);

// Protected: Change Password (available for BOTH Creator and Business accounts)
router.post('/change-password', authMiddleware, async (req: AuthRequest, res: Response) => {
  try {
    const currentPassword = String(req.body.currentPassword || '');
    const newPassword = String(req.body.newPassword || '');
    if (!currentPassword || !newPassword) {
      res.status(400).json({ error: 'Current password and new password are required.' });
      return;
    }
    if (newPassword.length < 8) {
      res.status(400).json({ error: 'New password must be at least 8 characters long.' });
      return;
    }
    if (currentPassword === newPassword) {
      res.status(400).json({ error: 'New password must be different from your current password.' });
      return;
    }

    const user = await prisma.user.findUnique({
      where: { id: req.userId! },
      select: { id: true, password_hash: true },
    });
    if (!user || !user.password_hash) {
      res.status(404).json({ error: 'Account password cannot be changed for this login method.' });
      return;
    }

    const valid = await bcrypt.compare(currentPassword, user.password_hash);
    if (!valid) {
      res.status(401).json({ error: 'Current password is incorrect.' });
      return;
    }

    const hashed = await bcrypt.hash(newPassword, 12);
    await prisma.user.update({
      where: { id: user.id },
      data: { password_hash: hashed, updated_at: new Date() },
    });

    res.status(200).json({ success: true, message: 'Password changed successfully.' });
  } catch (error: any) {
    res.status(500).json({ error: error.message || 'Failed to change password' });
  }
});

export default router;
