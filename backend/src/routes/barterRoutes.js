const express = require('express');
const { authenticate, optionalAuthenticate } = require('../middleware/authMiddleware');
const { uploadProductImages } = require('../middleware/uploadMiddleware');
const { writeRateLimiter } = require('../middleware/rateLimitMiddleware');

function createBarterRoutes({
  barterController,
  authMiddleware = authenticate,
  optionalAuthMiddleware = optionalAuthenticate,
}) {
  const router = express.Router();

  router.get('/products', optionalAuthMiddleware, barterController.listBarterProducts);
  router.get('/my-products', authMiddleware, barterController.listMyProducts);
  router.post('/my-products', authMiddleware, writeRateLimiter, uploadProductImages, barterController.createMyProduct);

  router.post('/requests', authMiddleware, writeRateLimiter, uploadProductImages, barterController.createRequest);
  router.get('/requests/sent', authMiddleware, barterController.getSentRequests);
  router.get('/requests/received', authMiddleware, barterController.getReceivedRequests);
  router.get('/requests/:id', authMiddleware, barterController.getRequestById);

  router.patch('/requests/:id/accept', authMiddleware, barterController.acceptRequest);
  router.patch('/requests/:id/reject', authMiddleware, barterController.rejectRequest);
  router.patch('/requests/:id/cancel', authMiddleware, barterController.cancelRequest);
  router.post('/requests/:id/counter-offer', authMiddleware, barterController.sendCounterOffer);
  router.patch('/requests/:id/respond-counter', authMiddleware, barterController.respondToCounterOffer);
  router.patch('/requests/:id/coordinate', authMiddleware, barterController.updateCoordination);
  router.patch('/requests/:id/complete', authMiddleware, barterController.completeRequest);
  router.patch('/requests/:id/flag', authMiddleware, barterController.flagRequest);

  return router;
}

module.exports = {
  createBarterRoutes,
};
