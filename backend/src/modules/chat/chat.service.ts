import { prisma } from '../../config/database.js';
import { io } from '../../shared/gateway/socket.js';
import { WalletService } from '../wallet/wallet.service.js';
import { v4 as uuidv4 } from 'uuid';
import { lockedChatTaskService } from '../../services/compliance/lockedChatTask.service.js';
import crypto from 'crypto';

export class ChatService {
  /**
   * Transform chat object from database format to API format
   */
  private static transformChat(chat: any) {
    return {
      id: chat.id,
      type: chat.type,
      name: chat.name,
      description: chat.description,
      avatarUrl: chat.avatar_url,
      unreadCount: chat.unreadCount !== undefined ? chat.unreadCount : 0,
      participants: chat.chat_participant?.map((p: any) => ({
        id: p.id,
        chatId: p.chat_id,
        userId: p.user_id,
        role: p.role,
        joinedAt: p.created_at.toISOString(),
        lastRead: p.lastRead.toISOString(),
        user: p.user ? {
          id: p.user.id,
          username: p.user.username,
          displayName: p.user.display_name,
          avatarUrl: p.user.avatar_url
        } : null
      })) || [],
      messages: chat.messages?.map((m: any) => ({
        id: m.id,
        chatId: m.chat_id,
        senderId: m.sender_id,
        payload: m.payload,
        mediaUrl: m.media_url,
        mediaType: m.media_type,
        isSystemEvent: m.is_system_event,
        status: m.status,
        createdAt: m.created_at.toISOString(),
        sender: m.user_messages_sender_idTouser ? {
          id: m.user_messages_sender_idTouser.id,
          username: m.user_messages_sender_idTouser.username,
          displayName: m.user_messages_sender_idTouser.display_name,
          avatarUrl: m.user_messages_sender_idTouser.avatar_url
        } : null
      })) || [],
      createdAt: chat.created_at.toISOString(),
      updatedAt: chat.updated_at.toISOString()
    };
  }

  /**
   * Get a single chat by ID
   */
  static async getChatById(userId: string, chat_id: string) {
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
        messages: { orderBy: { created_at: 'desc' }, take: 1,
          include: { user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } } }
        },
      },
    });

    if (!chat) throw new Error('Chat not found');

    const isParticipant = chat.chat_participant.some((p: any) => p.user_id === userId);
    if (!isParticipant) throw new Error('Not authorized');

    return this.transformChat(chat);
  }

  /**
   * Create or fetch existing Direct Chat
   */
  static async createDirectChat(userId: string, recipient_id: string) {
    // Allow self-chat
    // if (userId === recipientId) {
    //   throw new Error('Cannot create chat with yourself');
    // }

    // Check if a direct chat already exists between these two users (or self-chat)
    const isSelfChat = userId === recipient_id;
    const existingChat = await prisma.chat.findFirst({
      where: isSelfChat
        ? {
            type: 'DIRECT',
            AND: [
              { chat_participant: { some: { user_id: userId } } },
              { chat_participant: { every: { user_id: userId } } },
            ],
          }
        : {
            type: 'DIRECT',
            AND: [
              { chat_participant: { some: { user_id: userId } } },
              { chat_participant: { some: { user_id: recipient_id } } },
            ],
          },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
        messages: { orderBy: { created_at: 'desc' }, take: 1 },
      },
    });

    if (existingChat) return this.transformChat(existingChat);

    // Create new direct chat (including self-chat)
    const participantIds = userId === recipient_id ? [userId] : [userId, recipient_id];
    
    const newChat = await prisma.chat.create({
      data: {
        id: uuidv4(),
        type: 'DIRECT',
        updated_at: new Date(),
        chat_participant: {
          createMany: {
            data: participantIds.map(id => ({ 
              id: uuidv4(),
              user_id: id,
              role: 'member' 
            })),
          },
        },
      },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
        messages: { orderBy: { created_at: 'desc' }, take: 1 },
      },
    });

    // Broadcast new chat to user(s) in real-time
    io.to(`user:${userId}`).emit('chat:new_chat', newChat);
    if (userId !== recipient_id) {
      io.to(`user:${recipient_id}`).emit('chat:new_chat', newChat);
    }

    return this.transformChat(newChat);
  }

  /**
   * Create a Group Chat
   */
  static async createGroupChat(userId: string, name: string, description: string, participantIds: string[] = []) {
    if (!description || description.trim().length === 0) {
      throw new Error('Description is required');
    }

    const allParticipantIds = Array.from(new Set([userId, ...participantIds]));

    const chat = await prisma.chat.create({
      data: {
        id: uuidv4(),
        type: 'GROUP',
        name,
        description,
        updated_at: new Date(),
        chat_participant: {
          createMany: {
            data: allParticipantIds.map((id: any) => ({
              id: uuidv4(),
              user_id: id,
              role: id === userId ? 'admin' : 'member',
            })),
          },
        },
      },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
      },
    });

    // Optionally broadcast via Socket that these users were added
    allParticipantIds.forEach((pid: any) => {
      io.to(`user:${pid}`).emit('chat:new_chat', chat);
    });

    return this.transformChat(chat);
  }

  /**
   * Fetch all chats for a user
   */
  static async getChats(userId: string, page: number = 1, limit: number = 20, unreadOnly: boolean = false) {
    const skip = (page - 1) * limit;

    const chats = await prisma.chat.findMany({
      where: { chat_participant: { some: { user_id: userId } } },
      include: {
        chat_participant: { 
          include: { 
            user: { 
              select: { 
                id: true, 
                username: true, 
                display_name: true, 
                avatar_url: true 
              } 
            } 
          } 
        },
        messages: { 
          orderBy: { created_at: 'desc' }, 
          take: 1,
          include: {
            user_messages_sender_idTouser: {
              select: {
                id: true,
                username: true,
                display_name: true,
                avatar_url: true
              }
            }
          }
        },
      },
      orderBy: { updated_at: 'desc' },
      skip,
      take: limit,
    });

    const resultChats = [];
    for (const chat of chats) {
      const participant = chat.chat_participant.find((p: any) => p.user_id === userId);
      const lastRead = participant?.lastRead || new Date(0);

      const unreadCount = await prisma.messages.count({
        where: {
          chat_id: chat.id,
          sender_id: { not: userId },
          created_at: { gt: lastRead },
        },
      });

      const transformed = this.transformChat({ ...chat, unreadCount });
      if (!unreadOnly || unreadCount > 0) {
        resultChats.push(transformed);
      }
    }

    return resultChats;
  }

  /**
   * Send a message
   * Wave 3 Task 6.4: Check locked chat access before allowing messages
   */
  static async sendMessage(
    senderId: string,
    chat_id: string,
    payload: string,
    mediaUrl?: string,
    mediaType?: string,
    thumbnailUrl?: string,
    replyToId?: string,
    forwardedFromId?: string
  ) {
    // Ensure sender is participant
    const isParticipant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: senderId } },
    });

    if (!isParticipant) {
      throw new Error('Not authorized to send message in this chat');
    }

    // Wave 3 Task 6.4: Check locked chat access for DIRECT chats
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: { chat_participant: true }
    });

    if (chat && chat.type === 'DIRECT' && chat.chat_participant.length === 2) {
      // Find the other participant (potential creator)
      const otherParticipant = chat.chat_participant.find(p => p.user_id !== senderId);

      if (otherParticipant) {
        const accessCheck = await lockedChatTaskService.canUserMessageCreator(senderId, otherParticipant.user_id);

        if (!accessCheck.canMessage) {
          throw new Error(
            `Chat is locked. Unlock fee: ${accessCheck.unlockFeeKr} Rc. Please unlock chat with a task to message this creator.`
          );
        }
      }
    }

    // Sanitize payload
    const sanitizedPayload = payload.trim().substring(0, 10000);

    // Validate media URL if provided
    if (mediaUrl) {
      const { validateMediaUrl } = await import('../../utils/media-validator.js');
      const validation = validateMediaUrl(mediaUrl);
      
      if (!validation.isValid) {
        throw new Error(validation.error || 'Invalid media URL');
      }
      
      // Use sanitized URL
      mediaUrl = validation.sanitizedUrl;
    }

    const message = await prisma.messages.create({
      data: {
        id: uuidv4(),
        chat_id,
        sender_id: senderId,
        payload: sanitizedPayload,
        media_url: mediaUrl,
        media_type: mediaType,
        ...(replyToId && { reply_to_id: replyToId }),
        ...(forwardedFromId && { forwarded_from_id: forwardedFromId }),
        status: 'sent',
      },
      include: {
        user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
        user_messages_forwarded_from_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
    });

    // Update replies count if this is a reply
    if (replyToId) {
      await prisma.messages.update({
        where: { id: replyToId },
        data: { replies_count: { increment: 1 } }
      });
    }

    // Update chat's updatedAt for sorting and fetch updated chat with latest message
    const updatedChat = await prisma.chat.update({
      where: { id: chat_id },
      data: { updated_at: new Date() },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
        messages: { orderBy: { created_at: 'desc' }, take: 1 },
      },
    });

    // Find all participants to broadcast message via WebSocket
    const participants = await prisma.chat_participant.findMany({
      where: { chat_id },
      select: { user_id: true },
    });

    // Format message as camelCase for mobile client
    const formattedMessage = {
      id: message.id,
      chatId: message.chat_id,
      senderId: message.sender_id,
      payload: message.payload,
      mediaUrl: message.media_url,
      mediaType: message.media_type,
      isSystemEvent: message.is_system_event,
      status: message.status,
      replyToId: message.reply_to_id,
      forwardedFromId: message.forwarded_from_id,
      createdAt: message.created_at.toISOString(),
      sender: message.user_messages_sender_idTouser ? {
        id: message.user_messages_sender_idTouser.id,
        username: message.user_messages_sender_idTouser.username,
        displayName: message.user_messages_sender_idTouser.display_name,
        avatarUrl: message.user_messages_sender_idTouser.avatar_url
      } : null
    };

    participants.forEach((p: any) => {
      // Emit new message to each user's secure channel
      io.to(`user:${p.user_id}`).emit('chat:new_message', formattedMessage);
      
      // Emit updated chat to refresh chat list in real-time
      io.to(`user:${p.user_id}`).emit('chat:updated', this.transformChat(updatedChat));
    });

    return message;
  }

  /**
   * Delete a message (only sender can delete)
   */
  static async deleteMessage(userId: string, messageId: string) {
    const message = await prisma.messages.findUnique({
      where: { id: messageId },
      include: { chat: { include: { chat_participant: true } } },
    });

    if (!message) {
      throw new Error('Message not found');
    }

    if (message.sender_id !== userId) {
      throw new Error('Only the sender can delete this message');
    }

    await prisma.messages.delete({ where: { id: messageId } });

    // Broadcast deletion to all participants
    if (message.chat) {
      message.chat.chat_participant.forEach((p: any) => {
        io.to(`user:${p.user_id}`).emit('chat:message_deleted', {
          chat_id: message.chat_id,
          messageId,
        });
      });
    }

    return { success: true, message: 'Message deleted' };
  }

  /**
   * Forward a message to another chat
   */
  static async forwardMessage(
    userId: string,
    messageId: string,
    targetChatId: string
  ) {
    // Get original message
    const originalMessage = await prisma.messages.findUnique({
      where: { id: messageId },
      include: {
        user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
    });

    if (!originalMessage) {
      throw new Error('Message not found');
    }

    // Verify user is participant in target chat
    const isParticipant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id: targetChatId, user_id: userId } },
    });

    if (!isParticipant) {
      throw new Error('Not authorized to send message in this chat');
    }

    // Create forwarded message
    const forwardedMessage = await prisma.messages.create({
      data: {
        id: uuidv4(),
        chat_id: targetChatId,
        sender_id: userId,
        payload: originalMessage.payload,
        media_url: originalMessage.media_url,
        media_type: originalMessage.media_type,
        forwarded_from_id: originalMessage.sender_id,
        status: 'sent',
      },
      include: {
        user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
        user_messages_forwarded_from_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
    });

    // Update chat's updatedAt
    const updatedChat = await prisma.chat.update({
      where: { id: targetChatId },
      data: { updated_at: new Date() },
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
        messages: { orderBy: { created_at: 'desc' }, take: 1 },
      },
    });

    // Broadcast to target chat participants
    const participants = await prisma.chat_participant.findMany({
      where: { chat_id: targetChatId },
      select: { user_id: true },
    });

    participants.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:new_message', forwardedMessage);
      io.to(`user:${p.user_id}`).emit('chat:updated', updatedChat);
    });

    return forwardedMessage;
  }

  /**
   * Fetch messages for a chat
   */
  static async getMessages(userId: string, chat_id: string, page: number = 1, limit: number = 50) {
    // Ensure user is participant
    const isParticipant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
    });

    if (!isParticipant) {
      throw new Error('Not authorized to view messages in this chat');
    }

    const skip = (page - 1) * limit;

    return prisma.messages.findMany({
      where: { chat_id },
      include: {
        user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
        user_messages_forwarded_from_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
      orderBy: { created_at: 'desc' },
      skip,
      take: limit,
    });
  }

  /**
   * Send a tip in a chat (direct or group).
   */
  static async sendTipInChat(
    senderId: string,
    chat_id: string,
    recipient_id: string,
    amount_kr: number,
    currency: string
  ) {
    // Verify sender is participant
    const isParticipant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: senderId } },
    });
    if (!isParticipant) {
      throw new Error('Not authorized to send tips in this chat');
    }

    // Verify recipient is participant
    const recipientParticipant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: recipient_id } },
    });
    if (!recipientParticipant) {
      throw new Error('Recipient is not in this chat');
    }

    // Execute tip via WalletService
    const tipResult = await WalletService.sendTip(senderId, recipient_id, amount_kr, currency);

    // Send system message about the tip
    const sender = await prisma.user.findUnique({
      where: { id: senderId },
      select: { display_name: true },
    });
    const recipient = await prisma.user.findUnique({
      where: { id: recipient_id },
      select: { display_name: true },
    });

    const message = await prisma.messages.create({
      data: {
        id: uuidv4(),
        chat_id,
        sender_id: senderId,
        payload: `💸 ${sender?.display_name} tipped ${recipient?.display_name} ${amount_kr} Rc!`,
        is_system_event: true,
        status: 'sent',
      },
      include: {
        user_messages_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
    });

    // Broadcast to chat participants
    const participants = await prisma.chat_participant.findMany({
      where: { chat_id },
      select: { user_id: true },
    });

    participants.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:tip_sent', {
        message,
        tip_amount: amount_kr,
        sender_id: senderId,
        recipient_id,
      });
    });

    return { success: true, tipResult, message };
  }

  /**
   * Update group chat details (name, description, avatarUrl)
   * Only admins can update
   */
  static async updateGroupChat(
    userId: string,
    chat_id: string,
    updates: { name?: string; description?: string; avatarUrl?: string | null }
  ) {
    // Verify chat exists and is a group
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: { chat_participant: true },
    });

    if (!chat) {
      throw new Error('Chat not found');
    }

    if (chat.type !== 'GROUP') {
      throw new Error('Can only update group chats');
    }

    // Verify user is admin
    const participant = chat.chat_participant.find(p => p.user_id === userId);
    if (!participant || participant.role !== 'admin') {
      throw new Error('Only admins can update group details');
    }

    // Update chat
    const prismaData: any = { updated_at: new Date() };
    if (updates.name !== undefined) prismaData.name = updates.name;
    if (updates.description !== undefined) prismaData.description = updates.description;
    if (updates.avatarUrl !== undefined) prismaData.avatar_url = updates.avatarUrl;

    const updatedChat = await prisma.chat.update({
      where: { id: chat_id },
      data: prismaData,
      include: {
        chat_participant: { include: { user: { select: { id: true, username: true, display_name: true, avatar_url: true } } } },
      },
    });

    // Broadcast update to all participants
    chat.chat_participant.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:updated', updatedChat);
    });

    return this.transformChat(updatedChat);
  }

  /**
   * Manage group member (promote, demote, kick)
   * Only admins can manage members
   */
  static async manageMember(
    userId: string,
    chat_id: string,
    targetUserId: string,
    action: 'promote' | 'demote' | 'kick'
  ) {
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: { chat_participant: true },
    });

    if (!chat || chat.type !== 'GROUP') {
      throw new Error('Group not found');
    }

    const requester = chat.chat_participant.find(p => p.user_id === userId);
    if (!requester || requester.role !== 'admin') {
      throw new Error('Only admins can manage members');
    }

    const target = chat.chat_participant.find(p => p.user_id === targetUserId);
    if (!target) {
      throw new Error('User is not a member of this group');
    }

    // Protect the group owner (earliest-joined admin) from being kicked or demoted by another admin
    const adminsSorted = chat.chat_participant
      .filter(p => p.role === 'admin')
      .sort((a, b) => new Date(a.created_at).getTime() - new Date(b.created_at).getTime());
    const owner = adminsSorted[0];
    if (owner && targetUserId === owner.user_id && userId !== owner.user_id) {
      throw new Error('Admins cannot remove or demote the group owner');
    }

    if (action === 'kick') {
      await prisma.chat_participant.delete({
        where: { chat_id_user_id: { chat_id, user_id: targetUserId } },
      });

      // Broadcast member removed
      chat.chat_participant.forEach((p: any) => {
        io.to(`user:${p.user_id}`).emit('chat:member_removed', {
          chat_id,
          user_id: targetUserId,
        });
      });

      return { success: true, message: 'Member removed' };
    }

    const newRole = action === 'promote' ? 'admin' : 'member';
    await prisma.chat_participant.update({
      where: { chat_id_user_id: { chat_id, user_id: targetUserId } },
      data: { role: newRole },
    });

    // Broadcast role change
    chat.chat_participant.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:member_role_changed', {
        chat_id,
        user_id: targetUserId,
        newRole,
      });
    });

    return { success: true, message: `Member ${action}d successfully` };
  }

  /**
   * Transfer group ownership
   * Only current admin can transfer
   */
  static async transferOwnership(
    userId: string,
    chat_id: string,
    newOwnerId: string
  ) {
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: { chat_participant: true },
    });

    if (!chat || chat.type !== 'GROUP') {
      throw new Error('Group not found');
    }

    const currentOwner = chat.chat_participant.find(p => p.user_id === userId);
    if (!currentOwner || currentOwner.role !== 'admin') {
      throw new Error('Only the owner can transfer ownership');
    }

    const newOwner = chat.chat_participant.find(p => p.user_id === newOwnerId);
    if (!newOwner) {
      throw new Error('New owner is not a member of this group');
    }

    // Demote current owner to member
    await prisma.chat_participant.update({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
      data: { role: 'member' },
    });

    // Promote new owner to admin
    await prisma.chat_participant.update({
      where: { chat_id_user_id: { chat_id, user_id: newOwnerId } },
      data: { role: 'admin' },
    });

    // Broadcast ownership transfer
    chat.chat_participant.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:ownership_transferred', {
        chat_id,
        oldOwnerId: userId,
        newOwnerId,
      });
    });

    return { success: true, message: 'Ownership transferred successfully' };
  }

  /**
   * Leave group
   */
  static async leaveGroup(userId: string, chat_id: string) {
    const chat = await prisma.chat.findUnique({
      where: { id: chat_id },
      include: { chat_participant: true },
    });

    if (!chat || chat.type !== 'GROUP') {
      throw new Error('Group not found');
    }

    const participant = chat.chat_participant.find(p => p.user_id === userId);
    if (!participant) {
      throw new Error('You are not a member of this group');
    }

    // If user is the only admin, prevent leaving
    const admins = chat.chat_participant.filter((p: any) => p.role === 'admin');
    if (admins.length === 1 && participant.role === 'admin') {
      throw new Error('Transfer ownership before leaving the group');
    }

    await prisma.chat_participant.delete({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
    });

    // Broadcast member left
    chat.chat_participant.forEach((p: any) => {
      if (p.user_id !== userId) {
        io.to(`user:${p.user_id}`).emit('chat:member_left', {
          chat_id,
          user_id: userId,
        });
      }
    });

    return { success: true, message: 'You have left the group' };
  }

  /**
   * Mark messages as read
   */
  static async markAsRead(userId: string, chat_id: string) {
    const participant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
    });

    if (!participant) {
      throw new Error('Not a participant in this chat');
    }

    await prisma.chat_participant.update({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
      data: { lastRead: new Date() },
    });

    // Notify user's socket room that chat is read
    io.to(`user:${userId}`).emit('chat:read', { chatId: chat_id });

    return { success: true, message: 'Messages marked as read' };
  }

  /**
   * Send typing indicator
   */
  static async sendTypingIndicator(userId: string, chat_id: string, isTyping: boolean) {
    // Verify user is participant
    const participant = await prisma.chat_participant.findUnique({
      where: { chat_id_user_id: { chat_id, user_id: userId } },
    });

    if (!participant) {
      throw new Error('Not a participant in this chat');
    }

    // Get user info
    const user = await prisma.user.findUnique({
      where: { id: userId },
      select: { id: true, username: true, display_name: true, avatar_url: true },
    });

    // Get all participants except the sender
    const participants = await prisma.chat_participant.findMany({
      where: { chat_id, user_id: { not: userId } },
      select: { user_id: true },
    });

    // Broadcast typing indicator to other participants (not to self)
    participants.forEach((p: any) => {
      io.to(`user:${p.user_id}`).emit('chat:typing', {
        chat_id,
        user_id: userId,
        user,
        isTyping,
      });
    });

    return { success: true };
  }

  /**
   * Search for users to start a chat with
   */
  static async searchUsers(query: string) {
    if (!query || query.length < 2) {
      return [];
    }

    const users = await prisma.user.findMany({
      where: {
        OR: [
          { username: { contains: query, mode: 'insensitive' } },
          { display_name: { contains: query, mode: 'insensitive' } },
          { first_name: { contains: query, mode: 'insensitive' } },
          { last_name: { contains: query, mode: 'insensitive' } }
        ]
      },
      take: 20,
      select: {
        id: true,
        username: true,
        display_name: true,
        avatar_url: true,
        is_verified: true
      }
    });

    return users.map((u: any) => ({
      id: u.id,
      username: u.username,
      display_name: u.display_name,
      avatar_url: u.avatar_url,
      is_verified: u.is_verified || false,
      is_lovers: false
    }));
  }

  /**
   * Search for groups by name
   */
  static async searchGroups(query: string) {
    if (!query || query.length < 2) {
      return [];
    }

    const groups = await prisma.chat.findMany({
      where: {
        type: 'GROUP',
        name: {
          contains: query,
          mode: 'insensitive'
        }
      },
      take: 20,
      include: {
        chat_participant: {
          include: {
            user: {
              select: {
                id: true,
                username: true,
                display_name: true,
                avatar_url: true
              }
            }
          }
        }
      }
    });

    return groups.map(this.transformChat);
  }
}
