const express = require('express');
const { authorizeRoles } = require('../middleware/roleMiddleware');
const { writeRateLimiter } = require('../middleware/rateLimitMiddleware');

function createOrderRoutes({ orderController, authenticate }) {
  const router = express.Router();

  router.use(authenticate);

  // Specific paths MUST precede "/:id"
  router.get('/my-orders', orderController.getMyOrders);
  router.get(
    '/seller/orders',
    authorizeRoles('SELLER'),
    orderController.getSellerOrders
  );

  router.post('/', writeRateLimiter, orderController.placeOrder);
  router.get('/:id', orderController.getOrderById);
  router.patch(
    '/:id/status',
    authorizeRoles('SELLER'),
    orderController.updateOrderStatus
  );
  router.patch(
    '/:id/cod-collected',
    authorizeRoles('SELLER', 'ADMIN'),
    orderController.markCodCollected
  );
  router.patch('/:id/cancel', orderController.cancelOrder);

  return router;
}

module.exports = {
  createOrderRoutes,
};
