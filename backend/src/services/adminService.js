const { User, USER_ROLES } = require('../models/User');
const { Product, PRODUCT_CATEGORIES, MODERATION_STATUSES } = require('../models/Product');
const { Order, ORDER_STATUSES, PAYMENT_STATUSES } = require('../models/Order');
const { PaymentTransaction } = require('../models/PaymentTransaction');
const { BarterRequest, BARTER_STATUSES } = require('../models/BarterRequest');
const { ListingReport } = require('../models/ListingReport');
const { RiskFlag } = require('../models/RiskFlag');
const { AdminAuditLog } = require('../models/AdminAuditLog');
const AppError = require('../utils/AppError');
const { isValidObjectId, maybeLean, maybeSelect } = require('../utils/validators');

const RANGE_DAYS = {
  '7d': 7,
  '30d': 30,
  '90d': 90,
  all: null,
};

function idOf(doc) {
  if (!doc) return '';
  if (typeof doc === 'object') return String(doc._id || doc.id || '');
  return String(doc);
}

function parseDateRange(range = '30d', from, to) {
  const now = new Date();
  const normalized = String(range || '30d').trim().toLowerCase();
  if (!(normalized in RANGE_DAYS) && normalized !== 'custom') {
    throw new AppError('Range must be 7d, 30d, 90d, or all.', 400);
  }
  if (from || to) {
    const startDate = from ? new Date(from) : null;
    const endDate = to ? new Date(to) : null;
    if (startDate && Number.isNaN(startDate.getTime())) {
      throw new AppError('Invalid start date.', 400);
    }
    if (endDate && Number.isNaN(endDate.getTime())) {
      throw new AppError('Invalid end date.', 400);
    }
    if (endDate) endDate.setHours(23, 59, 59, 999);
    return { range: 'custom', startDate, endDate };
  }

  const days = RANGE_DAYS[normalized] ?? null;
  const startDate = days ? new Date(now.getTime() - days * 24 * 60 * 60 * 1000) : null;
  return { range: normalized in RANGE_DAYS ? normalized : '30d', startDate, endDate: now };
}

function inDateRange(value, startDate, endDate) {
  if (!startDate && !endDate) return true;
  if (!value) return false;
  const ts = new Date(value).getTime();
  if (Number.isNaN(ts)) return false;
  if (startDate && ts < startDate.getTime()) return false;
  if (endDate && ts > endDate.getTime()) return false;
  return true;
}

function escapeRegex(str) {
  return String(str || '').replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function csvCell(value) {
  const raw = String(value ?? '');
  const sanitized = /^[\s\t\r\n]*[=+\-@]/.test(raw) ? `'${raw}` : raw;
  return `"${sanitized.replace(/"/g, '""')}"`;
}

function buildCsv(headers, rows) {
  const lines = [headers.map(csvCell).join(',')];
  for (const row of rows) {
    lines.push(row.map(csvCell).join(','));
  }
  return lines.join('\n');
}

function toSafeAdminUser(userDoc) {
  if (!userDoc) return null;
  const obj = typeof userDoc.toJSON === 'function' ? userDoc.toJSON() : { ...userDoc };
  delete obj.password;
  return {
    id: String(obj.id || obj._id || ''),
    fullName: obj.fullName || '',
    email: obj.email || '',
    mobileNumber: obj.mobileNumber || '',
    village: obj.village || '',
    district: obj.district || '',
    role: obj.role || 'CUSTOMER',
    isActive: obj.isActive !== false,
    preferredLanguage: obj.preferredLanguage || 'en',
    suspendedAt: obj.suspendedAt || null,
    suspensionReason: obj.suspensionReason || '',
    createdAt: obj.createdAt || null,
    updatedAt: obj.updatedAt || null,
  };
}

function formatDayBucket(dateValue) {
  const d = new Date(dateValue);
  if (Number.isNaN(d.getTime())) return 'Unknown';
  return d.toISOString().slice(0, 10);
}

function formatMonthBucket(dateValue) {
  const d = new Date(dateValue);
  if (Number.isNaN(d.getTime())) return 'Unknown';
  return d.toISOString().slice(0, 7);
}

function createAdminService({
  userModel = User,
  productModel = Product,
  orderModel = Order,
  transactionModel = PaymentTransaction,
  barterModel = BarterRequest,
  reportModel = ListingReport,
  riskFlagModel = RiskFlag,
  auditLogModel = AdminAuditLog,
  notificationService = null,
} = {}) {
  async function recordAudit({ admin, action, targetType, targetId = null, reason = '', details = {} }) {
    if (!auditLogModel || typeof auditLogModel.create !== 'function') return null;
    try {
      return await auditLogModel.create({
        adminId: idOf(admin),
        adminName: admin?.fullName || 'Administrator',
        action,
        targetType,
        targetId,
        reason: String(reason || '').slice(0, 1000),
        details,
      });
    } catch (_err) {
      return null;
    }
  }

  async function fetchAll(model, sortSpec = { createdAt: -1 }, limit = 5000, projection = null, filter = {}) {
    if (!model || typeof model.find !== 'function') return [];
    let query = model.find(filter);
    if (projection) query = maybeSelect(query, projection);
    query = maybeLean(query);
    if (query && typeof query.sort === 'function') {
      query = query.sort(sortSpec);
      if (query && typeof query.limit === 'function') {
        query = query.limit(limit);
      }
    }
    return query;
  }

  async function getDashboardOverview({ range = '30d', from, to } = {}) {
    const { range: resolvedRange, startDate, endDate } = parseDateRange(range, from, to);

    const [users, products, orders, transactions, barters, reports, riskFlags] = await Promise.all([
      fetchAll(userModel, { createdAt: -1 }, 5000, 'role isActive createdAt'),
      fetchAll(productModel, { createdAt: -1 }, 5000, 'category listingStatus moderationStatus quantity createdAt'),
      fetchAll(orderModel, { createdAt: -1 }, 5000, 'orderStatus totalAmount paymentMethod paymentStatus createdAt'),
      fetchAll(transactionModel, { createdAt: -1 }, 5000, 'paymentMethod status createdAt'),
      fetchAll(barterModel, { createdAt: -1 }, 5000, 'status flaggedForReview disputeStatus createdAt'),
      fetchAll(reportModel, { createdAt: -1 }, 5000, 'productId'),
      fetchAll(riskFlagModel, { createdAt: -1 }, 5000, 'status risk'),
    ]);

    const recentThreshold = startDate || new Date(Date.now() - 7 * 24 * 60 * 60 * 1000);
    const filteredUsers = users.filter((u) => inDateRange(u.createdAt, startDate, endDate));
    const filteredOrders = orders.filter((o) => inDateRange(o.createdAt, startDate, endDate));
    const filteredBarters = barters.filter((b) => inDateRange(b.createdAt, startDate, endDate));
    const filteredTransactions = transactions.filter((t) => inDateRange(t.createdAt, startDate, endDate));
    const filteredProducts = products.filter((p) => inDateRange(p.createdAt, startDate, endDate));

    const reportedProductIds = new Set(reports.map((r) => idOf(r.productId)).filter(Boolean));

    const userStats = {
      totalUsers: users.length,
      totalCustomers: users.filter((u) => u.role === 'CUSTOMER').length,
      totalSellers: users.filter((u) => u.role === 'SELLER').length,
      totalAdmins: users.filter((u) => u.role === 'ADMIN').length,
      activeUsers: users.filter((u) => u.isActive !== false).length,
      suspendedUsers: users.filter((u) => u.isActive === false).length,
      recentlyRegisteredUsers: users.filter((u) => inDateRange(u.createdAt, recentThreshold, endDate)).length,
    };

    const productStats = {
      totalProducts: products.length,
      activeProducts: products.filter(
        (p) => p.listingStatus === 'PUBLISHED' && (p.moderationStatus || 'APPROVED') === 'APPROVED'
      ).length,
      pendingProducts: products.filter((p) => p.moderationStatus === 'PENDING').length,
      rejectedProducts: products.filter((p) =>
        ['REJECTED', 'REMOVED'].includes(p.moderationStatus)
      ).length,
      outOfStockProducts: products.filter((p) => Number(p.quantity) <= 0).length,
      reportedProducts: reportedProductIds.size,
    };

    const orderStats = {
      totalOrders: filteredOrders.length,
      pendingOrders: filteredOrders.filter((o) => o.orderStatus === 'PENDING').length,
      processingOrders: filteredOrders.filter((o) =>
        ['CONFIRMED', 'PROCESSING'].includes(o.orderStatus)
      ).length,
      shippedOrders: filteredOrders.filter((o) => o.orderStatus === 'SHIPPED').length,
      deliveredOrders: filteredOrders.filter((o) => o.orderStatus === 'DELIVERED').length,
      cancelledOrders: filteredOrders.filter((o) =>
        ['CANCELLED', 'REJECTED'].includes(o.orderStatus)
      ).length,
      totalOrderValue: Number(
        filteredOrders
          .filter((o) => !['CANCELLED', 'REJECTED'].includes(o.orderStatus))
          .reduce((sum, o) => sum + (Number(o.totalAmount) || 0), 0)
          .toFixed(2)
      ),
    };

    const barterStats = {
      totalRequests: filteredBarters.length,
      pendingRequests: filteredBarters.filter((b) =>
        ['PENDING', 'COUNTER_OFFERED'].includes(b.status)
      ).length,
      acceptedRequests: filteredBarters.filter((b) => b.status === 'ACCEPTED').length,
      completedExchanges: filteredBarters.filter((b) => b.status === 'COMPLETED').length,
      rejectedRequests: filteredBarters.filter((b) =>
        ['REJECTED', 'CANCELLED'].includes(b.status)
      ).length,
      disputedExchanges: filteredBarters.filter(
        (b) => b.flaggedForReview === true && b.disputeStatus !== 'RESOLVED'
      ).length,
    };

    const onlineDemoTx = filteredTransactions.filter((t) => t.paymentMethod === 'ONLINE');
    const codOrders = filteredOrders.filter((o) => o.paymentMethod === 'COD');
    const paymentStats = {
      demoLabel: 'DEMO/SIMULATED PAYMENTS — No real money is transferred',
      totalSimulatedTransactions: onlineDemoTx.length,
      successfulDemoPayments: onlineDemoTx.filter((t) => t.status === 'SUCCESS').length,
      failedDemoPayments: onlineDemoTx.filter((t) => t.status === 'FAILED').length,
      pendingDemoPayments: onlineDemoTx.filter((t) => t.status === 'PENDING').length,
      codOrders: codOrders.length,
      pendingCodPayments: codOrders.filter((o) => o.paymentStatus === 'COD_PENDING').length,
      collectedCodPayments: codOrders.filter((o) => o.paymentStatus === 'SUCCESS').length,
    };

    const riskStats = {
      openFlags: riskFlags.filter((f) => f.status === 'OPEN').length,
      escalatedFlags: riskFlags.filter((f) => f.status === 'ESCALATED').length,
      highRiskFlags: riskFlags.filter((f) => f.risk === 'HIGH' && f.status === 'OPEN').length,
    };

    // Charts
    const regBuckets = new Map();
    for (const u of filteredUsers) {
      const key = formatDayBucket(u.createdAt);
      regBuckets.set(key, (regBuckets.get(key) || 0) + 1);
    }

    const orderBuckets = new Map();
    for (const o of filteredOrders) {
      const key = formatDayBucket(o.createdAt);
      orderBuckets.set(key, (orderBuckets.get(key) || 0) + 1);
    }

    const categoryMap = new Map();
    for (const p of products) {
      const cat = p.category || 'Other';
      categoryMap.set(cat, (categoryMap.get(cat) || 0) + 1);
    }

    const monthlyMap = new Map();
    const bumpMonth = (dateVal, field) => {
      const m = formatMonthBucket(dateVal);
      if (m === 'Unknown') return;
      const cur = monthlyMap.get(m) || { month: m, users: 0, orders: 0, barters: 0, products: 0 };
      cur[field] += 1;
      monthlyMap.set(m, cur);
    };
    filteredUsers.forEach((u) => bumpMonth(u.createdAt, 'users'));
    filteredOrders.forEach((o) => bumpMonth(o.createdAt, 'orders'));
    filteredBarters.forEach((b) => bumpMonth(b.createdAt, 'barters'));
    filteredProducts.forEach((p) => bumpMonth(p.createdAt, 'products'));

    const barterOverview = [
      { label: 'Pending', count: barterStats.pendingRequests },
      { label: 'Accepted', count: barterStats.acceptedRequests },
      { label: 'Completed', count: barterStats.completedExchanges },
      { label: 'Rejected/Cancelled', count: barterStats.rejectedRequests },
      { label: 'Disputed', count: barterStats.disputedExchanges },
    ];

    return {
      range: resolvedRange,
      generatedAt: new Date().toISOString(),
      users: userStats,
      products: productStats,
      orders: orderStats,
      barter: barterStats,
      payments: paymentStats,
      risks: riskStats,
      charts: {
        userRegistrations: [...regBuckets.entries()]
          .sort((a, b) => a[0].localeCompare(b[0]))
          .slice(-14)
          .map(([label, count]) => ({ label, count })),
        orderActivity: [...orderBuckets.entries()]
          .sort((a, b) => a[0].localeCompare(b[0]))
          .slice(-14)
          .map(([label, count]) => ({ label, count })),
        productCategoryDistribution: [...categoryMap.entries()]
          .sort((a, b) => b[1] - a[1])
          .map(([label, count]) => ({ label, count })),
        monthlyMarketplaceActivity: [...monthlyMap.values()]
          .sort((a, b) => a.month.localeCompare(b.month))
          .slice(-12),
        barterActivityOverview: barterOverview,
      },
    };
  }

  async function listUsers({ search = '', role = '', district = '', status = '', page = 1, limit = 20 } = {}) {
    const pageNum = Math.max(1, Number(page) || 1);
    const limitNum = Math.min(100, Math.max(1, Number(limit) || 20));
    const allUsers = await fetchAll(
      userModel,
      { createdAt: -1 },
      5000,
      'fullName email mobileNumber village district role isActive suspendedAt suspensionReason createdAt updatedAt'
    );
    const flags = await fetchAll(riskFlagModel, { createdAt: -1 }, 5000, 'userId status');

    const openFlagsByUser = new Map();
    for (const flag of flags) {
      const uid = idOf(flag.userId);
      if (uid && ['OPEN', 'ESCALATED'].includes(flag.status)) {
        openFlagsByUser.set(uid, (openFlagsByUser.get(uid) || 0) + 1);
      }
    }

    const q = String(search || '').trim().toLowerCase();
    const roleFilter = String(role || '').trim().toUpperCase();
    const districtFilter = String(district || '').trim().toLowerCase();
    const statusFilter = String(status || '').trim().toUpperCase();

    const filtered = allUsers.filter((u) => {
      if (roleFilter && USER_ROLES.includes(roleFilter) && u.role !== roleFilter) return false;
      if (districtFilter && !String(u.district || '').toLowerCase().includes(districtFilter)) return false;
      if (statusFilter === 'ACTIVE' && u.isActive === false) return false;
      if (statusFilter === 'SUSPENDED' && u.isActive !== false) return false;
      if (statusFilter === 'REPORTED' && !openFlagsByUser.has(idOf(u))) return false;
      if (q) {
        const hay = `${u.fullName || ''} ${u.email || ''} ${u.mobileNumber || ''} ${u.village || ''} ${u.district || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const total = filtered.length;
    const paged = filtered.slice((pageNum - 1) * limitNum, pageNum * limitNum).map((u) => {
      const safe = toSafeAdminUser(u);
      return {
        ...safe,
        openRiskFlagsCount: openFlagsByUser.get(safe.id) || 0,
      };
    });

    const districts = [...new Set(allUsers.map((u) => String(u.district || '').trim()).filter(Boolean))].sort();

    return {
      users: paged,
      districts,
      pagination: {
        page: pageNum,
        limit: limitNum,
        total,
        totalPages: Math.max(1, Math.ceil(total / limitNum)),
      },
    };
  }

  async function getUserDetails(userId) {
    if (!isValidObjectId(userId)) throw new AppError('Invalid user ID.', 400);
    const user = await userModel.findById(userId);
    if (!user) throw new AppError('User not found.', 404);

    const uid = idOf(user);
    const [rawListings, rawCustOrders, rawSellerOrders, rawFlags] = await Promise.all([
      fetchAll(productModel, { updatedAt: -1 }, 50, null, { sellerId: uid }),
      fetchAll(orderModel, { createdAt: -1 }, 50, null, { customerId: uid }),
      fetchAll(orderModel, { createdAt: -1 }, 50, null, { sellerId: uid }),
      fetchAll(riskFlagModel, { createdAt: -1 }, 30, null, { userId: uid }),
    ]);

    const formatDoc = (d) => (typeof d.toJSON === 'function' ? d.toJSON() : d);

    return {
      user: toSafeAdminUser(user),
      sellerListings: rawListings.slice(0, 50).map(formatDoc),
      customerOrders: rawCustOrders.slice(0, 50).map(formatDoc),
      sellerOrders: rawSellerOrders.slice(0, 50).map(formatDoc),
      riskFlags: rawFlags.slice(0, 30).map(formatDoc),
    };
  }

  async function updateUserAccountStatus(targetUserId, adminUser, body = {}) {
    if (!isValidObjectId(targetUserId)) throw new AppError('Invalid user ID.', 400);
    if (String(targetUserId) === idOf(adminUser)) {
      throw new AppError('Administrators cannot suspend or deactivate their own account.', 400);
    }

    const user = await userModel.findById(targetUserId);
    if (!user) throw new AppError('User not found.', 404);

    if (typeof body.isActive !== 'boolean') {
      throw new AppError('isActive boolean value is required.', 400);
    }

    const reason = String(body.reason || '').trim();
    if (!body.isActive && reason.length < 3) {
      throw new AppError('Please provide a brief reason (at least 3 characters) to suspend an account.', 400);
    }

    user.isActive = body.isActive;
    if (!body.isActive) {
      user.suspendedAt = new Date();
      user.suspendedBy = idOf(adminUser);
      user.suspensionReason = reason.slice(0, 500);
    } else {
      user.suspendedAt = null;
      user.suspendedBy = null;
      user.suspensionReason = '';
    }
    await user.save();

    await recordAudit({
      admin: adminUser,
      action: body.isActive ? 'USER_ACTIVATED' : 'USER_SUSPENDED',
      targetType: 'USER',
      targetId: targetUserId,
      reason,
      details: { targetRole: user.role, targetEmail: user.email || user.mobileNumber || '' },
    });

    return { user: toSafeAdminUser(user) };
  }

  async function listProductsForModeration({
    search = '',
    category = '',
    district = '',
    sellerId = '',
    moderationStatus = '',
    reportedOnly = false,
    page = 1,
    limit = 20,
  } = {}) {
    const pageNum = Math.max(1, Number(page) || 1);
    const limitNum = Math.min(100, Math.max(1, Number(limit) || 20));
    if (sellerId && !isValidObjectId(String(sellerId))) {
      throw new AppError('Invalid seller ID filter.', 400);
    }

    const [products, users, reports] = await Promise.all([
      fetchAll(productModel, { createdAt: -1 }),
      fetchAll(userModel, { createdAt: -1 }, 5000, 'fullName district village'),
      fetchAll(reportModel, { createdAt: -1 }, 5000, 'productId reporterId reason createdAt'),
    ]);

    const userMap = new Map(users.map((u) => [idOf(u), u]));
    const reportMap = new Map();
    for (const r of reports) {
      const pid = idOf(r.productId);
      if (!pid) continue;
      if (!reportMap.has(pid)) reportMap.set(pid, []);
      const reporter = userMap.get(idOf(r.reporterId));
      reportMap.get(pid).push({
        id: idOf(r),
        reason: r.reason,
        reporterName: reporter?.fullName || 'Community Member',
        createdAt: r.createdAt || null,
      });
    }

    const q = String(search || '').trim().toLowerCase();
    const modFilter = String(moderationStatus || '').trim().toUpperCase();
    const districtFilter = String(district || '').trim().toLowerCase();
    const onlyReported = reportedOnly === true || String(reportedOnly).toLowerCase() === 'true';

    const enriched = products.map((p) => {
      const obj = typeof p.toJSON === 'function' ? p.toJSON() : { ...p };
      const sid = idOf(obj.sellerId);
      const seller = userMap.get(sid);
      const pid = String(obj.id || obj._id || '');
      const prodReports = reportMap.get(pid) || [];
      return {
        ...obj,
        id: pid,
        sellerId: sid,
        sellerName: seller?.fullName || obj.sellerName || 'Village Producer',
        sellerDistrict: seller?.district || obj.location || '',
        sellerVillage: seller?.village || obj.location || '',
        moderationStatus: obj.moderationStatus || 'APPROVED',
        moderationReason: obj.moderationReason || '',
        moderationHistory: Array.isArray(obj.moderationHistory) ? obj.moderationHistory : [],
        reportCount: prodReports.length,
        reports: prodReports,
      };
    });

    const filtered = enriched.filter((p) => {
      if (category && p.category !== category) return false;
      if (sellerId && p.sellerId !== String(sellerId)) return false;
      if (modFilter && MODERATION_STATUSES.includes(modFilter) && p.moderationStatus !== modFilter) {
        return false;
      }
      if (districtFilter && !String(p.sellerDistrict || p.location || '').toLowerCase().includes(districtFilter)) {
        return false;
      }
      if (onlyReported && p.reportCount === 0) return false;
      if (q) {
        const hay = `${p.name} ${p.description} ${p.category} ${p.sellerName} ${p.sellerDistrict} ${p.location}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const total = filtered.length;
    const paged = filtered.slice((pageNum - 1) * limitNum, pageNum * limitNum);

    return {
      products: paged,
      categories: PRODUCT_CATEGORIES,
      pagination: {
        page: pageNum,
        limit: limitNum,
        total,
        totalPages: Math.max(1, Math.ceil(total / limitNum)),
      },
    };
  }

  async function moderateProduct(productId, adminUser, targetStatus, body = {}) {
    if (!isValidObjectId(productId)) throw new AppError('Invalid product ID.', 400);
    if (!['APPROVED', 'REJECTED', 'REMOVED'].includes(targetStatus)) {
      throw new AppError('Unsupported moderation status.', 400);
    }

    const product = await productModel.findById(productId);
    if (!product) throw new AppError('Product not found.', 404);

    const reason = String(body.reason || body.note || '').trim();
    if ((targetStatus === 'REJECTED' || targetStatus === 'REMOVED') && reason.length < 5) {
      throw new AppError('Please provide a clear moderation reason (at least 5 characters).', 400);
    }

    product.moderationStatus = targetStatus;
    product.moderationReason = reason.slice(0, 500);
    product.moderatedBy = idOf(adminUser);
    product.moderatedAt = new Date();
    product.moderationHistory = product.moderationHistory || [];
    product.moderationHistory.push({
      actorId: idOf(adminUser),
      actorName: adminUser?.fullName || 'Administrator',
      action: targetStatus,
      reason: reason.slice(0, 500),
      timestamp: new Date(),
    });

    if (targetStatus === 'REJECTED' || targetStatus === 'REMOVED') {
      product.listingStatus = 'UNAVAILABLE';
    } else if (targetStatus === 'APPROVED' && product.listingStatus === 'DRAFT') {
      product.listingStatus = 'PUBLISHED';
    }

    await product.save();

    const auditAction =
      targetStatus === 'APPROVED'
        ? 'PRODUCT_APPROVED'
        : targetStatus === 'REJECTED'
        ? 'PRODUCT_REJECTED'
        : 'PRODUCT_REMOVED';

    await recordAudit({
      admin: adminUser,
      action: auditAction,
      targetType: 'PRODUCT',
      targetId: productId,
      reason,
      details: { productName: product.name, sellerId: idOf(product.sellerId) },
    });

    if (notificationService && typeof notificationService.recordProductModeration === 'function') {
      const notifType =
        targetStatus === 'APPROVED'
          ? 'PRODUCT_APPROVED'
          : targetStatus === 'REJECTED'
          ? 'PRODUCT_REJECTED'
          : 'PRODUCT_REMOVED';
      await notificationService
        .recordProductModeration({
          recipientId: idOf(product.sellerId),
          productId: idOf(product),
          type: notifType,
          title:
            targetStatus === 'APPROVED'
              ? 'Listing Approved'
              : targetStatus === 'REJECTED'
              ? 'Listing Rejected'
              : 'Listing Removed',
          message:
            targetStatus === 'APPROVED'
              ? `Your listing "${product.name}" was approved by an administrator.`
              : `Your listing "${product.name}" was ${targetStatus.toLowerCase()}: ${reason}`,
        })
        .catch(() => {});
    }

    const obj = typeof product.toJSON === 'function' ? product.toJSON() : { ...product };
    return { product: obj };
  }

  async function listOrders({
    search = '',
    orderStatus = '',
    paymentStatus = '',
    paymentMethod = '',
    from = '',
    to = '',
    page = 1,
    limit = 20,
  } = {}) {
    const pageNum = Math.max(1, Number(page) || 1);
    const limitNum = Math.min(100, Math.max(1, Number(limit) || 20));
    const { startDate, endDate } = from || to ? parseDateRange('all', from, to) : { startDate: null, endDate: null };

    const allOrders = await fetchAll(orderModel, { createdAt: -1 });
    const q = String(search || '').trim().toLowerCase();
    const orderFilter = String(orderStatus || '').trim().toUpperCase();
    const payStatusFilter = String(paymentStatus || '').trim().toUpperCase();
    const payMethodFilter = String(paymentMethod || '').trim().toUpperCase();

    const filtered = allOrders.filter((o) => {
      if (orderFilter && ORDER_STATUSES.includes(orderFilter) && o.orderStatus !== orderFilter) return false;
      if (payStatusFilter && PAYMENT_STATUSES.includes(payStatusFilter) && o.paymentStatus !== payStatusFilter) {
        return false;
      }
      if (payMethodFilter && ['COD', 'ONLINE'].includes(payMethodFilter) && o.paymentMethod !== payMethodFilter) {
        return false;
      }
      if (!inDateRange(o.createdAt, startDate, endDate)) return false;
      if (q) {
        const itemsText = (o.items || []).map((i) => i.productName).join(' ');
        const hay = `${o.orderNumber || ''} ${o.customerName || ''} ${o.sellerName || ''} ${itemsText}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const total = filtered.length;
    const paged = filtered.slice((pageNum - 1) * limitNum, pageNum * limitNum).map((o) =>
      typeof o.toJSON === 'function' ? o.toJSON() : o
    );

    return {
      orders: paged,
      pagination: {
        page: pageNum,
        limit: limitNum,
        total,
        totalPages: Math.max(1, Math.ceil(total / limitNum)),
      },
    };
  }

  async function listBarterRequests({
    search = '',
    status = '',
    disputedOnly = false,
    page = 1,
    limit = 20,
  } = {}) {
    const pageNum = Math.max(1, Number(page) || 1);
    const limitNum = Math.min(100, Math.max(1, Number(limit) || 20));

    let docs;
    if (barterModel && typeof barterModel.find === 'function') {
      const q = barterModel.find({});
      if (q && typeof q.populate === 'function') {
        docs = await maybeLean(
          q
            .populate('requesterId', 'fullName village district')
            .populate('receiverId', 'fullName village district')
            .populate('requestedProductId', 'name')
            .populate('offeredProductId', 'name')
            .sort({ createdAt: -1 })
            .limit(2000)
        );
      } else {
        docs = await fetchAll(barterModel, { createdAt: -1 });
      }
    } else {
      docs = [];
    }

    const qStr = String(search || '').trim().toLowerCase();
    const statusFilter = String(status || '').trim().toUpperCase();
    const onlyDisputed = disputedOnly === true || String(disputedOnly).toLowerCase() === 'true';

    const formatted = docs.map((d) => {
      const obj = typeof d.toJSON === 'function' ? d.toJSON() : { ...d };
      const requester = obj.requesterId && typeof obj.requesterId === 'object'
        ? { id: idOf(obj.requesterId), fullName: obj.requesterId.fullName || 'Member', village: obj.requesterId.village || '', district: obj.requesterId.district || '' }
        : { id: idOf(obj.requesterId), fullName: 'Member', village: '', district: '' };
      const receiver = obj.receiverId && typeof obj.receiverId === 'object'
        ? { id: idOf(obj.receiverId), fullName: obj.receiverId.fullName || 'Member', village: obj.receiverId.village || '', district: obj.receiverId.district || '' }
        : { id: idOf(obj.receiverId), fullName: 'Member', village: '', district: '' };
      const requestedProduct = obj.requestedProductId && typeof obj.requestedProductId === 'object'
        ? { id: idOf(obj.requestedProductId), name: obj.requestedProductId.name || '' }
        : { id: idOf(obj.requestedProductId), name: '' };
      const offeredProduct = obj.offeredProductId && typeof obj.offeredProductId === 'object'
        ? { id: idOf(obj.offeredProductId), name: obj.offeredProductId.name || '' }
        : { id: idOf(obj.offeredProductId), name: '' };

      return {
        ...obj,
        id: String(obj.id || obj._id || ''),
        requesterId: requester.id,
        requester,
        receiverId: receiver.id,
        receiver,
        requestedProductId: requestedProduct.id,
        requestedProduct,
        offeredProductId: offeredProduct.id,
        offeredProduct,
        disputeStatus: obj.disputeStatus || (obj.flaggedForReview ? 'UNDER_REVIEW' : 'NONE'),
        disputeResolution: obj.disputeResolution || '',
        adminNotes: Array.isArray(obj.adminNotes) ? obj.adminNotes : [],
      };
    });

    const filtered = formatted.filter((b) => {
      if (statusFilter && BARTER_STATUSES.includes(statusFilter) && b.status !== statusFilter) return false;
      if (onlyDisputed && !b.flaggedForReview && b.disputeStatus !== 'UNDER_REVIEW') return false;
      if (qStr) {
        const hay = `${b.id} ${b.requester.fullName} ${b.receiver.fullName} ${b.requestedProduct.name} ${b.offeredProduct.name} ${b.flagReason || ''}`.toLowerCase();
        if (!hay.includes(qStr)) return false;
      }
      return true;
    });

    const total = filtered.length;
    const paged = filtered.slice((pageNum - 1) * limitNum, pageNum * limitNum);

    return {
      requests: paged,
      pagination: {
        page: pageNum,
        limit: limitNum,
        total,
        totalPages: Math.max(1, Math.ceil(total / limitNum)),
      },
    };
  }

  async function addBarterAdminNote(requestId, adminUser, body = {}) {
    if (!isValidObjectId(requestId)) throw new AppError('Invalid barter request ID.', 400);
    const note = String(body.note || '').trim();
    if (note.length < 3 || note.length > 1000) {
      throw new AppError('Administrative note must be between 3 and 1000 characters.', 400);
    }

    const doc = await barterModel.findById(requestId);
    if (!doc) throw new AppError('Barter request not found.', 404);

    doc.adminNotes = doc.adminNotes || [];
    doc.adminNotes.push({
      adminId: idOf(adminUser),
      adminName: adminUser?.fullName || 'Administrator',
      note,
      timestamp: new Date(),
    });
    if (doc.flaggedForReview && (!doc.disputeStatus || doc.disputeStatus === 'NONE')) {
      doc.disputeStatus = 'UNDER_REVIEW';
    }
    await doc.save();

    await recordAudit({
      admin: adminUser,
      action: 'BARTER_NOTE_ADDED',
      targetType: 'BARTER',
      targetId: requestId,
      reason: note,
    });

    const obj = typeof doc.toJSON === 'function' ? doc.toJSON() : doc;
    return { request: obj };
  }

  async function resolveBarterDispute(requestId, adminUser, body = {}) {
    if (!isValidObjectId(requestId)) throw new AppError('Invalid barter request ID.', 400);
    const resolution = String(body.resolution || body.note || '').trim();
    if (resolution.length < 5 || resolution.length > 1000) {
      throw new AppError('Dispute resolution note must be between 5 and 1000 characters.', 400);
    }

    const doc = await barterModel.findById(requestId);
    if (!doc) throw new AppError('Barter request not found.', 404);

    // IMPORTANT: Never force status='COMPLETED' or mutate product inventory here.
    doc.disputeStatus = 'RESOLVED';
    doc.disputeResolution = resolution;
    doc.resolvedBy = idOf(adminUser);
    doc.resolvedAt = new Date();
    if (body.clearFlag === true) {
      doc.flaggedForReview = false;
    }
    doc.adminNotes = doc.adminNotes || [];
    doc.adminNotes.push({
      adminId: idOf(adminUser),
      adminName: adminUser?.fullName || 'Administrator',
      note: `Dispute resolved: ${resolution}`,
      timestamp: new Date(),
    });
    await doc.save();

    await recordAudit({
      admin: adminUser,
      action: 'BARTER_DISPUTE_RESOLVED',
      targetType: 'BARTER',
      targetId: requestId,
      reason: resolution,
      details: { barterStatus: doc.status },
    });

    const obj = typeof doc.toJSON === 'function' ? doc.toJSON() : doc;
    return { request: obj };
  }

  async function getAnalyticsReports({ range = '30d', from, to } = {}) {
    const { range: resolvedRange, startDate, endDate } = parseDateRange(range, from, to);

    const [users, products, orders, barters] = await Promise.all([
      fetchAll(userModel, { createdAt: 1 }),
      fetchAll(productModel, { createdAt: 1 }),
      fetchAll(orderModel, { createdAt: 1 }),
      fetchAll(barterModel, { createdAt: 1 }),
    ]);

    const filteredUsers = users.filter((u) => inDateRange(u.createdAt, startDate, endDate));
    const filteredOrders = orders.filter((o) => inDateRange(o.createdAt, startDate, endDate));
    const filteredBarters = barters.filter((b) => inDateRange(b.createdAt, startDate, endDate));

    const monthlyRegistrationsMap = new Map();
    const districtUsersMap = new Map();
    const districtSellersMap = new Map();

    for (const u of filteredUsers) {
      const month = formatMonthBucket(u.createdAt);
      const reg = monthlyRegistrationsMap.get(month) || { month, customers: 0, sellers: 0, total: 0 };
      if (u.role === 'SELLER') reg.sellers += 1;
      else if (u.role === 'CUSTOMER') reg.customers += 1;
      reg.total += 1;
      monthlyRegistrationsMap.set(month, reg);

      const district = String(u.district || 'Unspecified').trim() || 'Unspecified';
      districtUsersMap.set(district, (districtUsersMap.get(district) || 0) + 1);
      if (u.role === 'SELLER') {
        districtSellersMap.set(district, (districtSellersMap.get(district) || 0) + 1);
      }
    }

    const productCategoryCounts = new Map();
    const productById = new Map(products.map((p) => [idOf(p), p]));
    for (const p of products) {
      const cat = p.category || 'Other';
      productCategoryCounts.set(cat, (productCategoryCounts.get(cat) || 0) + 1);
    }

    const salesByProduct = new Map();
    const salesByCategory = new Map();
    const orderTrendsMap = new Map();

    for (const o of filteredOrders) {
      const day = formatDayBucket(o.createdAt);
      const t = orderTrendsMap.get(day) || { date: day, orders: 0, revenue: 0, cancelled: 0 };
      t.orders += 1;
      if (['CANCELLED', 'REJECTED'].includes(o.orderStatus)) {
        t.cancelled += 1;
      } else {
        t.revenue = Number((t.revenue + (Number(o.totalAmount) || 0)).toFixed(2));
        for (const item of o.items || []) {
          const pid = idOf(item.productId);
          const prod = productById.get(pid);
          const cat = prod?.category || 'Other';
          const qty = Number(item.quantity) || 0;
          const rev = Number(item.totalPrice) || 0;

          const curProd = salesByProduct.get(pid) || {
            productId: pid,
            productName: item.productName || prod?.name || 'Product',
            category: cat,
            unitsSold: 0,
            revenue: 0,
          };
          curProd.unitsSold += qty;
          curProd.revenue = Number((curProd.revenue + rev).toFixed(2));
          salesByProduct.set(pid, curProd);

          salesByCategory.set(cat, (salesByCategory.get(cat) || 0) + qty);
        }
      }
      orderTrendsMap.set(day, t);
    }

    const barterTrendsMap = new Map();
    for (const b of filteredBarters) {
      const day = formatDayBucket(b.createdAt);
      const entry = barterTrendsMap.get(day) || { date: day, total: 0, completed: 0, disputed: 0 };
      entry.total += 1;
      if (b.status === 'COMPLETED') entry.completed += 1;
      if (b.flaggedForReview) entry.disputed += 1;
      barterTrendsMap.set(day, entry);
    }

    return {
      range: resolvedRange,
      generatedAt: new Date().toISOString(),
      monthlyRegistrations: [...monthlyRegistrationsMap.values()].sort((a, b) =>
        a.month.localeCompare(b.month)
      ),
      districtUserDistribution: [...districtUsersMap.entries()]
        .map(([district, count]) => ({ district, count }))
        .sort((a, b) => b.count - a.count),
      districtSellerDistribution: [...districtSellersMap.entries()]
        .map(([district, count]) => ({ district, count }))
        .sort((a, b) => b.count - a.count),
      popularCategories: [...productCategoryCounts.entries()]
        .map(([category, listedCount]) => ({
          category,
          listedCount,
          unitsSold: salesByCategory.get(category) || 0,
        }))
        .sort((a, b) => b.unitsSold - a.unitsSold || b.listedCount - a.listedCount),
      bestSellingProducts: [...salesByProduct.values()]
        .sort((a, b) => b.unitsSold - a.unitsSold || b.revenue - a.revenue)
        .slice(0, 10),
      orderTrends: [...orderTrendsMap.values()].sort((a, b) => a.date.localeCompare(b.date)),
      barterCompletionTrends: [...barterTrendsMap.values()].sort((a, b) =>
        a.date.localeCompare(b.date)
      ),
    };
  }

  async function exportCsvReport({ type = 'analytics', range = '30d', from, to } = {}) {
    const cleanType = String(type || 'analytics').trim().toLowerCase();
    const { range: resolvedRange, startDate, endDate } = parseDateRange(range, from, to);
    const dateFilter = {};
    if (startDate || endDate) {
      dateFilter.createdAt = {};
      if (startDate) dateFilter.createdAt.$gte = startDate;
      if (endDate) dateFilter.createdAt.$lte = endDate;
    }

    if (cleanType === 'users') {
      const users = (await fetchAll(userModel, { createdAt: -1 }, 5000, 'role district village isActive createdAt', dateFilter)).filter((u) =>
        inDateRange(u.createdAt, startDate, endDate)
      );
      return {
        filename: `villagenova-users-${resolvedRange}.csv`,
        csv: buildCsv(
          ['User ID', 'Role', 'District', 'Village', 'Status', 'Registered At'],
          users.map((u) => [
            idOf(u),
            u.role,
            u.district || '',
            u.village || '',
            u.isActive === false ? 'SUSPENDED' : 'ACTIVE',
            u.createdAt ? new Date(u.createdAt).toISOString() : '',
          ])
        ),
      };
    }

    if (cleanType === 'products') {
      const products = (await fetchAll(productModel, { createdAt: -1 }, 5000, 'name category location price quantity listingStatus moderationStatus createdAt', dateFilter)).filter((p) =>
        inDateRange(p.createdAt, startDate, endDate)
      );
      return {
        filename: `villagenova-products-${resolvedRange}.csv`,
        csv: buildCsv(
          ['Product ID', 'Name', 'Category', 'Location', 'Price (INR)', 'Stock', 'Listing Status', 'Moderation Status'],
          products.map((p) => [
            idOf(p),
            p.name,
            p.category,
            p.location,
            p.price,
            p.quantity,
            p.listingStatus,
            p.moderationStatus || 'APPROVED',
          ])
        ),
      };
    }

    if (cleanType === 'orders') {
      const orders = (await fetchAll(orderModel, { createdAt: -1 }, 5000, 'orderNumber shippingAddress.district totalAmount paymentMethod paymentStatus orderStatus createdAt', dateFilter)).filter((o) =>
        inDateRange(o.createdAt, startDate, endDate)
      );
      return {
        filename: `villagenova-orders-${resolvedRange}.csv`,
        csv: buildCsv(
          ['Order Number', 'District', 'Total Amount (INR)', 'Payment Method', 'Payment Status', 'Order Status', 'Order Date'],
          orders.map((o) => [
            o.orderNumber,
            o.shippingAddress?.district || '',
            o.totalAmount,
            o.paymentMethod === 'ONLINE' ? 'ONLINE (DEMO)' : o.paymentMethod,
            o.paymentStatus,
            o.orderStatus,
            o.createdAt ? new Date(o.createdAt).toISOString() : '',
          ])
        ),
      };
    }

    if (cleanType === 'barter') {
      const barters = (await fetchAll(barterModel, { createdAt: -1 }, 5000, 'requestedQuantity offeredQuantity cashAdjustment.amount status disputeStatus flaggedForReview createdAt', dateFilter)).filter((b) =>
        inDateRange(b.createdAt, startDate, endDate)
      );
      return {
        filename: `villagenova-barter-${resolvedRange}.csv`,
        csv: buildCsv(
          ['Request ID', 'Requested Qty', 'Offered Qty', 'Cash Adjustment', 'Status', 'Dispute Status', 'Created At'],
          barters.map((b) => [
            idOf(b),
            b.requestedQuantity,
            b.offeredQuantity,
            b.cashAdjustment?.amount || 0,
            b.status,
            b.disputeStatus || (b.flaggedForReview ? 'UNDER_REVIEW' : 'NONE'),
            b.createdAt ? new Date(b.createdAt).toISOString() : '',
          ])
        ),
      };
    }

    const report = await getAnalyticsReports({ range: resolvedRange, from, to });
    return {
      filename: `villagenova-analytics-${resolvedRange}.csv`,
      csv: buildCsv(
        ['Section', 'Label', 'Metric 1', 'Metric 2'],
        [
          ...report.districtUserDistribution.map((d) => ['District Users', d.district, d.count, '']),
          ...report.districtSellerDistribution.map((d) => ['District Sellers', d.district, d.count, '']),
          ...report.popularCategories.map((c) => ['Category', c.category, c.listedCount, c.unitsSold]),
          ...report.bestSellingProducts.map((p) => ['Top Product', p.productName, p.unitsSold, p.revenue]),
        ]
      ),
    };
  }

  async function listAuditLogs({ page = 1, limit = 30 } = {}) {
    const pageNum = Math.max(1, Number(page) || 1);
    const limitNum = Math.min(100, Math.max(1, Number(limit) || 30));
    if (auditLogModel && typeof auditLogModel.countDocuments === 'function') {
      let query = auditLogModel.find({}).sort({ createdAt: -1 });
      if (typeof query.skip === 'function') query = query.skip((pageNum - 1) * limitNum);
      if (typeof query.limit === 'function') query = query.limit(limitNum);
      const [rows, total] = await Promise.all([
        maybeLean(query),
        auditLogModel.countDocuments({}),
      ]);
      return {
        logs: rows.map((l) => (typeof l.toJSON === 'function' ? l.toJSON() : l)),
        pagination: { page: pageNum, limit: limitNum, total, totalPages: Math.max(1, Math.ceil(total / limitNum)) },
      };
    }
    const logs = await fetchAll(auditLogModel, { createdAt: -1 }, 500);
    const total = logs.length;
    const paged = logs.slice((pageNum - 1) * limitNum, pageNum * limitNum).map((l) =>
      typeof l.toJSON === 'function' ? l.toJSON() : l
    );
    return {
      logs: paged,
      pagination: { page: pageNum, limit: limitNum, total, totalPages: Math.max(1, Math.ceil(total / limitNum)) },
    };
  }

  return {
    recordAudit,
    getDashboardOverview,
    listUsers,
    getUserDetails,
    updateUserAccountStatus,
    listProductsForModeration,
    moderateProduct,
    listOrders,
    listBarterRequests,
    addBarterAdminNote,
    resolveBarterDispute,
    getAnalyticsReports,
    exportCsvReport,
    listAuditLogs,
  };
}

module.exports = {
  createAdminService,
  parseDateRange,
  buildCsv,
};
