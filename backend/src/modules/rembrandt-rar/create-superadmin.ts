import { prisma } from '../../config/database.js';
import bcrypt from 'bcrypt';
import crypto from 'crypto';


async function main() {
  const email = process.env.SUPER_ADMIN_EMAIL || 'admin@krietiva.com';
  const username = process.env.SUPER_ADMIN_USERNAME || 'krietiva_admin';
  const password = process.env.SUPER_ADMIN_PASSWORD || 'RembrandtRAR2026!';

  try {
    const existing = await prisma.user.findFirst({
      where: { OR: [{ email }, { username }] }
    });

    if (existing) {
      await prisma.user.update({
        where: { id: existing.id },
        data: {
          account_type: 'SUPER_ADMIN',
          is_admin: true,
          is_verified: true,
          updated_at: new Date(),
        },
      });
      await prisma.admin_profile.upsert({
        where: { user_id: existing.id },
        update: { role: 'SUPER_ADMIN', updated_at: new Date() },
        create: {
          id: crypto.randomUUID(),
          user_id: existing.id,
          role: 'SUPER_ADMIN',
          updated_at: new Date(),
        }
      });
      console.log(`Updated existing super admin: ${existing.email} (${existing.username})`);
      return;
    }

    const salt = await bcrypt.genSalt(10);
    const hashedPassword = await bcrypt.hash(password, salt);

    const user = await prisma.user.create({
      data: {
        id: crypto.randomUUID(),
        email,
        username,
        first_name: 'Super',
        last_name: 'Admin',
        display_name: 'Super Admin',
        country: 'KE',
        currency: 'KES',
        password_hash: hashedPassword,
        is_verified: true,
        is_admin: true,
        account_type: 'SUPER_ADMIN',
        updated_at: new Date(),
        admin_profile: {
          create: {
            id: crypto.randomUUID(),
            role: 'SUPER_ADMIN',
            updated_at: new Date(),
          }
        }
      } as any
    });
    console.log(`Created super admin: ${user.email} (${user.username})`);

  } catch (err) {
    console.error('Error creating super admin:', err);
  } finally {
    await prisma.$disconnect();
  }
}

main();
