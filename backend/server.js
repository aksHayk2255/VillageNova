const { env, assertRequiredRuntimeEnv } = require('./src/config/env');
const { connectDatabase, disconnectDatabase } = require('./src/config/database');
const { configureCloudinary } = require('./src/config/cloudinary');
const { createApp } = require('./src/app');

function isGeminiConfigured() {
  const key = String(env.gemini.apiKey || '').trim().toLowerCase();
  return Boolean(key && key !== 'your_gemini_api_key' && !key.startsWith('replace_with_'));
}

async function startServer() {
  assertRequiredRuntimeEnv();
  await connectDatabase(env.mongodbUri);

  const cloudinaryReady = configureCloudinary();
  if (!cloudinaryReady) {
    console.warn(
      '[VillageNova] Cloudinary credentials are not set. Image uploads will fail until configured.'
    );
  }

  if (!isGeminiConfigured()) {
    console.warn(
      '[VillageNova] GEMINI_API_KEY is not set. AI endpoints will return 503 until configured.'
    );
  }

  const app = createApp();
  const server = app.listen(env.port, () => {
    console.log(`[VillageNova] API server listening on port ${env.port} (${env.nodeEnv})`);
  });

  const shutdown = async (signal) => {
    console.log(`[VillageNova] Received ${signal}. Shutting down gracefully...`);
    server.close(async () => {
      try {
        await disconnectDatabase();
        process.exit(0);
      } catch (err) {
        console.error('[VillageNova] Error during database disconnect:', err.message);
        process.exit(1);
      }
    });
  };

  process.on('SIGTERM', () => shutdown('SIGTERM'));
  process.on('SIGINT', () => shutdown('SIGINT'));
}

startServer().catch((err) => {
  console.error('[VillageNova] Failed to start server:', err.message);
  process.exit(1);
});
