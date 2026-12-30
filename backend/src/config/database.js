const mongoose = require('mongoose');
const { env } = require('./env');

let listenersRegistered = false;

function registerConnectionListeners() {
  if (listenersRegistered) return;
  listenersRegistered = true;

  mongoose.connection.on('connected', () => {
    const dbName = mongoose.connection.name || 'unknown';
    console.log(`[VillageNova] MongoDB connected (db=${dbName})`);
  });

  mongoose.connection.on('disconnected', () => {
    if (process.env.NODE_ENV !== 'test') {
      console.warn('[VillageNova] MongoDB disconnected.');
    }
  });

  mongoose.connection.on('error', (err) => {
    console.error('[VillageNova] MongoDB connection error:', err.message);
  });
}

function classifyConnectionError(err) {
  const msg = String(err?.message || 'Unknown MongoDB connection failure.');
  if (/authentication failed|bad auth/i.test(msg)) {
    return new Error(
      'MongoDB authentication failed. Verify the database username and password in MONGODB_URI (and URL-encode special characters).'
    );
  }
  if (/ENOTFOUND|querySrv/i.test(msg)) {
    return new Error(
      'MongoDB DNS/SRV lookup failed. Verify the Atlas cluster hostname in MONGODB_URI.'
    );
  }
  if (/ServerSelectionError|timed out|ECONNREFUSED|whitelist|IP/i.test(msg)) {
    return new Error(
      'Could not reach MongoDB server. Verify MONGODB_URI and ensure this host IP is allowed in MongoDB Atlas Network Access.'
    );
  }
  return new Error(`MongoDB connection failed: ${msg}`);
}

async function connectDatabase(uri = env.mongodbUri) {
  if (!uri) {
    throw new Error('MONGODB_URI is not configured.');
  }

  mongoose.set('strictQuery', true);
  registerConnectionListeners();

  try {
    await mongoose.connect(uri, {
      serverSelectionTimeoutMS: 10000,
      socketTimeoutMS: 45000,
      maxPoolSize: 10,
    });
    return mongoose.connection;
  } catch (err) {
    throw classifyConnectionError(err);
  }
}

async function disconnectDatabase() {
  if (mongoose.connection.readyState !== 0) {
    await mongoose.disconnect();
  }
}

module.exports = {
  connectDatabase,
  disconnectDatabase,
};
