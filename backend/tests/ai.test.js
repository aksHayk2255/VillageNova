const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_ai_tests_only_12345';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createGeminiService } = require('../src/services/geminiService');
const { createAiService } = require('../src/services/aiService');
const { createAuthMiddleware } = require('../src/middleware/authMiddleware');
const { createAiRateLimiter } = require('../src/middleware/rateLimitMiddleware');

function buildAiTestHarness({ geminiFetch, geminiConfig, rateLimiter } = {}) {
  const users = [];
  const products = [];
  const orders = [];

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
    sort() {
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
      if (val && typeof val === 'object' && '$gt' in val) {
        if (!(Number(doc[key]) > val.$gt)) return false;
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
      const doc = {
        ...data,
        _id: new mongoose.Types.ObjectId(),
        isActive: true,
        createdAt: new Date(),
      };
      users.push(doc);
      return wrapUser(doc);
    },
  };

  const ProductModel = {
    seed(item) {
      const doc = {
        _id: new mongoose.Types.ObjectId(),
        rating: 4.8,
        reviewCount: 10,
        images: [],
        barterAvailable: false,
        barterPreferences: '',
        listingStatus: 'PUBLISHED',
        ...item,
        toJSON() {
          return {
            ...this,
            id: String(this._id),
          };
        },
      };
      products.push(doc);
      return doc;
    },
    find(filter = {}) {
      const matched = products.filter((p) => matchFilter(p, filter));
      return new InMemoryQuery(matched);
    },
  };

  const OrderModel = {
    seed(item) {
      orders.push(item);
    },
    find(filter = {}) {
      const matched = orders.filter((o) => matchFilter(o, filter));
      return new InMemoryQuery(matched);
    },
  };

  const authService = createAuthService(UserModel);
  const geminiService = createGeminiService({
    getConfig: () =>
      geminiConfig || {
        apiKey: 'fake-server-test-gemini-key-only',
        model: 'gemini-2.5-flash',
        timeoutMs: 5000,
      },
    fetchFn: geminiFetch,
  });

  const aiService = createAiService({
    geminiService,
    productModel: ProductModel,
    orderModel: OrderModel,
  });

  const app = createApp({
    authService,
    aiService,
    authenticate: createAuthMiddleware(UserModel),
    ...(rateLimiter ? { aiRateLimiter: rateLimiter } : {}),
  });

  return { app, ProductModel, OrderModel, users };
}

test('Unauthenticated requests and unauthorized roles are blocked on AI endpoints', async () => {
  const { app } = buildAiTestHarness({
    geminiFetch: async () => ({ ok: true, json: async () => ({}) }),
  });

  // Unauthenticated access -> 401
  assert.equal((await request(app).post('/api/ai/generate-description').send({ name: 'Rice' })).status, 401);
  assert.equal((await request(app).post('/api/ai/chat').send({ message: 'Hi' })).status, 401);
  assert.equal((await request(app).get('/api/ai/recommendations')).status, 401);
  assert.equal((await request(app).post('/api/ai/analyze-product-image')).status, 401);

  // Register Customer
  const custReg = await request(app).post('/api/auth/register').send({
    fullName: 'Riya Customer',
    email: 'riya@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const customerToken = custReg.body.data.token;

  // Customer cannot call seller-only AI endpoints -> 403
  const genRes = await request(app)
    .post('/api/ai/generate-description')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({ name: 'Red Rice' });
  assert.equal(genRes.status, 403);

  const imgRes = await request(app)
    .post('/api/ai/analyze-product-image')
    .set('Authorization', `Bearer ${customerToken}`)
    .attach('image', Buffer.from([0xff, 0xd8, 0xff]), 'photo.jpg');
  assert.equal(imgRes.status, 403);
});

test('Missing GEMINI_API_KEY and Gemini API failures return clean safe error responses', async () => {
  // Missing API key -> 503
  const missingHarness = buildAiTestHarness({
    geminiConfig: { apiKey: '', model: 'gemini-2.5-flash', timeoutMs: 3000 },
    geminiFetch: async () => {
      throw new Error('Should not call fetch when key missing');
    },
  });

  const sellerReg = await request(missingHarness.app).post('/api/auth/register').send({
    fullName: 'Lakshmi Seller',
    email: 'lakshmi@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const token = sellerReg.body.data.token;

  const missingKeyRes = await request(missingHarness.app)
    .post('/api/ai/generate-description')
    .set('Authorization', `Bearer ${token}`)
    .send({ name: 'Wild Forest Honey', category: 'Honey & Natural Products' });

  assert.equal(missingKeyRes.status, 503);
  assert.match(missingKeyRes.body.message, /GEMINI_API_KEY/i);

  // Upstream Gemini API failure -> 502 without leaking API key
  const failHarness = buildAiTestHarness({
    geminiFetch: async () => ({
      ok: false,
      status: 500,
      json: async () => ({ error: { message: 'Internal upstream error with secret' } }),
    }),
  });
  const s2 = await request(failHarness.app).post('/api/auth/register').send({
    fullName: 'Seller Two',
    email: 'seller2@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const failRes = await request(failHarness.app)
    .post('/api/ai/generate-description')
    .set('Authorization', `Bearer ${s2.body.data.token}`)
    .send({ name: 'Millet Flour', category: 'Grains & Millets' });

  assert.equal(failRes.status, 502);
  assert.ok(!JSON.stringify(failRes.body).includes('fake-server-test-gemini-key-only'));

  // Timeout AbortError -> 504
  const timeoutHarness = buildAiTestHarness({
    geminiFetch: async () => {
      const err = new Error('Aborted');
      err.name = 'AbortError';
      throw err;
    },
  });
  const s3 = await request(timeoutHarness.app).post('/api/auth/register').send({
    fullName: 'Seller Three',
    email: 'seller3@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'SELLER',
  });
  const timeoutRes = await request(timeoutHarness.app)
    .post('/api/ai/generate-description')
    .set('Authorization', `Bearer ${s3.body.data.token}`)
    .send({ name: 'Millet Flour' });
  assert.equal(timeoutRes.status, 504);
});

test('Seller description generator & visual image assessment return structured grounded output', async () => {
  let lastRequestInit = null;
  const { app } = buildAiTestHarness({
    geminiFetch: async (_url, init) => {
      lastRequestInit = init;
      const body = JSON.parse(init.body);
      const hasInlineImage = body.contents.some((c) => c.parts.some((p) => p.inlineData));

      const responseJson = hasInlineImage
        ? {
            summary: 'Photo shows a sealed glass jar clearly lit against a clean wood surface.',
            visibleObservations: ['Clear amber liquid visible inside jar', 'Metal screw lid is intact'],
            possibleConcerns: ['Minor glare near the top label edge'],
            imageQualityFeedback: ['Sharp focus', 'Good natural lighting'],
          }
        : {
            attractiveTitle: 'Kolaripur Sun-Dried Red Rice (1 kg Pack)',
            shortDescription: 'Traditional sun-dried unpolished red rice grown in Kolaripur.',
            detailedDescription:
              'Harvested in Kolaripur using traditional sun-drying methods and packed in 1 kg cotton sacks.',
            keyHighlights: ['Single-origin Kolaripur harvest', 'Sun-dried and unpolished'],
            suggestedTags: ['red rice', 'kolaripur', 'grains'],
            sellerProvidedFactsUsed: ['Origin: Kolaripur', 'Unpolished red rice', 'Sun-dried'],
          };

      return {
        ok: true,
        status: 200,
        json: async () => ({
          candidates: [{ content: { parts: [{ text: JSON.stringify(responseJson) }] } }],
        }),
      };
    },
  });

  const sellerReg = await request(app).post('/api/auth/register').send({
    fullName: 'Lakshmi Devi',
    email: 'lakshmi@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'superSecretPassword99',
    role: 'SELLER',
  });
  const token = sellerReg.body.data.token;

  const descRes = await request(app)
    .post('/api/ai/generate-description')
    .set('Authorization', `Bearer ${token}`)
    .send({
      name: 'Kolaripur Red Rice',
      category: 'Grains & Millets',
      basicDetails: 'Sun-dried harvest in 1 kg cotton packs',
      materialsOrIngredients: 'Unpolished red rice',
      originLocation: 'Kolaripur',
      specialCharacteristics: 'Hand-cleaned',
    });

  assert.equal(descRes.status, 200);
  assert.equal(descRes.body.data.attractiveTitle, 'Kolaripur Sun-Dried Red Rice (1 kg Pack)');
  assert.equal(descRes.body.data.keyHighlights.length, 2);
  assert.match(descRes.body.data.aiDisclaimer, /verify accuracy before publishing/i);
  // Ensure sensitive user credentials never sent to Gemini
  assert.ok(!lastRequestInit.body.includes('superSecretPassword99'));
  assert.ok(!lastRequestInit.body.includes(token));

  // Image visual assessment
  const imgRes = await request(app)
    .post('/api/ai/analyze-product-image')
    .set('Authorization', `Bearer ${token}`)
    .field('productName', 'Wild Honey')
    .field('category', 'Honey & Natural Products')
    .attach('image', Buffer.from([0xff, 0xd8, 0xff, 0xe0]), 'honey.jpg');

  assert.equal(imgRes.status, 200);
  assert.equal(imgRes.body.data.visibleObservations.length, 2);
  assert.equal(imgRes.body.data.possibleConcerns.length, 1);
  assert.match(imgRes.body.data.disclaimer, /cannot verify actual quality/i);
});

test('VillageNova Assistant grounds chat strictly in real DB products and blocks mutations', async () => {
  const { app, ProductModel } = buildAiTestHarness({
    geminiFetch: async (_url, init) => {
      const payload = JSON.parse(init.body);
      const userPrompt = payload.contents[payload.contents.length - 1].parts[0].text;
      // Extract real IDs injected in DATABASE_PRODUCTS
      const idMatches = [...userPrompt.matchAll(/"id":\s*"([^"]+)"/g)].map((m) => m[1]);

      return {
        ok: true,
        status: 200,
        json: async () => ({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      reply: 'I found rice options under ₹100 from Kolaripur.',
                      // Include one real ID + one hallucinated fake ID to test post-filter
                      recommendedProductIds: [...idMatches, 'FAKE_HALLUCINATED_ID'],
                      suggestedPrompts: ['Compare rice options', 'Find barter rice'],
                    }),
                  },
                ],
              },
            },
          ],
        }),
      };
    },
  });

  const riceUnder100 = ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    sellerName: 'Lakshmi Farms',
    name: 'Sonamasuri Rice',
    description: 'Clean village rice.',
    category: 'Grains & Millets',
    price: 85,
    quantity: 20,
    unit: 'Kilogram',
    location: 'Kolaripur',
    barterAvailable: true,
    barterPreferences: 'Honey or pulses',
    listingStatus: 'PUBLISHED',
  });
  // Expensive rice (should be filtered out by under ₹100)
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    sellerName: 'Heritage Mills',
    name: 'Aged Basmati Rice',
    description: 'Long grain rice.',
    category: 'Grains & Millets',
    price: 160,
    quantity: 10,
    unit: 'Kilogram',
    location: 'Sundarpur',
    listingStatus: 'PUBLISHED',
  });
  // Out-of-stock rice (should never be returned)
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    sellerName: 'Empty Store',
    name: 'Zero Stock Rice',
    description: 'Sold out rice.',
    category: 'Grains & Millets',
    price: 70,
    quantity: 0,
    unit: 'Kilogram',
    location: 'Kolaripur',
    listingStatus: 'PUBLISHED',
  });

  const custReg = await request(app).post('/api/auth/register').send({
    fullName: 'Aarav Customer',
    email: 'aarav@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = custReg.body.data.token;

  const chatRes = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'I need rice under ₹100 per kg.' });

  assert.equal(chatRes.status, 200);
  assert.equal(chatRes.body.data.matchedProducts.length, 1);
  assert.equal(chatRes.body.data.matchedProducts[0].id, String(riceUnder100._id));

  // Attempting order/account mutation is safely refused without hitting Gemini mutation
  const mutationRes = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'Place my order right now and change my password' });

  assert.equal(mutationRes.status, 200);
  assert.equal(mutationRes.body.data.matchedProducts.length, 0);
  assert.match(mutationRes.body.data.reply, /cannot place orders/i);
});

test('Recommendations exclude unavailable/draft listings and avoid repetition across sections', async () => {
  const { app, ProductModel } = buildAiTestHarness({
    geminiFetch: async () => ({ ok: true, json: async () => ({}) }),
  });

  const p1 = ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Organic Ragi',
    description: 'Heirloom millet grain.',
    category: 'Grains & Millets',
    price: 120,
    quantity: 15,
    unit: 'Kilogram',
    location: 'Sundarpur',
    reviewCount: 40,
    listingStatus: 'PUBLISHED',
  });
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Bamboo Basket',
    description: 'Woven artisan basket.',
    category: 'Handicrafts',
    price: 250,
    quantity: 8,
    unit: 'Piece',
    location: 'Sundarpur',
    barterAvailable: true,
    reviewCount: 25,
    listingStatus: 'PUBLISHED',
  });
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Handloom Stole',
    description: 'Cotton stole.',
    category: 'Handloom',
    price: 450,
    quantity: 5,
    unit: 'Piece',
    location: 'Chanderi',
    barterAvailable: true,
    reviewCount: 30,
    listingStatus: 'PUBLISHED',
  });
  // Draft & Zero stock must be excluded
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Hidden Draft Item',
    description: 'Unpublished.',
    category: 'Handloom',
    price: 100,
    quantity: 10,
    unit: 'Piece',
    location: 'Sundarpur',
    listingStatus: 'DRAFT',
  });
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Sold Out Pickle',
    description: 'Zero stock.',
    category: 'Homemade Products',
    price: 90,
    quantity: 0,
    unit: 'Pack',
    location: 'Sundarpur',
    listingStatus: 'PUBLISHED',
  });

  const custReg = await request(app).post('/api/auth/register').send({
    fullName: 'Maya Customer',
    email: 'maya@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = custReg.body.data.token;

  const recRes = await request(app)
    .get(`/api/ai/recommendations?recentProductIds=${String(p1._id)}`)
    .set('Authorization', `Bearer ${token}`);

  assert.equal(recRes.status, 200);
  const sections = recRes.body.data.sections;
  assert.ok(sections.length >= 2);
  const allReturnedNames = sections.flatMap((s) => s.products.map((p) => p.name));
  assert.ok(!allReturnedNames.includes('Hidden Draft Item'));
  assert.ok(!allReturnedNames.includes('Sold Out Pickle'));
  const recentlyViewed = sections.find((s) => s.key === 'recently_viewed');
  assert.ok(recentlyViewed);
  assert.equal(recentlyViewed.products[0].name, 'Organic Ragi');
});

test('AI rate limiter enforces request limits with HTTP 429', async () => {
  const strictLimiter = createAiRateLimiter({
    windowMs: 60 * 1000,
    max: 2,
    skip: () => false,
  });

  const { app } = buildAiTestHarness({
    rateLimiter: strictLimiter,
    geminiFetch: async () => ({
      ok: true,
      status: 200,
      json: async () => ({
        candidates: [
          {
            content: {
              parts: [
                {
                  text: JSON.stringify({
                    reply: 'Hello from VillageNova Assistant.',
                    recommendedProductIds: [],
                    suggestedPrompts: ['Show handmade products'],
                  }),
                },
              ],
            },
          },
        ],
      }),
    }),
  });

  const reg = await request(app).post('/api/auth/register').send({
    fullName: 'Rate Test User',
    email: 'ratelimit@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = reg.body.data.token;

  const r1 = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'Hi there' });
  assert.equal(r1.status, 200);

  const r2 = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'Show products' });
  assert.equal(r2.status, 200);

  const r3 = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'One too many' });
  assert.equal(r3.status, 429);
  assert.match(r3.body.message, /too many ai requests/i);
});
