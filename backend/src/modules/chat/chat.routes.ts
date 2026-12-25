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

// ─── DIRECT CHAT LOCK WITH KR (must be before /:chatId) ───────────────
function durationToMs(duration: string): number {
  switch (duration) {
    case 'DAY': return 24 * 3600 * 1000;
    case 'WEEK': return 7 * 24 * 3600 * 1000;
    case 'QUARTERLY': return 90 * 24 * 3600 * 1000;
    case 'YEAR': return 365 * 24 * 3600 * 1000;
    case 'MONTH':
    default: return 30 * 24 * 3600 * 1000;
  }
}

router.get('/lock-settings', async (req: AuthRequest, res: Response) => {
  try {
    const userId = typeof req.query.userId === 'string' ? req.query.userId : req.userId!;
    const callerId = req.userId!;
    const settings = await prisma.chat_lock_settings.findUnique({ where: { user_id: userId } });
    if (!settings) {
      res.status(200).json({
        user_id: userId,
        is_locked: false,
        lock_amount_kr: 0,
        duration: 'MONTH',
        applies_to: 'ALL_USERS',
        target_user_id: null,
        target_account_type: 'ALL',
        is_unlocked_for_caller: true,
      });
      return;
    }

    let isUnlockedForCaller = true;
    if (settings.is_locked && settings.lock_amount_kr > 0 && callerId !== userId) {
      const callerUser = await prisma.user.findUnique({ where: { id: callerId }, select: { account_type: true } });
      const appliesToCaller =
        (settings.applies_to === 'ALL_USERS' || settings.target_user_id === callerId) &&
        (settings.target_account_type === 'ALL' || settings.target_account_type === callerUser?.account_type);
      if (appliesToCaller) {
        const activeUnlock = await prisma.chat_lock_unlock.findFirst({
          where: {
            owner_user_id: userId,
            payer_user_id: callerId,
            expires_at: { gt: new Date() },
          },
        });
        isUnlockedForCaller = Boolean(activeUnlock);
      }
    }

    res.status(200).json({ ...settings, is_unlocked_for_caller: isUnlockedForCaller });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

router.put('/lock-settings', async (req: AuthRequest, res: Response) => {
  try {
    const ownerUser = await prisma.user.findUnique({
      where: { id: req.userId! },
      select: { account_type: true },
    });
    if (ownerUser?.account_type === 'BUSINESS') {
      res.status(403).json({
        error: 'Business accounts cannot lock their chats. Chat lock is available only to Creator accounts.',
        code: 'CREATOR_ONLY_FEATURE',
      });
      return;
    }

    const isLocked = Boolean(req.body.isLocked);
    const lockAmountKr = Math.max(0, Number(req.body.lockAmountKr) || 0);
    const duration = ['DAY', 'WEEK', 'MONTH', 'QUARTERLY', 'YEAR'].includes(req.body.duration) ? req.body.duration : 'MONTH';
    const appliesTo = req.body.appliesTo === 'ONE_USER' ? 'ONE_USER' : 'ALL_USERS';
    const targetUserId = appliesTo === 'ONE_USER' && req.body.targetUserId ? String(req.body.targetUserId).trim() : null;
    const targetAccountType = ['CREATOR', 'BUSINESS', 'ALL'].includes(req.body.targetAccountType) ? req.body.targetAccountType : 'ALL';

    const saved = await prisma.chat_lock_settings.upsert({
      where: { user_id: req.userId! },
      update: {
        is_locked: isLocked,
        lock_amount_kr: lockAmountKr,
        duration,
        applies_to: appliesTo,
        target_user_id: targetUserId,
        target_account_type: targetAccountType,
      },
      create: {
        user_id: req.userId!,
        is_locked: isLocked,
        lock_amount_kr: lockAmountKr,
        duration,
        applies_to: appliesTo,
        target_user_id: targetUserId,
        target_account_type: targetAccountType,
      },
    });
    res.status(200).json(saved);
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

router.post('/lock-unlock', async (req: AuthRequest, res: Response) => {
  try {
    const ownerUserId = String(req.body.ownerUserId || '');
    const payerUserId = req.userId!;
    if (!ownerUserId || ownerUserId === payerUserId) {
      res.status(400).json({ error: 'Invalid target user' });
      return;
    }

    const settings = await prisma.chat_lock_settings.findUnique({ where: { user_id: ownerUserId } });
    if (!settings || !settings.is_locked || settings.lock_amount_kr <= 0) {
      res.status(200).json({ unlocked: true, message: 'Chat is not locked.' });
      return;
    }

    const feeKr = settings.lock_amount_kr;
    const platformFeeKr = Math.round(feeKr * 0.3 * 100) / 100;
    const ownerNetKr = Math.round((feeKr - platformFeeKr) * 100) / 100;
    const expiresAt = new Date(Date.now() + durationToMs(settings.duration));

    const unlock = await prisma.$transaction(async (tx) => {
      const payerWallet = await tx.wallets.findUnique({ where: { user_id: payerUserId } });
      if (!payerWallet || Number(payerWallet.kr_balance) < feeKr) {
        throw Object.assign(new Error(`Insufficient balance. Need ${feeKr} Kr to unlock this chat.`), { status: 402 });
      }
      await tx.wallets.update({
        where: { user_id: payerUserId },
        data: { kr_balance: { decrement: feeKr } },
      });
      const ownerUser = await tx.user.findUnique({ where: { id: ownerUserId }, select: { account_type: true } });
      const creditField = ownerUser?.account_type === 'BUSINESS' ? 'brand_ad_kr_balance' : 'kr_balance';
      await tx.wallets.upsert({
        where: { user_id: ownerUserId },
        update: { [creditField]: { increment: ownerNetKr }, updated_at: new Date() },
        create: {
          id: crypto.randomUUID(),
          user_id: ownerUserId,
          kr_balance: creditField === 'kr_balance' ? ownerNetKr : 0,
          brand_ad_kr_balance: creditField === 'brand_ad_kr_balance' ? ownerNetKr : 0,
          updated_at: new Date(),
        },
      });
      return tx.chat_lock_unlock.create({
        data: {
          id: crypto.randomUUID(),
          owner_user_id: ownerUserId,
          payer_user_id: payerUserId,
          paid_kr: feeKr,
          platform_fee_kr: platformFeeKr,
          owner_credited_kr: ownerNetKr,
          duration: settings.duration,
          expires_at: expiresAt,
        },
      });
    });

    res.status(201).json({
      unlocked: true,
      unlock,
      feeBreakdown: { paidKr: feeKr, platformFeeKr, ownerCreditedKr: ownerNetKr },
    });
  } catch (e: any) {
    res.status(e.status || 400).json({ error: e.message });
  }
});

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

// POST /api/v1/chat/:chatId/add-members — Group owner/admin adds one or more users directly
router.post('/:chatId/add-members', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const userIds: string[] = Array.isArray(req.body.userIds)
      ? req.body.userIds.map((id: any) => String(id).trim()).filter(Boolean)
      : req.body.userId
        ? [String(req.body.userId).trim()]
        : [];

    if (userIds.length === 0) {
      res.status(400).json({ error: 'Please provide at least one userId to add.' });
      return;
    }

    const actor = await prisma.chat_participant.findFirst({
      where: { chat_id: chatId, user_id: req.userId! },
    });
    if (!actor || actor.role !== 'admin') {
      res.status(403).json({ error: 'Only group owners/admins can add members.' });
      return;
    }

    const added: string[] = [];
    for (const uid of userIds) {
      await prisma.chat_participant.upsert({
        where: { chat_id_user_id: { chat_id: chatId, user_id: uid } },
        update: {},
        create: {
          id: crypto.randomUUID(),
          chat_id: chatId,
          user_id: uid,
          role: 'member',
        },
      });
      added.push(uid);
    }

    res.status(200).json({ success: true, addedCount: added.length, userIds: added });
  } catch (e: any) {
    res.status(400).json({ error: e.message || 'Failed to add members' });
  }
});
router.post('/:chatId/transfer-ownership', validateRequest(transferOwnershipSchema), ChatController.transferOwnership);
router.post('/:chatId/leave', ChatController.leaveGroup);

// POST /api/v1/chat/:chatId/report — Report a group (accessible to any member)
router.post('/:chatId/report', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const reason = String(req.body.reason || '').trim();
    const details = req.body.details ? String(req.body.details).trim().slice(0, 500) : null;
    if (!reason) {
      res.status(400).json({ error: 'Please provide a reason for reporting this group.' });
      return;
    }
    const report = await prisma.group_report.create({
      data: {
        id: crypto.randomUUID(),
        chat_id: chatId,
        reporter_id: req.userId!,
        reason: reason.slice(0, 120),
        details,
        status: 'OPEN',
      },
    });
    res.status(201).json({ success: true, report });
  } catch (e: any) {
    res.status(400).json({ error: e.message || 'Failed to submit report' });
  }
});

// ─── BAN / REMOVE WITH REASON & SINGLE APPEAL ─────────────────────────
router.post('/:chatId/ban-or-remove', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const targetId = String(req.body.userId || '');
    const action = req.body.action === 'BAN' ? 'BAN' : 'REMOVE';
    const reason = req.body.reason ? String(req.body.reason).trim().slice(0, 400) : null;

    const actor = await prisma.chat_participant.findFirst({ where: { chat_id: chatId, user_id: req.userId! } });
    if (!actor || actor.role !== 'admin') {
      res.status(403).json({ error: 'Only group owners/admins can remove or ban members.' });
      return;
    }
    if (!targetId || targetId === req.userId!) {
      res.status(400).json({ error: 'Invalid target user.' });
      return;
    }

    const record = await prisma.$transaction(async (tx) => {
      await tx.chat_participant.deleteMany({ where: { chat_id: chatId, user_id: targetId } });
      return tx.group_moderation_action.create({
        data: {
          id: crypto.randomUUID(),
          chat_id: chatId,
          target_id: targetId,
          moderator_id: req.userId!,
          action,
          reason,
          appeal_status: 'NONE',
          can_appeal: true,
        },
      });
    });

    res.status(201).json({ success: true, action: record });
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

// Affected user submits a single appeal
router.post('/:chatId/appeal', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const appealText = String(req.body.appealText || '').trim().slice(0, 600);
    if (!appealText) {
      res.status(400).json({ error: 'Please explain your appeal.' });
      return;
    }

    const latest = await prisma.group_moderation_action.findFirst({
      where: { chat_id: chatId, target_id: req.userId! },
      orderBy: { created_at: 'desc' },
    });
    if (!latest) {
      res.status(404).json({ error: 'No ban or removal record found for your account.' });
      return;
    }
    if (!latest.can_appeal || latest.appeal_status !== 'NONE') {
      res.status(403).json({ error: 'You have already used your one appeal for this action.' });
      return;
    }

    const updated = await prisma.group_moderation_action.update({
      where: { id: latest.id },
      data: { appeal_text: appealText, appeal_status: 'PENDING', appealed_at: new Date() },
    });
    res.status(200).json({ success: true, action: updated });
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

// Group admin views moderation actions & pending appeals
router.get('/:chatId/moderation-actions', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const actor = await prisma.chat_participant.findFirst({ where: { chat_id: chatId, user_id: req.userId! } });
    if (!actor || actor.role !== 'admin') {
      res.status(403).json({ error: 'Only group owners/admins can view moderation actions.' });
      return;
    }
    const items = await prisma.group_moderation_action.findMany({
      where: { chat_id: chatId },
      orderBy: { created_at: 'desc' },
    });
    res.status(200).json({ items });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

// Admin reviews an appeal: SUSTAIN (no more appeals) or UNBAN_REINSTATE (adds back; future ban allows new appeal)
router.post('/:chatId/moderation-actions/:actionId/review', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const actionId = String(req.params.actionId);
    const decision = req.body.decision === 'UNBAN_REINSTATE' ? 'UNBAN_REINSTATE' : 'SUSTAIN';

    const actor = await prisma.chat_participant.findFirst({ where: { chat_id: chatId, user_id: req.userId! } });
    if (!actor || actor.role !== 'admin') {
      res.status(403).json({ error: 'Only group owners/admins can review appeals.' });
      return;
    }

    const updated = await prisma.$transaction(async (tx) => {
      const row = await tx.group_moderation_action.findFirst({ where: { id: actionId, chat_id: chatId } });
      if (!row) throw Object.assign(new Error('Moderation action not found'), { status: 404 });

      if (decision === 'SUSTAIN') {
        return tx.group_moderation_action.update({
          where: { id: row.id },
          data: { appeal_status: 'SUSTAINED', can_appeal: false, reviewed_at: new Date() },
        });
      }

      await tx.chat_participant.upsert({
        where: { chat_id_user_id: { chat_id: chatId, user_id: row.target_id } },
        update: {},
        create: { id: crypto.randomUUID(), chat_id: chatId, user_id: row.target_id, role: 'member' },
      });
      return tx.group_moderation_action.update({
        where: { id: row.id },
        data: { appeal_status: 'REINSTATED', can_appeal: false, reviewed_at: new Date() },
      });
    });

    res.status(200).json({ success: true, action: updated });
  } catch (e: any) {
    res.status(e.status || 400).json({ error: e.message });
  }
});

// ─── SHAREABLE GROUP INVITE LINKS & PREVIEW CARD ──────────────────────
router.post('/:chatId/invite-link', async (req: AuthRequest, res: Response) => {
  try {
    const chatId = String(req.params.chatId);
    const actor = await prisma.chat_participant.findFirst({ where: { chat_id: chatId, user_id: req.userId! } });
    if (!actor || actor.role !== 'admin') {
      res.status(403).json({ error: 'Only group owners/admins can create invite links.' });
      return;
    }
    const existing = await prisma.group_invite_link.findFirst({ where: { chat_id: chatId, is_active: true } });
    const link = existing ?? (await prisma.group_invite_link.create({
      data: {
        code: crypto.randomBytes(6).toString('hex'),
        chat_id: chatId,
        created_by: req.userId!,
        is_active: true,
      },
    }));
    res.status(201).json({
      code: link.code,
      inviteUrl: `https://krietiva.app/g/${link.code}`,
    });
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

router.get('/invite/:code', async (req: AuthRequest, res: Response) => {
  try {
    const code = String(req.params.code);
    const link = await prisma.group_invite_link.findUnique({ where: { code } });
    if (!link || !link.is_active) {
      res.status(404).json({ error: 'Invite link not found or expired.' });
      return;
    }
    const chat = await prisma.chat.findUnique({
      where: { id: link.chat_id },
      include: {
        chat_participant: {
          include: { user: { select: { username: true, display_name: true } } },
        },
      },
    });
    if (!chat) {
      res.status(404).json({ error: 'Group not found.' });
      return;
    }
    const owner = chat.chat_participant.find((p) => p.role === 'admin')?.user;
    res.status(200).json({
      code: link.code,
      chatId: chat.id,
      name: chat.name,
      description: chat.description,
      avatarUrl: chat.avatar_url,
      ownerUsername: owner?.username ?? 'owner',
      membersCount: chat.chat_participant.length,
    });
  } catch (e: any) {
    res.status(500).json({ error: e.message });
  }
});

router.post('/invite/:code/join', async (req: AuthRequest, res: Response) => {
  try {
    const code = String(req.params.code);
    const userId = req.userId!;
    const link = await prisma.group_invite_link.findUnique({ where: { code } });
    if (!link || !link.is_active) {
      res.status(404).json({ error: 'Invite link not found or expired.' });
      return;
    }
    const latestBan = await prisma.group_moderation_action.findFirst({
      where: { chat_id: link.chat_id, target_id: userId, action: 'BAN' },
      orderBy: { created_at: 'desc' },
    });
    if (latestBan && latestBan.appeal_status !== 'REINSTATED') {
      res.status(403).json({
        error: `You are banned from this group.${latestBan.reason ? ` Reason: ${latestBan.reason}` : ''}`,
        canAppeal: latestBan.can_appeal && latestBan.appeal_status === 'NONE',
      });
      return;
    }
    await prisma.chat_participant.upsert({
      where: { chat_id_user_id: { chat_id: link.chat_id, user_id: userId } },
      update: {},
      create: { id: crypto.randomUUID(), chat_id: link.chat_id, user_id: userId, role: 'member' },
    });
    res.status(200).json({ joined: true, chatId: link.chat_id });
  } catch (e: any) {
    res.status(400).json({ error: e.message });
  }
});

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
