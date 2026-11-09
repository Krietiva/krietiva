import { prisma } from '../../config/database.js';
import { ShopNotificationService } from './notifications.service.js';
import crypto from 'crypto';

// ReviewService and WishlistService removed - tables no longer exist after feature removal

export class CartService {

  static async addToCart(userId: string, data: {
    product_id: string; quantity?: number; bargainPrice?: number;
  }) {
    const product = await prisma.products.findUniqueOrThrow({ where: { id: data.product_id } });
    if (product.status !== 'active') throw new Error('Product not available');

    return prisma.cart_items.upsert({
      where: { user_id_product_id: { user_id: userId, product_id: data.product_id } },
      create: {
        id: crypto.randomUUID(),
        user_id: userId,
        product_id: data.product_id,
        quantity: data.quantity || 1,
        bargain_price: data.bargainPrice ? data.bargainPrice : undefined,
      },
      update: {
        quantity: data.quantity || 1,
        bargain_price: data.bargainPrice ? data.bargainPrice : undefined,
      },
      include: {
        products: {
          select: {
            id: true, title: true, image_urls: true, price_kr: true,
            wholesale_price: true, wholesale_min_qty: true, stock: true, status: true,
            user: { select: { id: true, username: true, display_name: true, avatar_url: true } }
          }
        }
      }
    });
  }

  static async getCart(userId: string) {
    const items = await prisma.cart_items.findMany({
      where: { user_id: userId },
      include: {
        products: {
          select: {
            id: true, title: true, image_urls: true, price_kr: true,
            wholesale_price: true, wholesale_min_qty: true, stock: true, status: true,
            user: { select: { id: true, username: true, display_name: true, avatar_url: true } }
          }
        }
      },
      orderBy: { added_at: 'desc' }
    });

    // Calculate totals
    let totalKr = 0;
    const formatted = items.map((item: any) => {
      const price = item.bargain_price
        ? Number(item.bargain_price)
        : (item.products.wholesale_price && item.quantity >= (item.products.wholesale_min_qty || 999))
          ? Number(item.products.wholesale_price)
          : Number(item.products.price_kr);
      const lineTotal = price * item.quantity;
      totalKr += lineTotal;

      return {
        id: item.id,
        product: {
          ...item.products,
          price_kr: Number(item.products.price_kr),
          wholesale_price: item.products.wholesale_price ? Number(item.products.wholesale_price) : null,
        },
        quantity: item.quantity,
        unitPrice: price,
        lineTotal,
        bargain_price: item.bargain_price ? Number(item.bargain_price) : null,
      };
    });

    return { items: formatted, totalKr, itemCount: items.length };
  }

  static async removeFromCart(userId: string, product_id: string) {
    await prisma.cart_items.delete({
      where: { user_id_product_id: { user_id: userId, product_id } }
    });
  }

  static async clearCart(userId: string) {
    await prisma.cart_items.deleteMany({ where: { user_id: userId } });
  }
}

export class GiftService {

  static async sendGift(senderId: string, data: {
    recipient_id: string; product_id: string; message?: string;
  }) {
    const product = await prisma.products.findUniqueOrThrow({ where: { id: data.product_id } });
    const sender = await prisma.user.findUniqueOrThrow({
      where: { id: senderId },
      select: { display_name: true, username: true }
    });

    const gift = await prisma.gifts.create({
      data: {
        id: crypto.randomUUID(),
        sender_id: senderId,
        recipient_id: data.recipient_id,
        product_id: data.product_id,
        message: data.message,
        amount_kr: product.price_kr,
        status: 'pending',
        escrow_status: 'held',
      }
    });

    await ShopNotificationService.notifyGiftReceived(
      data.recipient_id,
      sender.display_name || sender.username,
      product.title,
      data.message
    ).catch(() => {});

    return gift;
  }

  static async getReceivedGifts(userId: string) {
    return prisma.gifts.findMany({
      where: { recipient_id: userId },
      include: {
        user_gifts_sender_idTouser: { select: { id: true, username: true, display_name: true, avatar_url: true } },
      },
      orderBy: { created_at: 'desc' }
    });
  }

  static async getSentGifts(userId: string) {
    return prisma.gifts.findMany({
      where: { sender_id: userId },
      orderBy: { created_at: 'desc' }
    });
  }
}
