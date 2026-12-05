const mongoose = require('mongoose');

const listingReportSchema = new mongoose.Schema(
  {
    productId: { type: mongoose.Schema.Types.ObjectId, ref: 'Product', required: true },
    reporterId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
    reason: { type: String, required: true, trim: true, maxlength: 500 },
  },
  { timestamps: true }
);

listingReportSchema.index({ productId: 1, reporterId: 1 }, { unique: true });
listingReportSchema.index({ createdAt: -1 });
const ListingReport = mongoose.model('ListingReport', listingReportSchema);

module.exports = { ListingReport };
