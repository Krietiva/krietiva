import 'dotenv/config';
import crypto from 'crypto';
import { prisma } from '../src/config/database.js';

async function main() {
  const owner = await prisma.user.findFirst({
    orderBy: { created_at: 'asc' },
    select: { id: true, username: true, country: true, currency: true },
  });

  if (!owner) {
    throw new Error('No users found in database. Create a user account first.');
  }

  // 1. Trial Challenge (2,000 Kr prize pool)
  const existingChallenge = await prisma.contest.findFirst({
    where: { title: 'Krietiva Trial Creative Challenge' },
  });

  if (!existingChallenge) {
    const contestId = crypto.randomUUID();
    const deadline = new Date(Date.now() + 14 * 24 * 60 * 60 * 1000);
    await prisma.contest.create({
      data: {
        id: contestId,
        creator_id: owner.id,
        title: 'Krietiva Trial Creative Challenge',
        description: 'Demo challenge: share a short 15–30s creative clip showcasing your talent. Top entry wins 2,000 Kr!',
        media_type: 'VIDEO',
        category: 'Creative',
        prize_total_kr: 2000,
        platform_fee_kr: 600,
        max_winners: 1,
        judging_criteria: 'COMBINATION',
        sponsor_name: 'Krietiva Demo',
        deadline,
        status: 'ACTIVE',
        contest_action: {
          create: [
            {
              id: crypto.randomUUID(),
              action_type: 'CUSTOM',
              target_url: 'https://krietiva.app',
              label: 'Share your entry on social media',
              sort_order: 0,
            },
          ],
        },
        contest_prize_distributions: {
          create: [
            {
              id: crypto.randomUUID(),
              rank: 1,
              percentage: 100,
            },
          ],
        },
      },
    });
    console.log(`✅ Created trial Challenge: ${contestId}`);
  } else {
    console.log(`ℹ️ Trial Challenge already exists: ${existingChallenge.id}`);
  }

  // 2. Demo Product (Electronics)
  const existingProduct = await prisma.products.findFirst({
    where: { title: 'Krietiva Demo Studio Microphone' },
  });

  if (!existingProduct) {
    const productId = crypto.randomUUID();
    await prisma.$transaction(async (tx) => {
      await tx.products.create({
        data: {
          id: productId,
          seller_id: owner.id,
          title: 'Krietiva Demo Studio Microphone',
          description: 'Plug-and-play USB condenser microphone ideal for creators, podcasts, and livestreams. Demo listing.',
          image_urls: ['https://images.unsplash.com/photo-1590602847861-f357a9332bbc?w=800'],
          price_kr: 1500,
          currency: owner.currency || 'KES',
          local_price: 1500,
          category: 'ELECTRONICS',
          subcategory: 'Audio',
          condition: 'NEW',
          brand: 'Krietiva Gear',
          location: owner.country || 'Kenya',
          stock: 10,
          updated_at: new Date(),
        },
      });
      await tx.electronics_details.create({
        data: {
          id: crypto.randomUUID(),
          product_id: productId,
          model: 'KM-USB1',
          warranty_months: 12,
        } as any,
      });
    });
    console.log(`✅ Created demo Product: ${productId}`);
  } else {
    console.log(`ℹ️ Demo Product already exists: ${existingProduct.id}`);
  }
}

main()
  .catch((err) => {
    console.error('Seed error:', err);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
