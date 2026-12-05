const jwt = require('jsonwebtoken');
const { env } = require('../config/env');
const { User } = require('../models/User');
const AppError = require('../utils/AppError');

/**
 * Extracts and verifies JWT Bearer token, attaching the active user to req.user.
 */
function createAuthMiddleware(userModel = User) {
  return async function authenticate(req, _res, next) {
    try {
      const authHeader = req.headers.authorization || '';
      if (!authHeader.startsWith('Bearer ')) {
        return next(new AppError('Authentication required. Missing Bearer token.', 401));
      }

      const token = authHeader.slice(7).trim();
      if (!token) {
        return next(new AppError('Authentication required. Empty token.', 401));
      }

      let payload;
      try {
        payload = jwt.verify(token, env.jwtSecret, { algorithms: ['HS256'] });
      } catch (_err) {
        return next(new AppError('Invalid or expired authentication token.', 401));
      }

      const user = await userModel.findById(payload.sub);
      if (!user || !user.isActive) {
        return next(new AppError('Account not found or inactive.', 401));
      }

      req.user = user;
      return next();
    } catch (err) {
      return next(err);
    }
  };
}

/**
 * Optional auth middleware for public endpoints that behave slightly differently
 * when an authenticated seller inspects their own draft product.
 */
function createOptionalAuthMiddleware(userModel = User) {
  return async function optionalAuthenticate(req, _res, next) {
    try {
      const authHeader = req.headers.authorization || '';
      if (!authHeader.startsWith('Bearer ')) return next();
      const token = authHeader.slice(7).trim();
      if (!token) return next();

      try {
        const payload = jwt.verify(token, env.jwtSecret, { algorithms: ['HS256'] });
        const user = await userModel.findById(payload.sub);
        if (user && user.isActive) {
          req.user = user;
        }
      } catch (_err) {
        // Ignore invalid optional tokens on public endpoints
      }
      return next();
    } catch (err) {
      return next(err);
    }
  };
}

module.exports = {
  authenticate: createAuthMiddleware(),
  optionalAuthenticate: createOptionalAuthMiddleware(),
  createAuthMiddleware,
  createOptionalAuthMiddleware,
};
