function createOrderController(orderService, paymentService) {
  return {
    async placeOrder(req, res, next) {
      try {
        const result = await orderService.placeOrder(req.user, req.body);
        const statusCode = result.duplicatePrevented ? 200 : 201;
        return res.status(statusCode).json({
          success: true,
          message: result.duplicatePrevented
            ? 'Existing order returned for duplicate request.'
            : 'Order placed successfully.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async getMyOrders(req, res, next) {
      try {
        const orders = await orderService.getCustomerOrders(req.user, req.query);
        return res.status(200).json({
          success: true,
          data: { orders },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getSellerOrders(req, res, next) {
      try {
        const orders = await orderService.getSellerOrders(req.user, req.query);
        return res.status(200).json({
          success: true,
          data: { orders },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getOrderById(req, res, next) {
      try {
        const order = await orderService.getOrderById(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          data: { order },
        });
      } catch (err) {
        return next(err);
      }
    },

    async updateOrderStatus(req, res, next) {
      try {
        const order = await orderService.updateSellerOrderStatus(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Order status updated.',
          data: { order },
        });
      } catch (err) {
        return next(err);
      }
    },

    async cancelOrder(req, res, next) {
      try {
        const order = await orderService.cancelCustomerOrder(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Order cancelled and stock restored.',
          data: { order },
        });
      } catch (err) {
        return next(err);
      }
    },

    async markCodCollected(req, res, next) {
      try {
        const result = await paymentService.markCodCollected(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          message: 'Cash-on-delivery payment marked as collected.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = {
  createOrderController,
};
