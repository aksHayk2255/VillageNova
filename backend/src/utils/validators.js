const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
const PHONE_ALLOWED_REGEX = /^\+?[0-9\s-]{10,16}$/;

function isValidEmail(value) {
  return typeof value === 'string' && EMAIL_REGEX.test(value.trim());
}

function isValidMobileNumber(value) {
  if (typeof value !== 'string') return false;
  const trimmed = value.trim();
  if (!PHONE_ALLOWED_REGEX.test(trimmed)) return false;
  const digits = trimmed.replace(/\D/g, '');
  return digits.length >= 10 && digits.length <= 15;
}

function normalizeMobileNumber(value) {
  if (!value || typeof value !== 'string') return '';
  return value.trim().replace(/\s+/g, ' ');
}

function isValidObjectId(id) {
  return typeof id === 'string' && /^[a-fA-F0-9]{24}$/.test(id);
}

function escapeRegex(value) {
  return String(value || '').replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function isSafeImageUrl(value) {
  if (typeof value !== 'string') return false;
  const trimmed = value.trim();
  if (!trimmed || trimmed.length > 1000) return false;
  if (trimmed.startsWith('/images/') && !trimmed.includes('..') && !trimmed.includes('\\')) {
    return /^\/images\/[a-zA-Z0-9/_.-]+$/.test(trimmed);
  }
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch (_err) {
    return false;
  }
}

function maybeSelect(query, projection) {
  if (query && typeof query.select === 'function') {
    return query.select(projection);
  }
  return query;
}

function maybeLean(query) {
  if (query && typeof query.lean === 'function') {
    return query.lean();
  }
  return query;
}

function toPlainDoc(doc) {
  if (!doc) return null;
  if (typeof doc.toJSON === 'function') {
    return doc.toJSON();
  }
  const obj = { ...doc };
  if (obj.id === undefined && obj._id !== undefined) {
    obj.id = String(obj._id);
  }
  delete obj._id;
  delete obj.__v;
  return obj;
}

module.exports = {
  isValidEmail,
  isValidMobileNumber,
  normalizeMobileNumber,
  isValidObjectId,
  escapeRegex,
  isSafeImageUrl,
  maybeSelect,
  maybeLean,
  toPlainDoc,
};
