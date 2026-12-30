const mongoose = require('mongoose');

function getHealth(_req, res) {
  return res.status(200).json({
    success: true,
    message: 'VillageNova API is running',
  });
}

function getReadiness(_req, res) {
  const readyState = mongoose.connection.readyState;
  const dbReady = readyState === 1;
  const statusMap = {
    0: 'disconnected',
    1: 'connected',
    2: 'connecting',
    3: 'disconnecting',
  };

  return res.status(dbReady ? 200 : 503).json({
    success: dbReady,
    message: dbReady ? 'VillageNova API is ready' : 'Database connection is not ready',
    database: statusMap[readyState] || 'unknown',
    uptimeSeconds: Math.floor(process.uptime()),
  });
}

module.exports = {
  getHealth,
  getReadiness,
};
