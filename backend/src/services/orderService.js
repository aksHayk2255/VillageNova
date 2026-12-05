const crypto = require('crypto');
const mongoose = require('mongoose');
const {
  Order,
  ORDER_STATUSES,
  PAYMENT_METHODS,
  CANCELLABLE_STATUSES,
  ALLOWED_SELLER_TRANSITIONS,
} = require('../models/Order');
const { Product } = require('../models/Product');
const { User } = require('../models/User');
const { createNotificationService } = require('./notificationService');
const AppError = require('../utils/AppError');
const { isValidMobileNumber, isValidObjectId, maybeLean, maybeSelect } = require('../utils/validators');

const PIN_CODE_REGEX = /^[1-9][0-9]{5}$/;
const FREE_DELIVERY_THRESHOLD = 500;
const STANDARD_DELIVERY_CHARGE = 30;

function computeDeliveryCharge(subtotal) {
  return subtotal >= FREE_DELIVERY_THRESHOLD ? 0 : STANDARD_DELIVERY_CHARGE;
}

function generateOrderNumber() {
  const datePart = new Date().toISOString().slice(0, 10).replace(/-/g, '');
  const randomPart = crypto.randomBytes(2).toString('hex').toUpperCase();
  return `VN-${datePart}-${randomPart}`;
}

function validateShippingAddress(address = {}) {
  const {
    fullName = '',
    mobileNumber = '',
    houseName = '',
    village = '',
    district = '',
    pinCode = '',
    latitude,
    longitude,
  } = address;

  if (String(fullName).trim().length < 2) {
    throw new AppError('Recipient full name is required.', 400);
  }
  if (!isValidMobileNumber(String(mobileNumber))) {
    throw new AppError('Enter a valid 10-digit mobile number for delivery.', 400);
  }
  if (!String(houseName).trim()) {
    throw new AppError('House name / street address is required.', 400);
  }
  if (!String(village).trim()) {
    throw new AppError('Village / town is required.', 400);
  }
  if (!String(district).trim()) {
    throw new AppError('District is required.', 400);
  }
  if (!PIN_CODE_REGEX.test(String(pinCode).trim())) {
    throw new AppError('Enter a valid 6-digit PIN code.', 400);
  }
  const hasLatitude = latitude !== undefined && latitude !== null && latitude !== '';
  const hasLongitude = longitude !== undefined && longitude !== null && longitude !== '';
  if (hasLatitude !== hasLongitude) {
    throw new AppError('Both delivery coordinates must be provided together.', 400);
  }
  if (
    hasLatitude &&
    (!Number.isFinite(Number(latitude)) || Number(latitude) < -90 || Number(latitude) > 90 ||
      !Number.isFinite(Number(longitude)) || Number(longitude) < -180 || Number(longitude) > 180)
  ) {
    throw new AppError('Delivery coordinates are invalid.', 400);
  }

  return {
    fullName: String(fullName).trim(),
    mobileNumber: String(mobileNumber).trim(),
    houseName: String(houseName).trim(),
    village: String(village).trim(),
    district: String(district).trim(),
    pinCode: String(pinCode).trim(),
    ...(hasLatitude ? {
      latitude: Number(latitude),
      longitude: Number(longitude),
    } : {}),
  };
}

function formatOrderResponse(orderDoc) {
  if (!orderDoc) return null;
  const obj = typeof orderDoc.toJSON === 'function' ? orderDoc.toJSON() : { ...orderDoc };
  if (obj.customerId && typeof obj.customerId === 'object') {
    obj.customerId = String(obj.customerId._id || obj.customerId.id);
  } else if (obj.customerId) {
    obj.customerId = String(obj.customerId);
  }
  if (obj.sellerId && typeof obj.sellerId === 'object') {
    obj.sellerId = String(obj.sellerId._id || obj.sellerId.id);
  } else if (obj.sellerId) {
    obj.sellerId = String(obj.sellerId);
  }
  obj.items = (obj.items || []).map((item) => ({
    ...item,
    productId: String(item.productId),
    sellerId: String(item.sellerId),
  }));
  return obj;
}

function isTransactionUnsupportedError(err) {
  const msg = String(err?.message || '').toLowerCase();
  return (
    msg.includes('replica set') ||
    msg.includes('transaction numbers are only allowed') ||
    msg.includes('sessions are not supported')
  );
}

function createOrderService({
  orderModel = Order,
  productModel = Product,
  userModel = User,
  notificationService = createNotificationService(),
  riskDetectionService = null,
  paymentService = null,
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
        // Safe fallback on standalone MongoDB without replica set: atomic conditional updates
        return workFn(null);
      }
      throw err;
    } finally {
      if (session && typeof session.endSession === 'function') {
        await session.endSession();
      }
    }
  }

  async function restoreOrderStock(order, session = null) {
    const options = session ? { session } : {};
    for (const item of order.items) {
      await productModel.findOneAndUpdate(
        { _id: item.productId },
        { $inc: { quantity: item.quantity } },
        options
      );
    }
  }

  return {
    async placeOrder(customerUser, body = {}) {
      const customerId = String(customerUser._id || customerUser.id);
      const {
        items = [],
        shippingAddress,
        paymentMethod = 'COD',
        idempotencyKey,
      } = body;

      if (!Array.isArray(items) || items.length === 0) {
        throw new AppError('Order must contain at least one product.', 400);
      }
      if (items.length > 50) {
        throw new AppError('An order can contain at most 50 line items.', 400);
      }
      if (!PAYMENT_METHODS.includes(paymentMethod)) {
        throw new AppError('Payment method must be COD or ONLINE.', 400);
      }

      const cleanAddress = validateShippingAddress(shippingAddress);

      // Consolidate duplicate productId entries in the same request
      const requestedMap = new Map();
      for (const rawItem of items) {
        const productId = String(rawItem?.productId || '').trim();
        const qty = Number(rawItem?.quantity);
        if (!isValidObjectId(productId)) {
          throw new AppError(`Invalid product ID: ${productId || 'empty'}.`, 400);
        }
        if (!Number.isInteger(qty) || qty < 1) {
          throw new AppError('Each item quantity must be a positive integer.', 400);
        }
        requestedMap.set(productId, (requestedMap.get(productId) || 0) + qty);
      }

      const cleanIdempotencyKey =
        typeof idempotencyKey === 'string' && idempotencyKey.trim()
          ? idempotencyKey.trim().slice(0, 128)
          : undefined;

      // Prevent duplicate order creation on retries/double-taps
      if (cleanIdempotencyKey) {
        const existingOrders = await maybeLean(
          orderModel.find({
            customerId,
            idempotencyKey: cleanIdempotencyKey,
          })
        );
        if (existingOrders.length > 0) {
          return {
            checkoutGroupId: existingOrders[0].checkoutGroupId,
            orders: existingOrders.map(formatOrderResponse),
            duplicatePrevented: true,
          };
        }
      }

      const checkoutGroupId = crypto.randomUUID();
      const paymentStatus = paymentMethod === 'ONLINE' ? 'PENDING' : 'COD_PENDING';

      const createdOrders = await runAtomicWork(async (session) => {
        const decremented = [];
        const sellerBuckets = new Map();

        try {
          for (const [productId, requestedQty] of requestedMap.entries()) {
            const query = {
              _id: productId,
              listingStatus: 'PUBLISHED',
              quantity: { $gte: requestedQty },
            };
            if (productModel && productModel.schema) {
              query.moderationStatus = { $nin: ['PENDING', 'REJECTED', 'REMOVED'] };
              query.isBarterOnly = { $ne: true };
            }
            const update = { $inc: { quantity: -requestedQty } };
            const options = session ? { new: true, session } : { new: true };

            const updatedProduct = await productModel.findOneAndUpdate(query, update, options);
            if (!updatedProduct) {
              const snapshot = await productModel.findById(productId);
              if (!snapshot) {
                throw new AppError('One or more selected products no longer exist.', 404);
              }
              if (
                snapshot.listingStatus !== 'PUBLISHED' ||
                ['PENDING', 'REJECTED', 'REMOVED'].includes(snapshot.moderationStatus) ||
                snapshot.isBarterOnly
              ) {
                throw new AppError(`"${snapshot.name}" is currently unavailable for purchase.`, 400);
              }
              throw new AppError(
                `Insufficient stock for "${snapshot.name}". Only ${snapshot.quantity} remaining.`,
                400
              );
            }
            if (
              ['PENDING', 'REJECTED', 'REMOVED'].includes(updatedProduct.moderationStatus) ||
              updatedProduct.isBarterOnly
            ) {
              await productModel.findOneAndUpdate(
                { _id: productId },
                { $inc: { quantity: requestedQty } },
                options
              );
              throw new AppError(`"${updatedProduct.name}" is currently unavailable for purchase.`, 400);
            }

            decremented.push({ productId, quantity: requestedQty });

            const sellerIdStr = String(updatedProduct.sellerId?._id || updatedProduct.sellerId);
            if (sellerIdStr === customerId) {
              throw new AppError(
                `You cannot place an order for your own listing "${updatedProduct.name}".`,
                400
              );
            }

            const unitPrice = Number(updatedProduct.price);
            const totalPrice = Number((unitPrice * requestedQty).toFixed(2));
            const itemSnapshot = {
              productId: updatedProduct._id || updatedProduct.id,
              productName: updatedProduct.name,
              productImage: Array.isArray(updatedProduct.images)
                ? updatedProduct.images[0] || ''
                : '',
              sellerLocation: updatedProduct.location || '',
              sellerId: sellerIdStr,
              quantity: requestedQty,
              unitPrice,
              totalPrice,
            };

            if (!sellerBuckets.has(sellerIdStr)) {
              sellerBuckets.set(sellerIdStr, []);
            }
            sellerBuckets.get(sellerIdStr).push(itemSnapshot);
          }

          const sellerIds = [...sellerBuckets.keys()];
          const sellerNameMap = new Map();
          if (sellerIds.length > 0 && userModel?.schema && typeof userModel.find === 'function') {
            const sellerDocs = await maybeLean(
              maybeSelect(userModel.find({ _id: { $in: sellerIds } }), 'fullName')
            );
            for (const doc of sellerDocs || []) {
              sellerNameMap.set(String(doc._id || doc.id), doc.fullName || 'Village Producer');
            }
          }

          const createdList = [];
          for (const [sellerIdStr, sellerItems] of sellerBuckets.entries()) {
            let sellerName = sellerNameMap.get(sellerIdStr);
            if (!sellerName) {
              const sellerDoc = await maybeSelect(userModel.findById(sellerIdStr), 'fullName');
              sellerName = sellerDoc?.fullName || 'Village Producer';
            }
            const subtotal = Number(
              sellerItems.reduce((sum, item) => sum + item.totalPrice, 0).toFixed(2)
            );
            const deliveryCharge = computeDeliveryCharge(subtotal);
            const totalAmount = Number((subtotal + deliveryCharge).toFixed(2));

            const createOptions = session ? { session } : {};
            const [created] = await orderModel.create(
              [
                {
                  orderNumber: generateOrderNumber(),
                  checkoutGroupId,
                  idempotencyKey: cleanIdempotencyKey,
                  customerId,
                  customerName: customerUser.fullName,
                  sellerId: sellerIdStr,
                  sellerName,
                  items: sellerItems,
                  shippingAddress: cleanAddress,
                  subtotal,
                  deliveryCharge,
                  totalAmount,
                  paymentMethod,
                  paymentStatus,
                  orderStatus: 'PENDING',
                  statusHistory: [
                    {
                      status: 'PENDING',
                      note:
                        paymentMethod === 'ONLINE'
                          ? 'Order placed. Demo payment is pending; no money has been transferred.'
                          : 'Order placed with Cash on Delivery.',
                      timestamp: new Date(),
                    },
                  ],
                },
              ],
              createOptions
            );

            await notificationService.recordOrderPlaced(created, session);
            createdList.push(created);
          }

          return createdList;
        } catch (err) {
          // If running without replica-set transaction, manually compensate decremented stock
          if (!session && decremented.length > 0) {
            for (const entry of decremented) {
              await productModel
                .findOneAndUpdate(
                  { _id: entry.productId },
                  { $inc: { quantity: entry.quantity } }
                )
                .catch(() => {});
            }
          }
          throw err;
        }
      });

      if (paymentMethod === 'COD' && paymentService) {
        await paymentService.recordCodOrders(createdOrders);
      }

      return {
        checkoutGroupId,
        orders: createdOrders.map(formatOrderResponse),
        duplicatePrevented: false,
      };
    },

    async getCustomerOrders(customerUser, queryParams = {}) {
      const customerId = String(customerUser._id || customerUser.id);
      const filter = { customerId };
      if (queryParams.status && ORDER_STATUSES.includes(queryParams.status)) {
        filter.orderStatus = queryParams.status;
      }

      const orders = await maybeLean(orderModel.find(filter).sort({ createdAt: -1 }));
      return orders.map(formatOrderResponse);
    },

    async getSellerOrders(sellerUser, queryParams = {}) {
      const sellerId = String(sellerUser._id || sellerUser.id);
      const filter = { sellerId };
      if (queryParams.status && ORDER_STATUSES.includes(queryParams.status)) {
        filter.orderStatus = queryParams.status;
      }

      const orders = await maybeLean(orderModel.find(filter).sort({ createdAt: -1 }));
      return orders.map(formatOrderResponse);
    },

    async getOrderById(orderId, requestingUser) {
      if (!isValidObjectId(orderId)) {
        throw new AppError('Invalid order ID.', 400);
      }

      const order = await orderModel.findById(orderId);
      if (!order) {
        throw new AppError('Order not found.', 404);
      }

      const requesterId = String(requestingUser._id || requestingUser.id);
      const isCustomerOwner = String(order.customerId) === requesterId;
      const isSellerOwner = String(order.sellerId) === requesterId;
      if (!isCustomerOwner && !isSellerOwner && requestingUser.role !== 'ADMIN') {
        throw new AppError('Forbidden: You do not have access to this order.', 403);
      }

      return formatOrderResponse(order);
    },

    async updateSellerOrderStatus(orderId, sellerUser, body = {}) {
      if (!isValidObjectId(orderId)) {
        throw new AppError('Invalid order ID.', 400);
      }

      const nextStatus = String(body.orderStatus || '').trim().toUpperCase();
      if (!ORDER_STATUSES.includes(nextStatus)) {
        throw new AppError('Invalid target order status.', 400);
      }

      const sellerId = String(sellerUser._id || sellerUser.id);

      const updatedOrder = await runAtomicWork(async (session) => {
        const order = await orderModel.findById(orderId);
        if (!order) {
          throw new AppError('Order not found.', 404);
        }
        if (String(order.sellerId) !== sellerId) {
          throw new AppError('Forbidden: Sellers can only update their own orders.', 403);
        }
        if (order.paymentMethod === 'ONLINE' && order.paymentStatus !== 'SUCCESS') {
          throw new AppError('Online orders must have successful payment before fulfillment.', 400);
        }

        const allowed = ALLOWED_SELLER_TRANSITIONS[order.orderStatus] || [];
        if (!allowed.includes(nextStatus)) {
          throw new AppError(
            `Cannot transition order from ${order.orderStatus} to ${nextStatus}.`,
            400
          );
        }

        const previousStatus = order.orderStatus;
        const noteText = body.note
          ? String(body.note).trim().slice(0, 500)
          : `Order marked as ${nextStatus}.`;

        if (typeof orderModel.findOneAndUpdate === 'function') {
          const claimed = await orderModel.findOneAndUpdate(
            { _id: orderId, sellerId, orderStatus: previousStatus },
            {
              $set: { orderStatus: nextStatus },
              $push: { statusHistory: { status: nextStatus, note: noteText, timestamp: new Date() } },
            },
            session ? { new: true, session } : { new: true }
          );
          if (!claimed) {
            throw new AppError('Order status was modified concurrently. Please refresh and retry.', 409);
          }
          if (nextStatus === 'REJECTED') {
            await restoreOrderStock(claimed, session);
          }
          await notificationService.recordSellerStatusChange(claimed, nextStatus, session);
          return claimed;
        }

        order.orderStatus = nextStatus;
        order.statusHistory.push({
          status: nextStatus,
          note: noteText,
          timestamp: new Date(),
        });

        await order.save(session ? { session } : undefined);
        if (nextStatus === 'REJECTED') {
          await restoreOrderStock(order, session);
        }
        await notificationService.recordSellerStatusChange(order, nextStatus, session);
        return order;
      });

      return formatOrderResponse(updatedOrder);
    },

    async cancelCustomerOrder(orderId, customerUser, body = {}) {
      if (!isValidObjectId(orderId)) {
        throw new AppError('Invalid order ID.', 400);
      }

      const customerId = String(customerUser._id || customerUser.id);

      const cancelledOrder = await runAtomicWork(async (session) => {
        const order = await orderModel.findById(orderId);
        if (!order) {
          throw new AppError('Order not found.', 404);
        }
        if (String(order.customerId) !== customerId) {
          throw new AppError('Forbidden: You can only cancel your own orders.', 403);
        }
        if (!CANCELLABLE_STATUSES.includes(order.orderStatus)) {
          throw new AppError(
            `Order cannot be cancelled while in ${order.orderStatus} status.`,
            400
          );
        }

        const cancelReason = body.reason
          ? String(body.reason).trim().slice(0, 500)
          : 'Cancelled by customer.';

        if (typeof orderModel.findOneAndUpdate === 'function') {
          const claimed = await orderModel.findOneAndUpdate(
            { _id: orderId, customerId, orderStatus: { $in: CANCELLABLE_STATUSES } },
            {
              $set: { orderStatus: 'CANCELLED' },
              $push: { statusHistory: { status: 'CANCELLED', note: cancelReason, timestamp: new Date() } },
            },
            session ? { new: true, session } : { new: true }
          );
          if (!claimed) {
            throw new AppError('Order can no longer be cancelled or was updated concurrently.', 409);
          }
          await restoreOrderStock(claimed, session);
          await notificationService.recordOrderCancelled(claimed, session);
          return claimed;
        }

        order.orderStatus = 'CANCELLED';
        order.statusHistory.push({
          status: 'CANCELLED',
          note: cancelReason,
          timestamp: new Date(),
        });

        await order.save(session ? { session } : undefined);
        await restoreOrderStock(order, session);
        await notificationService.recordOrderCancelled(order, session);
        return order;
      });

      if (riskDetectionService) {
        await riskDetectionService.recordActivity({
          action: 'ORDER_CANCELLED',
          userId: customerId,
          order: cancelledOrder,
        });
      }
      if (typeof notificationService.notifyAdmins === 'function') {
        const total = Number(cancelledOrder.totalAmount) || 0;
        if (total >= 5000) {
          await notificationService
            .notifyAdmins({
              type: 'ADMIN_ORDER_ALERT',
              title: 'High-Value Order Cancelled',
              message: `Order ${cancelledOrder.orderNumber} (₹${total}) was cancelled by ${customerUser.fullName}.`,
              orderId: cancelledOrder._id || cancelledOrder.id,
              orderNumber: cancelledOrder.orderNumber,
              targetUserId: customerId,
            })
            .catch(() => {});
        }
      }
      return formatOrderResponse(cancelledOrder);
    },
  };
}

module.exports = {
  createOrderService,
  computeDeliveryCharge,
  validateShippingAddress,
  formatOrderResponse,
};
