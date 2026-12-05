const express = require('express');
const { authorizeRoles } = require('../middleware/roleMiddleware');

function createAnalyticsRoutes({ analyticsController, authenticate, rateLimiter }) {
  const router = express.Router();
  router.use(authenticate, authorizeRoles('SELLER'));
  router.get('/seller/overview', analyticsController.overview);
  router.get('/seller/demand-forecast', analyticsController.demandForecast);
  router.get('/seller/stock-recommendations', analyticsController.stockRecommendations);
  router.get('/seller/ai-recommendations', rateLimiter, analyticsController.aiRecommendations);
  return router;
}

module.exports = { createAnalyticsRoutes };
