const cloudinary = require('cloudinary').v2;
const { env, isCloudinaryConfigured } = require('./env');

function configureCloudinary() {
  if (!isCloudinaryConfigured()) {
    return false;
  }

  cloudinary.config({
    cloud_name: env.cloudinary.cloudName,
    api_key: env.cloudinary.apiKey,
    api_secret: env.cloudinary.apiSecret,
    secure: true,
  });

  return true;
}

module.exports = {
  cloudinary,
  configureCloudinary,
};
