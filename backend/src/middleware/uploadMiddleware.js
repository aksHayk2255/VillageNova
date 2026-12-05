const multer = require('multer');
const AppError = require('../utils/AppError');

const ALLOWED_MIME_TYPES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
]);

const MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024; // 5 MB
const MAX_IMAGES_PER_REQUEST = 5;

const storage = multer.memoryStorage();

const uploadProductImages = multer({
  storage,
  limits: {
    fileSize: MAX_FILE_SIZE_BYTES,
    files: MAX_IMAGES_PER_REQUEST,
  },
  fileFilter(_req, file, cb) {
    if (!ALLOWED_MIME_TYPES.has(file.mimetype)) {
      return cb(
        new AppError(
          'Unsupported file type. Only JPEG, PNG, and WebP images are allowed.',
          400
        )
      );
    }
    return cb(null, true);
  },
}).array('images', MAX_IMAGES_PER_REQUEST);

const uploadSingleAiImage = multer({
  storage,
  limits: {
    fileSize: MAX_FILE_SIZE_BYTES,
    files: 1,
  },
  fileFilter(_req, file, cb) {
    if (!ALLOWED_MIME_TYPES.has(file.mimetype)) {
      return cb(
        new AppError(
          'Unsupported file type. Only JPEG, PNG, and WebP images are allowed.',
          400
        )
      );
    }
    return cb(null, true);
  },
}).single('image');

const MAGIC_SIGNATURES = {
  jpeg: (buf) => buf.length >= 3 && buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff,
  png: (buf) =>
    buf.length >= 4 && buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47,
  webp: (buf) =>
    buf.length >= 12 &&
    buf.toString('ascii', 0, 4) === 'RIFF' &&
    buf.toString('ascii', 8, 12) === 'WEBP',
};

function hasValidImageMagicBytes(file) {
  const buf = file?.buffer;
  if (!Buffer.isBuffer(buf) || buf.length < 3) return false;
  return MAGIC_SIGNATURES.jpeg(buf) || MAGIC_SIGNATURES.png(buf) || MAGIC_SIGNATURES.webp(buf);
}

function assertValidImageBuffers(input) {
  const files = Array.isArray(input) ? input : input ? [input] : [];
  for (const file of files) {
    if (!hasValidImageMagicBytes(file)) {
      throw new AppError(
        'Invalid or corrupted image file. Only valid JPEG, PNG, and WebP images are accepted.',
        400
      );
    }
  }
}

module.exports = {
  uploadProductImages,
  uploadSingleAiImage,
  assertValidImageBuffers,
  hasValidImageMagicBytes,
  ALLOWED_MIME_TYPES,
  MAX_FILE_SIZE_BYTES,
  MAX_IMAGES_PER_REQUEST,
};
