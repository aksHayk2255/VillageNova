const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_barter_tests_only_12345';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const { createNotificationService } = require('../src/services/notificationService');
const { createBarterService } = require('../src/services/barterService');
const { createAuthMiddleware, createOptionalAuthMiddleware } = require('../src/middleware/authMiddleware');

function buildBarterTestHarness() {
  const users = [];
  const products = [];
  const barterRequests = [];
  const notifications = [];

  class InMemoryQuery {
    constructor(rows, { single = false } = {}) {
      this._rows = rows;
      this._single = single;
    }
    populate(field) {
      this._rows = this._rows.map((row) => {
        const clone = { ...row };
        if (field === 'sellerId') {
          const u = users.find((x) => String(x._id) === String(clone.sellerId));
          if (u) clone.sellerId = { _id: u._id, fullName: u.fullName, village: u.village, district: u.district };
        }
        if (field === 'requesterId') {
          const u = users.find((x) => String(x._id) === String(clone.requesterId));
          if (u) clone.requesterId = { _id: u._id, fullName: u.fullName, village: u.village, district: u.district };
        }
        if (field === 'receiverId') {
          const u = users.find((x) => String(x._id) === String(clone.receiverId));
          if (u) clone.receiverId = { _id: u._id, fullName: u.fullName, village: u.village, district: u.district };
        }
        if (field === 'requestedProductId') {
          const p = products.find((x) => String(x._id) === String(clone.requestedProductId));
          if (p) clone.requestedProductId = { ...p };
        }
        if (field === 'offeredProductId') {
          const p = products.find((x) => String(x._id) === String(clone.offeredProductId));
          if (p) clone.offeredProductId = { ...p };
        }
        return clone;
      });
      return this;
    }
    select() {
      return this;
    }
    sort(spec) {
      const entries = Object.entries(spec || {});
      this._rows = [...this._rows].sort((a, b) => {
        for (const [f, dir] of entries) {
          const av = a[f] ?? 0;
          const bv = b[f] ?? 0;
          if (av < bv) return -1 * dir;
          if (av > bv) return 1 * dir;
        }
        return 0;
      });
      return this;
    }
    skip(n) {
      this._rows = this._rows.slice(n);
      return this;
    }
    limit(n) {
      this._rows = this._rows.slice(0, n);
      return this;
    }
    then(resolve, reject) {
      if (this._single) {
        const first = this._rows[0] || null;
        return Promise.resolve(first ? wrapBarterDoc(first) : null).then(resolve, reject);
      }
      return Promise.resolve(this._rows).then(resolve, reject);
    }
  }

  function matchFilter(doc, filter) {
    if (!filter) return true;
    for (const [key, val] of Object.entries(filter)) {
      if (key === '$or') {
        if (!val.some((sub) => matchFilter(doc, sub))) return false;
        continue;
      }
      if (val instanceof RegExp) {
        if (!val.test(String(doc[key] || ''))) return false;
        continue;
      }
      if (val && typeof val === 'object') {
        if ('$gt' in val && !(Number(doc[key]) > val.$gt)) return false;
        if ('$gte' in val && !(Number(doc[key]) >= val.$gte)) return false;
        if ('$in' in val && !val.$in.includes(doc[key])) return false;
        continue;
      }
      if (String(doc[key]) !== String(val)) return false;
    }
    return true;
  }

  function wrapUser(raw) {
    return {
      ...raw,
      comparePassword(candidate) {
        return bcrypt.compare(candidate, raw.password);
      },
      toJSON() {
        const copy = { ...raw };
        copy.id = String(raw._id);
        delete copy._id;
        delete copy.password;
        return copy;
      },
    };
  }

  function wrapProduct(raw) {
    return {
      ...raw,
      async save() {
        const idx = products.findIndex((p) => String(p._id) === String(raw._id));
        if (idx >= 0) products[idx] = raw;
        return wrapProduct(raw);
      },
      toJSON() {
        return { ...this, id: String(raw._id) };
      },
    };
  }

  function wrapBarterDoc(raw) {
    const underlying = barterRequests.find((b) => String(b._id) === String(raw._id)) || raw;
    return {
      ...raw,
      async save() {
        Object.assign(underlying, {
          status: this.status,
          requestedQuantity: this.requestedQuantity,
          offeredQuantity: this.offeredQuantity,
          cashAdjustment: this.cashAdjustment,
          counterOffer: this.counterOffer,
          offerHistory: this.offerHistory,
          deliveryCoordination: this.deliveryCoordination,
          requesterConfirmedCompletion: this.requesterConfirmedCompletion,
          receiverConfirmedCompletion: this.receiverConfirmedCompletion,
          flaggedForReview: this.flaggedForReview,
          flagReason: this.flagReason,
          flaggedBy: this.flaggedBy,
          expiresAt: this.expiresAt,
          completedAt: this.completedAt,
          updatedAt: new Date(),
        });
        return this;
      },
      toJSON() {
        return { ...this, id: String(raw._id) };
      },
    };
  }

  const UserModel = {
    async findOne(filter) {
      const found = users.find((u) => {
        if (filter.$or) {
          return filter.$or.some((sub) =>
            Object.entries(sub).every(([k, v]) => u[k] === v)
          );
        }
        return Object.entries(filter).every(([k, v]) => u[k] === v);
      });
      return found ? wrapUser(found) : null;
    },
    async findById(id) {
      const found = users.find((u) => String(u._id) === String(id));
      return found ? wrapUser(found) : null;
    },
    async create(data) {
      const doc = { ...data, _id: new mongoose.Types.ObjectId(), isActive: true, createdAt: new Date() };
      users.push(doc);
      return wrapUser(doc);
    },
  };

  const ProductModel = {
    async create(data) {
      const doc = {
        rating: 4.8,
        reviewCount: 0,
        images: [],
        barterAvailable: false,
        barterPreferences: '',
        barterPreferredCategories: [],
        barterPreferredItems: '',
        barterPartialCashAllowed: true,
        listingStatus: 'PUBLISHED',
        ...data,
        _id: new mongoose.Types.ObjectId(),
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(doc);
      return wrapProduct(doc);
    },
    find(filter = {}) {
      return new InMemoryQuery(products.filter((p) => matchFilter(p, filter)));
    },
    async countDocuments(filter = {}) {
      return products.filter((p) => matchFilter(p, filter)).length;
    },
    async findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      return found ? wrapProduct(found) : null;
    },
    async findOneAndUpdate(filter, update) {
      const found = products.find((p) => matchFilter(p, filter));
      if (!found) return null;
      if (update.$inc) {
        for (const [k, delta] of Object.entries(update.$inc)) {
          found[k] = Number(found[k]) + delta;
        }
      }
      found.updatedAt = new Date();
      return wrapProduct(found);
    },
  };

  const BarterRequestModel = {
    async create(data) {
      const doc = {
        offerHistory: [],
        offeredProductImages: [],
        requesterConfirmedCompletion: false,
        receiverConfirmedCompletion: false,
        flaggedForReview: false,
        flagReason: '',
        status: 'PENDING',
        ...data,
        _id: new mongoose.Types.ObjectId(),
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      barterRequests.push(doc);
      return wrapBarterDoc(doc);
    },
    find(filter = {}) {
      return new InMemoryQuery(
        barterRequests.filter((b) => matchFilter(b, filter)).map((b) => ({ ...b }))
      );
    },
    findById(id) {
      const matched = barterRequests.filter((b) => String(b._id) === String(id)).map((b) => ({ ...b }));
      return new InMemoryQuery(matched, { single: true });
    },
    async findOne(filter = {}) {
      const found = barterRequests.find((b) => matchFilter(b, filter));
      return found ? wrapBarterDoc(found) : null;
    },
  };

  const NotificationModel = {
    async create(docs) {
      const items = Array.isArray(docs) ? docs : [docs];
      for (const item of items) {
        notifications.push({
          ...item,
          _id: new mongoose.Types.ObjectId(),
          isRead: false,
          createdAt: new Date(),
          toJSON() {
            return { ...this, id: String(this._id) };
          },
        });
      }
    },
    find(filter = {}) {
      return new InMemoryQuery(notifications.filter((n) => matchFilter(n, filter)));
    },
  };

  const authService = createAuthService(UserModel);
  const notificationService = createNotificationService(NotificationModel);
  const cloudinaryStub = { uploadProductImages: async () => [] };
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: cloudinaryStub,
  });
  const barterService = createBarterService({
    barterModel: BarterRequestModel,
    productModel: ProductModel,
    notificationService,
    cloudinaryService: cloudinaryStub,
    mongooseInstance: { startSession: null },
  });

  const app = createApp({
    authService,
    productService,
    notificationService,
    barterService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return { app, products, barterRequests, notifications };
}

test('Barter hub lists only eligible published listings and creates validated barter request', async () => {
  const { app, products } = buildBarterTestHarness();

  const sellerReg = await request(app).post('/api/auth/register').send({
    fullName: 'Lakshmi Seller',
    email: 'lakshmi.barter@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerToken = sellerReg.body.data.token;

  const custReg = await request(app).post('/api/auth/register').send({
    fullName: 'Aarav Customer',
    email: 'aarav.barter@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const custToken = custReg.body.data.token;

  // Seller creates a barter-eligible honey product with structured preferences
  const honeyRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({
      name: 'Pure Raw Forest Honey',
      description: 'Harvested forest honey in glass jar.',
      category: 'Honey & Natural Products',
      price: 420,
      quantity: 5,
      unit: 'Litre',
      location: 'Kolaripur',
      barterAvailable: true,
      barterPreferences: 'Open to handmade crafts or grains',
      barterPreferredCategories: ['Grains & Millets', 'Handicrafts'],
      barterPreferredItems: 'Rice, vegetables, and grains',
      barterPartialCashAllowed: true,
      images: ['https://example.com/honey.jpg'],
      listingStatus: 'PUBLISHED',
    });
  assert.equal(honeyRes.status, 201);
  const honeyId = honeyRes.body.data.product.id;

  // Seller creates a non-barter listing (must NOT appear in /api/barter/products)
  await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({
      name: 'Cash Only Ghee',
      description: 'Not available for exchange.',
      category: 'Dairy Products',
      price: 600,
      quantity: 4,
      unit: 'Litre',
      location: 'Kolaripur',
      barterAvailable: false,
      images: ['https://example.com/ghee.jpg'],
      listingStatus: 'PUBLISHED',
    });

  // Customer adds their own rice item to offer
  const riceRes = await request(app)
    .post('/api/barter/my-products')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      name: 'Heirloom Red Rice',
      description: 'Sun-dried village rice harvest.',
      category: 'Grains & Millets',
      price: 90,
      quantity: 10,
      unit: 'Kilogram',
      location: 'Sundarpur',
    });
  assert.equal(riceRes.status, 201);
  const riceId = riceRes.body.data.product.id;

  // 1. Customer views barter-eligible products
  const hubRes = await request(app).get('/api/barter/products?category=Honey%20%26%20Natural%20Products');
  assert.equal(hubRes.status, 200);
  assert.equal(hubRes.body.data.products.length, 1);
  assert.equal(hubRes.body.data.products[0].name, 'Pure Raw Forest Honey');
  assert.equal(hubRes.body.data.products[0].barterPartialCashAllowed, true);

  // Self-exchange blocked
  const selfRes = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: riceId,
      offeredProductId: riceId,
      requestedQuantity: 1,
      offeredQuantity: 1,
    });
  assert.equal(selfRes.status, 400);

  // Insufficient offered stock blocked
  const overQtyRes = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: honeyId,
      offeredProductId: riceId,
      requestedQuantity: 1,
      offeredQuantity: 50,
    });
  assert.equal(overQtyRes.status, 409);

  // 2. Customer submits valid barter request
  const createReqRes = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: honeyId,
      offeredProductId: riceId,
      requestedQuantity: 1,
      offeredQuantity: 4,
      message: 'Happy to exchange 4 kg rice + Rs. 60 for 1 litre honey.',
      cashAdjustmentAmount: 60,
      cashAdjustmentDirection: 'REQUESTER_PAYS',
    });
  assert.equal(createReqRes.status, 201, JSON.stringify(createReqRes.body));
  const reqId = createReqRes.body.data.request.id;
  assert.equal(createReqRes.body.data.request.status, 'PENDING');

  // 3. Product owner receives request & notification
  const receivedRes = await request(app)
    .get('/api/barter/requests/received')
    .set('Authorization', `Bearer ${sellerToken}`);
  assert.equal(receivedRes.status, 200);
  assert.equal(receivedRes.body.data.requests.length, 1);
  assert.equal(receivedRes.body.data.requests[0].id, reqId);

  const notifRes = await request(app)
    .get('/api/notifications')
    .set('Authorization', `Bearer ${sellerToken}`);
  assert.equal(notifRes.status, 200);
  assert.ok(notifRes.body.data.notifications.some((n) => n.type === 'BARTER_REQUEST_CREATED'));

  // Stock must NOT change before completion
  assert.equal(products.find((p) => String(p._id) === honeyId).quantity, 5);
  assert.equal(products.find((p) => String(p._id) === riceId).quantity, 10);
});

test('Full barter accept, dual confirmation completion, and atomic inventory update', async () => {
  const { app, products } = buildBarterTestHarness();

  const sReg = await request(app).post('/api/auth/register').send({
    fullName: 'Owner Seller',
    email: 'owner.accept@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const ownerToken = sReg.body.data.token;

  const cReg = await request(app).post('/api/auth/register').send({
    fullName: 'Swap Customer',
    email: 'swap.customer@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const custToken = cReg.body.data.token;

  const thirdReg = await request(app).post('/api/auth/register').send({
    fullName: 'Intruder User',
    email: 'intruder@villagenova.app',
    village: 'Rampur',
    district: 'Lucknow',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const thirdToken = thirdReg.body.data.token;

  const potRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${ownerToken}`)
    .send({
      name: 'Terracotta Water Pot',
      description: 'Hand-thrown clay water pot.',
      category: 'Handicrafts',
      price: 300,
      quantity: 6,
      unit: 'Piece',
      location: 'Kolaripur',
      barterAvailable: true,
      images: ['https://example.com/pot.jpg'],
      listingStatus: 'PUBLISHED',
    });
  const potId = potRes.body.data.product.id;

  const milletRes = await request(app)
    .post('/api/barter/my-products')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      name: 'Pearl Millet',
      description: 'Organic farm millet harvest.',
      category: 'Grains & Millets',
      price: 100,
      quantity: 8,
      unit: 'Kilogram',
      location: 'Sundarpur',
    });
  const milletId = milletRes.body.data.product.id;

  const created = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: potId,
      offeredProductId: milletId,
      requestedQuantity: 2,
      offeredQuantity: 5,
    });
  const reqId = created.body.data.request.id;

  // Unauthorized third party cannot view or accept
  assert.equal(
    (await request(app).get(`/api/barter/requests/${reqId}`).set('Authorization', `Bearer ${thirdToken}`)).status,
    403
  );
  assert.equal(
    (
      await request(app)
        .patch(`/api/barter/requests/${reqId}/accept`)
        .set('Authorization', `Bearer ${custToken}`)
        .send({ confirmed: true })
    ).status,
    403
  );

  // Explicit confirmation required
  assert.equal(
    (
      await request(app)
        .patch(`/api/barter/requests/${reqId}/accept`)
        .set('Authorization', `Bearer ${ownerToken}`)
        .send({ confirmed: false })
    ).status,
    400
  );

  // 4. Owner accepts request
  const acceptRes = await request(app)
    .patch(`/api/barter/requests/${reqId}/accept`)
    .set('Authorization', `Bearer ${ownerToken}`)
    .send({ confirmed: true });
  assert.equal(acceptRes.status, 200);
  assert.equal(acceptRes.body.data.request.status, 'ACCEPTED');

  // Stock still unchanged before dual completion
  assert.equal(products.find((p) => String(p._id) === potId).quantity, 6);
  assert.equal(products.find((p) => String(p._id) === milletId).quantity, 8);

  // Coordinate pickup
  const coordRes = await request(app)
    .patch(`/api/barter/requests/${reqId}/coordinate`)
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      method: 'LOCAL_MEETUP',
      pickupLocation: 'Sundarpur Haat Bazaar',
      notes: 'Saturday 10 AM',
    });
  assert.equal(coordRes.status, 200);
  assert.equal(coordRes.body.data.request.deliveryCoordination.method, 'LOCAL_MEETUP');

  // 9. First party confirms completion -> still ACCEPTED
  const c1 = await request(app)
    .patch(`/api/barter/requests/${reqId}/complete`)
    .set('Authorization', `Bearer ${custToken}`);
  assert.equal(c1.status, 200);
  assert.equal(c1.body.data.request.status, 'ACCEPTED');
  assert.equal(c1.body.data.request.requesterConfirmedCompletion, true);
  assert.equal(c1.body.data.request.receiverConfirmedCompletion, false);

  // Duplicate confirmation by same party blocked
  assert.equal(
    (await request(app).patch(`/api/barter/requests/${reqId}/complete`).set('Authorization', `Bearer ${custToken}`))
      .status,
    409
  );

  // 10. Second party confirms -> COMPLETED & inventories updated safely
  const c2 = await request(app)
    .patch(`/api/barter/requests/${reqId}/complete`)
    .set('Authorization', `Bearer ${ownerToken}`);
  assert.equal(c2.status, 200);
  assert.equal(c2.body.data.request.status, 'COMPLETED');
  assert.equal(products.find((p) => String(p._id) === potId).quantity, 4);
  assert.equal(products.find((p) => String(p._id) === milletId).quantity, 3);
});

test('Counter-offer workflow, rejection, cancellation, and flagging for review', async () => {
  const { app } = buildBarterTestHarness();

  const sReg = await request(app).post('/api/auth/register').send({
    fullName: 'Weave Seller',
    email: 'weave@villagenova.app',
    village: 'Chanderi',
    district: 'Ashoknagar',
    password: 'password123',
    role: 'SELLER',
  });
  const ownerToken = sReg.body.data.token;

  const cReg = await request(app).post('/api/auth/register').send({
    fullName: 'Buyer Two',
    email: 'buyer2@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const custToken = cReg.body.data.token;

  const stoleRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${ownerToken}`)
    .send({
      name: 'Handwoven Cotton Stole',
      description: 'Traditional handloom cotton stole.',
      category: 'Handloom',
      price: 550,
      quantity: 5,
      unit: 'Piece',
      location: 'Chanderi',
      barterAvailable: true,
      images: ['https://example.com/stole.jpg'],
      listingStatus: 'PUBLISHED',
    });
  const stoleId = stoleRes.body.data.product.id;

  const spiceRes = await request(app)
    .post('/api/barter/my-products')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      name: 'Turmeric Powder',
      description: 'Farm-grown sun-dried turmeric.',
      category: 'Homemade Products',
      price: 120,
      quantity: 10,
      unit: 'Kilogram',
      location: 'Kolaripur',
    });
  const spiceId = spiceRes.body.data.product.id;

  // Request #1: Counter-offer -> Customer accepts counter-offer -> Flagged for review
  const r1 = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: stoleId,
      offeredProductId: spiceId,
      requestedQuantity: 1,
      offeredQuantity: 3,
    });
  const r1Id = r1.body.data.request.id;

  const counterRes = await request(app)
    .post(`/api/barter/requests/${r1Id}/counter-offer`)
    .set('Authorization', `Bearer ${ownerToken}`)
    .send({
      offeredQuantity: 4,
      requestedQuantity: 1,
      cashAdjustmentAmount: 50,
      cashAdjustmentDirection: 'REQUESTER_PAYS',
      message: 'Please make it 4 kg turmeric + Rs 50.',
      expiresInDays: 3,
    });
  assert.equal(counterRes.status, 200);
  assert.equal(counterRes.body.data.request.status, 'COUNTER_OFFERED');

  // Owner cannot respond to their own counter-offer (403)
  assert.equal(
    (
      await request(app)
        .patch(`/api/barter/requests/${r1Id}/respond-counter`)
        .set('Authorization', `Bearer ${ownerToken}`)
        .send({ action: 'ACCEPT', confirmed: true })
    ).status,
    403
  );

  // Customer accepts counter-offer
  const respRes = await request(app)
    .patch(`/api/barter/requests/${r1Id}/respond-counter`)
    .set('Authorization', `Bearer ${custToken}`)
    .send({ action: 'ACCEPT', confirmed: true });
  assert.equal(respRes.status, 200);
  assert.equal(respRes.body.data.request.status, 'ACCEPTED');
  assert.equal(respRes.body.data.request.offeredQuantity, 4);
  assert.equal(respRes.body.data.request.cashAdjustment.amount, 50);
  assert.ok(respRes.body.data.request.offerHistory.length >= 3);

  // Flag for admin review
  const flagRes = await request(app)
    .patch(`/api/barter/requests/${r1Id}/flag`)
    .set('Authorization', `Bearer ${custToken}`)
    .send({ reason: 'Item quantity discrepancy noticed at meetup.' });
  assert.equal(flagRes.status, 200);
  assert.equal(flagRes.body.data.request.flaggedForReview, true);

  // Request #2: Customer cancels pending request
  const r2 = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: stoleId,
      offeredProductId: spiceId,
      requestedQuantity: 1,
      offeredQuantity: 5,
    });
  const r2Id = r2.body.data.request.id;

  const cancelRes = await request(app)
    .patch(`/api/barter/requests/${r2Id}/cancel`)
    .set('Authorization', `Bearer ${custToken}`)
    .send({ reason: 'Changed plan' });
  assert.equal(cancelRes.status, 200);
  assert.equal(cancelRes.body.data.request.status, 'CANCELLED');

  // Request #3: Owner rejects pending request
  const r3 = await request(app)
    .post('/api/barter/requests')
    .set('Authorization', `Bearer ${custToken}`)
    .send({
      requestedProductId: stoleId,
      offeredProductId: spiceId,
      requestedQuantity: 1,
      offeredQuantity: 2,
    });
  const rejectRes = await request(app)
    .patch(`/api/barter/requests/${r3.body.data.request.id}/reject`)
    .set('Authorization', `Bearer ${ownerToken}`)
    .send({ reason: 'Need different category' });
  assert.equal(rejectRes.status, 200);
  assert.equal(rejectRes.body.data.request.status, 'REJECTED');
});
