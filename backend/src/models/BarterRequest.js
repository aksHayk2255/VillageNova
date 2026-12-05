const mongoose = require('mongoose');

const BARTER_STATUSES = [
  'PENDING',
  'ACCEPTED',
  'REJECTED',
  'COUNTER_OFFERED',
  'CANCELLED',
  'COMPLETED',
];

const CASH_ADJUSTMENT_DIRECTIONS = ['NONE', 'REQUESTER_PAYS', 'RECEIVER_PAYS'];
const COORDINATION_METHODS = ['UNDECIDED', 'PICKUP', 'LOCAL_MEETUP', 'DELIVERY'];
const DISPUTE_STATUSES = ['NONE', 'UNDER_REVIEW', 'RESOLVED'];

const adminNoteSchema = new mongoose.Schema(
  {
    adminId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    adminName: { type: String, trim: true, default: 'Administrator' },
    note: { type: String, required: true, trim: true, maxlength: 1000 },
    timestamp: { type: Date, default: Date.now },
  },
  { _id: false }
);

const cashAdjustmentSchema = new mongoose.Schema(
  {
    amount: {
      type: Number,
      default: 0,
      min: 0,
    },
    direction: {
      type: String,
      enum: CASH_ADJUSTMENT_DIRECTIONS,
      default: 'NONE',
    },
  },
  { _id: false }
);

const counterOfferSchema = new mongoose.Schema(
  {
    offeredQuantity: { type: Number, required: true, min: 1 },
    requestedQuantity: { type: Number, required: true, min: 1 },
    cashAdjustment: { type: cashAdjustmentSchema, default: () => ({ amount: 0, direction: 'NONE' }) },
    message: { type: String, trim: true, maxlength: 500, default: '' },
    proposedBy: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    expiresAt: { type: Date, required: true },
    status: {
      type: String,
      enum: ['PENDING', 'ACCEPTED', 'REJECTED'],
      default: 'PENDING',
    },
    createdAt: { type: Date, default: Date.now },
  },
  { _id: false }
);

const offerHistorySchema = new mongoose.Schema(
  {
    actorId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    action: { type: String, required: true, trim: true },
    offeredQuantity: { type: Number, min: 1 },
    requestedQuantity: { type: Number, min: 1 },
    cashAdjustment: { type: cashAdjustmentSchema, default: () => ({ amount: 0, direction: 'NONE' }) },
    message: { type: String, trim: true, maxlength: 500, default: '' },
    expiresAt: { type: Date, default: null },
    timestamp: { type: Date, default: Date.now },
  },
  { _id: false }
);

const deliveryCoordinationSchema = new mongoose.Schema(
  {
    method: {
      type: String,
      enum: COORDINATION_METHODS,
      default: 'UNDECIDED',
    },
    pickupLocation: { type: String, trim: true, maxlength: 240, default: '' },
    notes: { type: String, trim: true, maxlength: 400, default: '' },
    updatedBy: { type: mongoose.Schema.Types.ObjectId, ref: 'User', default: null },
    updatedAt: { type: Date, default: null },
  },
  { _id: false }
);

const barterRequestSchema = new mongoose.Schema(
  {
    requesterId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: true,
    },
    receiverId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: true,
    },
    requestedProductId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'Product',
      required: true,
    },
    offeredProductId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'Product',
      required: true,
    },
    requestedQuantity: {
      type: Number,
      required: true,
      min: 1,
      validate: {
        validator: Number.isInteger,
        message: 'Requested quantity must be a whole number.',
      },
    },
    offeredQuantity: {
      type: Number,
      required: true,
      min: 1,
      validate: {
        validator: Number.isInteger,
        message: 'Offered quantity must be a whole number.',
      },
    },
    message: {
      type: String,
      trim: true,
      maxlength: 600,
      default: '',
    },
    offeredProductDescription: {
      type: String,
      trim: true,
      maxlength: 1000,
      default: '',
    },
    offeredProductImages: {
      type: [String],
      default: [],
    },
    cashAdjustment: {
      type: cashAdjustmentSchema,
      default: () => ({ amount: 0, direction: 'NONE' }),
    },
    counterOffer: {
      type: counterOfferSchema,
      default: null,
    },
    offerHistory: {
      type: [offerHistorySchema],
      default: [],
    },
    deliveryCoordination: {
      type: deliveryCoordinationSchema,
      default: () => ({ method: 'UNDECIDED', pickupLocation: '', notes: '' }),
    },
    requesterConfirmedCompletion: {
      type: Boolean,
      default: false,
    },
    receiverConfirmedCompletion: {
      type: Boolean,
      default: false,
    },
    flaggedForReview: {
      type: Boolean,
      default: false,
    },
    flagReason: {
      type: String,
      trim: true,
      maxlength: 500,
      default: '',
    },
    flaggedBy: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      default: null,
    },
    disputeStatus: {
      type: String,
      enum: DISPUTE_STATUSES,
      default: 'NONE',
      index: true,
    },
    disputeResolution: {
      type: String,
      trim: true,
      maxlength: 1000,
      default: '',
    },
    resolvedBy: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      default: null,
    },
    resolvedAt: {
      type: Date,
      default: null,
    },
    adminNotes: {
      type: [adminNoteSchema],
      default: [],
    },
    status: {
      type: String,
      enum: BARTER_STATUSES,
      default: 'PENDING',
      index: true,
    },
    expiresAt: {
      type: Date,
      default: () => new Date(Date.now() + 7 * 24 * 60 * 60 * 1000),
    },
    completedAt: {
      type: Date,
      default: null,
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

barterRequestSchema.index({ createdAt: -1 });
barterRequestSchema.index({ requesterId: 1, createdAt: -1 });
barterRequestSchema.index({ requesterId: 1, status: 1, createdAt: -1 });
barterRequestSchema.index({ receiverId: 1, createdAt: -1 });
barterRequestSchema.index({ receiverId: 1, status: 1, createdAt: -1 });
barterRequestSchema.index({ requesterId: 1, requestedProductId: 1, offeredProductId: 1, status: 1 });
barterRequestSchema.index({ requesterId: 1, receiverId: 1, createdAt: -1 });

const BarterRequest = mongoose.model('BarterRequest', barterRequestSchema);

module.exports = {
  BarterRequest,
  BARTER_STATUSES,
  CASH_ADJUSTMENT_DIRECTIONS,
  COORDINATION_METHODS,
  DISPUTE_STATUSES,
};
