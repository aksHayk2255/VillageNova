const express = require('express');

function createPaymentRoutes({ paymentController, authenticate }) {
  const router = express.Router();
  router.use(authenticate);
  router.post('/demo/create', paymentController.createDemo);
  router.post('/demo/complete', paymentController.completeDemo);
  router.post('/demo/fail', paymentController.failDemo);
  router.get('/my-transactions', paymentController.getMyTransactions);
  return router;
}

module.exports = { createPaymentRoutes };
