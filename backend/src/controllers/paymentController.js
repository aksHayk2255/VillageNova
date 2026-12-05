function createPaymentController(paymentService) {
  return {
    async createDemo(req, res, next) {
      try {
        const transaction = await paymentService.createDemoPayment(req.user, req.body);
        return res.status(201).json({
          success: true,
          message: 'Demo payment created. No money was transferred.',
          data: { transaction, demo: true },
        });
      } catch (err) {
        return next(err);
      }
    },

    async completeDemo(req, res, next) {
      try {
        const transaction = await paymentService.completeDemoPayment(
          req.body?.transactionId,
          req.user
        );
        return res.status(200).json({
          success: true,
          message: 'Demo payment simulated as successful. No money was transferred.',
          data: { transaction, demo: true },
        });
      } catch (err) {
        return next(err);
      }
    },

    async failDemo(req, res, next) {
      try {
        const transaction = await paymentService.failDemoPayment(
          req.body?.transactionId,
          req.user
        );
        return res.status(200).json({
          success: true,
          message: 'Demo payment simulated as failed. No money was transferred.',
          data: { transaction, demo: true },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getMyTransactions(req, res, next) {
      try {
        const transactions = await paymentService.getMyTransactions(req.user);
        return res.status(200).json({ success: true, data: { transactions } });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = { createPaymentController };
