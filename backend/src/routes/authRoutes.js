const express = require('express');
const { authRateLimiter } = require('../middleware/rateLimitMiddleware');

function createAuthRoutes({ authController, authenticate }) {
  const router = express.Router();

  router.post('/register', authRateLimiter, authController.register);
  router.post('/login', authRateLimiter, authController.login);
  router.get('/me', authenticate, authController.getMe);
  router.patch('/preferences', authenticate, authController.updatePreferences);
  router.post('/logout', authenticate, authController.logout);

  return router;
}

module.exports = {
  createAuthRoutes,
};
