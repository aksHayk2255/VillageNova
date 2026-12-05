const { cloudinary, configureCloudinary } = require('../config/cloudinary');
const { env, isCloudinaryConfigured } = require('../config/env');
const AppError = require('../utils/AppError');

function extractPublicIdFromUrl(imageUrl) {
  if (!imageUrl || typeof imageUrl !== 'string') return null;
  try {
    const parsed = new URL(imageUrl);
    if (parsed.protocol !== 'https:') return null;
    const host = parsed.hostname.toLowerCase();
    if (host !== 'res.cloudinary.com' && !host.endsWith('.cloudinary.com')) return null;
    const marker = '/upload/';
    const idx = parsed.pathname.indexOf(marker);
    if (idx === -1) return null;
    let rest = parsed.pathname.slice(idx + marker.length);
    rest = rest.replace(/^v\d+\//, '');
    const lastDot = rest.lastIndexOf('.');
    return lastDot > 0 ? rest.slice(0, lastDot) : rest;
  } catch (_err) {
    return null;
  }
}

function uploadBufferToCloudinary(buffer, folder = env.cloudinary.folder) {
  if (!isCloudinaryConfigured()) {
    return Promise.reject(
      new AppError(
        'Cloudinary is not configured. Set CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET.',
        503
      )
    );
  }
  configureCloudinary();

  return new Promise((resolve, reject) => {
    const stream = cloudinary.uploader.upload_stream(
      {
        folder,
        resource_type: 'image',
      },
      (error, result) => {
        if (error) {
          return reject(new AppError('Image upload failed. Please try again.', 502));
        }
        return resolve({
          url: result.secure_url,
          publicId: result.public_id,
        });
      }
    );
    stream.end(buffer);
  });
}

async function uploadProductImages(files = []) {
  if (!files || files.length === 0) return [];
  const uploaded = await Promise.all(
    files.map((file) => uploadBufferToCloudinary(file.buffer))
  );
  return uploaded.map((item) => item.url);
}

async function deleteImageByUrl(imageUrl) {
  const publicId = extractPublicIdFromUrl(imageUrl);
  if (!publicId || !isCloudinaryConfigured()) return false;
  configureCloudinary();
  await cloudinary.uploader.destroy(publicId, { resource_type: 'image' });
  return true;
}

async function deleteImagesByUrls(imageUrls = []) {
  await Promise.all(
    (imageUrls || []).map((url) =>
      deleteImageByUrl(url).catch(() => false)
    )
  );
}

module.exports = {
  uploadProductImages,
  deleteImageByUrl,
  deleteImagesByUrls,
  extractPublicIdFromUrl,
};
