const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const jwt = require('jsonwebtoken');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_phase14_qa_suite_123456';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const { createNotificationService } = require('../src/services/notificationService');
const { createOrderService } = require('../src/services/orderService');
const { createPaymentService } = require('../src/services/paymentService');
const { createBarterService } = require('../src/services/barterService');
const { createRiskDetectionService } = require('../src/services/riskDetectionService');
const { createAdminService } = require('../src/services/adminService');
const { createAuthMiddleware, createOptionalAuthMiddleware } = require('../src/middleware/authMiddleware');

function buildFullStackHarness() {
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
  const deletedUrls = [];

  function match(doc, filter = {}) {
    if (!filter) return true;
    for (const [k, v] of Object.entries(filter)) {
      if (k === '$or') {
        if (!v.some((sub) => match(doc, sub))) return false;
        continue;
      }
      if (v instanceof RegExp) {
        if (!v.test(String(doc[k] || ''))) return false;
        continue;
      }
      if (v && typeof v === 'object' && !Array.isArray(v) && !(v instanceof mongoose.Types.ObjectId)) {
        const val = doc[k];
        if ('$gt' in v && !(Number(val) > v.$gt)) return false;
        if ('$gte' in v && val < v.$gte) return false;
        if ('$lte' in v && val > v.$lte) return false;
        if ('$ne' in v && String(val) === String(v.$ne)) return false;
        if ('$in' in v && !v.$in.some((item) => String(item) === String(val))) return false;
        if ('$nin' in v && v.$nin.some((item) => String(item) === String(val))) return false;
        continue;
      }
      if (Array.isArray(doc[k])) {
        if (!doc[k].some((el) => String(el) === String(v))) return false;
        continue;
      }
      if (String(doc[k]) !== String(v)) return false;
    }
    return true;
  }

  function wrapDoc(raw, store) {
    return {
      ...raw,
      async save() {
        const idx = store.findIndex((d) => String(d._id) === String(raw._id));
        this.updatedAt = new Date();
        if (idx >= 0) store[idx] = { ...store[idx], ...this };
        return this;
      },
      async deleteOne() {
        const idx = store.findIndex((d) => String(d._id) === String(raw._id));
        if (idx >= 0) store.splice(idx, 1);
      },
      toJSON() {
        const copy = { ...this };
        delete copy.save;
        delete copy.deleteOne;
        delete copy.toJSON;
        delete copy.comparePassword;
        delete copy.password;
        copy.id = String(raw._id);
        delete copy._id;
        return copy;
      },
    };
  }

  function makeQuery(rows, { single = false, wrap = null } = {}) {
    let list = [...rows];
    const query = {
      select() { return query; },
      lean() { return query; },
      populate(field) {
        list = list.map((row) => {
          const clone = { ...row };
          if (field === 'sellerId' || field === 'requesterId' || field === 'receiverId' || field === 'userId') {
            const u = users.find((x) => String(x._id) === String(clone[field]));
            if (u) clone[field] = { _id: u._id, fullName: u.fullName, village: u.village, district: u.district, role: u.role };
          }
          if (field === 'requestedProductId' || field === 'offeredProductId' || field === 'productId') {
            const p = products.find((x) => String(x._id) === String(clone[field]));
            if (p) clone[field] = { ...p };
          }
          if (field === 'orderId') {
            const o = orders.find((x) => String(x._id) === String(clone[field]));
            if (o) clone[field] = { ...o };
          }
          return clone;
        });
        return query;
      },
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
        return query;
      },
      skip(n) { list = list.slice(n); return query; },
      limit(n) { list = list.slice(0, n); return query; },
      then(resolve, reject) {
        if (single) {
          const first = list[0] || null;
          return Promise.resolve(first && wrap ? wrap(first) : first).then(resolve, reject);
        }
        return Promise.resolve(wrap ? list.map(wrap) : list).then(resolve, reject);
      },
    };
    return query;
  }

  const UserModel = {
    schema: true,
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
        suspensionReason: '',
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      users.push(raw);
      return { ...wrapDoc(raw, users), comparePassword: (c) => bcrypt.compare(c, raw.password) };
    },
    find(filter = {}) {
      return makeQuery(users.filter((u) => match(u, filter)), { wrap: (d) => wrapDoc(d, users) });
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
    schema: true,
    async create(data) {
      const raw = {
        rating: 4.8,
        reviewCount: 0,
        images: [],
        moderationStatus: 'APPROVED',
        moderationHistory: [],
        isBarterOnly: false,
        ...data,
        _id: new mongoose.Types.ObjectId(),
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(raw);
      return wrapDoc(raw, products);
    },
    find(filter = {}) {
      return makeQuery(products.filter((p) => match(p, filter)), { wrap: (d) => wrapDoc(d, products) });
    },
    async findOne(filter = {}) {
      const found = products.find((p) => match(p, filter));
      return found ? wrapDoc(found, products) : null;
    },
    async countDocuments(filter = {}) {
      return products.filter((p) => match(p, filter)).length;
    },
    findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      return makeQuery(found ? [found] : [], { single: true, wrap: (d) => wrapDoc(d, products) });
    },
    async findOneAndUpdate(filter, update) {
      const found = products.find((p) => match(p, filter));
      if (!found) return null;
      if (update.$inc) {
        for (const [k, delta] of Object.entries(update.$inc)) {
          found[k] = Number(found[k]) + delta;
        }
      }
      found.updatedAt = new Date();
      return wrapDoc(found, products);
    },
  };

  const OrderModel = {
    schema: true,
    async create(docs) {
      const arr = Array.isArray(docs) ? docs : [docs];
      return arr.map((d) => {
        const raw = { _id: new mongoose.Types.ObjectId(), statusHistory: [], paymentHistory: [], ...d, createdAt: new Date(), updatedAt: new Date() };
        orders.push(raw);
        return wrapDoc(raw, orders);
      });
    },
    find(filter = {}) {
      return makeQuery(orders.filter((o) => match(o, filter)), { wrap: (d) => wrapDoc(d, orders) });
    },
    async findById(id) {
      const found = orders.find((o) => String(o._id) === String(id));
      return found ? wrapDoc(found, orders) : null;
    },
    async findOneAndUpdate(filter, update) {
      const found = orders.find((o) => match(o, filter));
      if (!found) return null;
      if (update.$set) Object.assign(found, update.$set);
      if (update.$push) {
        for (const [k, item] of Object.entries(update.$push)) {
          found[k] = [...(found[k] || []), item];
        }
      }
      found.updatedAt = new Date();
      return wrapDoc(found, orders);
    },
  };

  const PaymentTransactionModel = {
    schema: true,
    async create(input) {
      const arr = Array.isArray(input) ? input : [input];
      const created = arr.map((d) => {
        const raw = { _id: new mongoose.Types.ObjectId(), completedAt: null, ...d, createdAt: new Date(), updatedAt: new Date() };
        transactions.push(raw);
        return wrapDoc(raw, transactions);
      });
      return Array.isArray(input) ? created : created[0];
    },
    find(filter = {}) {
      return makeQuery(transactions.filter((t) => match(t, filter)), { wrap: (d) => wrapDoc(d, transactions) });
    },
    async countDocuments(filter = {}) {
      return transactions.filter((t) => match(t, filter)).length;
    },
    async findOne(filter = {}) {
      const found = transactions.find((t) => match(t, filter));
      return found ? wrapDoc(found, transactions) : null;
    },
    async findById(id) {
      const found = transactions.find((t) => String(t._id) === String(id));
      return found ? wrapDoc(found, transactions) : null;
    },
    async findOneAndUpdate(filter, update) {
      const found = transactions.find((t) => match(t, filter));
      if (!found) return null;
      if (update.$set) Object.assign(found, update.$set);
      found.updatedAt = new Date();
      return wrapDoc(found, transactions);
    },
  };

  const BarterModel = {
    schema: true,
    async create(data) {
      const raw = {
        offerHistory: [],
        requesterConfirmedCompletion: false,
        receiverConfirmedCompletion: false,
        flaggedForReview: false,
        disputeStatus: 'NONE',
        adminNotes: [],
        status: 'PENDING',
        ...data,
        _id: new mongoose.Types.ObjectId(),
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      barters.push(raw);
      return wrapDoc(raw, barters);
    },
    find(filter = {}) {
      return makeQuery(barters.filter((b) => match(b, filter)), { wrap: (d) => wrapDoc(d, barters) });
    },
    findById(id) {
      const found = barters.find((b) => String(b._id) === String(id));
      return makeQuery(found ? [found] : [], { single: true, wrap: (d) => wrapDoc(d, barters) });
    },
    findOne(filter = {}) {
      const found = barters.find((b) => match(b, filter));
      const wrapped = found ? wrapDoc(found, barters) : null;
      return {
        select() { return Promise.resolve(wrapped); },
        then(res, rej) { return Promise.resolve(wrapped).then(res, rej); },
      };
    },
  };

  const ReportModel = {
    async create(d) { const raw = { _id: new mongoose.Types.ObjectId(), ...d, createdAt: new Date() }; reports.push(raw); return raw; },
    find(f = {}) { return makeQuery(reports.filter((r) => match(r, f))); },
    findOne(f = {}) {
      const found = reports.find((r) => match(r, f)) || null;
      return { select() { return Promise.resolve(found); }, then(res, rej) { return Promise.resolve(found).then(res, rej); } };
    },
    async countDocuments(f = {}) { return reports.filter((r) => match(r, f)).length; },
  };

  const RiskFlagModel = {
    async create(d) { const raw = { _id: new mongoose.Types.ObjectId(), status: 'OPEN', auditTrail: [], ...d, createdAt: new Date() }; riskFlags.push(raw); return wrapDoc(raw, riskFlags); },
    find(f = {}) { return makeQuery(riskFlags.filter((r) => match(r, f)), { wrap: (d) => wrapDoc(d, riskFlags) }); },
    async findById(id) { const found = riskFlags.find((r) => String(r._id) === String(id)); return found ? wrapDoc(found, riskFlags) : null; },
  };

  const NotificationModel = {
    async create(docs) {
      const arr = Array.isArray(docs) ? docs : [docs];
      for (const d of arr) notifications.push({ _id: new mongoose.Types.ObjectId(), isRead: false, ...d, createdAt: new Date() });
    },
    find(f = {}) { return makeQuery(notifications.filter((n) => match(n, f))); },
  };

  const ActivityModel = {
    async create(d) { const raw = { _id: new mongoose.Types.ObjectId(), ...d, createdAt: new Date() }; activities.push(raw); return raw; },
    find(f = {}) { return makeQuery(activities.filter((a) => match(a, f))); },
    async countDocuments(f = {}) { return activities.filter((a) => match(a, f)).length; },
  };

  const AuditLogModel = {
    async create(d) { const raw = { _id: new mongoose.Types.ObjectId(), ...d, createdAt: new Date() }; auditLogs.push(raw); return wrapDoc(raw, auditLogs); },
    find(f = {}) { return makeQuery(auditLogs.filter((l) => match(l, f)), { wrap: (d) => wrapDoc(d, auditLogs) }); },
    async countDocuments(f = {}) { return auditLogs.filter((l) => match(l, f)).length; },
  };

  const cloudinaryStub = {
    async uploadProductImages(files = []) {
      return files.map((file, idx) => `https://res.cloudinary.com/villagenova/image/upload/v1/villagenova/products/p14_${idx}_${file.originalname}`);
    },
    async deleteImagesByUrls(urls = []) {
      deletedUrls.push(...urls);
    },
  };

  const notificationService = createNotificationService(NotificationModel, UserModel);
  const authService = createAuthService(UserModel, { notificationService });
  const riskDetectionService = createRiskDetectionService({
    riskFlagModel: RiskFlagModel,
    reportModel: ReportModel,
    activityModel: ActivityModel,
    productModel: ProductModel,
    orderModel: OrderModel,
    barterModel: BarterModel,
    notificationService,
    auditLogModel: AuditLogModel,
  });
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: cloudinaryStub,
    riskDetectionService,
    notificationService,
  });
  const paymentService = createPaymentService({
    orderModel: OrderModel,
    transactionModel: PaymentTransactionModel,
  });
  const orderService = createOrderService({
    orderModel: OrderModel,
    productModel: ProductModel,
    userModel: UserModel,
    notificationService,
    riskDetectionService,
    paymentService,
    mongooseInstance: { startSession: null },
  });
  const barterService = createBarterService({
    barterModel: BarterModel,
    productModel: ProductModel,
    notificationService,
    riskDetectionService,
    cloudinaryService: cloudinaryStub,
    mongooseInstance: { startSession: null },
  });
  const adminService = createAdminService({
    userModel: UserModel,
    productModel: ProductModel,
    orderModel: OrderModel,
    transactionModel: PaymentTransactionModel,
    barterModel: BarterModel,
    reportModel: ReportModel,
    riskFlagModel: RiskFlagModel,
    auditLogModel: AuditLogModel,
    notificationService,
  });

  const app = createApp({
    authService,
    productService,
    orderService,
    paymentService,
    barterService,
    notificationService,
    riskDetectionService,
    adminService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return { app, UserModel, users, products, orders, transactions, barters, deletedUrls };
}

test('Phase 14 Security Audit: headers, JWT algo pinning, magic bytes, moderation lock, barter isolation & CSV escaping', async () => {
  const { app, UserModel, users, products, deletedUrls } = buildFullStackHarness();

  // 1. Security headers present & X-Powered-By removed
  const health = await request(app).get('/api/health');
  assert.equal(health.status, 200);
  assert.equal(health.headers['x-content-type-options'], 'nosniff');
  assert.equal(health.headers['x-frame-options'], 'DENY');
  assert.equal(health.headers['x-powered-by'], undefined);

  // 2. Register Admin (seeded), Seller A, Seller B, and Customer
  const adminUser = await users;
  assert.ok(adminUser);
  const sellerARes = await request(app).post('/api/auth/register').send({
    fullName: 'Meera Spices',
    email: 'meera.p14@villagenova.app',
    village: 'Munnar',
    district: 'Idukki',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerAToken = sellerARes.body.data.token;

  const sellerBRes = await request(app).post('/api/auth/register').send({
    fullName: 'Hari Crafts',
    email: 'hari.p14@villagenova.app',
    village: 'Aranmula',
    district: 'Pathanamthitta',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerBToken = sellerBRes.body.data.token;

  const custRes = await request(app).post('/api/auth/register').send({
    fullName: 'Ananya Nair',
    email: 'ananya.p14@villagenova.app',
    village: 'Aluva',
    district: 'Ernakulam',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const custToken = custRes.body.data.token;

  const adminReg = await request(app).post('/api/auth/register').send({
    fullName: 'Admin Attempt',
    email: 'admin.public@villagenova.app',
    village: 'TVM',
    district: 'Thiruvananthapuram',
    password: 'password123',
    role: 'ADMIN',
  });
  assert.equal(adminReg.status, 403);

  // 3. JWT alg=none rejected
  const unsignedToken = jwt.sign({ sub: String(users[0]._id), role: 'SELLER' }, '', { algorithm: 'none' });
  const algNoneRes = await request(app)
    .get('/api/products/seller/my-products')
    .set('Authorization', `Bearer ${unsignedToken}`);
  assert.equal(algNoneRes.status, 401);

  // 4. Spoofed MIME upload (plain text claiming image/jpeg) blocked by magic-byte check
  const fakeImgRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .field('name', 'Idukki Green Cardamom')
    .field('description', 'Sun cured organic Malabar cardamom.')
    .field('category', 'Spices and Masala')
    .field('price', '450')
    .field('quantity', '10')
    .field('unit', 'Kilogram')
    .field('location', 'Munnar')
    .attach('images', Buffer.from('NOT_A_REAL_JPEG_BYTES'), {
      filename: 'exploit.jpg',
      contentType: 'image/jpeg',
    });
  assert.equal(fakeImgRes.status, 400);

  // 5. Valid product listing with JPEG magic bytes succeeds
  const realImgRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .field('name', 'Malabar Black Pepper')
    .field('description', 'Whole dried black pepper harvested in Idukki.')
    .field('category', 'Spices and Masala')
    .field('price', '520')
    .field('quantity', '8')
    .field('unit', 'Kilogram')
    .field('location', 'Munnar')
    .field('barterAvailable', 'true')
    .attach('images', Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]), {
      filename: 'pepper.jpg',
      contentType: 'image/jpeg',
    });
  assert.equal(realImgRes.status, 201);
  const pepperId = realImgRes.body.data.product.id;
  const pepperImgUrl = realImgRes.body.data.product.images[0];

  // 6. Cross-tenant Cloudinary URL deletion IDOR prevention
  const sellerBCopy = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerBToken}`)
    .send({
      name: 'Brass Aranmula Mirror',
      description: 'Handcrafted traditional metal mirror.',
      category: 'Handicrafts',
      price: 1500,
      quantity: 3,
      unit: 'Piece',
      location: 'Aranmula',
      images: [pepperImgUrl],
      listingStatus: 'PUBLISHED',
    });
  assert.equal(sellerBCopy.status, 201);
  const sellerBProdId = sellerBCopy.body.data.product.id;

  await request(app)
    .delete(`/api/products/${sellerBProdId}`)
    .set('Authorization', `Bearer ${sellerBToken}`);
  assert.ok(!deletedUrls.includes(pepperImgUrl), 'Must NOT delete Cloudinary image still referenced by Seller A');

  // 7. Customer adds barter-only item via /api/barter/my-products -> excluded from storefront & checkout
  const custBarterRes = await request(app)
    .post('/api/barter/my-products')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      name: 'Banana Chips Pack',
      description: 'Homemade Kerala nendran banana chips.',
      category: 'Banana Products',
      price: 120,
      quantity: 5,
      unit: 'Pack',
      location: 'Aluva',
    });
  assert.equal(custBarterRes.status, 201);
  const custBarterId = custBarterRes.body.data.product.id;

  const catalogRes = await request(app).get('/api/products');
  assert.equal(catalogRes.status, 200);
  assert.ok(!catalogRes.body.data.products.some((p) => p.id === custBarterId));

  // Regex wildcard injection on location must NOT match all products
  const wildcardSearch = await request(app).get('/api/products?location=.*');
  assert.equal(wildcardSearch.status, 200);
  assert.equal(wildcardSearch.body.data.products.length, 0);

  // Buying customer barter-only product via order checkout must fail
  const buyBarterOnly = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${sellerBToken}`)
    .send({
      items: [{ productId: custBarterId, quantity: 1 }],
      paymentMethod: 'COD',
      shippingAddress: {
        fullName: 'Hari',
        mobileNumber: '9876543210',
        houseName: 'Craft House',
        village: 'Aranmula',
        district: 'Pathanamthitta',
        pinCode: '689533',
      },
    });
  assert.equal(buyBarterOnly.status, 400);

  // 8. Admin moderation reject blocks seller from flipping back to PUBLISHED
  await UserModel.create({
    fullName: 'System Admin',
    email: 'root.admin@villagenova.app',
    village: 'TVM',
    district: 'Thiruvananthapuram',
    password: 'adminPassword99',
    role: 'ADMIN',
  });
  const adminLogin = await request(app).post('/api/auth/login').send({
    identifier: 'root.admin@villagenova.app',
    password: 'adminPassword99',
  });
  const adminToken = adminLogin.body.data.token;

  const rejectRes = await request(app)
    .patch(`/api/admin/products/${pepperId}/reject`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ reason: 'Mislabelled harvest grade details' });
  assert.equal(rejectRes.status, 200);

  const bypassPublish = await request(app)
    .patch(`/api/products/${pepperId}/availability`)
    .set('Authorization', `Bearer ${sellerAToken}`)
    .send({ listingStatus: 'PUBLISHED' });
  assert.equal(bypassPublish.status, 403);

  // Approve back and verify seller can now re-publish before purchase
  await request(app)
    .patch(`/api/admin/products/${pepperId}/approve`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ reason: 'Seller corrected listing details' });

  const republishRes = await request(app)
    .patch(`/api/products/${pepperId}/availability`)
    .set('Authorization', `Bearer ${sellerAToken}`)
    .send({ listingStatus: 'PUBLISHED' });
  assert.equal(republishRes.status, 200);

  // 9. Missing body on /api/payments/demo/complete returns 400 (not 500)
  const emptyPayComplete = await request(app)
    .post('/api/payments/demo/complete')
    .set('Authorization', `Bearer ${custToken}`);
  assert.equal(emptyPayComplete.status, 400);

  // 10. Non-enumeration on suspended user login: wrong password -> 401, valid password -> 403
  await request(app)
    .patch(`/api/admin/users/${sellerBRes.body.data.user.id}/status`)
    .set('Authorization', `Bearer ${adminToken}`)
    .send({ isActive: false, reason: 'Temporary verification hold' });

  const suspendedWrongPwd = await request(app).post('/api/auth/login').send({
    identifier: 'hari.p14@villagenova.app',
    password: 'wrongPassword!',
  });
  assert.equal(suspendedWrongPwd.status, 401);

  const suspendedRightPwd = await request(app).post('/api/auth/login').send({
    identifier: 'hari.p14@villagenova.app',
    password: 'password123',
  });
  assert.equal(suspendedRightPwd.status, 403);

  // 11. End-to-End Customer Purchase + Simulated Payment + Seller Order Visibility
  const checkoutRes = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      items: [{ productId: pepperId, quantity: 2 }],
      paymentMethod: 'ONLINE',
      shippingAddress: {
        fullName: 'Ananya Nair',
        mobileNumber: '9876501234',
        houseName: 'Palm Grove',
        village: 'Aluva',
        district: 'Ernakulam',
        pinCode: '683101',
      },
    });
  assert.equal(checkoutRes.status, 201);
  const createdOrderId = checkoutRes.body.data.orders[0].id;
  assert.equal(products.find((p) => String(p._id) === pepperId).quantity, 6);

  const demoCreate = await request(app)
    .post('/api/payments/demo/create')
    .set('Authorization', `Bearer ${custToken}`)
    .send({ orderIds: [createdOrderId], idempotencyKey: 'p14-demo-key-1' });
  assert.equal(demoCreate.status, 201);
  const txId = demoCreate.body.data.transaction.id;

  const demoComplete = await request(app)
    .post('/api/payments/demo/complete')
    .set('Authorization', `Bearer ${custToken}`)
    .send({ transactionId: txId });
  assert.equal(demoComplete.status, 200);
  assert.equal(demoComplete.body.data.transaction.status, 'SUCCESS');

  const sellerOrders = await request(app)
    .get('/api/orders/seller/orders')
    .set('Authorization', `Bearer ${sellerAToken}`);
  assert.equal(sellerOrders.status, 200);
  assert.equal(sellerOrders.body.data.orders[0].paymentStatus, 'SUCCESS');

  // 12. CSV export sanitizes leading-whitespace formula payload & invalid range header
  products[0].name = '\t=CMD("calc")';
  const badRangeExport = await request(app)
    .get('/api/admin/reports/export?type=products&from=2026-01-01&range=30d"%0d%0aSet-Cookie:x=1')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(badRangeExport.status, 400);

  const safeCsvExport = await request(app)
    .get('/api/admin/reports/export?type=products&range=30d')
    .set('Authorization', `Bearer ${adminToken}`);
  assert.equal(safeCsvExport.status, 200);
  assert.match(safeCsvExport.text, /'[\t ]*=CMD/);
});
