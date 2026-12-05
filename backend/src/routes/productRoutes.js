const express = require('express');
const { authorizeRoles } = require('../middleware/roleMiddleware');
const { uploadProductImages } = require('../middleware/uploadMiddleware');
const { writeRateLimiter } = require('../middleware/rateLimitMiddleware');

function createProductRoutes({ productController, authenticate, optionalAuthenticate }) {
  const router = express.Router();

  // Seller-specific routes MUST be registered before "/:id"
  router.get(
    '/seller/my-products',
    authenticate,
    authorizeRoles('SELLER'),
    productController.listMyProducts
  );

  router.get('/', productController.listPublished);
  router.get('/:id', optionalAuthenticate, productController.getById);
  router.post(
    '/:id/report',
    authenticate,
    writeRateLimiter,
    productController.reportListing
  );

  router.post(
    '/',
    authenticate,
    authorizeRoles('SELLER'),
    writeRateLimiter,
    uploadProductImages,
    productController.create
  );

  router.put(
    '/:id',
    authenticate,
    authorizeRoles('SELLER'),
    writeRateLimiter,
    uploadProductImages,
    productController.update
  );

  router.delete(
    '/:id',
    authenticate,
    authorizeRoles('SELLER'),
    productController.remove
  );

  router.patch(
    '/:id/availability',
    authenticate,
    authorizeRoles('SELLER'),
    productController.updateAvailability
  );

  router.patch(
    '/:id/stock',
    authenticate,
    authorizeRoles('SELLER'),
    productController.updateStock
  );

  return router;
}

module.exports = {
  createProductRoutes,
};
