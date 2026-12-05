const mongoose = require('mongoose');

const NOTIFICATION_TYPES = [
  'ORDER_PLACED',
  'ORDER_CONFIRMED',
  'ORDER_REJECTED',
  'ORDER_PROCESSING',
  'ORDER_SHIPPED',
  'ORDER_DELIVERED',
  'ORDER_CANCELLED',
  'BARTER_REQUEST_CREATED',
  'BARTER_REQUEST_ACCEPTED',
  'BARTER_REQUEST_REJECTED',
  'BARTER_REQUEST_CANCELLED',
  'BARTER_COUNTER_OFFERED',
  'BARTER_COUNTER_ACCEPTED',
  'BARTER_COUNTER_REJECTED',
  'BARTER_COMPLETED',
  'BARTER_FLAGGED',
  'PRODUCT_APPROVED',
  'PRODUCT_REJECTED',
  'PRODUCT_REMOVED',
  'ADMIN_NEW_SELLER',
  'ADMIN_PRODUCT_PENDING',
  'ADMIN_PRODUCT_REPORTED',
  'ADMIN_USER_REPORTED',
  'ADMIN_RISK_FLAG',
  'ADMIN_BARTER_DISPUTE',
  'ADMIN_ORDER_ALERT',
];

const notificationSchema = new mongoose.Schema(
  {
    recipientId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: true,
    },
    orderId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'Order',
      required: false,
    },
    orderNumber: {
      type: String,
      default: '',
    },
    barterRequestId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'BarterRequest',
      required: false,
    },
    productId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'Product',
      required: false,
    },
    targetUserId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: false,
    },
    riskFlagId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'RiskFlag',
      required: false,
    },
    type: {
      type: String,
      enum: NOTIFICATION_TYPES,
      required: true,
    },
    title: {
      type: String,
      required: true,
      trim: true,
    },
    message: {
      type: String,
      required: true,
      trim: true,
    },
    isRead: {
      type: Boolean,
      default: false,
    },
  },
  {
    timestamps: true,
    toJSON: {
      transform(_doc, ret) {
        ret.id = String(ret._id);
        delete ret._id;
        delete ret.__v;
        return ret;
      },
    },
  }
);

notificationSchema.index({ recipientId: 1, createdAt: -1 });
notificationSchema.index({ recipientId: 1, isRead: 1 });

const Notification = mongoose.model('Notification', notificationSchema);

module.exports = {
  Notification,
  NOTIFICATION_TYPES,
};
