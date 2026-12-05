const mongoose = require('mongoose');

const RISK_LEVELS = ['LOW', 'MEDIUM', 'HIGH'];
const REVIEW_STATUSES = ['OPEN', 'REVIEWED', 'DISMISSED', 'ESCALATED'];

const auditEntrySchema = new mongoose.Schema(
  {
    actorId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    action: { type: String, enum: ['CREATED', 'REVIEWED', 'DISMISSED', 'ESCALATED', 'NOTE_ADDED'], required: true },
    note: { type: String, trim: true, maxlength: 1000, default: '' },
    timestamp: { type: Date, default: Date.now },
  },
  { _id: false }
);

const riskFlagSchema = new mongoose.Schema(
  {
    type: { type: String, required: true, index: true },
    score: { type: Number, required: true, min: 0, max: 100 },
    risk: { type: String, enum: RISK_LEVELS, required: true, index: true },
    reason: { type: String, required: true, trim: true, maxlength: 1000 },
    userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', default: null, index: true },
    productId: { type: mongoose.Schema.Types.ObjectId, ref: 'Product', default: null, index: true },
    orderId: { type: mongoose.Schema.Types.ObjectId, ref: 'Order', default: null, index: true },
    barterRequestId: { type: mongoose.Schema.Types.ObjectId, ref: 'BarterRequest', default: null },
    status: { type: String, enum: REVIEW_STATUSES, default: 'OPEN' },
    reviewedBy: { type: mongoose.Schema.Types.ObjectId, ref: 'User', default: null },
    reviewedAt: { type: Date, default: null },
    auditTrail: { type: [auditEntrySchema], default: [] },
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

riskFlagSchema.index({ status: 1, risk: 1, createdAt: -1 });
riskFlagSchema.index({ createdAt: -1 });
riskFlagSchema.index({ status: 1, createdAt: -1 });
riskFlagSchema.index({ risk: 1, createdAt: -1 });
riskFlagSchema.index({ userId: 1, createdAt: -1 });
const RiskFlag = mongoose.model('RiskFlag', riskFlagSchema);

module.exports = { RiskFlag, RISK_LEVELS, REVIEW_STATUSES };
