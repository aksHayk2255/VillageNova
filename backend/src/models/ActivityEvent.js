const mongoose = require('mongoose');

const activityEventSchema = new mongoose.Schema(
  {
    action: { type: String, required: true, index: true },
    userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    productId: { type: mongoose.Schema.Types.ObjectId, ref: 'Product', default: null, index: true },
    orderId: { type: mongoose.Schema.Types.ObjectId, ref: 'Order', default: null },
    barterRequestId: { type: mongoose.Schema.Types.ObjectId, ref: 'BarterRequest', default: null },
    details: { type: mongoose.Schema.Types.Mixed, default: {} },
  },
  { timestamps: true }
);

activityEventSchema.index({ userId: 1, action: 1, productId: 1, createdAt: -1 });
const ActivityEvent = mongoose.model('ActivityEvent', activityEventSchema);

module.exports = { ActivityEvent };
