const { env, assertRequiredRuntimeEnv } = require('../src/config/env');
const { connectDatabase, disconnectDatabase } = require('../src/config/database');
const { User } = require('../src/models/User');

async function main() {
  const email = process.env.ADMIN_EMAIL || process.argv[2];
  const password = process.env.ADMIN_PASSWORD || process.argv[3];
  const fullName = process.env.ADMIN_NAME || 'VillageNova Administrator';
  const village = process.env.ADMIN_VILLAGE || 'Thiruvananthapuram';
  const district = process.env.ADMIN_DISTRICT || 'Thiruvananthapuram';

  if (!email || !password || password.length < 6) {
    console.error('Usage: node scripts/createAdmin.js <email> <password(min 6 chars)>');
    process.exit(1);
  }

  assertRequiredRuntimeEnv();
  await connectDatabase(env.mongodbUri);

  const normalizedEmail = String(email).trim().toLowerCase();
  let admin = await User.findOne({ email: normalizedEmail });
  if (admin) {
    admin.role = 'ADMIN';
    admin.isActive = true;
    admin.password = password;
    await admin.save();
    console.log(`[VillageNova] Updated existing ADMIN user: ${normalizedEmail}`);
  } else {
    admin = await User.create({
      fullName,
      email: normalizedEmail,
      village,
      district,
      password,
      role: 'ADMIN',
      isActive: true,
    });
    console.log(`[VillageNova] Created ADMIN user: ${normalizedEmail} (id=${admin.id})`);
  }

  await disconnectDatabase();
}

main().catch((err) => {
  console.error('[VillageNova] Admin seed failed:', err.message);
  process.exit(1);
});
