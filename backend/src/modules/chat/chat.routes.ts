import { Router, Response } from 'express';
import crypto from 'crypto';
import { prisma } from '../../config/database.js';
import { authMiddleware as requireAuth, AuthRequest } from '../../middleware/auth.js';
import { blockDirectChatTips } from '../../middleware/blockDirectChatTips.js';
import { ChatController } from './chat.controller.js';
import { ChatMediaController } from './chat-media.controller.js';
import { validateRequest } from '../../middleware/validate.js';
import { createDirectChatSchema, createGroupChatSchema, sendMessageSchema, updateGroupChatSchema, manageMemberSchema, transferOwnershipSchema, mediaUploadSignatureSchema, validateMediaSchema, validateLinkSchema } from './chat.validation.js';

const router = Router();

// All chat routes require authentication
router.use(requireAuth);

router.get('/', ChatController.getChats);

// Search endpoints (must be before /:chatId to avoid route conflicts)
router.get('/search/users', ChatController.searchUsers);
router.get('/search/groups', ChatController.searchGroups);

router.post('/direct', validateRequest(createDirectChatSchema), ChatController.createDirectChat);
router.post('/group', validateRequest(createGroupChatSchema), ChatController.createGroupChat);

router.get('/:chatId', ChatController.getChatById);
router.get('/:chatId/messages', ChatController.getMessages);
router.post('/:chatId/messages', validateRequest(sendMessageSchema), ChatController.sendMessage);

// Media upload routes
router.post('/:chatId/media/signature', validateRequest(mediaUploadSignatureSchema), ChatMediaController.getUploadSignature);
router.post('/media/validate', validateRequest(validateMediaSchema), ChatMediaController.validateMedia);
router.post('/link/validate', validateRequest(validateLinkSchema), ChatMediaController.validateLink);
router.post('/:chatId/avatar/signature', ChatMediaController.getAvatarUploadSignature);
router.post('/:chatId/mark-read', ChatController.markAsRead);
router.post('/:chatId/typing', ChatController.sendTypingIndicator);
router.delete('/messages/:messageId', ChatController.deleteMessage);
router.post('/messages/:messageId/forward', ChatController.forwardMessage);
// Block tips in direct chats (compliance requirement 2.2.2)
router.post('/:chatId/tip', blockDirectChatTips, ChatController.sendTip);
router.put('/:chatId', validateRequest(updateGroupChatSchema), ChatController.updateGroupChat);
router.post('/:chatId/manage-member', validateRequest(manageMemberSchema), ChatController.manageMember);
router.post('/:chatId/transfer-ownership', validateRequest(transferOwnershipSchema), ChatController.transferOwnership);
router.post('/:chatId/leave', ChatController.leaveGroup);

// ─── PAID LOCKED GROUPS & JOIN QUESTIONNAIRES ─────────────────────────
router.get('/:chatId/lock-settings', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const settings = await prisma.group_lock_settings.findUnique({ where: { chat_id: chatId } });
    res.status(200).json(settings ?? {
      chat_id: chatId,
      is_locked: false,
      billing_type: 'ONE_OFF',
      billing_interval: 'MONTHLY',
      entry_fee_kr: 0,
      owner_currency: 'KES',
      owner_local_amount: 0,
      questions: [],
    });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

router.put('/:chatId/lock-settings', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const participant = await prisma.chat_participant.findFirst({
      where: { chat_id: chatId, user_id: req.userId! },
    });
    if (!participant || participant.role !== 'admin') {
      res.status(403).json({ error: 'Only the group owner/admin can update lock settings.' });
      return;
    }
    const isLocked = Boolean(req.body.isLocked);
    const billingType = req.body.billingType === 'RECURRING' ? 'RECURRING' : 'ONE_OFF';
    const billingInterval = ['WEEKLY', 'MONTHLY', 'QUARTERLY'].includes(req.body.billingInterval)
      ? req.body.billingInterval
      : 'MONTHLY';
    const entryFeeKr = Math.max(0, Number(req.body.entryFeeKr) || 0);
    const ownerCurrency = String(req.body.ownerCurrency || 'KES').slice(0, 3).toUpperCase();
    const ownerLocalAmount = Math.max(0, Number(req.body.ownerLocalAmount) || 0);
    const questions = Array.isArray(req.body.questions)
      ? req.body.questions.map((q: any) => String(q).trim()).filter(Boolean).slice(0, 10)
      : [];

    const saved = await prisma.group_lock_settings.upsert({
      where: { chat_id: chatId },
      update: {
        is_locked: isLocked,
        billing_type: billingType,
        billing_interval: billingInterval,
        entry_fee_kr: entryFeeKr,
        owner_currency: ownerCurrency,
        owner_local_amount: ownerLocalAmount,
        questions,
      },
      create: {
        chat_id: chatId,
        is_locked: isLocked,
        billing_type: billingType,
        billing_interval: billingInterval,
        entry_fee_kr: entryFeeKr,
        owner_currency: ownerCurrency,
        owner_local_amount: ownerLocalAmount,
        questions,
      },
    });
    res.status(200).json(saved);
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

router.post('/:chatId/join-request', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const userId = req.userId!;
    const answers = Array.isArray(req.body.answers) ? req.body.answers : [];

    const settings = await prisma.group_lock_settings.findUnique({ where: { chat_id: chatId } });
    const entryFeeKr = settings?.is_locked ? settings.entry_fee_kr : 0;
    const platformFeeKr = Math.round(entryFeeKr * 0.3 * 100) / 100;
    const ownerCreditedKr = Math.round((entryFeeKr - platformFeeKr) * 100) / 100;

    const ownerParticipant = await prisma.chat_participant.findFirst({
      where: { chat_id: chatId, role: 'admin' },
    });

    const created = await prisma.$transaction(async (tx) => {
      if (entryFeeKr > 0) {
        const payerWallet = await tx.wallets.findUnique({ where: { user_id: userId } });
        if (!payerWallet || Number(payerWallet.kr_balance) < entryFeeKr) {
          throw Object.assign(new Error(`Insufficient balance. Need ${entryFeeKr} Kr to request access.`), { status: 402 });
        }
        await tx.wallets.update({
          where: { user_id: userId },
          data: { kr_balance: { decrement: entryFeeKr } },
        });
        if (ownerParticipant) {
          const ownerUser = await tx.user.findUnique({
            where: { id: ownerParticipant.user_id },
            select: { account_type: true },
          });
          // Business owners receive funds in Brand Ad Wallet (platform-spend only, non-withdrawable)
          const creditField = ownerUser?.account_type === 'BUSINESS' ? 'brand_ad_kr_balance' : 'kr_balance';
          await tx.wallets.upsert({
            where: { user_id: ownerParticipant.user_id },
            update: { [creditField]: { increment: ownerCreditedKr }, updated_at: new Date() },
            create: {
              id: crypto.randomUUID(),
              user_id: ownerParticipant.user_id,
              kr_balance: creditField === 'kr_balance' ? ownerCreditedKr : 0,
              brand_ad_kr_balance: creditField === 'brand_ad_kr_balance' ? ownerCreditedKr : 0,
              updated_at: new Date(),
            },
          });
        }
      }

      return tx.group_join_request.create({
        data: {
          id: crypto.randomUUID(),
          chat_id: chatId,
          user_id: userId,
          answers,
          paid_kr: entryFeeKr,
          platform_fee_kr: platformFeeKr,
          owner_credited_kr: ownerCreditedKr,
          status: 'PENDING',
        },
      });
    });

    res.status(201).json(created);
  } catch (e: any) {
    res.status(e.status || 400).json({ error: e.message });
  }
});

router.get('/:chatId/join-requests', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const participant = await prisma.chat_participant.findFirst({
      where: { chat_id: chatId, user_id: req.userId! },
    });
    if (!participant || participant.role !== 'admin') {
      res.status(403).json({ error: 'Only the group owner/admin can view join requests.' });
      return;
    }
    const items = await prisma.group_join_request.findMany({
      where: { chat_id: chatId },
      orderBy: { created_at: 'desc' },
    });
    res.status(200).json({ items });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

router.post('/:chatId/join-requests/:requestId/review', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const requestId = String(req.params.requestId);
    const decision = req.body.decision === 'APPROVED' ? 'APPROVED' : 'DECLINED';

    const participant = await prisma.chat_participant.findFirst({
      where: { chat_id: chatId, user_id: req.userId! },
    });
    if (!participant || participant.role !== 'admin') {
      res.status(403).json({ error: 'Only the group owner/admin can review join requests.' });
      return;
    }

    const updated = await prisma.$transaction(async (tx) => {
      const reqRow = await tx.group_join_request.findFirst({ where: { id: requestId, chat_id: chatId } });
      if (!reqRow) throw Object.assign(new Error('Join request not found'), { status: 404 });

      const reviewed = await tx.group_join_request.update({
        where: { id: reqRow.id },
        data: { status: decision, reviewed_at: new Date() },
      });

      if (decision === 'APPROVED') {
        await tx.chat_participant.upsert({
          where: { chat_id_user_id: { chat_id: chatId, user_id: reqRow.user_id } },
          update: {},
          create: { id: crypto.randomUUID(), chat_id: chatId, user_id: reqRow.user_id, role: 'member' },
        });
      }
      return reviewed;
    });

    res.status(200).json(updated);
  } catch (e: any) {
    res.status(e.status || 400).json({ error: e.message });
  }
});

export default router;
