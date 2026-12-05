const multer = require('multer');
const AppError = require('../utils/AppError');

function notFoundHandler(req, _res, next) {
  next(new AppError(`Route not found: ${req.method} ${req.originalUrl}`, 404));
}

function errorHandler(err, _req, res, _next) {
  let statusCode = err.statusCode || 500;
  let message = err.message || 'Internal server error.';
  let details = err.details;

  if (err instanceof multer.MulterError) {
    statusCode = 400;
    if (err.code === 'LIMIT_FILE_SIZE') {
      message = 'Image size exceeds the 5 MB limit per file.';
    } else if (err.code === 'LIMIT_FILE_COUNT') {
      message = 'You can upload up to 5 images per product.';
    } else {
      message = err.message;
    }
  } else if (err.name === 'ValidationError') {
    statusCode = 400;
    const errors = Object.values(err.errors || {}).map((e) => e.message);
    message = errors[0] || 'Validation failed.';
    details = errors;
  } else if (err.code === 11000) {
    statusCode = 409;
    const duplicateField = Object.keys(err.keyPattern || {})[0] || 'identifier';
    message = `An account with this ${duplicateField} already exists.`;
  } else if (err.name === 'CastError') {
    statusCode = 400;
    message = `Invalid ${err.path || 'identifier'} format.`;
  }

  if (statusCode >= 500 && process.env.NODE_ENV !== 'test') {
    console.error('[VillageNova API Error]', err);
    if (!err.isOperational) {
      message = 'Internal server error.';
      details = undefined;
    }
  }

  const payload = {
    success: false,
    message,
  };
  if (details) {
    payload.details = details;
  }

  return res.status(statusCode).json(payload);
}

module.exports = {
  notFoundHandler,
  errorHandler,
};
