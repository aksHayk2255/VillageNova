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
const {
  createAuthMiddleware,
  createOptionalAuthMiddleware,
} = require('../src/middleware/authMiddleware');
const { extractPublicIdFromUrl } = require('../src/services/cloudinaryService');

function buildInMemoryModels() {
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
      async save() {
        const idx = products.findIndex((p) => String(p._id) === String(raw._id));
        const seller = users.find((u) => String(u._id) === String(raw.sellerId));
        this.updatedAt = new Date();
        if (idx >= 0) {
          products[idx] = { ...this };
        }
        return wrapProduct({
          ...this,
          sellerId: seller
            ? { _id: seller._id, fullName: seller.fullName, village: seller.village }
            : this.sellerId,
        });
      },
      async deleteOne() {
        const idx = products.findIndex((p) => String(p._id) === String(raw._id));
        if (idx >= 0) products.splice(idx, 1);
      },
      toJSON() {
        const copy = { ...this };
        delete copy.save;
        delete copy.deleteOne;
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
        reviewCount: 0,
        createdAt: new Date(),
        updatedAt: new Date(),
      };
      products.push(doc);
      return wrapProduct(doc);
    },
    find(filter) {
      const matched = products
        .filter((p) => matchFilter(p, filter))
        .map((p) => {
          const seller = users.find((u) => String(u._id) === String(p.sellerId));
          return wrapProduct({
            ...p,
            sellerId: seller
              ? { _id: seller._id, fullName: seller.fullName, village: seller.village }
              : p.sellerId,
          });
        });
      return new InMemoryQuery(matched);
    },
    async countDocuments(filter) {
      return products.filter((p) => matchFilter(p, filter)).length;
    },
    findById(id) {
      const found = products.find((p) => String(p._id) === String(id));
      const query = {
        populate() {
          return Promise.resolve(
            found
              ? (() => {
                  const seller = users.find((u) => String(u._id) === String(found.sellerId));
                  return wrapProduct({
                    ...found,
                    sellerId: seller
                      ? { _id: seller._id, fullName: seller.fullName, village: seller.village }
                      : found.sellerId,
                  });
                })()
              : null
          );
        },
        then(resolve, reject) {
          return Promise.resolve(found ? wrapProduct(found) : null).then(resolve, reject);
        },
      };
      return query;
    },
  };

  return { UserModel, ProductModel, users, products };
}

function buildTestHarness() {
  const { UserModel, ProductModel } = buildInMemoryModels();
  const uploadedFiles = [];
  const deletedUrls = [];

  const mockCloudinaryService = {
    async uploadProductImages(files = []) {
      return files.map((file, idx) => {
        const url = `https://res.cloudinary.com/villagenova-demo/image/upload/v1/villagenova/products/${Date.now()}_${idx}_${file.originalname}.jpg`;
        uploadedFiles.push(url);
        return url;
      });
    },
    async deleteImagesByUrls(urls = []) {
      deletedUrls.push(...urls);
    },
  };

  const authService = createAuthService(UserModel);
  const productService = createProductService({
    productModel: ProductModel,
    cloudinaryService: mockCloudinaryService,
  });

  const app = createApp({
    authService,
    productService,
    authenticate: createAuthMiddleware(UserModel),
    optionalAuthenticate: createOptionalAuthMiddleware(UserModel),
  });

  return { app, uploadedFiles, deletedUrls };
}

test('GET /api/health returns running status', async () => {
  const { app } = buildTestHarness();
  const res = await request(app).get('/api/health');

  assert.equal(res.status, 200);
  assert.deepEqual(res.body, {
    success: true,
    message: 'VillageNova API is running',
  });
});

test('Auth register, login, JWT verification, admin restriction, and password security', async () => {
  const { app } = buildTestHarness();

  // Reject public ADMIN registration
  const adminRes = await request(app).post('/api/auth/register').send({
    fullName: 'Admin Attempt',
    email: 'admin@villagenova.app',
    village: 'Central',
    district: 'Varanasi',
    password: 'password123',
    role: 'ADMIN',
  });
  assert.equal(adminRes.status, 403);

  // Register Customer
  const customerReg = await request(app).post('/api/auth/register').send({
    fullName: 'Aarav Verma',
    email: 'aarav@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  assert.equal(customerReg.status, 201);
  assert.ok(customerReg.body.data.token);
  assert.equal(customerReg.body.data.user.role, 'CUSTOMER');
  assert.equal(customerReg.body.data.user.password, undefined);

  // Duplicate email rejected
  const dupRes = await request(app).post('/api/auth/register').send({
    fullName: 'Aarav Duplicate',
    email: 'aarav@villagenova.app',
    village: 'Sundarpur',
    district: 'Varanasi',
    password: 'password123',
    role: 'CUSTOMER',
  });
  assert.equal(dupRes.status, 409);

  // Invalid password rejected
  const badLogin = await request(app).post('/api/auth/login').send({
    identifier: 'aarav@villagenova.app',
    password: 'wrongpassword',
  });
  assert.equal(badLogin.status, 401);

  // Valid login succeeds
  const loginRes = await request(app).post('/api/auth/login').send({
    identifier: 'aarav@villagenova.app',
    password: 'password123',
  });
  assert.equal(loginRes.status, 200);
  const token = loginRes.body.data.token;

  // /me requires valid JWT
  const unauthMe = await request(app).get('/api/auth/me');
  assert.equal(unauthMe.status, 401);

  const authMe = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${token}`);
  assert.equal(authMe.status, 200);
  assert.equal(authMe.body.data.user.email, 'aarav@villagenova.app');
});

test('Seller product CRUD, image upload/cleanup, ownership checks, and customer search/filter', async () => {
  const { app, uploadedFiles, deletedUrls } = buildTestHarness();

  // Register Customer + two Sellers
  const custRes = await request(app).post('/api/auth/register').send({
    fullName: 'Customer One',
    mobileNumber: '+91 98765 00001',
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
    fullName: 'Ramesh Seller',
    email: 'ramesh@villagenova.app',
    village: 'Majuli',
    district: 'Majuli',
    password: 'password123',
    role: 'SELLER',
  });
  const sellerBToken = sellerBRes.body.data.token;

  // Customer blocked from Seller routes
  const customerCreate = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${customerToken}`)
    .send({ name: 'Test' });
  assert.equal(customerCreate.status, 403);

  // Invalid file MIME rejected by Multer
  const badUpload = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .field('name', 'Organic Ragi')
    .field('description', 'Stone-cleaned organic finger millet.')
    .field('category', 'Grains & Millets')
    .field('price', '180')
    .field('quantity', '20')
    .field('unit', 'Kilogram')
    .field('location', 'Kolaripur')
    .attach('images', Buffer.from('not-an-image'), {
      filename: 'script.txt',
      contentType: 'text/plain',
    });
  assert.equal(badUpload.status, 400);

  // Valid multipart product creation with image upload
  const createRes = await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .field('name', 'Organic Finger Millet (Ragi)')
    .field('description', 'Stone-cleaned heirloom finger millet grown cleanly.')
    .field('category', 'Grains & Millets')
    .field('price', '180')
    .field('quantity', '24')
    .field('unit', 'Kilogram')
    .field('location', 'Kolaripur')
    .field('barterAvailable', 'true')
    .field('barterPreferences', 'Turmeric')
    .field('listingStatus', 'PUBLISHED')
    .attach('images', Buffer.from([0xff, 0xd8, 0xff, 0xe0]), {
      filename: 'ragi.jpg',
      contentType: 'image/jpeg',
    });

  assert.equal(createRes.status, 201);
  assert.equal(uploadedFiles.length, 1);
  const productId = createRes.body.data.product.id;
  const originalImageUrl = createRes.body.data.product.images[0];

  // Create a Draft product (should NOT appear in public customer GET /api/products)
  await request(app)
    .post('/api/products')
    .set('Authorization', `Bearer ${sellerAToken}`)
    .send({
      name: 'Draft Millet Pack',
      description: 'Draft product not yet published publicly.',
      category: 'Grains & Millets',
      price: 150,
      quantity: 5,
      unit: 'Pack',
      location: 'Kolaripur',
      listingStatus: 'DRAFT',
    });

  // Seller A sees both products
  const myProductsRes = await request(app)
    .get('/api/products/seller/my-products')
    .set('Authorization', `Bearer ${sellerAToken}`);
  assert.equal(myProductsRes.status, 200);
  assert.equal(myProductsRes.body.data.products.length, 2);

  // Customer sees only PUBLISHED products + search & price filters
  const browseRes = await request(app).get(
    '/api/products?search=Ragi&category=Grains+%26+Millets&minPrice=100&maxPrice=250&sort=price_asc'
  );
  assert.equal(browseRes.status, 200);
  assert.equal(browseRes.body.data.products.length, 1);
  assert.equal(browseRes.body.data.products[0].name, 'Organic Finger Millet (Ragi)');

  // Negative stock rejected
  const negStock = await request(app)
    .patch(`/api/products/${productId}/stock`)
    .set('Authorization', `Bearer ${sellerAToken}`)
    .send({ quantity: -5 });
  assert.equal(negStock.status, 400);

  // Ownership check: Seller B cannot modify or delete Seller A's product
  const forbiddenEdit = await request(app)
    .put(`/api/products/${productId}`)
    .set('Authorization', `Bearer ${sellerBToken}`)
    .send({ name: 'Hijacked' });
  assert.equal(forbiddenEdit.status, 403);

  // Seller A updates image -> old Cloudinary URL scheduled for deletion
  const updateRes = await request(app)
    .put(`/api/products/${productId}`)
    .set('Authorization', `Bearer ${sellerAToken}`)
    .field('price', '195')
    .field('existingImages', '[]')
    .attach('images', Buffer.from([0x89, 0x50, 0x4e, 0x47]), {
      filename: 'ragi_v2.png',
      contentType: 'image/png',
    });
  assert.equal(updateRes.status, 200);
  assert.equal(updateRes.body.data.product.price, 195);
  assert.ok(deletedUrls.includes(originalImageUrl));

  // Seller A deletes product -> remaining image cleaned up
  const updatedImageUrl = updateRes.body.data.product.images[0];
  const deleteRes = await request(app)
    .delete(`/api/products/${productId}`)
    .set('Authorization', `Bearer ${sellerAToken}`);
  assert.equal(deleteRes.status, 200);
  assert.ok(deletedUrls.includes(updatedImageUrl));
});

test('Cloudinary URL public_id extraction handles versioned folder URLs', () => {
  const publicId = extractPublicIdFromUrl(
    'https://res.cloudinary.com/demo/image/upload/v1733400000/villagenova/products/sample_ragi.jpg'
  );
  assert.equal(publicId, 'villagenova/products/sample_ragi');
});
