const express = require('express');
const { authorizeRoles } = require('../middleware/roleMiddleware');
const { writeRateLimiter } = require('../middleware/rateLimitMiddleware');

function createAdminRoutes({ riskFlagController, adminController = null, authenticate }) {
  const router = express.Router();
  router.use(authenticate, authorizeRoles('ADMIN'), writeRateLimiter);

  // Risk flags (Phase 11 + Phase 13 escalation)
  router.get('/risk-flags', riskFlagController.list);
  router.patch('/risk-flags/:id/review', riskFlagController.review);
  router.patch('/risk-flags/:id/dismiss', riskFlagController.dismiss);
  if (typeof riskFlagController.escalate === 'function') {
    router.patch('/risk-flags/:id/escalate', riskFlagController.escalate);
  }

  if (adminController) {
    // Dashboard & Analytics (Phase 13)
    router.get('/dashboard', adminController.getDashboard);
    router.get('/analytics', adminController.getAnalytics);
    router.get('/reports/export', adminController.exportReport);
    router.get('/notifications', adminController.listNotifications);
    router.get('/audit-logs', adminController.listAuditLogs);

    // User Management
    router.get('/users', adminController.listUsers);
    router.get('/users/:id', adminController.getUserDetails);
    router.patch('/users/:id/status', adminController.updateUserStatus);

    // Product Moderation
    router.get('/products', adminController.listProducts);
    router.patch('/products/:id/approve', adminController.approveProduct);
    router.patch('/products/:id/reject', adminController.rejectProduct);
    router.patch('/products/:id/remove', adminController.removeProduct);

    // Order Monitoring
    router.get('/orders', adminController.listOrders);

    // Barter Monitoring & Dispute Resolution
    router.get('/barter', adminController.listBarter);
    router.post('/barter/:id/notes', adminController.addBarterNote);
    router.patch('/barter/:id/resolve', adminController.resolveBarterDispute);
  }

  return router;
}

module.exports = { createAdminRoutes };
