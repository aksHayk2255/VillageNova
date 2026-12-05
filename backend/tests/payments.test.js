const test = require('node:test');
const assert = require('node:assert/strict');
const mongoose = require('mongoose');
const request = require('supertest');
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_payment_tests_12345';
const { createPaymentService } = require('../src/services/paymentService');
const { createApp } = require('../src/app');

function buildPaymentHarness() {
  const orders = [];
  const transactions = [];

  function matches(record, filter) {
    return Object.entries(filter).every(([key, value]) => {
      if (key === 'orderIds') {
        return record.orderIds.some((id) => String(id) === String(value));
      }
      return String(record[key]) === String(value);
    });
  }

  function makeOrder(data) {
    const order = {
      _id: new mongoose.Types.ObjectId(),
      paymentHistory: [],
      ...data,
      async save() { return this; },
      toJSON() {
        const { _id, save, toJSON, ...rest } = this;
        return { ...rest, id: String(_id) };
      },
    };
    orders.push(order);
    return order;
  }

  function makeTransaction(data) {
    const transaction = {
      _id: new mongoose.Types.ObjectId(),
      createdAt: new Date(),
      completedAt: null,
      ...data,
      async save() { return this; },
      toJSON() {
        const { _id, save, toJSON, ...rest } = this;
        return { ...rest, id: String(_id) };
      },
    };
    transactions.push(transaction);
    return transaction;
  }

  const orderModel = {
    findById: async (id) => orders.find((order) => String(order._id) === String(id)) || null,
    find: async (filter) => orders.filter((order) => matches(order, filter)),
  };
  const transactionModel = {
    findOne: async (filter) => transactions.find((item) => matches(item, filter)) || null,
    findById: async (id) =>
      transactions.find((item) => String(item._id) === String(id)) || null,
    find(filter) {
      const found = transactions.filter((item) => matches(item, filter));
      return {
        sort() { return this; },
        then(resolve, reject) { return Promise.resolve(found).then(resolve, reject); },
      };
    },
    async create(input) {
      if (Array.isArray(input)) return input.map(makeTransaction);
      return makeTransaction(input);
    },
    async findOneAndUpdate(filter, update) {
      const transaction = transactions.find((item) => matches(item, filter));
      if (!transaction) return null;
      Object.assign(transaction, update.$set);
      return transaction;
    },
  };

  return {
    orders,
    transactions,
    makeOrder,
    service: createPaymentService({ orderModel, transactionModel }),
  };
}

function onlineOrder(customerId, checkoutGroupId = 'checkout_demo') {
  return {
    customerId,
    sellerId: new mongoose.Types.ObjectId(),
    checkoutGroupId,
    paymentMethod: 'ONLINE',
    paymentStatus: 'PENDING',
    orderStatus: 'PENDING',
    totalAmount: 125,
    paymentHistory: [],
  };
}

test('successful demo payment is backend-controlled and duplicate create requests reuse the transaction', async () => {
  const harness = buildPaymentHarness();
  const customerId = new mongoose.Types.ObjectId();
  const customer = { _id: customerId, role: 'CUSTOMER' };
  const order = harness.makeOrder(onlineOrder(customerId));
  const payload = {
    orderIds: [String(order._id)],
    idempotencyKey: 'checkout-payment-attempt-1',
  };

  const first = await harness.service.createDemoPayment(customer, payload);
  const duplicate = await harness.service.createDemoPayment(customer, payload);
  assert.equal(duplicate.id, first.id);
  assert.match(first.transactionReference, /^VN-DEMO-/);
  assert.equal(first.status, 'PENDING');
  assert.equal(harness.transactions.length, 1);
  assert.equal(order.paymentStatus, 'PENDING');
  await assert.rejects(
    harness.service.createDemoPayment(customer, {
      orderIds: [String(new mongoose.Types.ObjectId())],
      idempotencyKey: payload.idempotencyKey,
    }),
    /already used for different orders/
  );

  const completed = await harness.service.completeDemoPayment(first.id, customer);
  assert.equal(completed.status, 'SUCCESS');
  assert.equal(order.paymentStatus, 'SUCCESS');
  assert.equal(order.paymentHistory[0].status, 'SUCCESS');
  await assert.rejects(
    harness.service.failDemoPayment(first.id, customer),
    /Only pending demo payments/
  );
});

test('concurrent completion and failure cannot apply two transitions to one transaction', async () => {
  const harness = buildPaymentHarness();
  const customerId = new mongoose.Types.ObjectId();
  const customer = { _id: customerId, role: 'CUSTOMER' };
  const order = harness.makeOrder(onlineOrder(customerId));
  const transaction = await harness.service.createDemoPayment(customer, {
    orderIds: [String(order._id)],
    idempotencyKey: 'concurrent-attempt',
  });
  const results = await Promise.allSettled([
    harness.service.completeDemoPayment(transaction.id, customer),
    harness.service.failDemoPayment(transaction.id, customer),
  ]);
  assert.equal(results.filter((result) => result.status === 'fulfilled').length, 1);
  assert.equal(results.filter((result) => result.status === 'rejected').length, 1);
});

test('failed demo attempts can be retried without creating another order', async () => {
  const harness = buildPaymentHarness();
  const customerId = new mongoose.Types.ObjectId();
  const customer = { _id: customerId, role: 'CUSTOMER' };
  const order = harness.makeOrder(onlineOrder(customerId));
  const orderCount = harness.orders.length;
  const first = await harness.service.createDemoPayment(customer, {
    orderIds: [String(order._id)],
    idempotencyKey: 'attempt-fail',
  });
  const failed = await harness.service.failDemoPayment(first.id, customer);
  const retry = await harness.service.createDemoPayment(customer, {
    orderIds: [String(order._id)],
    idempotencyKey: 'attempt-retry',
  });

  assert.equal(failed.status, 'FAILED');
  assert.equal(retry.status, 'PENDING');
  assert.equal(retry.attemptNumber, 2);
  assert.notEqual(retry.transactionReference, first.transactionReference);
  assert.equal(harness.orders.length, orderCount);
  assert.equal(order.paymentHistory.length, 2);
});

test('COD is recorded as pending and only its owning seller can mark it collected', async () => {
  const harness = buildPaymentHarness();
  const customerId = new mongoose.Types.ObjectId();
  const sellerId = new mongoose.Types.ObjectId();
  const order = harness.makeOrder({
    ...onlineOrder(customerId),
    sellerId,
    paymentMethod: 'COD',
    paymentStatus: 'COD_PENDING',
  });

  await harness.service.recordCodOrders([order]);
  const [record] = await harness.service.getMyTransactions({ _id: customerId });
  assert.equal(record.paymentMethod, 'COD');
  assert.equal(record.status, 'COD_PENDING');
  assert.match(record.transactionReference, /^VN-COD-/);

  await assert.rejects(
    harness.service.markCodCollected(String(order._id), {
      _id: new mongoose.Types.ObjectId(),
      role: 'SELLER',
    }),
    /only collect payment for their own orders/
  );
  const collected = await harness.service.markCodCollected(String(order._id), {
    _id: sellerId,
    role: 'SELLER',
  });
  assert.equal(collected.order.paymentStatus, 'SUCCESS');
  assert.equal(order.paymentHistory[0].status, 'SUCCESS');
});

test('demo payments reject other customers and non-online orders', async () => {
  const harness = buildPaymentHarness();
  const customerId = new mongoose.Types.ObjectId();
  const otherCustomer = { _id: new mongoose.Types.ObjectId(), role: 'CUSTOMER' };
  const order = harness.makeOrder(onlineOrder(customerId));
  await assert.rejects(
    harness.service.createDemoPayment(otherCustomer, {
      orderIds: [String(order._id)],
      idempotencyKey: 'not-owner',
    }),
    /orders are unavailable/
  );

  const codOrder = harness.makeOrder({
    ...onlineOrder(customerId, 'checkout_cod'),
    paymentMethod: 'COD',
    paymentStatus: 'COD_PENDING',
  });

  test('payment API requires authentication', async () => {
    const response = await request(createApp()).get('/api/payments/my-transactions');
    assert.equal(response.status, 401);
  });
  await assert.rejects(
    harness.service.createDemoPayment({ _id: customerId }, {
      orderIds: [String(codOrder._id)],
      idempotencyKey: 'not-online',
    }),
    /Only active online orders/
  );
});
