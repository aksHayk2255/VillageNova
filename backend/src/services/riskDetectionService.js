const { ActivityEvent } = require('../models/ActivityEvent');
const { ListingReport } = require('../models/ListingReport');
const { RiskFlag } = require('../models/RiskFlag');
const { Product } = require('../models/Product');
const { Order } = require('../models/Order');
const { BarterRequest } = require('../models/BarterRequest');
const AppError = require('../utils/AppError');
const { isValidObjectId, maybeLean, maybeSelect, toPlainDoc } = require('../utils/validators');

function classifyRisk(score) {
  if (score >= 75) return 'HIGH';
  if (score >= 40) return 'MEDIUM';
  return 'LOW';
}

function createRiskDetectionService({
  activityModel = ActivityEvent,
  reportModel = ListingReport,
  riskFlagModel = RiskFlag,
  productModel = Product,
  orderModel = Order,
  barterModel = BarterRequest,
  notificationService = null,
  auditLogModel = null,
} = {}) {
  async function createFlag({ type, score, reason, userId, productId, orderId, barterRequestId }) {
    const safeScore = Math.max(0, Math.min(100, Math.round(score)));
    const flag = await riskFlagModel.create({
      type,
      score: safeScore,
      risk: classifyRisk(safeScore),
      reason: String(reason).slice(0, 1000),
      userId: userId || null,
      productId: productId || null,
      orderId: orderId || null,
      barterRequestId: barterRequestId || null,
      status: 'OPEN',
      auditTrail: [{
        actorId: userId,
        action: 'CREATED',
        note: 'Automated rule-based risk indicator; not a fraud determination.',
      }],
    });
    if (notificationService && typeof notificationService.notifyAdmins === 'function') {
      await notificationService
        .notifyAdmins({
          type: 'ADMIN_RISK_FLAG',
          title: `Risk Indicator: ${type.replace(/_/g, ' ')}`,
          message: String(reason).slice(0, 220),
          productId: productId || null,
          targetUserId: userId || null,
          orderId: orderId || null,
          barterRequestId: barterRequestId || null,
          riskFlagId: flag._id || flag.id || null,
        })
        .catch(() => {});
    }
    return flag;
  }

  async function countMatching(model, filter, fallbackLimit = 20) {
    if (typeof model.countDocuments === 'function') {
      return model.countDocuments(filter);
    }
    const rows = await maybeLean(maybeSelect(model.find(filter), '_id').limit(fallbackLimit));
    return rows.length;
  }

  async function recordActivity(event) {
    const { action, userId, product, order, barterRequest, details = {} } = event;
    await activityModel.create({
      action,
      userId,
      productId: product?._id || product?.id || event.productId || null,
      orderId: order?._id || order?.id || event.orderId || null,
      barterRequestId: barterRequest?._id || barterRequest?.id || event.barterRequestId || null,
      details,
    });

    if (action === 'PRODUCT_CREATED' && product) {
      const sellerProducts = await maybeLean(
        maybeSelect(productModel.find({ sellerId: userId }), '_id name category price').limit(200)
      );
      const normalizedName = String(product.name || '').toLowerCase().replace(/[^a-z0-9]/g, '');
      const duplicate = sellerProducts.find((candidate) =>
        String(candidate._id || candidate.id) !== String(product._id || product.id) &&
        String(candidate.name || '').toLowerCase().replace(/[^a-z0-9]/g, '') === normalizedName
      );
      if (duplicate) {
        await createFlag({
          type: 'DUPLICATE_LISTING',
          score: 55,
          userId,
          productId: product._id || product.id,
          reason: `This listing closely duplicates seller listing "${duplicate.name}". This may be intentional; review both listings.`,
        });
      }

      const sameCategory = sellerProducts.filter((candidate) =>
        candidate.category === product.category && Number(candidate.price) > 0
      );
      if (sameCategory.length >= 5) {
        const prices = sameCategory.map((candidate) => Number(candidate.price)).sort((a, b) => a - b);
        const median = prices[Math.floor(prices.length / 2)];
        if (median > 0 && (Number(product.price) > median * 4 || Number(product.price) < median / 4)) {
          await createFlag({
            type: 'UNUSUAL_PRICE',
            score: 48,
            userId,
            productId: product._id || product.id,
            reason: `Listing price is unusually far from this seller's ${product.category} listings (category median ₹${median}). Please verify the price.`,
          });
        }
      }
    }

    if (action === 'PRODUCT_UPDATED') {
      const since = new Date(Date.now() - 24 * 60 * 60 * 1000);
      const editCount = await countMatching(activityModel, {
        action,
        userId,
        productId: product?._id || product?.id || event.productId,
        createdAt: { $gte: since },
      }, 20);
      if (editCount >= 5) {
        await createFlag({
          type: 'REPEATED_LISTING_MODIFICATIONS',
          score: 43,
          userId,
          productId: product?._id || product?.id || event.productId,
          reason: 'Five or more listing modifications were recorded for this product within 24 hours.',
        });
      }
    }

    if (action === 'ORDER_CANCELLED') {
      const since = new Date(Date.now() - 7 * 24 * 60 * 60 * 1000);
      const cancellationCount = await countMatching(orderModel, {
        customerId: userId,
        orderStatus: 'CANCELLED',
        updatedAt: { $gte: since },
      }, 50);
      if (cancellationCount >= 4) {
        await createFlag({
          type: 'REPEATED_ORDER_CANCELLATIONS',
          score: 60,
          userId,
          orderId: order?._id || order?.id || event.orderId,
          reason: 'Four or more orders were cancelled by this customer within seven days.',
        });
      }
    }

    if (action === 'BARTER_REQUEST_CREATED' && barterRequest) {
      const since = new Date(Date.now() - 24 * 60 * 60 * 1000);
      const requestCount = await countMatching(barterModel, {
        requesterId: userId,
        receiverId: barterRequest.receiverId,
        createdAt: { $gte: since },
      }, 30);
      if (requestCount >= 5) {
        await createFlag({
          type: 'REPEATED_BARTER_REQUESTS',
          score: 52,
          userId,
          productId: barterRequest.requestedProductId,
          barterRequestId: barterRequest._id || barterRequest.id,
          reason: 'Five or more barter requests from this requester to the same seller were made within 24 hours.',
        });
      }
    }
  }

  async function reportListing(user, productId, reason) {
    if (!isValidObjectId(productId)) throw new AppError('Invalid product ID.', 400);
    const cleanReason = String(reason || '').trim();
    if (cleanReason.length < 5 || cleanReason.length > 500) {
      throw new AppError('Report reason must contain 5 to 500 characters.', 400);
    }
    const product = await productModel.findById(productId);
    if (!product || product.listingStatus !== 'PUBLISHED') throw new AppError('Product not found.', 404);
    const reporterId = String(user._id || user.id);
    const existing = await maybeSelect(reportModel.findOne({ productId, reporterId }), '_id');
    if (existing) throw new AppError('You have already reported this listing.', 409);
    await reportModel.create({ productId, reporterId, reason: cleanReason });
    if (notificationService && typeof notificationService.notifyAdmins === 'function') {
      await notificationService
        .notifyAdmins({
          type: 'ADMIN_PRODUCT_REPORTED',
          title: 'Product Listing Reported',
          message: `"${product.name}" was reported by a community member: ${cleanReason.slice(0, 160)}`,
          productId,
          targetUserId: product.sellerId,
        })
        .catch(() => {});
    }
    const reportCount = await countMatching(reportModel, { productId }, 100);
    if (reportCount >= 3) {
      await createFlag({
        type: 'MULTIPLE_LISTING_REPORTS',
        score: 72,
        userId: product.sellerId,
        productId,
        reason: `${reportCount} community reports have been filed for this listing. Reports are unverified and require review.`,
      });
    }
    return { productId, message: 'Report submitted for review.' };
  }

  async function listFlags({ risk, status, limit = 100 } = {}) {
    const filter = {};
    if (risk) {
      const normalized = String(risk).toUpperCase();
      if (!['LOW', 'MEDIUM', 'HIGH'].includes(normalized)) {
        throw new AppError('Risk filter must be LOW, MEDIUM, or HIGH.', 400);
      }
      filter.risk = normalized;
    }
    if (status) {
      const normalized = String(status).toUpperCase();
      if (!['OPEN', 'REVIEWED', 'DISMISSED', 'ESCALATED'].includes(normalized)) {
        throw new AppError('Review status must be OPEN, REVIEWED, DISMISSED, or ESCALATED.', 400);
      }
      filter.status = normalized;
    }
    const safeLimit = Math.min(200, Math.max(1, Number(limit) || 100));
    const items = await maybeLean(
      riskFlagModel.find(filter)
        .populate('userId', 'fullName role')
        .populate('productId', 'name category price')
        .populate('orderId', 'orderNumber orderStatus')
        .sort({ createdAt: -1 })
        .limit(safeLimit)
    );
    return { flags: items.map(toPlainDoc) };
  }

  async function updateFlag(id, admin, action, note = '') {
    if (!isValidObjectId(id)) throw new AppError('Invalid risk flag ID.', 400);
    const cleanNote = String(note || '').trim();
    if (cleanNote.length > 1000) throw new AppError('Internal note cannot exceed 1000 characters.', 400);
    const flag = await riskFlagModel.findById(id);
    if (!flag) throw new AppError('Risk flag not found.', 404);
    const actorId = admin._id || admin.id;
    if (action === 'REVIEWED') {
      flag.status = 'REVIEWED';
      flag.reviewedBy = actorId;
      flag.reviewedAt = new Date();
    } else if (action === 'DISMISSED') {
      flag.status = 'DISMISSED';
      flag.reviewedBy = actorId;
      flag.reviewedAt = new Date();
    } else if (action === 'ESCALATED') {
      flag.status = 'ESCALATED';
      flag.reviewedBy = actorId;
      flag.reviewedAt = new Date();
    } else {
      throw new AppError('Unsupported review action.', 400);
    }
    flag.auditTrail.push({
      actorId,
      action,
      note: cleanNote,
      timestamp: new Date(),
    });
    await flag.save();
    if (auditLogModel && typeof auditLogModel.create === 'function') {
      await auditLogModel
        .create({
          adminId: actorId,
          adminName: admin.fullName || 'Administrator',
          action: `RISK_FLAG_${action}`,
          targetType: 'RISK_FLAG',
          targetId: id,
          reason: cleanNote,
          details: { riskType: flag.type, riskLevel: flag.risk },
        })
        .catch(() => {});
    }
    return flag;
  }

  return { recordActivity, reportListing, listFlags, updateFlag, createFlag };
}

module.exports = { createRiskDetectionService, classifyRisk };
