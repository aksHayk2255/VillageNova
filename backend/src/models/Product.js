const mongoose = require('mongoose');

const KERALA_PRODUCT_CATEGORIES = [
  'Spices and Masala',
  'Rice and Grains',
  'Coconut Products',
  'Banana Products',
  'Vegetables',
  'Fruits',
  'Seafood and Dry Fish',
  'Traditional Snacks',
  'Handicrafts',
  'Handloom and Textiles',
  'Honey and Natural Products',
  'Dairy and Homemade Products',
];

const KERALA_DISTRICTS = [
  'Thiruvananthapuram',
  'Kollam',
  'Pathanamthitta',
  'Alappuzha',
  'Kottayam',
  'Idukki',
  'Ernakulam',
  'Thrissur',
  'Palakkad',
  'Malappuram',
  'Kozhikode',
  'Wayanad',
  'Kannur',
  'Kasaragod',
];

const PRODUCT_CATEGORIES = [
  'Grains & Millets',
  'Fresh Produce',
  'Handloom',
  'Handicrafts',
  'Dairy Products',
  'Homemade Products',
  'Honey & Natural Products',
  'Spices and Masala',
  'Rice and Grains',
  'Coconut Products',
  'Banana Products',
  'Vegetables',
  'Fruits',
  'Seafood and Dry Fish',
  'Traditional Snacks',
  'Handloom and Textiles',
  'Honey and Natural Products',
  'Dairy and Homemade Products',
  'Other',
];

const PRODUCT_UNITS = [
  'kg',
  'g',
  'litre',
  'ml',
  'piece',
  'packet',
  'dozen',
  'Kilogram',
  'Gram',
  'Litre',
  'Millilitre',
  'Piece',
  'Pack',
  'Dozen',
];

const LISTING_STATUSES = ['DRAFT', 'PUBLISHED', 'UNAVAILABLE'];
const MODERATION_STATUSES = ['PENDING', 'APPROVED', 'REJECTED', 'REMOVED'];

const moderationHistorySchema = new mongoose.Schema(
  {
    actorId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: true,
    },
    actorName: {
      type: String,
      trim: true,
      default: 'Administrator',
    },
    action: {
      type: String,
      enum: ['SUBMITTED', 'APPROVED', 'REJECTED', 'REMOVED'],
      required: true,
    },
    reason: {
      type: String,
      trim: true,
      maxlength: 500,
      default: '',
    },
    timestamp: {
      type: Date,
      default: Date.now,
    },
  },
  { _id: false }
);

const productSchema = new mongoose.Schema(
  {
    sellerId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      required: [true, 'Seller ID is required.'],
      index: true,
    },
    name: {
      type: String,
      required: [true, 'Product name is required.'],
      trim: true,
      minlength: [2, 'Product name must be at least 2 characters.'],
      maxlength: [140, 'Product name cannot exceed 140 characters.'],
    },
    description: {
      type: String,
      required: [true, 'Product description is required.'],
      trim: true,
      minlength: [10, 'Product description must be at least 10 characters.'],
      maxlength: [2000, 'Product description cannot exceed 2000 characters.'],
    },
    category: {
      type: String,
      required: [true, 'Category is required.'],
      enum: PRODUCT_CATEGORIES,
      index: true,
    },
    price: {
      type: Number,
      required: [true, 'Price is required.'],
      min: [0, 'Price cannot be negative.'],
      index: true,
    },
    quantity: {
      type: Number,
      required: [true, 'Stock quantity is required.'],
      min: [0, 'Stock quantity cannot be negative.'],
      validate: {
        validator: Number.isInteger,
        message: 'Quantity must be a whole number.',
      },
    },
    unit: {
      type: String,
      required: [true, 'Unit is required.'],
      enum: PRODUCT_UNITS,
    },
    images: {
      type: [String],
      default: [],
    },
    location: {
      type: String,
      required: [true, 'Seller location is required.'],
      trim: true,
      maxlength: 120,
      index: true,
    },
    district: {
      type: String,
      trim: true,
      maxlength: 120,
      default: '',
      index: true,
    },
    isDemoListing: {
      type: Boolean,
      default: false,
      index: true,
    },
    seedKey: {
      type: String,
      trim: true,
      default: undefined,
    },
    barterAvailable: {
      type: Boolean,
      default: false,
      index: true,
    },
    barterPreferences: {
      type: String,
      trim: true,
      maxlength: 300,
      default: '',
    },
    barterPreferredCategories: {
      type: [String],
      default: [],
    },
    barterPreferredItems: {
      type: String,
      trim: true,
      maxlength: 300,
      default: '',
    },
    barterPartialCashAllowed: {
      type: Boolean,
      default: true,
    },
    isBarterOnly: {
      type: Boolean,
      default: false,
      index: true,
    },
    rating: {
      type: Number,
      default: 4.8,
      min: 0,
      max: 5,
    },
    reviewCount: {
      type: Number,
      default: 0,
      min: 0,
    },
    listingStatus: {
      type: String,
      enum: LISTING_STATUSES,
      default: 'DRAFT',
      index: true,
    },
    moderationStatus: {
      type: String,
      enum: MODERATION_STATUSES,
      default: 'APPROVED',
      index: true,
    },
    moderationReason: {
      type: String,
      trim: true,
      maxlength: 500,
      default: '',
    },
    moderatedBy: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      default: null,
    },
    moderatedAt: {
      type: Date,
      default: null,
    },
    moderationHistory: {
      type: [moderationHistorySchema],
      default: [],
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

productSchema.index({ name: 'text', description: 'text', location: 'text' });
productSchema.index({ listingStatus: 1, moderationStatus: 1, isBarterOnly: 1, reviewCount: -1, rating: -1, createdAt: -1 });
productSchema.index({ listingStatus: 1, moderationStatus: 1, isBarterOnly: 1, category: 1, price: 1 });
productSchema.index({ listingStatus: 1, moderationStatus: 1, isBarterOnly: 1, price: 1, createdAt: -1 });
productSchema.index({ listingStatus: 1, moderationStatus: 1, isBarterOnly: 1, rating: -1, reviewCount: -1 });
productSchema.index({ listingStatus: 1, moderationStatus: 1, isBarterOnly: 1, createdAt: -1 });
productSchema.index({ listingStatus: 1, barterAvailable: 1, createdAt: -1, quantity: 1 });
productSchema.index({ listingStatus: 1, barterAvailable: 1, reviewCount: -1, createdAt: -1, quantity: 1 });
productSchema.index({ sellerId: 1, listingStatus: 1, updatedAt: -1 });
productSchema.index({ sellerId: 1, createdAt: -1 });
productSchema.index({ createdAt: -1 });
productSchema.index({ moderationStatus: 1, createdAt: -1 });
productSchema.index({ district: 1, listingStatus: 1, moderationStatus: 1 });
productSchema.index({ seedKey: 1 }, { unique: true, sparse: true });

const Product = mongoose.model('Product', productSchema);

module.exports = {
  Product,
  PRODUCT_CATEGORIES,
  KERALA_PRODUCT_CATEGORIES,
  KERALA_DISTRICTS,
  PRODUCT_UNITS,
  LISTING_STATUSES,
  MODERATION_STATUSES,
};
