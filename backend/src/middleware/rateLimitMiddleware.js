const rateLimit = require('express-rate-limit');

const authRateLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 30,
  standardHeaders: true,
  legacyHeaders: false,
  skip: () => process.env.NODE_ENV === 'test',
  message: {
    success: false,
    message: 'Too many authentication attempts. Please try again later.',
  },
});

function createAiRateLimiter({
  windowMs = 15 * 60 * 1000,
  max = 30,
  skip = () => process.env.NODE_ENV === 'test',
} = {}) {
  return rateLimit({
    windowMs,
    max,
    standardHeaders: true,
    legacyHeaders: false,
    skip,
    keyGenerator: (req) => (req.user && req.user._id ? String(req.user._id) : req.ip),
    message: {
      success: false,
      message: 'Too many AI requests. Please wait a moment before trying again.',
    },
  });
}

const aiRateLimiter = createAiRateLimiter();

const writeRateLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 120,
  standardHeaders: true,
  legacyHeaders: false,
  skip: () => process.env.NODE_ENV === 'test',
  keyGenerator: (req) => (req.user && req.user._id ? String(req.user._id) : req.ip),
  message: {
    success: false,
    message: 'Too many requests. Please slow down and try again shortly.',
  },
});

module.exports = {
  authRateLimiter,
  aiRateLimiter,
  writeRateLimiter,
  createAiRateLimiter,
};
