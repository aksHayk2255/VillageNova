const jwt = require('jsonwebtoken');
const { env } = require('../config/env');
const { User, PUBLIC_REGISTRATION_ROLES } = require('../models/User');
const AppError = require('../utils/AppError');
const {
  isValidEmail,
  isValidMobileNumber,
  normalizeMobileNumber,
  maybeSelect,
} = require('../utils/validators');
const { isValidLanguageCode } = require('../utils/multilingualSearch');

function signJwtToken(user) {
  if (!env.jwtSecret) {
    throw new AppError('JWT_SECRET is not configured on the server.', 500);
  }
  return jwt.sign(
    {
      sub: String(user.id || user._id),
      role: user.role,
    },
    env.jwtSecret,
    { expiresIn: env.jwtExpiresIn }
  );
}

function toSafeUser(userDoc) {
  if (!userDoc) return null;
  if (typeof userDoc.toJSON === 'function') {
    return userDoc.toJSON();
  }
  const { password, __v, _id, ...rest } = userDoc;
  return {
    id: String(rest.id || _id),
    ...rest,
  };
}

function createAuthService(userModel = User, { notificationService = null } = {}) {
  return {
    async register(payload) {
      const {
        fullName = '',
        email = '',
        mobileNumber = '',
        identifier = '',
        village = '',
        district = '',
        password = '',
        role = 'CUSTOMER',
      } = payload || {};

      if (role === 'ADMIN') {
        throw new AppError('Public registration as ADMIN is not permitted.', 403);
      }
      if (!PUBLIC_REGISTRATION_ROLES.includes(role)) {
        throw new AppError('Role must be CUSTOMER or SELLER.', 400);
      }

      if (!String(fullName).trim() || String(fullName).trim().length < 2) {
        throw new AppError('Full name must be at least 2 characters.', 400);
      }
      if (!String(village).trim()) {
        throw new AppError('Village / Gram Panchayat is required.', 400);
      }
      if (!String(district).trim()) {
        throw new AppError('District is required.', 400);
      }
      if (!password || String(password).length < 6) {
        throw new AppError('Password must be at least 6 characters.', 400);
      }
      if (String(password).length > 128) {
        throw new AppError('Password cannot exceed 128 characters.', 400);
      }

      let resolvedEmail = String(email || '').trim().toLowerCase();
      let resolvedMobile = normalizeMobileNumber(mobileNumber);

      if (identifier && !resolvedEmail && !resolvedMobile) {
        const trimmedId = String(identifier).trim();
        if (isValidEmail(trimmedId)) {
          resolvedEmail = trimmedId.toLowerCase();
        } else if (isValidMobileNumber(trimmedId)) {
          resolvedMobile = normalizeMobileNumber(trimmedId);
        } else {
          throw new AppError('Enter a valid email address or mobile number.', 400);
        }
      }

      if (!resolvedEmail && !resolvedMobile) {
        throw new AppError('Either email or mobileNumber is required.', 400);
      }
      if (resolvedEmail && !isValidEmail(resolvedEmail)) {
        throw new AppError('Invalid email address format.', 400);
      }
      if (resolvedMobile && !isValidMobileNumber(resolvedMobile)) {
        throw new AppError('Invalid mobile number format.', 400);
      }

      const duplicateChecks = [];
      if (resolvedEmail) duplicateChecks.push({ email: resolvedEmail });
      if (resolvedMobile) duplicateChecks.push({ mobileNumber: resolvedMobile });

      const existing = await maybeSelect(userModel.findOne({ $or: duplicateChecks }), '_id');
      if (existing) {
        throw new AppError('An account with this email or mobile number already exists.', 409);
      }

      const userData = {
        fullName: String(fullName).trim(),
        village: String(village).trim(),
        district: String(district).trim(),
        password: String(password),
        role,
      };
      if (resolvedEmail) userData.email = resolvedEmail;
      if (resolvedMobile) userData.mobileNumber = resolvedMobile;

      const user = await userModel.create(userData);
      const token = signJwtToken(user);

      if (
        role === 'SELLER' &&
        notificationService &&
        typeof notificationService.notifyAdmins === 'function'
      ) {
        await notificationService
          .notifyAdmins({
            type: 'ADMIN_NEW_SELLER',
            title: 'New Seller Registration',
            message: `${userData.fullName} (${userData.village}, ${userData.district}) registered as a seller.`,
            targetUserId: user._id || user.id,
          })
          .catch(() => {});
      }

      return {
        token,
        user: toSafeUser(user),
      };
    },

    async login(payload) {
      const { identifier = '', email = '', mobileNumber = '', password = '' } = payload || {};
      const rawIdentifier = String(identifier || email || mobileNumber).trim();

      if (!rawIdentifier || !password || String(password).length > 128) {
        throw new AppError('Email/mobile number and password are required.', 400);
      }

      const query = isValidEmail(rawIdentifier)
        ? { email: rawIdentifier.toLowerCase() }
        : { mobileNumber: normalizeMobileNumber(rawIdentifier) };

      const user = await userModel.findOne(query).select('+password');
      if (!user) {
        throw new AppError('Invalid credentials.', 401);
      }

      const matches = await user.comparePassword(String(password));
      if (!matches) {
        throw new AppError('Invalid credentials.', 401);
      }
      if (!user.isActive) {
        throw new AppError('This account is deactivated.', 403);
      }

      const token = signJwtToken(user);
      return {
        token,
        user: toSafeUser(user),
      };
    },

    getCurrentUser(userDoc) {
      return toSafeUser(userDoc);
    },

    async updatePreferences(userDoc, payload = {}) {
      if (!userDoc) {
        throw new AppError('Authentication required.', 401);
      }

      const updates = {};
      if (payload.preferredLanguage !== undefined) {
        const lang = String(payload.preferredLanguage || '').trim().toLowerCase();
        if (!isValidLanguageCode(lang)) {
          throw new AppError(
            'Unsupported language. Supported languages: en, ml, hi, ta, kn, te.',
            400
          );
        }
        updates.preferredLanguage = lang;
      }
      if (payload.voiceInputEnabled !== undefined) {
        updates.voiceInputEnabled = Boolean(payload.voiceInputEnabled);
      }
      if (payload.ttsEnabled !== undefined) {
        updates.ttsEnabled = Boolean(payload.ttsEnabled);
      }

      Object.assign(userDoc, updates);
      if (typeof userDoc.save === 'function') {
        await userDoc.save();
        return toSafeUser(userDoc);
      }
      if (typeof userModel.findByIdAndUpdate === 'function') {
        const updated = await userModel.findByIdAndUpdate(
          userDoc._id || userDoc.id,
          { $set: updates },
          { new: true }
        );
        return toSafeUser(updated || userDoc);
      }
      return toSafeUser(userDoc);
    },
  };
}

module.exports = {
  createAuthService,
  signJwtToken,
  toSafeUser,
};
