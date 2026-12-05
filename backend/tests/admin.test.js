const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_phase13_tests';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const { createNotificationService } = require('../src/services/notificationService');
const { createRiskDetectionService } = require('../src/services/riskDetectionService');
const { createAdminService } = require('../src/services/adminService');
const { createAuthMiddleware, createOptionalAuthMiddleware } = require('../src/middleware/authMiddleware');

function makeQuery(rows) {
  let list = [...rows];
  return {
    select() { return this; },
    populate() { return this; },
    sort(spec) {
      const entries = Object.entries(spec || {});
      list = [...list].sort((a, b) => {
        for (const [k, dir] of entries) {
          const av = a[k] ?? 0;
          const bv = b[k] ?? 0;
          if (av < bv) return -1 * dir;
          if (av > bv) return 1 * dir;
        }
        return 0;
      });
      return this;
    },
    skip(n) { list = list.slice(n); return this; },
    limit(n) { list = list.slice(0, n); return this; },
    then(resolve, reject) { return Promise.resolve(list).then(resolve, reject); },
  };
}

function buildPhase13Harness() {
  const users = [];
  const products = [];
  const orders = [];
  const transactions = [];
  const barters = [];
  const reports = [];
  const riskFlags = [];
  const notifications = [];
  const activities = [];
  const auditLogs = [];

  function wrapDoc(raw, store) {
    return {
      ...raw,
      async save() {
        const idx = store.findIndex((d) => String(d._id) === String(raw._id));
        this.updatedAt = new Date();
        if (idx >= 0) store[idx] = { ...store[idx], ...this };
        return this;
      },
      toJSON() {
        const copy = { ...this };
        delete copy.save;
        delete copy.toJSON;
        delete copy.comparePassword;
        delete copy.password;
        copy.id = String(raw._id);
        delete copy._id;
        return copy;
      },
    };
  }

  function match(doc, filter = {}) {
    for (const [k, v] of Object.entries(filter)) {
      if (k === '$or') {
        if (!v.some((sub) => match(doc, sub))) return false;
        continue;
      }
      if (v instanceof RegExp) {
        if (!v.test(String(doc[k] || ''))) return false;
        continue;
      }
      if (v && typeof v === 'object' && ('$gte' in v || '$lte' in v || '$in' in v)) {
        const val = doc[k];
        if ('$gte' in v && val < v.$gte) return false;
        if ('$lte' in v && val > v.$lte) return false;
        if ('$in' in v && !v.$in.includes(val)) return false;
        continue;
      }
      if (String(doc[k]) !== String(v)) return false;
    }
    return true;
  }

  const UserModel = {
    async create(data) {
      const password = await bcrypt.hash(data.password, 4);
      const raw = {
        _id: new mongoose.Types.ObjectId(),
        fullName: data.fullName,
        email: data.email || '',
        mobileNumber: data.mobileNumber || '',
        village: data.village || '',
        district: data.district || '',
        password,
        role: data.role || 'CUSTOMER',
        isActive: data.isActive !== false,
        preferredLanguage: 'en',
        suspendedAt: null,
        suspendedBy: null,
        suspensionReason: '',
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      users.push(raw);
      return {
        ...wrapDoc(raw, users),
        comparePassword: (c) => bcrypt.compare(c, raw.password),
      };
    },
    find(filter = {}) {
      return makeQuery(users.filter((u) => match(u, filter)).map((u) => wrapDoc(u, users)));
    },
    findOne(filter = {}) {
      const found = users.find((u) => match(u, filter));
      const wrapped = found
        ? { ...wrapDoc(found, users), comparePassword: (c) => bcrypt.compare(c, found.password) }
        : null;
      return {
        select() { return Promise.resolve(wrapped); },
        then(res, rej) { return Promise.resolve(wrapped).then(res, rej); },
      };
    },
    async findById(id) {
      const found = users.find((u) => String(u._id) === String(id));
      return found ? wrapDoc(found, users) : null;
    },
  };

  const ProductModel = {
    async create(data) {
      const raw = {
        _id: new mongoose.Types.ObjectId(),
        ...data,
        moderationStatus: data.moderationStatus || 'APPROVED',
        moderationHistory: data.moderationHistory || [],
        rating: 4.8,
        reviewCount: 0,
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(raw);
      return wrapDoc(raw, products);
    },
    find(filter = {}) {
      return makeQuery(products.filter((p) => match(p, filter)).map((p) => wrapDoc(p, products)));
    },
    async countDocuments(filter = {}) {
      return products.filter((p) => match(p, filter)).length;
    },
    findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      const w = found ? wrapDoc(found, products) : null;
      return {
        populate() { return Promise.resolve(w); },
        then(res, rej) { return Promise.resolve(w).then(res, rej); },
      };
    },
  };

  const OrderModel = {
    find(filter = {}) {
      return makeQuery(orders.filter((o) => match(o, filter)).map((o) => wrapDoc(o, orders)));
    },
    async findById(id) {
      const found = orders.find((o) => String(o._id) === String(id));
      return found ? wrapDoc(found, orders) : null;
    },
  };

  const TransactionModel = {
    find(filter = {}) {
      return makeQuery(transactions.filter((t) => match(t, filter)).map((t) => wrapDoc(t, transactions)));
    },
  };

  const BarterModel = {
    find(filter = {}) {
      const populated = barters.filter((b) => match(b, filter)).map((b) => {
        const reqUser = users.find((u) => String(u._id) === String(b.requesterId));
        const recUser = users.find((u) => String(u._id) === String(b.receiverId));
        const reqProd = products.find((p) => String(p._id) === String(b.requestedProductId));
        const offProd = products.find((p) => String(p._id) === String(b.offeredProductId));
        return wrapDoc({
          ...b,
          requesterId: reqUser || b.requesterId,
          receiverId: recUser || b.receiverId,
          requestedProductId: reqProd || b.requestedProductId,
          offeredProductId: offProd || b.offeredProductId,
        }, barters);
      });
      return makeQuery(populated);
    },
    async findById(id) {
      const found = barters.find((b) => String(b._id) === String(id));
      return found ? wrapDoc(found, barters) : null;
    },
  };

  const ReportModel = {
    async create(data) {
      const raw = { _id: new mongoose.Types.ObjectId(), ...data, createdAt: new Date() };
      reports.push(raw);
      return wrapDoc(raw, reports);
    },
    async findOne(filter = {}) {
      const found = reports.find((r) => match(r, filter));
      return found ? wrapDoc(found, reports) : null;
    },
    find(filter = {}) {
      return makeQuery(reports.filter((r) => match(r, filter)).map((r) => wrapDoc(r, reports)));
    },
  };

  const RiskFlagModel = {
    async create(data) {
      const raw = { _id: new mongoose.Types.ObjectId(), ...data, createdAt: new Date() };
      riskFlags.push(raw);
      return wrapDoc(raw, riskFlags);
    },
    find(filter = {}) {
      const rows = riskFlags.filter((f) => match(f, filter)).map((f) => {
        const u = users.find((usr) => String(usr._id) === String(f.userId));
        const p = products.find((prd) => String(prd._id) === String(f.productId));
        return wrapDoc({
          ...f,
          userId: u ? { _id: u._id, fullName: u.fullName, role: u.role } : null,
          productId: p ? { _id: p._id, name: p.name, category: p.category, price: p.price } : null,
        }, riskFlags);
      });
      return makeQuery(rows);
    },
    async findById(id) {
      const found = riskFlags.find((f) => String(f._id) === String(id));
      return found ? wrapDoc(found, riskFlags) : null;
    },
  };

  const NotificationModel = {
    async create(docs) {
      const list = Array.isArray(docs) ? docs : [docs];
      const created = list.map((d) => {
        const raw = { _id: new mongoose.Types.ObjectId(), isRead: false, ...d, createdAt: new Date() };
        notifications.push(raw);
        return wrapDoc(raw, notifications);
      });
      return Array.isArray(docs) ? created : created[0];
    },
    find(filter = {}) {
      return makeQuery(notifications.filter((n) => match(n, filter)).map((n) => wrapDoc(n, notifications)));
    },
    async findOneAndUpdate(filter, update) {
      const found = notifications.find((n) => match(n, filter));
      if (!found) return null;
      Object.assign(found, update);
      return wrapDoc(found, notifications);
    },
    async updateMany(filter, update) {
      notifications.filter((n) => match(n, filter)).forEach((n) => Object.assign(n, update));
    },
  };

  const ActivityModel = {
    async create(data) {
      const raw = { _id: new mongoose.Types.ObjectId(), ...data, createdAt: new Date() };
      activities.push(raw);
      return raw;
    },
    find(filter = {}) {
      return makeQuery(activities.filter((a) => match(a, filter)));
    },
  };

  const AuditLogModel = {
    async create(data) {
      const raw = { _id: new mongoose.Types.ObjectId(), ...data, createdAt: new Date() };
      auditLogs.push(raw);
      return wrapDoc(raw, auditLogs);
    },
    find(filter = {}) {
      return makeQuery(auditLogs.filter((l) => match(l, filter)).map((l) => wrapDoc(l, auditLogs)));
    },
  };

  const notificationService = createNotificationService(NotificationModel, UserModel);
  const authService = createAuthService(UserModel, { notificationService });
  const riskDetectionService = createRiskDetectionService({
    activityModel: ActivityModel,
    reportModel: ReportModel,
    riskFlagModel: RiskFlagModel,
    productModel: ProductModel,
    orderModel: OrderModel,
    barterModel: BarterModel,
    notificationService,
    auditLogModel: AuditLogModel,
  });
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: { uploadProductImages: async () => ['https://cdn.test/img.jpg'], deleteImagesByUrls: async () => {} },
    riskDetectionService,
    notificationService,
  });
  const adminService = createAdminService({
    userModel: UserModel,
    productModel: ProductModel,
    orderModel: OrderModel,
    transactionModel: TransactionModel,
    barterModel: BarterModel,
    reportModel: ReportModel,
    riskFlagModel: RiskFlagModel,
    auditLogModel: AuditLogModel,
    notificationService,
  });

  const app = createApp({
    authService,
    productService,
    notificationService,
    riskDetectionService,
    adminService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return {
    app,
    UserModel,
    riskDetectionService,
    stores: { users, products, orders, transactions, barters, reports, riskFlags, notifications, auditLogs },
  };
}

test('Phase 13 Admin Auth, RBAC, Dashboard, Users, Moderation, Orders, Barter, Risks, Notifications & CSV Export', async () => {
  const { app, UserModel, riskDetectionService, stores } = buildPhase13Harness();

  // 1. Seed Admin (public registration for ADMIN must remain blocked)
  const blockedReg = await request(app).post('/api/auth/register').send({
    fullName: 'Bad Admin',
    email: 'badadmin@villagenova.app',
    village: 'Kochi',
    district: 'Ernakulam',
    password: 'password123',
    role: 'ADMIN',
  });
  assert.equal(blockedReg.status, 403);

  await UserModel.create({
    fullName: 'Kerala Admin',
    email: 'admin@villagenova.app',
    village: 'Kakkanad',
    district: 'Ernakulam',
    password: 'AdminPassword123',
    role: 'ADMIN',
  });

  const adminLogin = await request(app).post('/api/auth/login').send({
    identifier: 'admin@villagenova.app',
    password: 'AdminPassword123',
  });
  assert.equal(adminLogin.status, 200);
  const adminToken = adminLogin.body.data.token;
  const adminId = adminLogin.body.data.user.id;

  // Register Customer & Seller (Seller triggers admin notification)
  const custReg = await request(app).post('/api/auth/register').send({
    fullName: 'Ananya Nair',
    email: 'ananya@villagenova.app',
    village: 'Munnar',
    district: 'Idukki',
    password: 'password123',
    role: 'CUSTOMER',
  });
  assert.equal(custReg.status, 201);
  const customerToken = custReg.body.data.token;
  const customerId = custReg.body.data.user.id;

  const sellerReg = await request(app).post('/api/auth/register').send({
    fullName: 'Rajan Spices',
    email: 'rajan@villagenova.app',
    village: 'Kumily',
    district: 'Idukki',
    password: 'password123',
    role: 'SELLER',
  });
  assert.equal(sellerReg.status, 201);
  const sellerToken = sellerReg.body.data.token;
  const sellerId = sellerReg.body.data.user.id;

  // 2 & 3. Customer & Seller cannot access any admin routes
  for (const endpoint of ['/api/admin/dashboard', '/api/admin/users', '/api/admin/products', '/api/admin/orders', '/api/admin/barter', '/api/admin/analytics']) {
    const custResp = await request(app).get(endpoint).set('Authorization', `Bearer ${customerToken}`);
    assert.equal(custResp.status, 403);
    const sellerResp = await request(app).get(endpoint).set('Authorization', `Bearer ${sellerToken}`);
    assert.equal(sellerResp.status, 403);
  }

  // 7. Seller submits a pending Kerala category product & an approved product
  const pendingCreate = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({
      name: 'Idukki Cardamom Grade A',
      description: 'Freshly dried green cardamom pods from Idukki hills.',
      category: 'Spices and Masala',
      price: 420,
      quantity: 15,
      unit: 'Kilogram',
      location: 'Kumily',
      images: ['https://cdn.test/cardamom.jpg'],
      listingStatus: 'PUBLISHED',
      moderationStatus: 'PENDING',
    });
  assert.equal(pendingCreate.status, 201);
  const pendingProductId = pendingCreate.body.data.product.id;

  // Pending product is hidden from public catalog until approved
  const pubBefore = await request(app).get('/api/products');
  assert.equal(pubBefore.body.data.products.length, 0);

  // Admin approves pending product
  const approveRes = await request(app)
    .patch(`/api/admin/products/${pendingProductId}/approve`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ note: 'Verified Kerala spice listing' });
  assert.equal(approveRes.status, 200);
  assert.equal(approveRes.body.data.product.moderationStatus, 'APPROVED');

  const pubAfter = await request(app).get('/api/products');
  assert.equal(pubAfter.body.data.products.length, 1);

  // Customer reports product -> triggers admin notification
  const reportRes = await request(app)
    .post(`/api/products/${pendingProductId}/report`)
    .set('Authorization', `Bearer ${customerToken}`)
    .send({ reason: 'Suspicious image metadata on listing' });
  assert.equal(reportRes.status, 201);

  // Admin rejects product with reason -> hidden again
  const rejectRes = await request(app)
    .patch(`/api/admin/products/${pendingProductId}/reject`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ reason: 'Photo does not match item description' });
  assert.equal(rejectRes.status, 200);
  assert.equal(rejectRes.body.data.product.moderationStatus, 'REJECTED');
  assert.equal(rejectRes.body.data.product.listingStatus, 'UNAVAILABLE');

  // Seed order, demo transaction, barter dispute, and risk flag for monitoring tests
  const orderId = new mongoose.Types.ObjectId();
  stores.orders.push({
    _id: orderId,
    orderNumber: 'VN-20261205-TEST',
    checkoutGroupId: 'grp-1',
    customerId,
    customerName: 'Ananya Nair',
    sellerId,
    sellerName: 'Rajan Spices',
    items: [{ productId: pendingProductId, productName: 'Idukki Cardamom Grade A', quantity: 2, unitPrice: 420, totalPrice: 840 }],
    shippingAddress: { fullName: 'Ananya Nair', mobileNumber: '9876543210', houseName: 'Tea View', village: 'Munnar', district: 'Idukki', pinCode: '685612' },
    subtotal: 840,
    deliveryCharge: 0,
    totalAmount: 840,
    paymentMethod: 'ONLINE',
    paymentStatus: 'FAILED',
    orderStatus: 'PENDING',
    createdAt: new Date(),
  });
  stores.transactions.push({
    _id: new mongoose.Types.ObjectId(),
    transactionReference: 'VN-DEMO-123',
    checkoutGroupId: 'grp-1',
    orderIds: [orderId],
    customerId,
    paymentMethod: 'ONLINE',
    status: 'FAILED',
    amount: 840,
    attemptNumber: 1,
    idempotencyKey: 'idem-1',
    createdAt: new Date(),
  });
  const barterId = new mongoose.Types.ObjectId();
  stores.barters.push({
    _id: barterId,
    requesterId: customerId,
    receiverId: sellerId,
    requestedProductId: pendingProductId,
    offeredProductId: pendingProductId,
    requestedQuantity: 1,
    offeredQuantity: 2,
    cashAdjustment: { amount: 50, direction: 'REQUESTER_PAYS' },
    status: 'ACCEPTED',
    flaggedForReview: true,
    flagReason: 'Weight mismatch at meetup',
    disputeStatus: 'UNDER_REVIEW',
    adminNotes: [],
    createdAt: new Date(),
  });
  const flag = await riskDetectionService.createFlag({
    type: 'UNUSUAL_PRICE',
    score: 82,
    userId: sellerId,
    productId: pendingProductId,
    reason: 'Price spike detected',
  });

  // 4 & 13. Dashboard overview & Analytics
  const dashRes = await request(app)
    .get('/api/admin/dashboard?range=30d')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(dashRes.status, 200);
  assert.equal(dashRes.body.data.users.totalUsers, 3);
  assert.equal(dashRes.body.data.users.totalSellers, 1);
  assert.equal(dashRes.body.data.orders.totalOrders, 1);
  assert.equal(dashRes.body.data.barter.disputedExchanges, 1);
  assert.equal(dashRes.body.data.payments.failedDemoPayments, 1);
  assert.match(dashRes.body.data.payments.demoLabel, /DEMO/i);

  const analyticsRes = await request(app)
    .get('/api/admin/analytics?range=30d')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(analyticsRes.status, 200);
  assert.ok(analyticsRes.body.data.districtUserDistribution.some((d) => d.district === 'Idukki'));

  const csvRes = await request(app)
    .get('/api/admin/reports/export?type=orders&range=30d')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(csvRes.status, 200);
  assert.match(csvRes.headers['content-type'], /text\/csv/);
  assert.match(csvRes.text, /VN-20261205-TEST/);
  assert.match(csvRes.text, /ONLINE \(DEMO\)/);

  // 5 & 6. Search/filter users, self-suspend protection, suspend & reactivate
  const usersRes = await request(app)
    .get('/api/admin/users?search=Rajan&role=SELLER&district=Idukki')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(usersRes.status, 200);
  assert.equal(usersRes.body.data.users.length, 1);

  const selfSuspend = await request(app)
    .patch(`/api/admin/users/${adminId}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ isActive: false, reason: 'Self test' });
  assert.equal(selfSuspend.status, 400);

  const suspendRes = await request(app)
    .patch(`/api/admin/users/${sellerId}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ isActive: false, reason: 'Repeated listing violations' });
  assert.equal(suspendRes.status, 200);
  assert.equal(suspendRes.body.data.user.isActive, false);

  const blockedSellerLogin = await request(app).post('/api/auth/login').send({
    identifier: 'rajan@villagenova.app',
    password: 'password123',
  });
  assert.equal(blockedSellerLogin.status, 403);

  const reactivateRes = await request(app)
    .patch(`/api/admin/users/${sellerId}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ isActive: true, reason: 'Resolved' });
  assert.equal(reactivateRes.status, 200);
  assert.equal(reactivateRes.body.data.user.isActive, true);

  // 8. Monitor orders
  const ordersRes = await request(app)
    .get('/api/admin/orders?paymentStatus=FAILED')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(ordersRes.status, 200);
  assert.equal(ordersRes.body.data.orders.length, 1);

  // 9 & 11. Barter note & dispute resolution without changing status to COMPLETED
  const noteRes = await request(app)
    .post(`/api/admin/barter/${barterId}/notes`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ note: 'Contacted both parties for clarification.' });
  assert.equal(noteRes.status, 200);

  const resolveRes = await request(app)
    .patch(`/api/admin/barter/${barterId}/resolve`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ resolution: 'Agreed to re-weigh items at panchayat center.', clearFlag: false });
  assert.equal(resolveRes.status, 200);
  assert.equal(resolveRes.body.data.request.disputeStatus, 'RESOLVED');
  assert.equal(resolveRes.body.data.request.status, 'ACCEPTED');

  // 10. Escalate & review risk flag
  const escalateRes = await request(app)
    .patch(`/api/admin/risk-flags/${flag._id}/escalate`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ note: 'Escalated for senior review' });
  assert.equal(escalateRes.status, 200);
  assert.equal(escalateRes.body.data.flag.status, 'ESCALATED');

  // 12. Admin notifications & audit logs
  const notifRes = await request(app)
    .get('/api/admin/notifications')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(notifRes.status, 200);
  assert.ok(notifRes.body.data.notifications.length >= 3);

  const auditRes = await request(app)
    .get('/api/admin/audit-logs')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(auditRes.status, 200);
  assert.ok(auditRes.body.data.logs.length >= 5);
});
