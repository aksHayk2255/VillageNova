const { env, assertRequiredRuntimeEnv } = require('./src/config/env');
const { connectDatabase } = require('./src/config/database');
const { configureCloudinary } = require('./src/config/cloudinary');
const { createApp } = require('./src/app');

async function startServer() {
  assertRequiredRuntimeEnv();
  await connectDatabase(env.mongodbUri);

  const cloudinaryReady = configureCloudinary();
  if (!cloudinaryReady) {
    console.warn(
      '[VillageNova] Cloudinary credentials are not set. Image uploads will fail until configured.'
    );
  }

  const app = createApp();
  app.listen(env.port, () => {
    console.log(`[VillageNova] API server listening on port ${env.port} (${env.nodeEnv})`);
  });
}

startServer().catch((err) => {
  console.error('[VillageNova] Failed to start server:', err.message);
  process.exit(1);
});
