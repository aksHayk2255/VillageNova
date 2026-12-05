const {
  Product,
  PRODUCT_CATEGORIES,
  PRODUCT_UNITS,
  LISTING_STATUSES,
  MODERATION_STATUSES,
} = require('../models/Product');
const defaultCloudinaryService = require('./cloudinaryService');
const AppError = require('../utils/AppError');
const { isValidObjectId, escapeRegex, isSafeImageUrl, maybeLean } = require('../utils/validators');
const { normalizeRegionalQuery } = require('../utils/multilingualSearch');

function parseBoolean(value, fallback = false) {
  if (typeof value === 'boolean') return value;
  if (typeof value === 'string') {
    if (value.toLowerCase() === 'true') return true;
    if (value.toLowerCase() === 'false') return false;
  }
  return fallback;
}

function parseImageUrlsField(raw, { validateUrls = false } = {}) {
  let urls = [];
  if (!raw) return [];
  if (Array.isArray(raw)) {
    urls = raw.filter((u) => typeof u === 'string' && u.trim()).map((u) => u.trim());
  } else if (typeof raw === 'string') {
    const trimmed = raw.trim();
    if (!trimmed) return [];
    if (trimmed.startsWith('[')) {
      try {
        const parsed = JSON.parse(trimmed);
        urls = Array.isArray(parsed)
          ? parsed.filter((u) => typeof u === 'string' && u.trim()).map((u) => u.trim())
          : [];
      } catch (_err) {
        return [];
      }
    } else {
      urls = trimmed
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean);
    }
  }
  if (!validateUrls) return urls;
  if (urls.length > 10) {
    throw new AppError('A product can contain at most 10 images.', 400);
  }
  for (const url of urls) {
    if (!isSafeImageUrl(url)) {
      throw new AppError('All image URLs must be valid http/https URLs.', 400);
    }
  }
  return urls;
}

function parsePreferredCategories(raw) {
  const list = parseImageUrlsField(raw);
  return list.filter((cat) => PRODUCT_CATEGORIES.includes(cat));
}

function formatProductResponse(productDoc) {
  if (!productDoc) return null;
  const obj = typeof productDoc.toJSON === 'function' ? productDoc.toJSON() : { ...productDoc };
  if (obj.sellerId && typeof obj.sellerId === 'object' && obj.sellerId.fullName) {
    obj.sellerName = obj.sellerId.fullName;
    obj.sellerLocation = obj.district || obj.sellerId.district || obj.sellerId.village || obj.location;
    obj.sellerDistrict = obj.district || obj.sellerId.district || obj.location || '';
    obj.sellerId = String(obj.sellerId._id || obj.sellerId.id);
  } else if (obj.sellerId) {
    obj.sellerDistrict = obj.district || obj.location || '';
    obj.sellerId = String(obj.sellerId);
  }
  return obj;
}

function createProductService({
  productModel = Product,
  cloudinaryService = defaultCloudinaryService,
  riskDetectionService = null,
  notificationService = null,
} = {}) {
  return {
    async createProduct(sellerUser, body, files = []) {
      const {
        name = '',
        description = '',
        category = '',
        price,
        quantity,
        unit = '',
        location = '',
        district = '',
        barterAvailable = false,
        barterPreferences = '',
        barterPreferredCategories = [],
        barterPreferredItems = '',
        barterPartialCashAllowed = true,
        listingStatus = 'PUBLISHED',
        moderationStatus = 'APPROVED',
      } = body || {};

      if (!String(name).trim() || String(name).trim().length < 2) {
        throw new AppError('Product name must be at least 2 characters.', 400);
      }
      if (!PRODUCT_CATEGORIES.includes(category)) {
        throw new AppError('Invalid product category.', 400);
      }
      if (!String(description).trim() || String(description).trim().length < 10) {
        throw new AppError('Product description must be at least 10 characters.', 400);
      }

      const parsedPrice = Number(price);
      if (Number.isNaN(parsedPrice) || parsedPrice < 0) {
        throw new AppError('Price must be a valid non-negative number.', 400);
      }

      const parsedQuantity = Number(quantity);
      if (!Number.isInteger(parsedQuantity) || parsedQuantity < 0) {
        throw new AppError('Quantity must be a non-negative integer.', 400);
      }

      if (!PRODUCT_UNITS.includes(unit)) {
        throw new AppError('Invalid product unit.', 400);
      }
      if (!String(location).trim()) {
        throw new AppError('Seller location is required.', 400);
      }
      if (!LISTING_STATUSES.includes(listingStatus)) {
        throw new AppError('Invalid listing status.', 400);
      }

      const bodyImageUrls = parseImageUrlsField(body?.images || body?.existingImages, { validateUrls: true });
      const uploadedUrls = await cloudinaryService.uploadProductImages(files);
      const allImages = [...bodyImageUrls, ...uploadedUrls];

      if (listingStatus === 'PUBLISHED' && allImages.length === 0) {
        throw new AppError('At least one product image is required to publish a listing.', 400);
      }

      const requestedModStatus = String(moderationStatus || 'APPROVED').toUpperCase();
      const safeModStatus = requestedModStatus === 'PENDING' ? 'PENDING' : 'APPROVED';

      const isBarter = parseBoolean(barterAvailable, false);
      const sellerId = sellerUser._id || sellerUser.id;
      const resolvedDistrict = String(district || sellerUser.district || location).trim();
      const product = await productModel.create({
        sellerId,
        name: String(name).trim(),
        description: String(description).trim(),
        category,
        price: parsedPrice,
        quantity: parsedQuantity,
        unit,
        images: allImages,
        location: String(location).trim(),
        district: resolvedDistrict,
        barterAvailable: isBarter,
        barterPreferences: isBarter
          ? String(barterPreferences || '').trim()
          : '',
        barterPreferredCategories: isBarter
          ? parsePreferredCategories(barterPreferredCategories)
          : [],
        barterPreferredItems: isBarter
          ? String(barterPreferredItems || '').trim()
          : '',
        barterPartialCashAllowed: isBarter
          ? parseBoolean(barterPartialCashAllowed, true)
          : false,
        listingStatus,
        moderationStatus: safeModStatus,
        ...(safeModStatus === 'PENDING'
          ? {
              moderationHistory: [
                {
                  actorId: sellerId,
                  actorName: sellerUser.fullName || 'Seller',
                  action: 'SUBMITTED',
                  reason: 'Submitted for administrator review.',
                },
              ],
            }
          : {}),
      });

      if (
        safeModStatus === 'PENDING' &&
        notificationService &&
        typeof notificationService.notifyAdmins === 'function'
      ) {
        await notificationService
          .notifyAdmins({
            type: 'ADMIN_PRODUCT_PENDING',
            title: 'Product Awaiting Approval',
            message: `${sellerUser.fullName || 'A seller'} submitted "${product.name}" for moderation review.`,
            productId: product._id || product.id,
            targetUserId: sellerId,
          })
          .catch(() => {});
      }

      if (riskDetectionService) {
        await riskDetectionService.recordActivity({
          action: 'PRODUCT_CREATED',
          userId: sellerId,
          product,
        });
      }
      return formatProductResponse(product);
    },

    async listPublishedProducts(queryParams = {}) {
      const {
        page = 1,
        limit = 20,
        category,
        search,
        location,
        district,
        minPrice,
        maxPrice,
        barterAvailable,
        availableOnly,
        sort = 'popularity',
      } = queryParams;

      const pageNum = Math.max(1, Number(page) || 1);
      const limitNum = Math.min(50, Math.max(1, Number(limit) || 20));
      const filter = { listingStatus: 'PUBLISHED' };
      if (productModel && productModel.schema) {
        filter.moderationStatus = { $nin: ['PENDING', 'REJECTED', 'REMOVED'] };
        filter.isBarterOnly = { $ne: true };
      }

      if (category && PRODUCT_CATEGORIES.includes(category)) {
        filter.category = category;
      }
      const districtQuery = String(district || '').trim();
      if (districtQuery) {
        const rx = new RegExp(`^${escapeRegex(districtQuery)}$`, 'i');
        if (productModel && productModel.schema) {
          filter.$and = [...(filter.$and || []), { $or: [{ district: rx }, { location: rx }] }];
        } else {
          filter.location = rx;
        }
      } else if (location && String(location).trim()) {
        const locRx = new RegExp(`^${escapeRegex(String(location).trim())}$`, 'i');
        if (productModel && productModel.schema) {
          filter.$and = [...(filter.$and || []), { $or: [{ location: locRx }, { district: locRx }] }];
        } else {
          filter.location = locRx;
        }
      }
      if (barterAvailable !== undefined && barterAvailable !== '') {
        filter.barterAvailable = parseBoolean(barterAvailable, false);
      }
      if (parseBoolean(availableOnly, false)) {
        filter.quantity = { $gt: 0 };
      }

      const normalizedSearch = search && String(search).trim()
        ? normalizeRegionalQuery(String(search).trim())
        : null;

      if (minPrice !== undefined || maxPrice !== undefined || (normalizedSearch && normalizedSearch.maxPrice !== null)) {
        const priceFilter = {};
        if (minPrice !== undefined && minPrice !== '') {
          const min = Number(minPrice);
          if (Number.isNaN(min) || min < 0) {
            throw new AppError('minPrice must be a non-negative number.', 400);
          }
          priceFilter.$gte = min;
        }
        const effectiveMax = maxPrice !== undefined && maxPrice !== ''
          ? Number(maxPrice)
          : normalizedSearch?.maxPrice;
        if (effectiveMax !== undefined && effectiveMax !== null) {
          if (Number.isNaN(effectiveMax) || effectiveMax < 0) {
            throw new AppError('maxPrice must be a non-negative number.', 400);
          }
          priceFilter.$lte = effectiveMax;
        }
        if (Object.keys(priceFilter).length > 0) {
          filter.price = priceFilter;
        }
      }

      if (normalizedSearch) {
        const searchTerms = [
          normalizedSearch.originalQuery,
          ...normalizedSearch.canonicalTerms,
        ].filter(Boolean);

        const orClauses = [];
        for (const term of searchTerms) {
          const regex = new RegExp(term.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'i');
          orClauses.push(
            { name: regex },
            { description: regex },
            { location: regex },
            { category: regex }
          );
        }
        if (orClauses.length > 0) {
          if (filter.$and) {
            filter.$and.push({ $or: orClauses });
          } else {
            filter.$or = orClauses;
          }
        }
        if (normalizedSearch.barterIntent && filter.barterAvailable === undefined) {
          filter.barterAvailable = true;
        }
      }

      const sortSpec = (() => {
        switch (sort) {
          case 'price_asc':
            return { price: 1, createdAt: -1 };
          case 'price_desc':
            return { price: -1, createdAt: -1 };
          case 'rating':
            return { rating: -1, reviewCount: -1 };
          case 'newest':
            return { createdAt: -1 };
          case 'popularity':
          default:
            return { reviewCount: -1, rating: -1, createdAt: -1 };
        }
      })();

      const [items, total] = await Promise.all([
        maybeLean(
          productModel
            .find(filter)
            .populate('sellerId', 'fullName village district')
            .sort(sortSpec)
            .skip((pageNum - 1) * limitNum)
            .limit(limitNum)
        ),
        productModel.countDocuments(filter),
      ]);

      const visibleItems = items.filter(
        (item) =>
          !['PENDING', 'REJECTED', 'REMOVED'].includes(item.moderationStatus) &&
          !item.isBarterOnly
      );

      return {
        products: visibleItems.map(formatProductResponse),
        pagination: {
          page: pageNum,
          limit: limitNum,
          total,
          totalPages: Math.max(1, Math.ceil(total / limitNum)),
        },
      };
    },

    async getProductById(productId, requestingUser = null) {
      if (!isValidObjectId(productId)) {
        throw new AppError('Invalid product ID.', 400);
      }

      const product = await productModel
        .findById(productId)
        .populate('sellerId', 'fullName village district');

      if (!product) {
        throw new AppError('Product not found.', 404);
      }

      const ownerId = String(product.sellerId?._id || product.sellerId);
      const requesterId = requestingUser ? String(requestingUser._id || requestingUser.id) : null;
      const isOwner = requesterId && ownerId === requesterId;
      const isAdmin = requestingUser?.role === 'ADMIN';
      const isPubliclyApproved =
        product.listingStatus === 'PUBLISHED' &&
        !['PENDING', 'REJECTED', 'REMOVED'].includes(product.moderationStatus);

      if (!isPubliclyApproved && !isOwner && !isAdmin) {
        throw new AppError('Product is not publicly available.', 404);
      }

      return formatProductResponse(product);
    },

    async getSellerProducts(sellerUser, queryParams = {}) {
      const sellerId = sellerUser._id || sellerUser.id;
      const filter = { sellerId };
      if (queryParams.status && LISTING_STATUSES.includes(queryParams.status)) {
        filter.listingStatus = queryParams.status;
      }

      const items = await maybeLean(
        productModel
          .find(filter)
          .sort({ updatedAt: -1 })
      );

      return items.map(formatProductResponse);
    },

    async updateProduct(productId, sellerUser, body, files = []) {
      if (!isValidObjectId(productId)) {
        throw new AppError('Invalid product ID.', 400);
      }

      const existing = await productModel.findById(productId);
      if (!existing) {
        throw new AppError('Product not found.', 404);
      }

      const sellerId = String(sellerUser._id || sellerUser.id);
      if (String(existing.sellerId) !== sellerId) {
        throw new AppError('Forbidden: You can only modify your own products.', 403);
      }

      if (body.name !== undefined) {
        if (String(body.name).trim().length < 2) {
          throw new AppError('Product name must be at least 2 characters.', 400);
        }
        existing.name = String(body.name).trim();
      }
      if (body.description !== undefined) {
        if (String(body.description).trim().length < 10) {
          throw new AppError('Product description must be at least 10 characters.', 400);
        }
        existing.description = String(body.description).trim();
      }
      if (body.category !== undefined) {
        if (!PRODUCT_CATEGORIES.includes(body.category)) {
          throw new AppError('Invalid product category.', 400);
        }
        existing.category = body.category;
      }
      if (body.price !== undefined) {
        const parsedPrice = Number(body.price);
        if (Number.isNaN(parsedPrice) || parsedPrice < 0) {
          throw new AppError('Price cannot be negative.', 400);
        }
        existing.price = parsedPrice;
      }
      if (body.quantity !== undefined) {
        const parsedQty = Number(body.quantity);
        if (!Number.isInteger(parsedQty) || parsedQty < 0) {
          throw new AppError('Quantity must be a non-negative integer.', 400);
        }
        existing.quantity = parsedQty;
      }
      if (body.unit !== undefined) {
        if (!PRODUCT_UNITS.includes(body.unit)) {
          throw new AppError('Invalid product unit.', 400);
        }
        existing.unit = body.unit;
      }
      if (body.location !== undefined) {
        if (!String(body.location).trim()) {
          throw new AppError('Seller location is required.', 400);
        }
        existing.location = String(body.location).trim();
      }
      if (body.barterAvailable !== undefined) {
        existing.barterAvailable = parseBoolean(body.barterAvailable, existing.barterAvailable);
        if (!existing.barterAvailable) {
          existing.barterPreferences = '';
          existing.barterPreferredCategories = [];
          existing.barterPreferredItems = '';
          existing.barterPartialCashAllowed = false;
        }
      }
      if (body.barterPreferences !== undefined && existing.barterAvailable) {
        existing.barterPreferences = String(body.barterPreferences || '').trim();
      }
      if (body.barterPreferredCategories !== undefined && existing.barterAvailable) {
        existing.barterPreferredCategories = parsePreferredCategories(body.barterPreferredCategories);
      }
      if (body.barterPreferredItems !== undefined && existing.barterAvailable) {
        existing.barterPreferredItems = String(body.barterPreferredItems || '').trim();
      }
      if (body.barterPartialCashAllowed !== undefined && existing.barterAvailable) {
        existing.barterPartialCashAllowed = parseBoolean(
          body.barterPartialCashAllowed,
          existing.barterPartialCashAllowed
        );
      }
      if (body.listingStatus !== undefined) {
        if (!LISTING_STATUSES.includes(body.listingStatus)) {
          throw new AppError('Invalid listing status.', 400);
        }
        if (
          body.listingStatus === 'PUBLISHED' &&
          ['REJECTED', 'REMOVED'].includes(existing.moderationStatus)
        ) {
          throw new AppError(
            'Rejected or removed products cannot be published without administrator approval.',
            403
          );
        }
        existing.listingStatus = body.listingStatus;
      }

      const hasExistingImagesField =
        body.existingImages !== undefined || body.images !== undefined;
      const keptImages = hasExistingImagesField
        ? parseImageUrlsField(
            body.existingImages !== undefined ? body.existingImages : body.images,
            { validateUrls: true }
          )
        : existing.images;

      const uploadedUrls = await cloudinaryService.uploadProductImages(files);
      const nextImages = [...keptImages, ...uploadedUrls];

      if (existing.listingStatus === 'PUBLISHED' && nextImages.length === 0) {
        throw new AppError('At least one product image is required for published listings.', 400);
      }

      const removedImages = existing.images.filter((url) => !nextImages.includes(url));
      if (removedImages.length > 0) {
        const safeToDelete = [];
        for (const url of removedImages) {
          if (typeof productModel.findOne === 'function') {
            const referencedElsewhere = await productModel.findOne({
              _id: { $ne: existing._id || existing.id },
              images: url,
            });
            if (!referencedElsewhere) safeToDelete.push(url);
          } else {
            safeToDelete.push(url);
          }
        }
        if (safeToDelete.length > 0) {
          await cloudinaryService.deleteImagesByUrls(safeToDelete);
        }
      }

      existing.images = nextImages;
      await existing.save();
      if (riskDetectionService) {
        await riskDetectionService.recordActivity({
          action: 'PRODUCT_UPDATED',
          userId: sellerId,
          product: existing,
        });
      }
      return formatProductResponse(existing);
    },

    async deleteProduct(productId, sellerUser) {
      if (!isValidObjectId(productId)) {
        throw new AppError('Invalid product ID.', 400);
      }

      const existing = await productModel.findById(productId);
      if (!existing) {
        throw new AppError('Product not found.', 404);
      }

      const sellerId = String(sellerUser._id || sellerUser.id);
      if (String(existing.sellerId) !== sellerId) {
        throw new AppError('Forbidden: You can only delete your own products.', 403);
      }

      if (existing.images && existing.images.length > 0) {
        const safeToDelete = [];
        for (const url of existing.images) {
          if (typeof productModel.findOne === 'function') {
            const referencedElsewhere = await productModel.findOne({
              _id: { $ne: existing._id || existing.id },
              images: url,
            });
            if (!referencedElsewhere) safeToDelete.push(url);
          } else {
            safeToDelete.push(url);
          }
        }
        if (safeToDelete.length > 0) {
          await cloudinaryService.deleteImagesByUrls(safeToDelete);
        }
      }

      await existing.deleteOne();
      return { id: productId };
    },

    async updateAvailability(productId, sellerUser, body = {}) {
      if (!isValidObjectId(productId)) {
        throw new AppError('Invalid product ID.', 400);
      }

      const existing = await productModel.findById(productId);
      if (!existing) {
        throw new AppError('Product not found.', 404);
      }

      const sellerId = String(sellerUser._id || sellerUser.id);
      if (String(existing.sellerId) !== sellerId) {
        throw new AppError('Forbidden: You can only update your own products.', 403);
      }

      const nextStatus = body.listingStatus
        ? body.listingStatus
        : existing.listingStatus === 'PUBLISHED'
        ? 'UNAVAILABLE'
        : 'PUBLISHED';

      if (!LISTING_STATUSES.includes(nextStatus)) {
        throw new AppError('Invalid listing status.', 400);
      }
      if (
        nextStatus === 'PUBLISHED' &&
        ['REJECTED', 'REMOVED'].includes(existing.moderationStatus)
      ) {
        throw new AppError(
          'Rejected or removed products cannot be published without administrator approval.',
          403
        );
      }

      existing.listingStatus = nextStatus;
      await existing.save();
      return formatProductResponse(existing);
    },

    async updateStock(productId, sellerUser, body = {}) {
      if (!isValidObjectId(productId)) {
        throw new AppError('Invalid product ID.', 400);
      }

      const existing = await productModel.findById(productId);
      if (!existing) {
        throw new AppError('Product not found.', 404);
      }

      const sellerId = String(sellerUser._id || sellerUser.id);
      if (String(existing.sellerId) !== sellerId) {
        throw new AppError('Forbidden: You can only update your own products.', 403);
      }

      const parsedQuantity = Number(body.quantity);
      if (!Number.isInteger(parsedQuantity) || parsedQuantity < 0) {
        throw new AppError('Stock quantity must be a non-negative integer.', 400);
      }

      existing.quantity = parsedQuantity;
      await existing.save();
      return formatProductResponse(existing);
    },
  };
}

module.exports = {
  createProductService,
  formatProductResponse,
};
