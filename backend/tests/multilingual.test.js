const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_phase10_tests_12345';

const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const { createGeminiService } = require('../src/services/geminiService');
const { createAiService } = require('../src/services/aiService');
const { createAuthMiddleware, createOptionalAuthMiddleware } = require('../src/middleware/authMiddleware');
const { normalizeRegionalQuery } = require('../src/utils/multilingualSearch');

function buildMultilingualTestHarness({ geminiFetch, geminiConfig } = {}) {
  const users = [];
  const products = [];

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
      if (val && typeof val === 'object') {
        if ('$gt' in val && !(Number(doc[key]) > val.$gt)) return false;
        if ('$gte' in val && !(Number(doc[key]) >= val.$gte)) return false;
        if ('$lte' in val && !(Number(doc[key]) <= val.$lte)) return false;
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
      async save() {
        Object.assign(raw, {
          preferredLanguage: this.preferredLanguage,
          voiceInputEnabled: this.voiceInputEnabled,
          ttsEnabled: this.ttsEnabled,
        });
        return this;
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
          return filter.$or.some((sub) => Object.entries(sub).every(([k, v]) => u[k] === v));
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
        preferredLanguage: 'en',
        voiceInputEnabled: true,
        ttsEnabled: false,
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
        reviewCount: 15,
        images: [],
        barterAvailable: false,
        barterPreferences: '',
        listingStatus: 'PUBLISHED',
        ...item,
        toJSON() {
          return { ...this, id: String(this._id) };
        },
      };
      products.push(doc);
      return doc;
    },
    find(filter = {}) {
      return new InMemoryQuery(products.filter((p) => matchFilter(p, filter)));
    },
    async countDocuments(filter = {}) {
      return products.filter((p) => matchFilter(p, filter)).length;
    },
  };

  const authService = createAuthService(UserModel);
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: { uploadProductImages: async () => [] },
  });
  const geminiService = createGeminiService({
    getConfig: () =>
      geminiConfig || {
        apiKey: 'fake-phase10-test-gemini-key',
        model: 'gemini-2.5-flash',
        timeoutMs: 5000,
      },
    fetchFn: geminiFetch,
  });
  const aiService = createAiService({
    geminiService,
    productModel: ProductModel,
  });

  const app = createApp({
    authService,
    productService,
    aiService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return { app, ProductModel };
}

test('Regional query normalizer extracts Malayalam and Hinglish keywords and price caps', () => {
  const mlQuery = normalizeRegionalQuery('എനിക്ക് നൂറ് രൂപയ്ക്ക് താഴെയുള്ള അരി വേണം');
  assert.ok(mlQuery.canonicalTerms.includes('rice'));
  assert.equal(mlQuery.maxPrice, 100);

  const hiQuery = normalizeRegionalQuery('Mujhe 500 rupaye ke andar handmade products chahiye.');
  assert.ok(hiQuery.canonicalTerms.includes('handmade'));
  assert.equal(hiQuery.maxPrice, 500);
});

test('User language and voice preferences persist and validate supported codes', async () => {
  const { app } = buildMultilingualTestHarness({
    geminiFetch: async () => ({ ok: true, json: async () => ({}) }),
  });

  // Unauthenticated blocked
  assert.equal((await request(app).patch('/api/auth/preferences').send({ preferredLanguage: 'ml' })).status, 401);

  const reg = await request(app).post('/api/auth/register').send({
    fullName: 'Ananya Nair',
    email: 'ananya@villagenova.app',
    village: 'Kottayam',
    district: 'Kottayam',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = reg.body.data.token;
  assert.equal(reg.body.data.user.preferredLanguage, 'en');
  assert.equal(reg.body.data.user.ttsEnabled, false);

  // Unsupported language code rejected
  const badRes = await request(app)
    .patch('/api/auth/preferences')
    .set('Authorization', `Bearer ${token}`)
    .send({ preferredLanguage: 'fr' });
  assert.equal(badRes.status, 400);

  // Update to Malayalam + TTS enabled
  const okRes = await request(app)
    .patch('/api/auth/preferences')
    .set('Authorization', `Bearer ${token}`)
    .send({ preferredLanguage: 'ml', voiceInputEnabled: true, ttsEnabled: true });
  assert.equal(okRes.status, 200);
  assert.equal(okRes.body.data.user.preferredLanguage, 'ml');
  assert.equal(okRes.body.data.user.ttsEnabled, true);
});

test('Multilingual search and VillageNova Assistant handle Malayalam & Hinglish queries with real catalog records', async () => {
  const { app, ProductModel } = buildMultilingualTestHarness({
    geminiFetch: async (_url, init) => {
      const payload = JSON.parse(init.body);
      const userPrompt = payload.contents[payload.contents.length - 1].parts[0].text;
      const idMatches = [...userPrompt.matchAll(/"id":\s*"([^"]+)"/g)].map((m) => m[1]);
      const isMalayalam = userPrompt.includes('TARGET_LANGUAGE: Malayalam');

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
                      reply: isMalayalam
                        ? 'തീർച്ചയായും! ലഭ്യമായ തേൻ ഉൽപ്പന്നങ്ങൾ ഇവിടെ കാണാം.'
                        : 'यहाँ ₹500 के अंदर उपलब्ध हस्तनिर्मित उत्पाद हैं।',
                      recommendedProductIds: idMatches,
                      suggestedPrompts: isMalayalam ? ['അരി കാണിക്കുക'] : ['शहद दिखाएं'],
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

  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Sonamasuri Rice',
    description: 'Sun-dried heirloom rice.',
    category: 'Grains & Millets',
    price: 85,
    quantity: 20,
    unit: 'Kilogram',
    location: 'Kolaripur',
  });
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Costly Basmati Rice',
    description: 'Premium aged rice.',
    category: 'Grains & Millets',
    price: 220,
    quantity: 10,
    unit: 'Kilogram',
    location: 'Sundarpur',
  });
  const honeyDoc = ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Wild Forest Honey',
    description: 'Raw forest honey.',
    category: 'Honey & Natural Products',
    price: 340,
    quantity: 8,
    unit: 'Litre',
    location: 'Wayanad',
  });
  ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Bamboo Craft Basket',
    description: 'Handmade woven bamboo basket.',
    category: 'Handicrafts',
    price: 280,
    quantity: 5,
    unit: 'Piece',
    location: 'Majuli',
  });

  // Existing search endpoint handles Malayalam voice search ("rice under 100")
  const searchRes = await request(app).get(
    `/api/products?search=${encodeURIComponent('എനിക്ക് നൂറ് രൂപയ്ക്ക് താഴെയുള്ള അരി വേണം')}`
  );
  assert.equal(searchRes.status, 200);
  assert.equal(searchRes.body.data.products.length, 1);
  assert.equal(searchRes.body.data.products[0].name, 'Sonamasuri Rice');

  const reg = await request(app).post('/api/auth/register').send({
    fullName: 'Kiran Rao',
    email: 'kiran@villagenova.app',
    village: 'Wayanad',
    district: 'Wayanad',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = reg.body.data.token;

  // Malayalam AI assistant chat
  const mlChat = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'എനിക്ക് തേൻ വേണം', targetLanguage: 'ml' });
  assert.equal(mlChat.status, 200);
  assert.equal(mlChat.body.data.targetLanguage, 'ml');
  assert.equal(mlChat.body.data.originalQuery, 'എനിക്ക് തേൻ വേണം');
  assert.equal(mlChat.body.data.matchedProducts[0].id, String(honeyDoc._id));

  // Hinglish AI assistant chat
  const hiChat = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({
      message: 'Mujhe 500 rupaye ke andar handmade products chahiye.',
      targetLanguage: 'hi',
    });
  assert.equal(hiChat.status, 200);
  assert.equal(hiChat.body.data.matchedProducts[0].name, 'Bamboo Craft Basket');

  // Unsupported language falls back cleanly to English with explicit notice
  const fallbackChat = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${token}`)
    .send({ message: 'Show honey', targetLanguage: 'es' });
  assert.equal(fallbackChat.status, 200);
  assert.equal(fallbackChat.body.data.languageFallbackUsed, true);
  assert.match(fallbackChat.body.data.reply, /not currently supported/i);
});

test('Assistant uses localized catalog-safe replies instead of unverified Gemini prose', async () => {
  const { app, ProductModel } = buildMultilingualTestHarness({
    geminiFetch: async (_url, init) => {
      const payload = JSON.parse(init.body);
      const userPrompt = payload.contents[payload.contents.length - 1].parts[0].text;
      const productIds = [...userPrompt.matchAll(/"id":\s*"([^"]+)"/g)].map((match) => match[1]);
      return {
        ok: true,
        status: 200,
        json: async () => ({
          candidates: [{
            content: {
              parts: [{
                text: JSON.stringify({
                  reply: 'This rice costs ₹1 and cures disease.',
                  recommendedProductIds: productIds,
                  suggestedPrompts: ['Try imaginary miracle rice'],
                }),
              }],
            },
          }],
        }),
      };
    },
  });

  const rice = ProductModel.seed({
    sellerId: new mongoose.Types.ObjectId(),
    name: 'Sonamasuri Rice',
    description: 'Sun-dried village rice.',
    category: 'Grains & Millets',
    price: 85,
    quantity: 20,
    unit: 'Kilogram',
    location: 'Kolaripur',
  });

  const reg = await request(app).post('/api/auth/register').send({
    fullName: 'Safe Reply Customer',
    email: 'safe.reply@villagenova.app',
    village: 'Kolaripur',
    district: 'Kolar',
    password: 'password123',
    role: 'CUSTOMER',
  });

  const response = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${reg.body.data.token}`)
    .send({ message: 'Show rice', targetLanguage: 'hi' });

  assert.equal(response.status, 200);
  assert.equal(response.body.data.reply, 'आपकी खोज से मेल खा सकने वाली उपलब्ध लिस्टिंग मिलीं। मौजूदा जानकारी के लिए उत्पाद कार्ड देखें।');
  assert.equal(response.body.data.matchedProducts[0].id, String(rice._id));
  assert.equal(response.body.data.matchedProducts[0].price, 85);
  assert.ok(!response.body.data.reply.includes('₹1'));
  assert.ok(!response.body.data.suggestedPrompts.includes('Try imaginary miracle rice'));

  const mutationResponse = await request(app)
    .post('/api/ai/chat')
    .set('Authorization', `Bearer ${reg.body.data.token}`)
    .send({ message: 'Place my order now', targetLanguage: 'ml' });

  assert.equal(mutationResponse.status, 200);
  assert.match(mutationResponse.body.data.reply, /ഓർഡർ നൽകാനോ/);
  assert.equal(mutationResponse.body.data.targetLanguage, 'ml');
});

test('POST /api/ai/translate translates descriptions safely and validates errors', async () => {
  const { app } = buildMultilingualTestHarness({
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
                    translatedText: 'പരമ്പരാഗത രീതിയിൽ വിളവെടുത്ത ശുദ്ധമായ തേൻ.',
                  }),
                },
              ],
            },
          },
        ],
      }),
    }),
  });

  // Unauthenticated blocked
  assert.equal(
    (await request(app).post('/api/ai/translate').send({ text: 'Hello', targetLanguage: 'ml' })).status,
    401
  );

  const reg = await request(app).post('/api/auth/register').send({
    fullName: 'Meera Dev',
    email: 'meera@villagenova.app',
    village: 'Thrissur',
    district: 'Thrissur',
    password: 'password123',
    role: 'CUSTOMER',
  });
  const token = reg.body.data.token;

  // Unsupported targetLanguage rejected
  const invalidLangRes = await request(app)
    .post('/api/ai/translate')
    .set('Authorization', `Bearer ${token}`)
    .send({ text: 'Pure raw forest honey', targetLanguage: 'de' });
  assert.equal(invalidLangRes.status, 400);

  // Valid translation returns originalText + translatedText + aiGenerated marker
  const okRes = await request(app)
    .post('/api/ai/translate')
    .set('Authorization', `Bearer ${token}`)
    .send({
      text: 'Pure raw forest honey harvested naturally.',
      targetLanguage: 'ml',
    });
  assert.equal(okRes.status, 200);
  assert.equal(okRes.body.data.originalText, 'Pure raw forest honey harvested naturally.');
  assert.equal(okRes.body.data.targetLanguage, 'ml');
  assert.equal(okRes.body.data.aiGenerated, true);
  assert.ok(okRes.body.data.translatedText.length > 0);
});
