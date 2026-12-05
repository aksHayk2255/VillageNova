const crypto = require('crypto');
const { Order } = require('../models/Order');
const { PaymentTransaction } = require('../models/PaymentTransaction');
const AppError = require('../utils/AppError');
const { isValidObjectId, maybeLean } = require('../utils/validators');

function userId(user) {
  return String(user?._id || user?.id || '');
}

function formatTransaction(transaction) {
  if (!transaction) return null;
  return typeof transaction.toJSON === 'function'
    ? transaction.toJSON()
    : { ...transaction, id: String(transaction.id || transaction._id) };
}

function transactionReference(method) {
  const prefix = method === 'COD' ? 'VN-COD' : 'VN-DEMO';
  return `${prefix}-${Date.now()}-${crypto.randomBytes(4).toString('hex').toUpperCase()}`;
}

function createPaymentService({
  orderModel = Order,
  transactionModel = PaymentTransaction,
} = {}) {
  async function recordOrderPayment(order, transaction, status) {
    order.paymentStatus = status;
    order.paymentHistory = order.paymentHistory || [];
    order.paymentHistory.push({
      transactionId: transaction._id || transaction.id,
      transactionReference: transaction.transactionReference,
      paymentMethod: transaction.paymentMethod,
      status,
      amount: order.totalAmount,
      timestamp: new Date(),
    });
    await order.save();
  }

  async function recordCodOrders(orders) {
    for (const order of orders) {
      const [transaction] = await transactionModel.create([{
        transactionReference: transactionReference('COD'),
        checkoutGroupId: order.checkoutGroupId,
        orderIds: [order._id || order.id],
        customerId: order.customerId,
        paymentMethod: 'COD',
        status: 'COD_PENDING',
        amount: order.totalAmount,
        attemptNumber: 1,
        idempotencyKey: `cod:${order.id || order._id}`,
      }]);
      await recordOrderPayment(order, transaction, 'COD_PENDING');
    }
  }

  async function createDemoPayment(customer, body = {}) {
    const customerId = userId(customer);
    const orderIds = [...new Set(
      Array.isArray(body.orderIds) ? body.orderIds.map(String) : []
    )];
    const idempotencyKey = String(body.idempotencyKey || '').trim();
    if (!orderIds.length || orderIds.length > 20 || orderIds.some((id) => !isValidObjectId(id))) {
      throw new AppError('Provide valid order IDs for the demo payment.', 400);
    }
    if (!idempotencyKey || idempotencyKey.length > 100) {
      throw new AppError('A valid payment idempotency key is required.', 400);
    }

    const existing = await transactionModel.findOne({ customerId, idempotencyKey });
    if (existing) {
      const previousOrderIds = existing.orderIds.map(String).sort();
      const requestedOrderIds = [...orderIds].sort();
      if (
        previousOrderIds.length !== requestedOrderIds.length ||
        previousOrderIds.some((id, index) => id !== requestedOrderIds[index])
      ) {
        throw new AppError('Payment idempotency key was already used for different orders.', 409);
      }
      return formatTransaction(existing);
    }

    const orders = await (orderIds.length > 1 && orderModel?.schema && typeof orderModel.find === 'function'
      ? maybeLean(orderModel.find({ _id: { $in: orderIds } }))
      : Promise.all(orderIds.map((id) => orderModel.findById(id))));
    if (
      !Array.isArray(orders) ||
      orders.length !== orderIds.length ||
      orders.some((order) => !order || String(order.customerId) !== customerId)
    ) {
      throw new AppError('One or more orders are unavailable for this payment.', 404);
    }
    const checkoutGroupId = orders[0].checkoutGroupId;
    if (orders.some((order) =>
      order.checkoutGroupId !== checkoutGroupId ||
      order.paymentMethod !== 'ONLINE' ||
      ['CANCELLED', 'REJECTED'].includes(order.orderStatus)
    )) {
      throw new AppError('Only active online orders from one checkout can be paid together.', 400);
    }
    const checkoutOrders = await orderModel.find({ customerId, checkoutGroupId });
    if (
      checkoutOrders.length !== orders.length ||
      checkoutOrders.some((order) => !orderIds.includes(String(order._id || order.id)))
    ) {
      throw new AppError('All orders in the checkout must be included in the payment.', 400);
    }

    const pending = await transactionModel.findOne({
      checkoutGroupId,
      paymentMethod: 'ONLINE',
      status: 'PENDING',
    });
    if (pending) return formatTransaction(pending);

    const attemptCount = typeof transactionModel.countDocuments === 'function'
      ? await transactionModel.countDocuments({ checkoutGroupId })
      : (await transactionModel.find({ checkoutGroupId })).length;
    const attemptNumber = attemptCount + 1;
    let transaction;
    try {
      transaction = await transactionModel.create({
        transactionReference: transactionReference('ONLINE'),
        checkoutGroupId,
        orderIds: orders.map((order) => order._id || order.id),
        customerId,
        paymentMethod: 'ONLINE',
        status: 'PENDING',
        amount: Number(orders.reduce((sum, order) => sum + order.totalAmount, 0).toFixed(2)),
        attemptNumber,
        idempotencyKey,
      });
    } catch (err) {
      if (err?.code !== 11000) throw err;
      const concurrentDuplicate = await transactionModel.findOne({
        customerId,
        idempotencyKey,
      }) || await transactionModel.findOne({
        checkoutGroupId,
        paymentMethod: 'ONLINE',
        status: 'PENDING',
      });
      if (!concurrentDuplicate) throw err;
      return formatTransaction(concurrentDuplicate);
    }
    await Promise.all(orders.map((order) => recordOrderPayment(order, transaction, 'PENDING')));
    return formatTransaction(transaction);
  }

  async function transitionDemoPayment(transactionId, customer, nextStatus) {
    if (!isValidObjectId(transactionId)) throw new AppError('Invalid transaction ID.', 400);
    const transaction = await transactionModel.findById(transactionId);
    if (!transaction) throw new AppError('Payment transaction not found.', 404);
    if (String(transaction.customerId) !== userId(customer)) {
      throw new AppError('Forbidden: You can only update your own demo payments.', 403);
    }
    if (transaction.paymentMethod !== 'ONLINE' || transaction.status !== 'PENDING') {
      throw new AppError('Only pending demo payments can be completed or failed.', 400);
    }

    const orders = await (transaction.orderIds.length > 1 && orderModel?.schema && typeof orderModel.find === 'function'
      ? orderModel.find({ _id: { $in: transaction.orderIds } })
      : Promise.all(transaction.orderIds.map((id) => orderModel.findById(String(id)))));
    if (
      !Array.isArray(orders) ||
      orders.length !== transaction.orderIds.length ||
      orders.some((order) =>
        !order || String(order.customerId) !== userId(customer) ||
        ['CANCELLED', 'REJECTED'].includes(order.orderStatus)
      )
    ) {
      throw new AppError('A related order is no longer eligible for payment.', 400);
    }

    const completedAt = new Date();
    const completedTransaction = await transactionModel.findOneAndUpdate(
      {
        _id: transaction._id || transaction.id,
        customerId: userId(customer),
        paymentMethod: 'ONLINE',
        status: 'PENDING',
      },
      { $set: { status: nextStatus, completedAt } },
      { new: true }
    );
    if (!completedTransaction) {
      throw new AppError('This demo payment has already been completed or failed.', 400);
    }
    await Promise.all(
      orders.map((order) => {
        order.paymentStatus = nextStatus;
        const entry = (order.paymentHistory || []).find(
          (item) => String(item.transactionId) === String(completedTransaction._id || completedTransaction.id)
        );
        if (entry) {
          entry.status = nextStatus;
          entry.timestamp = completedAt;
        }
        return order.save();
      })
    );
    return formatTransaction(completedTransaction);
  }

  return {
    recordCodOrders,
    createDemoPayment,
    completeDemoPayment: (id, customer) => transitionDemoPayment(id, customer, 'SUCCESS'),
    failDemoPayment: (id, customer) => transitionDemoPayment(id, customer, 'FAILED'),

    async getMyTransactions(customer) {
      let query = transactionModel
        .find({ customerId: userId(customer) })
        .sort({ createdAt: -1 });
      if (query && typeof query.limit === 'function') {
        query = query.limit(100);
      }
      const transactions = await maybeLean(query);
      return transactions.map(formatTransaction);
    },

    async markCodCollected(orderId, actor) {
      if (!isValidObjectId(orderId)) throw new AppError('Invalid order ID.', 400);
      if (!['SELLER', 'ADMIN'].includes(actor.role)) {
        throw new AppError('Only sellers or administrators can collect COD payments.', 403);
      }
      const order = await orderModel.findById(orderId);
      if (!order) throw new AppError('Order not found.', 404);
      if (actor.role === 'SELLER' && String(order.sellerId) !== userId(actor)) {
        throw new AppError('Sellers can only collect payment for their own orders.', 403);
      }
      if (order.paymentMethod !== 'COD' || order.paymentStatus !== 'COD_PENDING') {
        throw new AppError('Only pending COD payments can be collected.', 400);
      }
      const transaction = await transactionModel.findOne({
        orderIds: order._id || order.id,
        paymentMethod: 'COD',
        status: 'COD_PENDING',
      });
      if (!transaction) throw new AppError('COD payment record not found.', 404);
      const completedAt = new Date();
      const completedTransaction = await transactionModel.findOneAndUpdate(
        {
          _id: transaction._id || transaction.id,
          paymentMethod: 'COD',
          status: 'COD_PENDING',
        },
        { $set: { status: 'SUCCESS', completedAt } },
        { new: true }
      );
      if (!completedTransaction) {
        throw new AppError('This COD payment has already been collected.', 400);
      }
      order.paymentStatus = 'SUCCESS';
      const entry = (order.paymentHistory || []).find(
        (item) => String(item.transactionId) === String(completedTransaction._id || completedTransaction.id)
      );
      if (entry) {
        entry.status = 'SUCCESS';
        entry.timestamp = completedAt;
      }
      await order.save();
      return {
        order: order.toJSON ? order.toJSON() : order,
        transaction: formatTransaction(completedTransaction),
      };
    },
  };
}

module.exports = { createPaymentService };
