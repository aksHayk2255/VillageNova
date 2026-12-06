const { Notification } = require('../models/Notification');
const { User } = require('../models/User');
const AppError = require('../utils/AppError');
const { isValidObjectId, maybeLean, maybeSelect, toPlainDoc } = require('../utils/validators');

const STATUS_TO_EVENT = {
  CONFIRMED: {
    type: 'ORDER_CONFIRMED',
    title: 'Order Confirmed',
    buildMessage: (orderNum) => `Your order ${orderNum} was accepted by the seller.`,
  },
  REJECTED: {
    type: 'ORDER_REJECTED',
    title: 'Order Rejected',
    buildMessage: (orderNum) =>
      `Your order ${orderNum} was rejected by the seller. Stock has been released.`,
  },
  PROCESSING: {
    type: 'ORDER_PROCESSING',
    title: 'Order Being Prepared',
    buildMessage: (orderNum) => `Your order ${orderNum} is now being packed and prepared.`,
  },
  SHIPPED: {
    type: 'ORDER_SHIPPED',
    title: 'Order Shipped',
    buildMessage: (orderNum) => `Your order ${orderNum} has been dispatched for delivery.`,
  },
  DELIVERED: {
    type: 'ORDER_DELIVERED',
    title: 'Order Delivered',
    buildMessage: (orderNum) => `Your order ${orderNum} has been delivered.`,
  },
};

function createNotificationService(notificationModel = Notification, userModel = User) {
  return {
    async notifyAdmins({
      type,
      title,
      message,
      orderId = null,
      orderNumber = '',
      barterRequestId = null,
      productId = null,
      targetUserId = null,
      riskFlagId = null,
    }, session = null) {
      if (!userModel || typeof userModel.find !== 'function') return [];
      const admins = await maybeLean(
        maybeSelect(userModel.find({ role: 'ADMIN', isActive: true }), '_id')
      );
      if (!Array.isArray(admins) || admins.length === 0) return [];
      const options = session ? { session } : {};
      const docs = admins.map((admin) => ({
        recipientId: admin._id || admin.id,
        type,
        title,
        message,
        ...(orderId ? { orderId } : {}),
        orderNumber: orderNumber || '',
        ...(barterRequestId ? { barterRequestId } : {}),
        ...(productId ? { productId } : {}),
        ...(targetUserId ? { targetUserId } : {}),
        ...(riskFlagId ? { riskFlagId } : {}),
      }));
      return notificationModel.create(docs, options);
    },

    async recordProductModeration({ recipientId, productId, type, title, message }) {
      if (!recipientId || !productId) return null;
      return notificationModel.create({
        recipientId,
        productId,
        type,
        title,
        message,
      });
    },

    async recordOrderPlaced(order, session = null) {
      const options = session ? { session } : {};
      await notificationModel.create(
        [
          {
            recipientId: order.sellerId,
            orderId: order._id || order.id,
            orderNumber: order.orderNumber,
            type: 'ORDER_PLACED',
            title: 'New Incoming Order',
            message: `${order.customerName} placed order ${order.orderNumber} (${order.items.length} item(s)).`,
          },
        ],
        options
      );
    },

    async recordSellerStatusChange(order, newStatus, session = null) {
      const descriptor = STATUS_TO_EVENT[newStatus];
      if (!descriptor) return;
      const options = session ? { session } : {};
      await notificationModel.create(
        [
          {
            recipientId: order.customerId,
            orderId: order._id || order.id,
            orderNumber: order.orderNumber,
            type: descriptor.type,
            title: descriptor.title,
            message: descriptor.buildMessage(order.orderNumber),
          },
        ],
        options
      );
    },

    async recordOrderCancelled(order, session = null) {
      const options = session ? { session } : {};
      await notificationModel.create(
        [
          {
            recipientId: order.sellerId,
            orderId: order._id || order.id,
            orderNumber: order.orderNumber,
            type: 'ORDER_CANCELLED',
            title: 'Order Cancelled by Customer',
            message: `Customer ${order.customerName} cancelled order ${order.orderNumber}. Stock restored.`,
          },
        ],
        options
      );
    },

    async recordBarterEvent(
      { recipientId, barterRequestId, type, title, message },
      session = null
    ) {
      if (!recipientId || !barterRequestId) return;
      const options = session ? { session } : {};
      await notificationModel.create(
        [
          {
            recipientId,
            barterRequestId,
            orderNumber: '',
            type,
            title,
            message,
          },
        ],
        options
      );
    },

    async listForUser(userId) {
      const notifications = await maybeLean(
        notificationModel
          .find({ recipientId: userId })
          .sort({ createdAt: -1 })
          .limit(50)
      );

      const formatted = notifications.map((n) => {
        const obj = toPlainDoc(n);
        if (obj && obj.recipientId) obj.recipientId = String(obj.recipientId);
        return obj;
      });
      const unreadCount = formatted.filter((n) => !n.isRead).length;
      return {
        notifications: formatted,
        unreadCount,
      };
    },

    async markAsRead(notificationId, userId) {
      if (!isValidObjectId(notificationId)) {
        throw new AppError('Invalid notification ID.', 400);
      }
      const updated = await notificationModel.findOneAndUpdate(
        { _id: notificationId, recipientId: userId },
        { isRead: true },
        { new: true }
      );
      if (!updated) {
        throw new AppError('Notification not found.', 404);
      }
      return typeof updated.toJSON === 'function' ? updated.toJSON() : updated;
    },

    async markAllAsRead(userId) {
      await notificationModel.updateMany(
        { recipientId: userId, isRead: false },
        { isRead: true }
      );
      return { success: true };
    },
  };
}

module.exports = {
  createNotificationService,
};
