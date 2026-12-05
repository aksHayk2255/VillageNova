const { env, assertRequiredRuntimeEnv } = require('../src/config/env');
const { connectDatabase, disconnectDatabase } = require('../src/config/database');
const { User } = require('../src/models/User');
const { Product } = require('../src/models/Product');
const { seedKeralaCatalog } = require('../src/data/keralaCatalogSeed');

async function main() {
  assertRequiredRuntimeEnv();
  await connectDatabase(env.mongodbUri);

  const summary = await seedKeralaCatalog({
    userModel: User,
    productModel: Product,
  });

  console.log(
    `[VillageNova] Kerala Demo Catalogue Seed Complete: ` +
      `inserted=${summary.insertedProducts}, skippedExisting=${summary.skippedExisting}, ` +
      `createdDemoSellers=${summary.createdSellers}, totalDefined=${summary.totalCatalogEntries}`
  );

  await disconnectDatabase();
}

main().catch((err) => {
  console.error('[VillageNova] Kerala catalogue seed failed:', err.message);
  process.exit(1);
});
