const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_unit_tests_only_12345';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const { createNotificationService } = require('../src/services/notificationService');
const { createOrderService } = require('../src/services/orderService');
const {
  createAuthMiddleware,
  createOptionalAuthMiddleware,
} = require('../src/middleware/authMiddleware');

function buildOrderTestHarness() {
  const users = [];
  const products = [];
  const orders = [];
  const notifications = [];

  class InMemoryQuery {
    constructor(rows) {
      this._rows = rows;
    }
    select() {
      return this;
    }
    populate() {
      return this;
    }
    sort(spec) {
      const entries = Object.entries(spec || {});
      this._rows = [...this._rows].sort((a, b) => {
        for (const [field, dir] of entries) {
          const av = a[field] ?? 0;
          const bv = b[field] ?? 0;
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
      if (val && typeof val === 'object' && ('$gte' in val || '$lte' in val)) {
        const num = Number(doc[key]);
        if ('$gte' in val && num < val.$gte) return false;
        if ('$lte' in val && num > val.$lte) return false;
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
        const { password, ...safe } = raw;
        return { id: String(raw._id), ...safe };
      },
    };
  }

  const UserModel = {
    findOne(filter) {
      const found = users.find((u) => matchFilter(u, filter));
      if (!found) {
        return {
          select: () => Promise.resolve(null),
          then: (res, rej) => Promise.resolve(null).then(res, rej),
        };
      }
      return {
        select: () => Promise.resolve(wrapUser(found)),
        then: (res, rej) => Promise.resolve(wrapUser(found)).then(res, rej),
      };
    },
    async findById(id) {
      const found = users.find((u) => String(u._id) === String(id));
      return found ? wrapUser(found) : null;
    },
    async create(data) {
      const salt = await bcrypt.genSalt(4);
      const hashedPassword = await bcrypt.hash(data.password, salt);
      const doc = {
        _id: new mongoose.Types.ObjectId(),
        fullName: data.fullName,
        email: data.email || undefined,
        mobileNumber: data.mobileNumber || undefined,
        village: data.village,
        district: data.district,
        password: hashedPassword,
        role: data.role || 'CUSTOMER',
        profileImage: '',
        isActive: true,
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      users.push(doc);
      return wrapUser(doc);
    },
  };

  function wrapProduct(raw) {
    return {
      ...raw,
      toJSON() {
        const copy = { ...this };
        delete copy.toJSON;
        copy.id = String(raw._id);
        delete copy._id;
        return copy;
      },
    };
  }

  const ProductModel = {
    async create(data) {
      const doc = {
        _id: new mongoose.Types.ObjectId(),
        ...data,
        rating: 4.8,
        reviewCount: 10,
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(doc);
      return wrapProduct(doc);
    },
    find(filter) {
      return new InMemoryQuery(
        products.filter((p) => matchFilter(p, filter)).map(wrapProduct)
      );
    },
    async countDocuments(filter) {
      return products.filter((p) => matchFilter(p, filter)).length;
    },
    findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      return {
        populate: () => Promise.resolve(found ? wrapProduct(found) : null),
        then: (res, rej) => Promise.resolve(found ? wrapProduct(found) : null).then(res, rej),
      };
    },
    async findOneAndUpdate(filter, update) {
      const idx = products.findIndex((p) => matchFilter(p, filter));
      if (idx === -1) return null;
      if (update.$inc && typeof update.$inc.quantity === 'number') {
        products[idx].quantity += update.$inc.quantity;
        products[idx].updatedAt = new Date();
      }
      return wrapProduct(products[idx]);
    },
  };

  function wrapOrder(raw) {
    return {
      ...raw,
      async save() {
        const idx = orders.findIndex((o) => String(o._id) === String(raw._id));
        this.updatedAt = new Date();
        if (idx >= 0) orders[idx] = { ...this };
        return wrapOrder(this);
      },
      toJSON() {
        const copy = { ...this };
        delete copy.save;
        delete copy.toJSON;
        copy.id = String(raw._id);
        delete copy._id;
        return copy;
      },
    };
  }

  const OrderModel = {
    async create(docs) {
      const arr = Array.isArray(docs) ? docs : [docs];
      return arr.map((d) => {
        const doc = {
          _id: new mongoose.Types.ObjectId(),
          ...d,
          createdAt: new Date(),
          updatedAt: new Date(),
        };
        orders.push(doc);
        return wrapOrder(doc);
      });
    },
    find(filter) {
      return new InMemoryQuery(orders.filter((o) => matchFilter(o, filter)).map(wrapOrder));
    },
    async findById(id) {
      const found = orders.find((o) => String(o._id) === String(id));
      return found ? wrapOrder(found) : null;
    },
  };

  function wrapNotification(raw) {
    return {
      ...raw,
      toJSON() {
        const copy = { ...this };
        delete copy.toJSON;
        copy.id = String(raw._id);
        delete copy._id;
        return copy;
      },
    };
  }

  const NotificationModel = {
    async create(docs) {
      const arr = Array.isArray(docs) ? docs : [docs];
      return arr.map((d) => {
        const doc = {
          _id: new mongoose.Types.ObjectId(),
          ...d,
          isRead: false,
          createdAt: new Date(),
          updatedAt: new Date(),
        };
        notifications.push(doc);
        return wrapNotification(doc);
      });
    },
    find(filter) {
      return new InMemoryQuery(
        notifications.filter((n) => matchFilter(n, filter)).map(wrapNotification)
      );
    },
    async findOneAndUpdate(filter, update) {
      const idx = notifications.findIndex((n) => matchFilter(n, filter));
      if (idx === -1) return null;
      Object.assign(notifications[idx], update);
      return wrapNotification(notifications[idx]);
    },
    async updateMany(filter, update) {
      notifications.forEach((n) => {
        if (matchFilter(n, filter)) Object.assign(n, update);
      });
    },
  };

  const mockCloudinaryService = {
    async uploadProductImages(files = []) {
      return files.map((f, i) => `https://res.cloudinary.com/demo/image/upload/v1/${i}_${f.originalname}.jpg`);
    },
    async deleteImagesByUrls() {},
  };

  const authService = createAuthService(UserModel);
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: mockCloudinaryService,
  });
  const notificationService = createNotificationService(NotificationModel);
  const paymentService = { recordCodOrders: async () => {} };
  const orderService = createOrderService({
    orderModel: OrderModel,
    productModel: ProductModel,
    userModel: UserModel,
    notificationService,
    paymentService,
    mongooseInstance: {},
  });

  const app = createApp({
    authService,
    productService,
    notificationService,
    paymentService,
    orderService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return { app, products, orders, notifications };
}

const VALID_ADDRESS = {
  fullName: 'Aarav Verma',
  mobileNumber: '+91 98765 43210',
  houseName: 'Green Cottage 14',
  village: 'Sundarpur',
  district: 'Varanasi',
  pinCode: '221005',
};

test('Multi-seller checkout splits seller orders, recalculates totals, decrements stock, and prevents duplicates', async () => {
  const { app, products } = buildOrderTestHarness();

  const custRes = await request(app).post('/api/auth/register').send({
    fullName: 'Aarav Verma',
    email: 'aarav@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const customerToken = custRes.body.data.token;

  const sellerARes = await request(app).post('/api/auth/register').send({
    fullName: 'Lakshmi Devi',
    email: 'lakshmi@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerAToken = sellerARes.body.data.token;

  const sellerBRes = await request(app).post('/api/auth/register').send({
    fullName: 'Bunkar Collective',
    email: 'bunkar@villagenova.app',
    village: 'Chanderi',
    district: 'Ashoknagar',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerBToken = sellerBRes.body.data.token;

  const prodARes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .send({
      name: 'Organic Finger Millet',
      description: 'Stone-cleaned heirloom ragi from Kolaripur.',
      category: 'Grains & Millets',
      price: 180,
      quantity: 10,
      unit: 'Kilogram',
      location: 'Kolaripur',
      images: ['https://res.cloudinary.com/demo/image/upload/v1/ragi.jpg'],
      listingStatus: 'PUBLISHED',
    });
  const prodAId = prodARes.body.data.product.id;

  const prodBRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerBToken}`)
    .send({
      name: 'Handwoven Khadi Stole',
      description: 'Naturally dyed breathable cotton stole.',
      category: 'Handloom',
      price: 650,
      quantity: 5,
      unit: 'Piece',
      location: 'Chanderi',
      images: ['https://res.cloudinary.com/demo/image/upload/v1/khadi.jpg'],
      listingStatus: 'PUBLISHED',
    });
  const prodBId = prodBRes.body.data.product.id;

  // Place multi-seller order with idempotencyKey
  const orderPayload = {
    items: [
      { productId: prodAId, quantity: 2 },
      { productId: prodBId, quantity: 1 },
    ],
    shippingAddress: VALID_ADDRESS,
    paymentMethod: 'COD',
    paymentStatus: 'SUCCESS',
    idempotencyKey: 'checkout_key_001',
  };

  const placeRes = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send(orderPayload);

  assert.equal(placeRes.status, 201);
  assert.equal(placeRes.body.data.orders.length, 2);
  assert.ok(placeRes.body.data.orders.every((order) => order.paymentStatus === 'COD_PENDING'));

  const sellerAOrder = placeRes.body.data.orders.find((o) => o.items[0].productId === prodAId);
  const sellerBOrder = placeRes.body.data.orders.find((o) => o.items[0].productId === prodBId);

  // Server recalculated totals: 2*180=360 (+30 delivery = 390), 1*650=650 (+0 free delivery = 650)
  assert.equal(sellerAOrder.subtotal, 360);
  assert.equal(sellerAOrder.deliveryCharge, 30);
  assert.equal(sellerAOrder.totalAmount, 390);
  assert.equal(sellerBOrder.subtotal, 650);
  assert.equal(sellerBOrder.deliveryCharge, 0);
  assert.equal(sellerBOrder.totalAmount, 650);

  // Stock decremented atomically
  assert.equal(products.find((p) => String(p._id) === prodAId).quantity, 8);
  assert.equal(products.find((p) => String(p._id) === prodBId).quantity, 4);

  // Duplicate idempotencyKey returns existing orders without double-decrementing stock
  const dupRes = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send(orderPayload);
  assert.equal(dupRes.status, 200);
  assert.equal(dupRes.body.data.duplicatePrevented, true);
  assert.equal(products.find((p) => String(p._id) === prodAId).quantity, 8);

  // Notifications created for both sellers
  const sellerANotif = await request(app)
    .get('/api/notifications')
    .set('Authorization', `Bearer ${sellerAToken}`);
  assert.equal(sellerANotif.status, 200);
  assert.equal(sellerANotif.body.data.unreadCount, 1);
  assert.equal(sellerANotif.body.data.notifications[0].type, 'ORDER_PLACED');
});

test('Order stock limits, seller status transitions, cancellation stock restoration, and role access', async () => {
  const { app, products, orders } = buildOrderTestHarness();

  const custRes = await request(app).post('/api/auth/register').send({
    fullName: 'Customer Two',
    email: 'cust2@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const customerToken = custRes.body.data.token;

  const sellerRes = await request(app).post('/api/auth/register').send({
    fullName: 'Seller Two',
    email: 'seller2@villagenova.app',
    village: 'Rampur',
    district: 'Varanasi',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerToken = sellerRes.body.data.token;

  const prodRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({
      name: 'Bilona Cow Ghee',
      description: 'Slow-churned A2 village ghee in small batches.',
      category: 'Dairy Products',
      price: 540,
      quantity: 3,
      unit: 'Litre',
      location: 'Rampur',
      images: ['https://res.cloudinary.com/demo/image/upload/v1/ghee.jpg'],
      listingStatus: 'PUBLISHED',
    });
  const prodId = prodRes.body.data.product.id;

  const invalidCoordinates = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({
      items: [{ productId: prodId, quantity: 1 }],
      shippingAddress: { ...VALID_ADDRESS, latitude: 12.9 },
      paymentMethod: 'COD',
    });
  assert.equal(invalidCoordinates.status, 400);
  assert.match(invalidCoordinates.body.message, /Both delivery coordinates/);
  assert.equal(products[0].quantity, 3);

  // Overselling rejected (requested 4 when stock is 3)
  const oversell = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({
      items: [{ productId: prodId, quantity: 4 }],
      shippingAddress: VALID_ADDRESS,
      paymentMethod: 'COD',
    });
  assert.equal(oversell.status, 400);
  assert.equal(products[0].quantity, 3);

  // Place valid order for qty 2 -> stock becomes 1
  const order1Res = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({
      items: [{ productId: prodId, quantity: 2 }],
      shippingAddress: VALID_ADDRESS,
      paymentMethod: 'ONLINE',
    });
  assert.equal(order1Res.status, 201);
  const order1 = order1Res.body.data.orders[0];
  assert.equal(order1.paymentStatus, 'PENDING');
  assert.equal(products[0].quantity, 1);

  // Customer cannot access seller incoming orders
  const custSellerOrders = await request(app)
    .get('/api/orders/seller/orders')
    .set('Authorization', `Bearer ${customerToken}`);
  assert.equal(custSellerOrders.status, 403);

  const unpaidAccept = await request(app)
    .patch(`/api/orders/${order1.id}/status`)
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({ orderStatus: 'CONFIRMED' });
  assert.equal(unpaidAccept.status, 400);
  assert.match(unpaidAccept.body.message, /successful payment/);
  orders.find((order) => String(order._id) === order1.id).paymentStatus = 'SUCCESS';

  // Invalid transition PENDING -> DELIVERED blocked
  const invalidJump = await request(app)
    .patch(`/api/orders/${order1.id}/status`)
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({ orderStatus: 'DELIVERED' });
  assert.equal(invalidJump.status, 400);

  // Seller accepts -> processing -> shipped -> delivered
  for (const nextStatus of ['CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED']) {
    const stepRes = await request(app)
      .patch(`/api/orders/${order1.id}/status`)
      .set('Authorization', `Bearer ${sellerToken}`)
      .send({ orderStatus: nextStatus });
    assert.equal(stepRes.status, 200);
    assert.equal(stepRes.body.data.order.orderStatus, nextStatus);
  }

  // Delivered order cannot be cancelled by customer
  const cancelDelivered = await request(app)
    .patch(`/api/orders/${order1.id}/cancel`)
    .set('Authorization', `Bearer ${customerToken}`)
    .send({});
  assert.equal(cancelDelivered.status, 400);

  // Place second order for remaining qty 1 -> stock 0, then customer cancels -> stock restored to 1!
  const order2Res = await request(app)
    .post('/api/orders')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({
      items: [{ productId: prodId, quantity: 1 }],
      shippingAddress: VALID_ADDRESS,
      paymentMethod: 'COD',
    });
  assert.equal(order2Res.status, 201);
  const order2Id = order2Res.body.data.orders[0].id;
  assert.equal(products[0].quantity, 0);

  const cancelRes = await request(app)
    .patch(`/api/orders/${order2Id}/cancel`)
    .set('Authorization', `Bearer ${customerToken}`)
    .send({ reason: 'Changed mind' });
  assert.equal(cancelRes.status, 200);
  assert.equal(cancelRes.body.data.order.orderStatus, 'CANCELLED');
  assert.equal(products[0].quantity, 1);
});
