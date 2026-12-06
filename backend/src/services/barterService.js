const mongoose = require('mongoose');
const {
  BarterRequest,
  BARTER_STATUSES,
  CASH_ADJUSTMENT_DIRECTIONS,
  COORDINATION_METHODS,
} = require('../models/BarterRequest');
const { Product, PRODUCT_CATEGORIES, PRODUCT_UNITS } = require('../models/Product');
const defaultCloudinaryService = require('./cloudinaryService');
const { createNotificationService } = require('./notificationService');
const AppError = require('../utils/AppError');
const { isValidObjectId, escapeRegex, maybeLean, maybeSelect, toPlainDoc } = require('../utils/validators');

const PRODUCT_POPULATE_FIELDS =
  'name category price unit quantity images location barterAvailable barterPreferences barterPreferredCategories barterPreferredItems barterPartialCashAllowed listingStatus';

function normalizeParty(party) {
  if (!party) return { id: '', fullName: 'Community Member', village: '', district: '' };
  if (typeof party === 'object' && (party._id || party.id)) {
    return {
      id: String(party._id || party.id),
      fullName: party.fullName || 'Community Member',
      village: party.village || '',
      district: party.district || '',
    };
  }
  return { id: String(party), fullName: 'Community Member', village: '', district: '' };
}

function normalizeProductRef(product) {
  if (!product) return null;
  if (typeof product === 'object' && (product._id || product.id)) {
    return {
      id: String(product._id || product.id),
      name: product.name || '',
      category: product.category || '',
      price: Number(product.price || 0),
      unit: product.unit || 'Piece',
      quantity: Number(product.quantity ?? 0),
      images: Array.isArray(product.images) ? product.images : [],
      location: product.location || '',
      barterAvailable: Boolean(product.barterAvailable),
      barterPreferences: product.barterPreferences || '',
      barterPreferredCategories: Array.isArray(product.barterPreferredCategories)
        ? product.barterPreferredCategories
        : [],
      barterPreferredItems: product.barterPreferredItems || '',
      barterPartialCashAllowed:
        product.barterPartialCashAllowed !== undefined ? Boolean(product.barterPartialCashAllowed) : true,
      listingStatus: product.listingStatus || 'PUBLISHED',
    };
  }
  return { id: String(product) };
}

function formatBarterRequestResponse(doc) {
  if (!doc) return null;
  const obj = typeof doc.toJSON === 'function' ? doc.toJSON() : { ...doc };
  const requester = normalizeParty(obj.requesterId);
  const receiver = normalizeParty(obj.receiverId);
  const requestedProduct = normalizeProductRef(obj.requestedProductId);
  const offeredProduct = normalizeProductRef(obj.offeredProductId);

  return {
    id: String(obj.id || obj._id),
    requesterId: requester.id,
    requester,
    receiverId: receiver.id,
    receiver,
    requestedProductId: requestedProduct?.id || '',
    requestedProduct,
    offeredProductId: offeredProduct?.id || '',
    offeredProduct,
    requestedQuantity: Number(obj.requestedQuantity || 1),
    offeredQuantity: Number(obj.offeredQuantity || 1),
    message: obj.message || '',
    offeredProductDescription: obj.offeredProductDescription || '',
    offeredProductImages: Array.isArray(obj.offeredProductImages) ? obj.offeredProductImages : [],
    cashAdjustment: obj.cashAdjustment || { amount: 0, direction: 'NONE' },
    counterOffer: obj.counterOffer
      ? {
          ...obj.counterOffer,
          proposedBy: obj.counterOffer.proposedBy ? String(obj.counterOffer.proposedBy) : '',
        }
      : null,
    offerHistory: (obj.offerHistory || []).map((entry) => ({
      ...entry,
      actorId: entry.actorId ? String(entry.actorId) : '',
    })),
    deliveryCoordination: obj.deliveryCoordination || {
      method: 'UNDECIDED',
      pickupLocation: '',
      notes: '',
    },
    requesterConfirmedCompletion: Boolean(obj.requesterConfirmedCompletion),
    receiverConfirmedCompletion: Boolean(obj.receiverConfirmedCompletion),
    flaggedForReview: Boolean(obj.flaggedForReview),
    flagReason: obj.flagReason || '',
    status: obj.status || 'PENDING',
    expiresAt: obj.expiresAt || null,
    completedAt: obj.completedAt || null,
    createdAt: obj.createdAt || null,
    updatedAt: obj.updatedAt || null,
  };
}

function formatProductCatalogItem(doc) {
  const obj = toPlainDoc(doc);
  if (!obj) return null;
  if (obj.sellerId && typeof obj.sellerId === 'object') {
    obj.sellerName = obj.sellerId.fullName || 'Village Producer';
    obj.sellerLocation = obj.district || obj.sellerId.district || obj.sellerId.village || obj.location || '';
    obj.sellerDistrict = obj.district || obj.sellerId.district || obj.location || '';
    obj.sellerId = String(obj.sellerId._id || obj.sellerId.id);
  } else if (obj.sellerId) {
    obj.sellerDistrict = obj.district || obj.location || '';
    obj.sellerId = String(obj.sellerId);
  }
  return obj;
}

function parseCashAdjustment(rawAmount, rawDirection) {
  if (rawAmount && typeof rawAmount === 'object') {
    return parseCashAdjustment(rawAmount.amount, rawAmount.direction);
  }
  const amount = rawAmount === undefined || rawAmount === '' ? 0 : Number(rawAmount);
  if (Number.isNaN(amount) || amount < 0) {
    throw new AppError('Cash adjustment amount must be zero or positive.', 400);
  }
  let direction = String(rawDirection || (amount > 0 ? 'REQUESTER_PAYS' : 'NONE')).toUpperCase();
  if (!CASH_ADJUSTMENT_DIRECTIONS.includes(direction)) {
    throw new AppError('Invalid cash adjustment direction.', 400);
  }
  if (amount === 0) {
    direction = 'NONE';
  } else if (direction === 'NONE') {
    direction = 'REQUESTER_PAYS';
  }
  return { amount, direction };
}

function isTransactionUnsupportedError(err) {
  const msg = String(err?.message || '').toLowerCase();
  return (
    msg.includes('replica set') ||
    msg.includes('transaction numbers are only allowed') ||
    msg.includes('sessions are not supported')
  );
}

function createBarterService({
  barterModel = BarterRequest,
  productModel = Product,
  notificationService = createNotificationService(),
  riskDetectionService = null,
  cloudinaryService = defaultCloudinaryService,
  mongooseInstance = mongoose,
} = {}) {
  async function runAtomicWork(workFn) {
    if (typeof mongooseInstance.startSession !== 'function') {
      return workFn(null);
    }

    let session = null;
    try {
      session = await mongooseInstance.startSession();
      let result;
      await session.withTransaction(async () => {
        result = await workFn(session);
      });
      return result;
    } catch (err) {
      if (isTransactionUnsupportedError(err)) {
        return workFn(null);
      }
      throw err;
    } finally {
      if (session) {
        await session.endSession();
      }
    }
  }

  async function findPopulatedRequest(requestId) {
    const cleanId = String(requestId || '');
    if (!isValidObjectId(cleanId)) {
      throw new AppError('Invalid barter request ID.', 400);
    }
    const requestDoc = await barterModel
      .findById(cleanId)
      .populate('requesterId', 'fullName village district')
      .populate('receiverId', 'fullName village district')
      .populate('requestedProductId', PRODUCT_POPULATE_FIELDS)
      .populate('offeredProductId', PRODUCT_POPULATE_FIELDS);

    if (!requestDoc) {
      throw new AppError('Barter request not found.', 404);
    }
    return requestDoc;
  }

  return {
    async listBarterProducts(query = {}) {
      const {
        category,
        location,
        search,
        productType,
        sort = 'recent',
        nearLocation,
      } = query;

      const filter = {
        listingStatus: 'PUBLISHED',
        barterAvailable: true,
        quantity: { $gt: 0 },
      };
      if (productModel && productModel.schema) {
        filter.moderationStatus = { $nin: ['PENDING', 'REJECTED', 'REMOVED'] };
      }

      if (category && PRODUCT_CATEGORIES.includes(category)) {
        filter.category = category;
      }
      if (location && String(location).trim()) {
        filter.location = new RegExp(escapeRegex(String(location).trim()), 'i');
      }

      const combinedSearch = String(search || productType || '').trim();
      if (combinedSearch) {
        const regex = new RegExp(escapeRegex(combinedSearch), 'i');
        filter.$or = [
          { name: regex },
          { description: regex },
          { category: regex },
          { barterPreferences: regex },
          { barterPreferredItems: regex },
        ];
      }

      const sortSpec = sort === 'popular' ? { reviewCount: -1, createdAt: -1 } : { createdAt: -1 };
      const docs = await maybeLean(
        productModel
          .find(filter)
          .populate('sellerId', 'fullName village district')
          .sort(sortSpec)
          .limit(80)
      );

      let products = docs
        .filter((d) => !['PENDING', 'REJECTED', 'REMOVED'].includes(d.moderationStatus))
        .map(formatProductCatalogItem)
        .filter(Boolean);

      if (sort === 'nearby' && nearLocation && String(nearLocation).trim()) {
        const nearLower = String(nearLocation).trim().toLowerCase();
        products = products.sort((a, b) => {
          const aMatch = String(a.location || '').toLowerCase().includes(nearLower) ? 1 : 0;
          const bMatch = String(b.location || '').toLowerCase().includes(nearLower) ? 1 : 0;
          return bMatch - aMatch;
        });
      }

      return { products };
    },

    async listUserOwnedProducts(user) {
      const userId = user._id || user.id;
      const docs = await maybeLean(
        productModel
          .find({
            sellerId: userId,
            listingStatus: 'PUBLISHED',
            quantity: { $gt: 0 },
          })
          .populate('sellerId', 'fullName village district')
          .sort({ updatedAt: -1 })
          .limit(50)
      );

      return {
        products: docs
          .filter((d) => !['PENDING', 'REJECTED', 'REMOVED'].includes(d.moderationStatus))
          .map(formatProductCatalogItem)
          .filter(Boolean),
      };
    },

    async createUserBarterProduct(user, body = {}, files = []) {
      const {
        name = '',
        description = '',
        category = 'Grains & Millets',
        price = 0,
        quantity = 1,
        unit = 'Kilogram',
        location = user.village || '',
      } = body;

      if (String(name).trim().length < 2) {
        throw new AppError('Item name must be at least 2 characters.', 400);
      }
      if (!PRODUCT_CATEGORIES.includes(category)) {
        throw new AppError('Invalid product category.', 400);
      }
      if (String(description).trim().length < 10) {
        throw new AppError('Item description must be at least 10 characters.', 400);
      }
      const parsedQty = Number(quantity);
      if (!Number.isInteger(parsedQty) || parsedQty < 1) {
        throw new AppError('Quantity must be a positive whole number.', 400);
      }
      const parsedPrice = Number(price);
      if (Number.isNaN(parsedPrice) || parsedPrice < 0) {
        throw new AppError('Estimated value must be non-negative.', 400);
      }
      if (!PRODUCT_UNITS.includes(unit)) {
        throw new AppError('Invalid product unit.', 400);
      }
      if (!String(location).trim()) {
        throw new AppError('Item location is required.', 400);
      }

      const uploadedUrls = await cloudinaryService.uploadProductImages(files);
      const created = await productModel.create({
        sellerId: user._id || user.id,
        name: String(name).trim(),
        description: String(description).trim(),
        category,
        price: parsedPrice,
        quantity: parsedQty,
        unit,
        images: uploadedUrls,
        location: String(location).trim(),
        barterAvailable: true,
        barterPreferences: 'Open to village goods exchange',
        barterPartialCashAllowed: true,
        isBarterOnly: user.role !== 'SELLER',
        listingStatus: 'PUBLISHED',
      });

      return formatProductCatalogItem(created);
    },

    async createBarterRequest(requesterUser, body = {}, files = []) {
      const requesterId = String(requesterUser._id || requesterUser.id);
      const {
        requestedProductId,
        offeredProductId,
        requestedQuantity = 1,
        offeredQuantity = 1,
        message = '',
        offeredProductDescription = '',
        cashAdjustment,
        cashAdjustmentAmount,
        cashAdjustmentDirection,
      } = body;

      if (!isValidObjectId(requestedProductId)) {
        throw new AppError('Valid requested product ID is required.', 400);
      }
      if (!isValidObjectId(offeredProductId)) {
        throw new AppError('Valid offered product ID is required.', 400);
      }
      if (String(requestedProductId) === String(offeredProductId)) {
        throw new AppError('You cannot exchange a product for itself.', 400);
      }

      const reqQty = Number(requestedQuantity);
      const offQty = Number(offeredQuantity);
      if (!Number.isInteger(reqQty) || reqQty < 1) {
        throw new AppError('Requested quantity must be at least 1.', 400);
      }
      if (!Number.isInteger(offQty) || offQty < 1) {
        throw new AppError('Offered quantity must be at least 1.', 400);
      }

      const normalizedCash = parseCashAdjustment(
        cashAdjustment !== undefined ? cashAdjustment : cashAdjustmentAmount,
        cashAdjustmentDirection
      );

      const [requestedProduct, offeredProduct] = await Promise.all([
        productModel.findById(requestedProductId),
        productModel.findById(offeredProductId),
      ]);

      if (
        !requestedProduct ||
        requestedProduct.listingStatus !== 'PUBLISHED' ||
        ['PENDING', 'REJECTED', 'REMOVED'].includes(requestedProduct.moderationStatus)
      ) {
        throw new AppError('Requested product is not published or does not exist.', 404);
      }
      if (!requestedProduct.barterAvailable) {
        throw new AppError('This product is not open for barter exchange.', 400);
      }
      if (requestedProduct.quantity < reqQty) {
        throw new AppError(
          `Requested quantity exceeds available stock (${requestedProduct.quantity}).`,
          409
        );
      }

      const receiverId = String(requestedProduct.sellerId);
      if (receiverId === requesterId) {
        throw new AppError('You cannot submit a barter request for your own product.', 400);
      }

      if (
        !offeredProduct ||
        offeredProduct.listingStatus !== 'PUBLISHED' ||
        ['PENDING', 'REJECTED', 'REMOVED'].includes(offeredProduct.moderationStatus)
      ) {
        throw new AppError('Offered product must be valid and published.', 404);
      }
      if (String(offeredProduct.sellerId) !== requesterId) {
        throw new AppError('You can only offer products that belong to your account.', 403);
      }
      if (offeredProduct.quantity < offQty) {
        throw new AppError(
          `Insufficient stock on your offered product (${offeredProduct.quantity} available).`,
          409
        );
      }

      if (normalizedCash.amount > 0 && requestedProduct.barterPartialCashAllowed === false) {
        throw new AppError(
          'The product owner has disabled partial cash adjustments for this listing.',
          400
        );
      }

      // Prevent conflicting duplicate active requests for the same pair
      const duplicate = await maybeSelect(
        barterModel.findOne({
          requesterId,
          requestedProductId,
          offeredProductId,
          status: { $in: ['PENDING', 'COUNTER_OFFERED'] },
        }),
        '_id'
      );
      if (duplicate) {
        throw new AppError(
          'An active barter request for these products already exists.',
          409
        );
      }

      const uploadedImages = await cloudinaryService.uploadProductImages(files);

      const created = await barterModel.create({
        requesterId,
        receiverId,
        requestedProductId,
        offeredProductId,
        requestedQuantity: reqQty,
        offeredQuantity: offQty,
        message: String(message || '').trim().slice(0, 600),
        offeredProductDescription:
          String(offeredProductDescription || '').trim().slice(0, 1000) ||
          offeredProduct.description,
        offeredProductImages:
          uploadedImages.length > 0 ? uploadedImages : offeredProduct.images || [],
        cashAdjustment: normalizedCash,
        offerHistory: [
          {
            actorId: requesterId,
            action: 'PROPOSED',
            offeredQuantity: offQty,
            requestedQuantity: reqQty,
            cashAdjustment: normalizedCash,
            message: String(message || '').trim().slice(0, 500),
          },
        ],
        status: 'PENDING',
      });

      if (riskDetectionService) {
        await riskDetectionService.recordActivity({
          action: 'BARTER_REQUEST_CREATED',
          userId: requesterId,
          barterRequest: created,
        });
      }

      await notificationService.recordBarterEvent({
        recipientId: receiverId,
        barterRequestId: created._id || created.id,
        type: 'BARTER_REQUEST_CREATED',
        title: 'New Barter Request',
        message: `${requesterUser.fullName} offered ${offQty} × ${offeredProduct.name} for your ${requestedProduct.name}.`,
      });

      const populated = await findPopulatedRequest(String(created._id || created.id));
      return formatBarterRequestResponse(populated);
    },

    async getSentRequests(user, query = {}) {
      const userId = user._id || user.id;
      const filter = { requesterId: userId };
      if (query.status && BARTER_STATUSES.includes(String(query.status).toUpperCase())) {
        filter.status = String(query.status).toUpperCase();
      }
      const docs = await maybeLean(
        barterModel
          .find(filter)
          .populate('requesterId', 'fullName village district')
          .populate('receiverId', 'fullName village district')
          .populate('requestedProductId', PRODUCT_POPULATE_FIELDS)
          .populate('offeredProductId', PRODUCT_POPULATE_FIELDS)
          .sort({ createdAt: -1 })
          .limit(50)
      );

      return docs.map(formatBarterRequestResponse);
    },

    async getReceivedRequests(user, query = {}) {
      const userId = user._id || user.id;
      const filter = { receiverId: userId };
      if (query.status && BARTER_STATUSES.includes(String(query.status).toUpperCase())) {
        filter.status = String(query.status).toUpperCase();
      }
      const docs = await maybeLean(
        barterModel
          .find(filter)
          .populate('requesterId', 'fullName village district')
          .populate('receiverId', 'fullName village district')
          .populate('requestedProductId', PRODUCT_POPULATE_FIELDS)
          .populate('offeredProductId', PRODUCT_POPULATE_FIELDS)
          .sort({ createdAt: -1 })
          .limit(50)
      );

      return docs.map(formatBarterRequestResponse);
    },

    async getRequestById(requestId, user) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

      if (userId !== reqId && userId !== recId && user.role !== 'ADMIN') {
        throw new AppError('Forbidden: You do not have access to this barter request.', 403);
      }
      return formatBarterRequestResponse(doc);
    },

    async acceptRequest(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);

      if (userId !== recId) {
        throw new AppError('Forbidden: Only the product owner can accept this request.', 403);
      }
      if (doc.status !== 'PENDING') {
        throw new AppError(
          `Only PENDING requests can be accepted (current status: ${doc.status}).`,
          409
        );
      }
      if (body.confirmed !== true) {
        throw new AppError('Explicit confirmation (confirmed: true) is required to accept.', 400);
      }

      // Check current product availability (without modifying inventory yet)
      const [requestedProd, offeredProd] = await Promise.all([
        productModel.findById(doc.requestedProductId?._id || doc.requestedProductId),
        productModel.findById(doc.offeredProductId?._id || doc.offeredProductId),
      ]);
      if (!requestedProd || requestedProd.quantity < doc.requestedQuantity) {
        throw new AppError('Your requested product no longer has sufficient stock.', 409);
      }
      if (!offeredProd || offeredProd.quantity < doc.offeredQuantity) {
        throw new AppError('The offered product no longer has sufficient stock.', 409);
      }

      doc.status = 'ACCEPTED';
      doc.offerHistory.push({
        actorId: userId,
        action: 'ACCEPTED',
        offeredQuantity: doc.offeredQuantity,
        requestedQuantity: doc.requestedQuantity,
        cashAdjustment: doc.cashAdjustment,
        message: String(body.note || 'Exchange accepted by product owner.').trim(),
      });
      await doc.save();

      await notificationService.recordBarterEvent({
        recipientId: reqId,
        barterRequestId: doc._id || doc.id,
        type: 'BARTER_REQUEST_ACCEPTED',
        title: 'Barter Request Accepted',
        message: `${user.fullName} accepted your barter request for ${requestedProd.name}. Coordinate pickup or delivery now.`,
      });

      return formatBarterRequestResponse(doc);
    },

    async rejectRequest(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);

      if (userId !== recId) {
        throw new AppError('Forbidden: Only the product owner can reject this request.', 403);
      }
      if (!['PENDING', 'COUNTER_OFFERED'].includes(doc.status)) {
        throw new AppError(`Cannot reject request in ${doc.status} status.`, 409);
      }

      doc.status = 'REJECTED';
      doc.offerHistory.push({
        actorId: userId,
        action: 'REJECTED',
        offeredQuantity: doc.offeredQuantity,
        requestedQuantity: doc.requestedQuantity,
        cashAdjustment: doc.cashAdjustment,
        message: String(body.reason || 'Declined by product owner.').trim(),
      });
      await doc.save();

      await notificationService.recordBarterEvent({
        recipientId: reqId,
        barterRequestId: doc._id || doc.id,
        type: 'BARTER_REQUEST_REJECTED',
        title: 'Barter Request Declined',
        message: `${user.fullName} declined your barter proposal.`,
      });

      return formatBarterRequestResponse(doc);
    },

    async cancelRequest(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

      if (userId !== reqId) {
        throw new AppError('Forbidden: Only the requesting customer can cancel this request.', 403);
      }
      if (!['PENDING', 'COUNTER_OFFERED'].includes(doc.status)) {
        throw new AppError(`Cannot cancel request in ${doc.status} status.`, 409);
      }

      doc.status = 'CANCELLED';
      doc.offerHistory.push({
        actorId: userId,
        action: 'CANCELLED',
        offeredQuantity: doc.offeredQuantity,
        requestedQuantity: doc.requestedQuantity,
        cashAdjustment: doc.cashAdjustment,
        message: String(body.reason || 'Cancelled by requester.').trim(),
      });
      await doc.save();

      await notificationService.recordBarterEvent({
        recipientId: recId,
        barterRequestId: doc._id || doc.id,
        type: 'BARTER_REQUEST_CANCELLED',
        title: 'Barter Request Cancelled',
        message: `${user.fullName} cancelled their pending barter request.`,
      });

      return formatBarterRequestResponse(doc);
    },

    async sendCounterOffer(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);

      if (userId !== recId) {
        throw new AppError('Forbidden: Only the product owner can send a counter-offer.', 403);
      }
      if (!['PENDING', 'COUNTER_OFFERED'].includes(doc.status)) {
        throw new AppError(`Cannot counter-offer in ${doc.status} status.`, 409);
      }

      const altOfferedQty = Number(body.offeredQuantity);
      const altRequestedQty = Number(body.requestedQuantity);
      if (!Number.isInteger(altOfferedQty) || altOfferedQty < 1) {
        throw new AppError('Alternative offered quantity must be at least 1.', 400);
      }
      if (!Number.isInteger(altRequestedQty) || altRequestedQty < 1) {
        throw new AppError('Alternative requested quantity must be at least 1.', 400);
      }

      const [requestedProd, offeredProd] = await Promise.all([
        productModel.findById(doc.requestedProductId?._id || doc.requestedProductId),
        productModel.findById(doc.offeredProductId?._id || doc.offeredProductId),
      ]);
      if (!requestedProd || requestedProd.quantity < altRequestedQty) {
        throw new AppError('Requested quantity exceeds your available product stock.', 409);
      }
      if (!offeredProd || offeredProd.quantity < altOfferedQty) {
        throw new AppError('Alternative offered quantity exceeds offered product stock.', 409);
      }

      const cashAdj = parseCashAdjustment(
        body.cashAdjustment !== undefined ? body.cashAdjustment : body.cashAdjustmentAmount,
        body.cashAdjustmentDirection
      );

      let expiresAt;
      if (body.expiresAt) {
        expiresAt = new Date(body.expiresAt);
        if (Number.isNaN(expiresAt.getTime()) || expiresAt.getTime() <= Date.now()) {
          throw new AppError('Counter-offer expiry date must be in the future.', 400);
        }
      } else {
        const days = Math.min(30, Math.max(1, Number(body.expiresInDays) || 5));
        expiresAt = new Date(Date.now() + days * 24 * 60 * 60 * 1000);
      }

      const counterMessage = String(body.message || '').trim().slice(0, 500);

      doc.counterOffer = {
        offeredQuantity: altOfferedQty,
        requestedQuantity: altRequestedQty,
        cashAdjustment: cashAdj,
        message: counterMessage,
        proposedBy: userId,
        expiresAt,
        status: 'PENDING',
        createdAt: new Date(),
      };
      doc.status = 'COUNTER_OFFERED';
      doc.expiresAt = expiresAt;
      doc.offerHistory.push({
        actorId: userId,
        action: 'COUNTER_OFFERED',
        offeredQuantity: altOfferedQty,
        requestedQuantity: altRequestedQty,
        cashAdjustment: cashAdj,
        message: counterMessage,
        expiresAt,
      });
      await doc.save();

      await notificationService.recordBarterEvent({
        recipientId: reqId,
        barterRequestId: doc._id || doc.id,
        type: 'BARTER_COUNTER_OFFERED',
        title: 'Counter-Offer Received',
        message: `${user.fullName} proposed new terms on your barter request.`,
      });

      return formatBarterRequestResponse(doc);
    },

    async respondToCounterOffer(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

      if (userId !== reqId) {
        throw new AppError(
          'Forbidden: Only the recipient of the counter-offer can respond.',
          403
        );
      }
      if (doc.status !== 'COUNTER_OFFERED' || !doc.counterOffer) {
        throw new AppError('There is no active counter-offer to respond to.', 409);
      }
      if (
        doc.counterOffer.expiresAt &&
        new Date(doc.counterOffer.expiresAt).getTime() <= Date.now()
      ) {
        throw new AppError('This counter-offer has expired.', 409);
      }

      const action = String(body.action || '').toUpperCase();
      if (action !== 'ACCEPT' && action !== 'REJECT') {
        throw new AppError('Counter-offer response action must be ACCEPT or REJECT.', 400);
      }

      if (action === 'ACCEPT') {
        if (body.confirmed !== true) {
          throw new AppError(
            'Explicit confirmation (confirmed: true) is required to accept a counter-offer.',
            400
          );
        }
        const [requestedProd, offeredProd] = await Promise.all([
          productModel.findById(doc.requestedProductId?._id || doc.requestedProductId),
          productModel.findById(doc.offeredProductId?._id || doc.offeredProductId),
        ]);
        if (
          !requestedProd ||
          requestedProd.listingStatus !== 'PUBLISHED' ||
          ['PENDING', 'REJECTED', 'REMOVED'].includes(requestedProd.moderationStatus) ||
          requestedProd.quantity < doc.counterOffer.requestedQuantity
        ) {
          throw new AppError('Requested product is no longer available in that quantity.', 409);
        }
        if (
          !offeredProd ||
          offeredProd.listingStatus !== 'PUBLISHED' ||
          ['PENDING', 'REJECTED', 'REMOVED'].includes(offeredProd.moderationStatus) ||
          offeredProd.quantity < doc.counterOffer.offeredQuantity
        ) {
          throw new AppError('Offered product is no longer available in that quantity.', 409);
        }
        doc.offeredQuantity = doc.counterOffer.offeredQuantity;
        doc.requestedQuantity = doc.counterOffer.requestedQuantity;
        doc.cashAdjustment = doc.counterOffer.cashAdjustment;
        doc.counterOffer.status = 'ACCEPTED';
        doc.status = 'ACCEPTED';
        doc.offerHistory.push({
          actorId: userId,
          action: 'COUNTER_ACCEPTED',
          offeredQuantity: doc.offeredQuantity,
          requestedQuantity: doc.requestedQuantity,
          cashAdjustment: doc.cashAdjustment,
          message: String(body.note || 'Counter-offer accepted.').trim(),
        });
        await doc.save();

        await notificationService.recordBarterEvent({
          recipientId: recId,
          barterRequestId: doc._id || doc.id,
          type: 'BARTER_COUNTER_ACCEPTED',
          title: 'Counter-Offer Accepted',
          message: `${user.fullName} accepted your counter-offer terms.`,
        });
      } else {
        doc.counterOffer.status = 'REJECTED';
        doc.status = 'REJECTED';
        doc.offerHistory.push({
          actorId: userId,
          action: 'COUNTER_REJECTED',
          offeredQuantity: doc.counterOffer.offeredQuantity,
          requestedQuantity: doc.counterOffer.requestedQuantity,
          cashAdjustment: doc.counterOffer.cashAdjustment,
          message: String(body.note || 'Counter-offer declined.').trim(),
        });
        await doc.save();

        await notificationService.recordBarterEvent({
          recipientId: recId,
          barterRequestId: doc._id || doc.id,
          type: 'BARTER_COUNTER_REJECTED',
          title: 'Counter-Offer Rejected',
          message: `${user.fullName} declined your counter-offer.`,
        });
      }

      return formatBarterRequestResponse(doc);
    },

    async updateDeliveryCoordination(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

      if (userId !== reqId && userId !== recId) {
        throw new AppError('Forbidden: Not a participant of this exchange.', 403);
      }
      if (doc.status !== 'ACCEPTED') {
        throw new AppError('Delivery coordination is only available for ACCEPTED exchanges.', 409);
      }

      const method = String(body.method || doc.deliveryCoordination?.method || 'UNDECIDED').toUpperCase();
      if (!COORDINATION_METHODS.includes(method)) {
        throw new AppError('Invalid coordination method.', 400);
      }

      doc.deliveryCoordination = {
        method,
        pickupLocation: String(body.pickupLocation || '').trim().slice(0, 240),
        notes: String(body.notes || '').trim().slice(0, 400),
        updatedBy: userId,
        updatedAt: new Date(),
      };
      await doc.save();

      return formatBarterRequestResponse(doc);
    },

    async confirmCompletion(requestId, user) {
      return runAtomicWork(async (session) => {
        const doc = await findPopulatedRequest(requestId);
        const userId = String(user._id || user.id);
        const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
        const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

        if (userId !== reqId && userId !== recId) {
          throw new AppError('Forbidden: Only exchange participants can confirm receipt.', 403);
        }
        if (doc.status === 'COMPLETED') {
          throw new AppError('This barter exchange has already been completed.', 409);
        }
        if (doc.status !== 'ACCEPTED') {
          throw new AppError('Only ACCEPTED exchanges can be confirmed for completion.', 409);
        }

        if (userId === reqId) {
          if (doc.requesterConfirmedCompletion) {
            throw new AppError('You have already confirmed receipt for this exchange.', 409);
          }
          doc.requesterConfirmedCompletion = true;
        } else {
          if (doc.receiverConfirmedCompletion) {
            throw new AppError('You have already confirmed receipt for this exchange.', 409);
          }
          doc.receiverConfirmedCompletion = true;
        }

        if (doc.requesterConfirmedCompletion && doc.receiverConfirmedCompletion) {
          const reqProdId = String(doc.requestedProductId?._id || doc.requestedProductId);
          const offProdId = String(doc.offeredProductId?._id || doc.offeredProductId);
          const sessionOpts = session ? { new: true, session } : { new: true };

          const updatedRequested = await productModel.findOneAndUpdate(
            {
              _id: reqProdId,
              listingStatus: 'PUBLISHED',
              quantity: { $gte: doc.requestedQuantity },
            },
            { $inc: { quantity: -doc.requestedQuantity } },
            sessionOpts
          );
          if (!updatedRequested) {
            throw new AppError(
              'Requested product no longer has enough stock to complete exchange.',
              409
            );
          }

          const updatedOffered = await productModel.findOneAndUpdate(
            {
              _id: offProdId,
              listingStatus: 'PUBLISHED',
              quantity: { $gte: doc.offeredQuantity },
            },
            { $inc: { quantity: -doc.offeredQuantity } },
            sessionOpts
          );
          if (!updatedOffered) {
            if (!session) {
              await productModel
                .findOneAndUpdate(
                  { _id: reqProdId },
                  { $inc: { quantity: doc.requestedQuantity } },
                  { new: true }
                )
                .catch(() => {});
            }
            throw new AppError(
              'Offered product no longer has enough stock to complete exchange.',
              409
            );
          }

          doc.status = 'COMPLETED';
          doc.completedAt = new Date();
          doc.offerHistory.push({
            actorId: userId,
            action: 'COMPLETED',
            offeredQuantity: doc.offeredQuantity,
            requestedQuantity: doc.requestedQuantity,
            cashAdjustment: doc.cashAdjustment,
            message: 'Both parties confirmed receipt; inventory updated safely.',
          });
          await doc.save(session ? { session } : undefined);

          await Promise.all([
            notificationService.recordBarterEvent(
              {
                recipientId: reqId,
                barterRequestId: doc._id || doc.id,
                type: 'BARTER_COMPLETED',
                title: 'Barter Exchange Completed',
                message: 'Both parties confirmed receipt. Your barter exchange is now completed.',
              },
              session
            ),
            notificationService.recordBarterEvent(
              {
                recipientId: recId,
                barterRequestId: doc._id || doc.id,
                type: 'BARTER_COMPLETED',
                title: 'Barter Exchange Completed',
                message: 'Both parties confirmed receipt. Your barter exchange is now completed.',
              },
              session
            ),
          ]);
        } else {
          doc.offerHistory.push({
            actorId: userId,
            action: 'COMPLETION_CONFIRMED_BY_PARTY',
            offeredQuantity: doc.offeredQuantity,
            requestedQuantity: doc.requestedQuantity,
            cashAdjustment: doc.cashAdjustment,
            message: `${user.fullName} confirmed receipt. Waiting for the other party.`,
          });
          await doc.save(session ? { session } : undefined);
        }

        return formatBarterRequestResponse(doc);
      });
    },

    async flagForReview(requestId, user, body = {}) {
      const doc = await findPopulatedRequest(requestId);
      const userId = String(user._id || user.id);
      const reqId = String(doc.requesterId?._id || doc.requesterId?.id || doc.requesterId);
      const recId = String(doc.receiverId?._id || doc.receiverId?.id || doc.receiverId);

      if (userId !== reqId && userId !== recId) {
        throw new AppError('Forbidden: Only exchange participants can report an issue.', 403);
      }
      const reason = String(body.reason || '').trim();
      if (reason.length < 5) {
        throw new AppError('Please provide a brief reason (at least 5 characters) for review.', 400);
      }

      doc.flaggedForReview = true;
      doc.flagReason = reason.slice(0, 500);
      doc.flaggedBy = userId;
      doc.disputeStatus = 'UNDER_REVIEW';
      doc.offerHistory.push({
        actorId: userId,
        action: 'FLAGGED_FOR_REVIEW',
        offeredQuantity: doc.offeredQuantity,
        requestedQuantity: doc.requestedQuantity,
        cashAdjustment: doc.cashAdjustment,
        message: `Flagged for admin review: ${doc.flagReason}`,
      });
      await doc.save();

      if (riskDetectionService && typeof riskDetectionService.createFlag === 'function') {
        await riskDetectionService
          .createFlag({
            type: 'BARTER_DISPUTE',
            score: 65,
            userId,
            productId: doc.requestedProductId?._id || doc.requestedProductId,
            barterRequestId: doc._id || doc.id,
            reason: `Barter exchange flagged by ${user.fullName}: ${doc.flagReason}`,
          })
          .catch(() => {});
      }

      if (typeof notificationService.notifyAdmins === 'function') {
        await notificationService
          .notifyAdmins({
            type: 'ADMIN_BARTER_DISPUTE',
            title: 'Barter Exchange Flagged',
            message: `${user.fullName} flagged a barter exchange for admin review: ${doc.flagReason}`,
            barterRequestId: doc._id || doc.id,
            targetUserId: userId,
          })
          .catch(() => {});
      }

      const otherPartyId = userId === reqId ? recId : reqId;
      await notificationService.recordBarterEvent({
        recipientId: otherPartyId,
        barterRequestId: doc._id || doc.id,
        type: 'BARTER_FLAGGED',
        title: 'Exchange Flagged for Review',
        message: `${user.fullName} reported an issue on a barter exchange: ${doc.flagReason}`,
      });

      return formatBarterRequestResponse(doc);
    },
  };
}

module.exports = {
  createBarterService,
  formatBarterRequestResponse,
  parseCashAdjustment,
};
