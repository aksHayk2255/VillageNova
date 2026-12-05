const mongoose = require('mongoose');
const bcrypt = require('bcrypt');
const { isValidEmail, isValidMobileNumber } = require('../utils/validators');

const USER_ROLES = ['CUSTOMER', 'SELLER', 'ADMIN'];
const PUBLIC_REGISTRATION_ROLES = ['CUSTOMER', 'SELLER'];
const SUPPORTED_USER_LANGUAGES = ['en', 'ml', 'hi', 'ta', 'kn', 'te'];

const userSchema = new mongoose.Schema(
  {
    fullName: {
      type: String,
      required: [true, 'Full name is required.'],
      trim: true,
      minlength: [2, 'Full name must be at least 2 characters.'],
      maxlength: [100, 'Full name cannot exceed 100 characters.'],
    },
    email: {
      type: String,
      trim: true,
      lowercase: true,
      sparse: true,
      unique: true,
      validate: {
        validator(val) {
          return !val || isValidEmail(val);
        },
        message: 'Invalid email address format.',
      },
    },
    mobileNumber: {
      type: String,
      trim: true,
      sparse: true,
      unique: true,
      validate: {
        validator(val) {
          return !val || isValidMobileNumber(val);
        },
        message: 'Invalid mobile number format.',
      },
    },
    village: {
      type: String,
      required: [true, 'Village / Gram Panchayat is required.'],
      trim: true,
      maxlength: 120,
    },
    district: {
      type: String,
      required: [true, 'District is required.'],
      trim: true,
      maxlength: 120,
    },
    password: {
      type: String,
      required: [true, 'Password is required.'],
      minlength: [6, 'Password must be at least 6 characters.'],
      select: false,
    },
    role: {
      type: String,
      enum: USER_ROLES,
      default: 'CUSTOMER',
      required: true,
    },
    profileImage: {
      type: String,
      default: '',
    },
    preferredLanguage: {
      type: String,
      enum: SUPPORTED_USER_LANGUAGES,
      default: 'en',
    },
    voiceInputEnabled: {
      type: Boolean,
      default: true,
    },
    ttsEnabled: {
      type: Boolean,
      default: false,
    },
    isActive: {
      type: Boolean,
      default: true,
    },
    suspendedAt: {
      type: Date,
      default: null,
    },
    suspendedBy: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      default: null,
    },
    suspensionReason: {
      type: String,
      trim: true,
      maxlength: 500,
      default: '',
    },
  },
  {
    timestamps: true,
    toJSON: {
      transform(_doc, ret) {
        ret.id = String(ret._id);
        delete ret._id;
        delete ret.__v;
        delete ret.password;
        return ret;
      },
    },
  }
);

userSchema.pre('validate', function ensureContactPresent(next) {
  if (!this.email && !this.mobileNumber) {
    this.invalidate('email', 'Either email or mobile number is required.');
  }
  next();
});

userSchema.pre('save', async function hashPasswordIfModified(next) {
  if (!this.isModified('password')) return next();
  const salt = await bcrypt.genSalt(10);
  this.password = await bcrypt.hash(this.password, salt);
  next();
});

userSchema.methods.comparePassword = function comparePassword(candidatePassword) {
  return bcrypt.compare(candidatePassword, this.password);
};

userSchema.index({ role: 1, isActive: 1 });
userSchema.index({ createdAt: -1 });
userSchema.index({ district: 1, createdAt: -1 });

const User = mongoose.model('User', userSchema);

module.exports = {
  User,
  USER_ROLES,
  PUBLIC_REGISTRATION_ROLES,
};
