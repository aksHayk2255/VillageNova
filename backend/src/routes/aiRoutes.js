const express = require('express');
const { authenticate } = require('../middleware/authMiddleware');
const { authorizeRoles } = require('../middleware/roleMiddleware');
const { aiRateLimiter } = require('../middleware/rateLimitMiddleware');
const { uploadSingleAiImage } = require('../middleware/uploadMiddleware');

function createAiRoutes({
  aiController,
  authMiddleware = authenticate,
  rateLimiter = aiRateLimiter,
}) {
  const router = express.Router();

  router.post(
    '/generate-description',
    authMiddleware,
    authorizeRoles('SELLER', 'ADMIN'),
    rateLimiter,
    aiController.generateDescription
  );

  router.post('/chat', authMiddleware, rateLimiter, aiController.chat);

  router.post('/translate', authMiddleware, rateLimiter, aiController.translate);

  router.get(
    '/recommendations',
    authMiddleware,
    rateLimiter,
    aiController.recommendations
  );

  router.post(
    '/analyze-product-image',
    authMiddleware,
    authorizeRoles('SELLER', 'ADMIN'),
    rateLimiter,
    uploadSingleAiImage,
    aiController.analyzeProductImage
  );

  return router;
}

module.exports = {
  createAiRoutes,
};
