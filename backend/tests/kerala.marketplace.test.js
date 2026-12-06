const test = require('node:test');
const assert = require('node:assert/strict');
const bcrypt = require('bcrypt');
const request = require('supertest');
const mongoose = require('mongoose');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test_jwt_secret_for_villagenova_kerala_tests_12345';

const {
  KERALA_PRODUCT_CATEGORIES,
  KERALA_DISTRICTS,
  PRODUCT_CATEGORIES,
  PRODUCT_UNITS,
} = require('../src/models/Product');
const {
  DEMO_SELLERS,
  KERALA_DEMO_PRODUCTS,
  seedKeralaCatalog,
} = require('../src/data/keralaCatalogSeed');
const { normalizeRegionalQuery } = require('../src/utils/multilingualSearch');
const { createApp } = require('../src/app');
const { createAuthService } = require('../src/services/authService');
const { createProductService } = require('../src/services/productService');
const {
  createAuthMiddleware,
  createOptionalAuthMiddleware,
} = require('../src/middleware/authMiddleware');

function buildKeralaInMemoryModels() {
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
      if (key === '$and') {
        if (!val.every((sub) => matchFilter(doc, sub))) return false;
        continue;
      }
      if (key === '$or') {
        if (!val.some((sub) => matchFilter(doc, sub))) return false;
        continue;
      }
      if (val instanceof RegExp) {
        if (!val.test(String(doc[key] || ''))) return false;
        continue;
      }
      if (val && typeof val === 'object') {
        if ('$nin' in val && val.$nin.includes(doc[key])) return false;
        if ('$ne' in val && doc[key] === val.$ne) return false;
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
      toJSON() {
        const { password, ...safe } = raw;
        return { id: String(raw._id), ...safe };
      },
    };
  }

  const UserModel = {
    schema: true,
    findOne(filter) {
      const found = users.find((u) => matchFilter(u, filter));
      if (!found) {
        return {
          select() {
            return Promise.resolve(null);
          },
          then(resolve, reject) {
            return Promise.resolve(null).then(resolve, reject);
          },
        };
      }
      return {
        select() {
          return Promise.resolve(wrapUser(found));
        },
        then(resolve, reject) {
          return Promise.resolve(wrapUser(found)).then(resolve, reject);
        },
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
        isActive: data.isActive !== undefined ? data.isActive : true,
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
      async save() {
        const idx = products.findIndex((p) => String(p._id) === String(raw._id));
        const seller = users.find((u) => String(u._id) === String(raw.sellerId));
        this.updatedAt = new Date();
        if (idx >= 0) {
          products[idx] = { ...this, sellerName: seller ? seller.fullName : this.sellerName };
        }
        return this;
      },
      async deleteOne() {
        const idx = products.findIndex((p) => String(p._id) === String(raw._id));
        if (idx >= 0) products.splice(idx, 1);
      },
    };
  }

  const ProductModel = {
    schema: true,
    findOne(filter) {
      const found = products.find((p) => matchFilter(p, filter));
      return Promise.resolve(found ? wrapProduct(found) : null);
    },
    findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      const result = found ? wrapProduct(found) : null;
      return {
        populate() {
          return Promise.resolve(result);
        },
        then(resolve, reject) {
          return Promise.resolve(result).then(resolve, reject);
        },
      };
    },
    find(filter) {
      const matched = products.filter((p) => matchFilter(p, filter)).map(wrapProduct);
      return new InMemoryQuery(matched);
    },
    async countDocuments(filter) {
      return products.filter((p) => matchFilter(p, filter)).length;
    },
    async create(data) {
      const seller = users.find((u) => String(u._id) === String(data.sellerId));
      const doc = {
        _id: new mongoose.Types.ObjectId(),
        ...data,
        sellerName: seller ? seller.fullName : data.sellerName || '',
        sellerId: data.sellerId,
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(doc);
      return wrapProduct(doc);
    },
  };

  return { users, products, UserModel, ProductModel };
}

test('Kerala categories, districts, and realistic units are all configured cleanly', () => {
  assert.equal(KERALA_PRODUCT_CATEGORIES.length, 12);
  assert.deepEqual(KERALA_PRODUCT_CATEGORIES, [
    'Spices and Masala',
    'Rice and Grains',
    'Coconut Products',
    'Banana Products',
    'Vegetables',
    'Fruits',
    'Seafood and Dry Fish',
    'Traditional Snacks',
    'Handicrafts',
    'Handloom and Textiles',
    'Honey and Natural Products',
    'Dairy and Homemade Products',
  ]);
  for (const cat of KERALA_PRODUCT_CATEGORIES) {
    assert.ok(PRODUCT_CATEGORIES.includes(cat), `Missing category in PRODUCT_CATEGORIES: ${cat}`);
  }

  assert.equal(KERALA_DISTRICTS.length, 14);
  assert.ok(KERALA_DISTRICTS.includes('Thiruvananthapuram'));
  assert.ok(KERALA_DISTRICTS.includes('Wayanad'));
  assert.ok(KERALA_DISTRICTS.includes('Kasaragod'));

  for (const unit of ['kg', 'g', 'litre', 'ml', 'piece', 'packet', 'dozen', 'Kilogram']) {
    assert.ok(PRODUCT_UNITS.includes(unit), `Missing supported unit: ${unit}`);
  }
});

test('Kerala catalog seed covers all 12 categories, marks demo entries, preserves user data, and is idempotent', async () => {
  const { UserModel, ProductModel, products } = buildKeralaInMemoryModels();

  const existingSeller = await UserModel.create({
    fullName: 'Existing Farmers Store',
    email: 'existing.farmer@example.com',
    village: 'Pala',
    district: 'Kottayam',
    password: 'password123',
    role: 'SELLER',
  });
  await ProductModel.create({
    sellerId: existingSeller._id,
    name: 'Existing User Rubber Honey',
    description: 'User created listing that must never be overwritten.',
    category: 'Honey and Natural Products',
    price: 450,
    quantity: 8,
    unit: 'kg',
    location: 'Pala',
    district: 'Kottayam',
    listingStatus: 'PUBLISHED',
    moderationStatus: 'APPROVED',
    isDemoListing: false,
  });

  const firstRun = await seedKeralaCatalog({ userModel: UserModel, productModel: ProductModel });
  assert.equal(firstRun.createdSellers, DEMO_SELLERS.length);
  assert.equal(firstRun.insertedProducts, KERALA_DEMO_PRODUCTS.length);
  assert.equal(firstRun.skippedExisting, 0);

  // Every one of the 12 Kerala categories has seeded demonstration products
  const seededCategories = new Set(products.map((p) => p.category));
  for (const cat of KERALA_PRODUCT_CATEGORIES) {
    assert.ok(seededCategories.has(cat), `No seeded Kerala demo products in category: ${cat}`);
  }

  // Existing user listing remains untouched
  const userListing = products.find((p) => p.name === 'Existing User Rubber Honey');
  assert.ok(userListing);
  assert.equal(userListing.isDemoListing, false);

  // Every demo entry carries honest demo flag and valid unit/district
  const demoEntries = products.filter((p) => p.isDemoListing);
  assert.equal(demoEntries.length, KERALA_DEMO_PRODUCTS.length);
  for (const entry of demoEntries) {
    assert.ok(KERALA_DISTRICTS.includes(entry.district), `Invalid district: ${entry.district}`);
    assert.ok(PRODUCT_UNITS.includes(entry.unit), `Invalid unit: ${entry.unit}`);
    assert.ok(entry.description.includes('Demonstration catalogue entry'));
  }

  // Second run inserts 0 duplicates
  const secondRun = await seedKeralaCatalog({ userModel: UserModel, productModel: ProductModel });
  assert.equal(secondRun.createdSellers, 0);
  assert.equal(secondRun.insertedProducts, 0);
  assert.equal(secondRun.skippedExisting, KERALA_DEMO_PRODUCTS.length);
});

test('Malayalam search expansion and district/barter/stock filtering work across published products API', async () => {
  const expandedOil = normalizeRegionalQuery('വെളിച്ചെണ്ണ').canonicalTerms;
  assert.ok(expandedOil.includes('coconut oil') && expandedOil.includes('oil'));

  const expandedRice = normalizeRegionalQuery('മട്ട').canonicalTerms;
  assert.ok(expandedRice.includes('matta') && expandedRice.includes('rice'));

  const expandedPepper = normalizeRegionalQuery('കുരുമുളക്').canonicalTerms;
  assert.ok(expandedPepper.includes('black pepper') && expandedPepper.includes('pepper'));

  const { UserModel, ProductModel, products } = buildKeralaInMemoryModels();
  await seedKeralaCatalog({ userModel: UserModel, productModel: ProductModel });

  // Add one out-of-stock Wayanad listing to test availableOnly
  const wayanadSeller = await UserModel.findOne({ email: 'demo.wayanad@villagenova.app' });
  await ProductModel.create({
    sellerId: wayanadSeller._id,
    name: 'Out of Stock Bamboo Craft',
    description: 'Out of stock test item in Wayanad.',
    category: 'Handicrafts',
    price: 300,
    quantity: 0,
    unit: 'piece',
    location: 'Sulthan Bathery',
    district: 'Wayanad',
    barterAvailable: false,
    listingStatus: 'PUBLISHED',
    moderationStatus: 'APPROVED',
    isDemoListing: true,
  });

  const authService = createAuthService(UserModel);
  const productService = createProductService({
    productModel: ProductModel,
    userModel: UserModel,
    cloudinaryService: {
      isConfigured: () => false,
      uploadProductImages: async () => [],
      deleteImageByUrl: async () => true,
    },
  });
  const app = createApp({
    authService,
    productService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  // 1. District filter returns only Wayanad listings
  const wayanadRes = await request(app).get('/api/products?district=Wayanad&limit=50');
  assert.equal(wayanadRes.status, 200);
  assert.ok(wayanadRes.body.data.products.length >= 2);
  assert.ok(wayanadRes.body.data.products.every((p) => p.sellerDistrict === 'Wayanad'));

  // 2. availableOnly=true excludes out-of-stock item
  const inStockRes = await request(app).get('/api/products?district=Wayanad&availableOnly=true&limit=50');
  assert.equal(inStockRes.status, 200);
  assert.ok(inStockRes.body.data.products.every((p) => p.quantity > 0));
  assert.ok(!inStockRes.body.data.products.some((p) => p.name === 'Out of Stock Bamboo Craft'));

  // 3. Category + Barter filter works cleanly
  const spiceBarterRes = await request(app).get(
    '/api/products?category=Spices%20and%20Masala&barterAvailable=true&limit=50'
  );
  assert.equal(spiceBarterRes.status, 200);
  assert.ok(spiceBarterRes.body.data.products.length >= 1);
  assert.ok(
    spiceBarterRes.body.data.products.every(
      (p) => p.category === 'Spices and Masala' && p.barterAvailable === true
    )
  );

  // 4. Malayalam search query finds Cold-Pressed Coconut Oil / Coconut Products
  const mlSearchRes = await request(app).get(
    `/api/products?search=${encodeURIComponent('വെളിച്ചെണ്ണ')}&limit=50`
  );
  assert.equal(mlSearchRes.status, 200);
  assert.ok(
    mlSearchRes.body.data.products.some((p) => p.name.toLowerCase().includes('coconut oil')),
    'Malayalam search for വെളിച്ചെണ്ണ should match Coconut Oil products'
  );

  // 5. Sellers can list any Kerala category from any district (no artificial district lock)
  const ernakulamReg = await request(app).post('/api/auth/register').send({
    fullName: 'Kochi Spice Merchant',
    email: 'kochi.seller@example.com',
    village: 'Aluva',
    district: 'Ernakulam',
    password: 'password123',
    role: 'SELLER',
  });
  assert.equal(ernakulamReg.status, 201);
  const sellerToken = ernakulamReg.body.data.token;

  const createRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerToken}`)
    .send({
      name: 'Ernakulam Grown Cardamom',
      description: 'Freshly dried green cardamom pods sold in Ernakulam.',
      category: 'Spices and Masala',
      price: 920,
      quantity: 12,
      unit: 'packet',
      location: 'Aluva',
      district: 'Ernakulam',
      images: ['https://example.com/cardamom.jpg'],
      listingStatus: 'PUBLISHED',
    });
  assert.equal(createRes.status, 201);
  assert.equal(createRes.body.data.product.category, 'Spices and Masala');
  assert.equal(createRes.body.data.product.unit, 'packet');
  assert.equal(createRes.body.data.product.sellerDistrict, 'Ernakulam');
  assert.ok(products.some((p) => p.name === 'Ernakulam Grown Cardamom'));
});

test('Mongoose Product queries cast $ne/$lte/$nin filters cleanly without sanitizeFilter CastError', () => {
  const { Product } = require('../src/models/Product');
  assert.ok(!mongoose.get('sanitizeFilter'));
  const castFilter = Product.find({
    listingStatus: 'PUBLISHED',
    moderationStatus: { $nin: ['PENDING', 'REJECTED', 'REMOVED'] },
    isBarterOnly: { $ne: true },
    price: { $lte: 100 },
    quantity: { $gt: 0 },
  }).cast(Product);
  assert.deepEqual(castFilter.isBarterOnly, { $ne: true });
  assert.deepEqual(castFilter.price, { $lte: 100 });
});

test('Lean Mongoose product and barter documents normalize _id to id', () => {
  const { formatProductResponse } = require('../src/services/productService');
  const { toPlainDoc } = require('../src/utils/validators');
  const oid = new mongoose.Types.ObjectId();
  const sellerOid = new mongoose.Types.ObjectId();

  const formatted = formatProductResponse({
    _id: oid,
    __v: 0,
    sellerId: { _id: sellerOid, fullName: 'Wayanad Collective', village: 'Kalpetta', district: 'Wayanad' },
    name: 'Wayanadan Black Pepper',
    district: 'Wayanad',
    location: 'Kalpetta',
  });
  assert.equal(formatted.id, String(oid));
  assert.equal(formatted._id, undefined);
  assert.equal(formatted.sellerId, String(sellerOid));
  assert.equal(formatted.sellerDistrict, 'Wayanad');

  const plain = toPlainDoc({ _id: oid, __v: 2, title: 'Alert' });
  assert.equal(plain.id, String(oid));
  assert.equal(plain._id, undefined);
});
