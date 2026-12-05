const mongoose = require('mongoose');

const PAYMENT_METHODS = ['ONLINE', 'COD'];
const PAYMENT_STATUSES = ['PENDING', 'SUCCESS', 'FAILED', 'COD_PENDING'];

const paymentTransactionSchema = new mongoose.Schema(
  {
    transactionReference: {
      type: String,
      required: true,
      unique: true,
      index: true,
    },
    checkoutGroupId: { type: String, required: true, index: true },
    orderIds: [{
      type: mongoose.Schema.Types.ObjectId,
      ref: 'Order',
      required: true,
    }],
    customerId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: true,
    },
    paymentMethod: { type: String, enum: PAYMENT_METHODS, required: true },
    status: { type: String, enum: PAYMENT_STATUSES, required: true },
    amount: { type: Number, required: true, min: 0 },
    attemptNumber: { type: Number, required: true, min: 1 },
    idempotencyKey: { type: String, trim: true, required: true },
    completedAt: { type: Date, default: null },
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

paymentTransactionSchema.index(
  { customerId: 1, idempotencyKey: 1 },
  { unique: true }
);
paymentTransactionSchema.index({ customerId: 1, createdAt: -1 });
paymentTransactionSchema.index({ orderIds: 1, paymentMethod: 1, status: 1 });
paymentTransactionSchema.index({ createdAt: -1 });
paymentTransactionSchema.index(
  { checkoutGroupId: 1, paymentMethod: 1 },
  {
    unique: true,
    partialFilterExpression: { paymentMethod: 'ONLINE', status: 'PENDING' },
  }
);

const PaymentTransaction = mongoose.model(
  'PaymentTransaction',
  paymentTransactionSchema
);

module.exports = { PaymentTransaction, PAYMENT_METHODS, PAYMENT_STATUSES };
