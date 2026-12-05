const test = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const mongoose = require('mongoose');
const { calculateForecast, getDailySeries, DAY_MS } = require('../src/services/forecasting');
const { createAnalyticsService } = require('../src/services/analyticsService');
const { createRiskDetectionService } = require('../src/services/riskDetectionService');
const { createApp } = require('../src/app');

test('Demand forecast uses a weighted daily estimate and marks sparse sales as insufficient', () => {
  const forecast = calculateForecast(
    [2, 0, 3, 0, 2, 0, 8, 0, 3, 0, 4, 0, 10, 0, 3, 0, 2, 0, 7, 0, 4, 0, 2, 0, 9, 0, 3, 0, 5, 0],
    12
  );
  assert.equal(forecast.sufficientData, true);
  assert.ok(forecast.estimated7DayDemand > 0);
  assert.equal(forecast.estimated30DayDemand, Math.round(forecast.estimated7DayDemand * 30 / 7 * 100) / 100);

  const sparse = calculateForecast(Array(30).fill(0).map((value, index) => index === 29 ? 5 : value), 20);
  assert.equal(sparse.sufficientData, false);
  assert.equal(sparse.estimated7DayDemand, null);
});

test('Daily sales exclude cancelled orders and group order quantities by date', () => {
  const now = Date.now();
  const productId = 'product-a';
  const series = getDailySeries([
    { orderStatus: 'DELIVERED', createdAt: new Date(now - DAY_MS), items: [{ productId, quantity: 3 }] },
    { orderStatus: 'CANCELLED', createdAt: new Date(now - DAY_MS), items: [{ productId, quantity: 20 }] },
  ], productId, now, 3);
  assert.equal(series.reduce((sum, qty) => sum + qty, 0), 3);
});

test('Seller analytics query and aggregate only the authenticated seller records', async () => {
  const sellerId = new mongoose.Types.ObjectId().toString();
  const otherSellerId = new mongoose.Types.ObjectId().toString();
  const productId = new mongoose.Types.ObjectId().toString();
  let capturedSellerId = '';
  const orders = [{
    sellerId,
    orderStatus: 'DELIVERED',
    paymentStatus: 'SUCCESS',
    createdAt: new Date(),
    items: [{ productId, productName: 'Millet', quantity: 4, totalPrice: 200 }],
  }];
  const products = [{
    _id: productId,
    sellerId,
    name: 'Millet',
    category: 'Grains & Millets',
    quantity: 10,
    unit: 'Kilogram',
  }];
  const makeQuery = (rows) => ({
    sort() { return this; },
    limit() { return Promise.resolve(rows); },
    then(resolve, reject) { return Promise.resolve(rows).then(resolve, reject); },
  });
  const service = createAnalyticsService({
    orderModel: {
      find(filter) {
        capturedSellerId = String(filter.sellerId);
        return makeQuery(orders.filter((order) => order.sellerId === capturedSellerId));
      },
    },
    productModel: {
      find(filter) {
        assert.equal(String(filter.sellerId), sellerId);
        return makeQuery(products.filter((product) => product.sellerId === String(filter.sellerId)));
      },
    },
  });
  const result = await service.getOverview({ _id: sellerId });
  assert.equal(capturedSellerId, sellerId);
  assert.notEqual(capturedSellerId, otherSellerId);
  assert.equal(result.totalProductsSold, 4);
  assert.equal(result.totalRevenue, 200);
  assert.equal(result.bestSellingProducts[0].productName, 'Millet');
});

test('Risk flags carry scores and review actions preserve an admin audit trail', async () => {
  const saved = [];
  const actorId = new mongoose.Types.ObjectId().toString();
  const flag = {
    _id: new mongoose.Types.ObjectId().toString(),
    status: 'OPEN',
    auditTrail: [],
    async save() { saved.push(this); },
  };
  const service = createRiskDetectionService({
    activityModel: { create: async () => ({}), find: () => ({ limit: async () => [] }) },
    reportModel: {},
    riskFlagModel: {
      create: async (value) => ({ ...value, risk: value.score >= 75 ? 'HIGH' : 'MEDIUM' }),
      findById: async () => flag,
      find: () => ({
        populate() { return this; },
        sort() { return this; },
        limit: async () => [],
      }),
    },
    productModel: {},
    orderModel: {},
    barterModel: {},
  });
  const reviewed = await service.updateFlag(flag._id, { _id: actorId }, 'REVIEWED', 'Checked with seller');
  assert.equal(reviewed.status, 'REVIEWED');
  assert.equal(reviewed.auditTrail[0].action, 'REVIEWED');
  assert.equal(reviewed.auditTrail[0].note, 'Checked with seller');
  assert.equal(saved.length, 1);
});

test('Seller endpoints and admin risk review enforce role authorization', async () => {
  const app = createApp({
    authenticate: (req, _res, next) => {
      const role = req.headers['x-test-role'] || 'CUSTOMER';
      req.user = { _id: new mongoose.Types.ObjectId().toString(), role };
      next();
    },
    analyticsService: {
      getOverview: async () => ({ totalRevenue: 0 }),
      getDemandForecast: async () => ({ forecasts: [] }),
      getStockRecommendations: async () => ({ recommendations: [] }),
      getAiRecommendations: async () => ({ recommendations: [] }),
    },
    riskDetectionService: {
      listFlags: async () => ({ flags: [] }),
      updateFlag: async () => ({ status: 'REVIEWED' }),
      reportListing: async () => ({}),
    },
  });
  assert.equal((await request(app).get('/api/analytics/seller/overview')).status, 403);
  assert.equal((await request(app).get('/api/analytics/seller/overview').set('x-test-role', 'SELLER')).status, 200);
  assert.equal((await request(app).get('/api/admin/risk-flags').set('x-test-role', 'SELLER')).status, 403);
  assert.equal((await request(app).get('/api/admin/risk-flags').set('x-test-role', 'ADMIN')).status, 200);
  assert.equal((await request(app).patch(`/api/admin/risk-flags/${new mongoose.Types.ObjectId()}/dismiss`)
    .set('x-test-role', 'ADMIN').send({ note: 'False positive' })).status, 200);
});
