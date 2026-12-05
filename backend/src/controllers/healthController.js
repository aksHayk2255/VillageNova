function getHealth(_req, res) {
  return res.status(200).json({
    success: true,
    message: 'VillageNova API is running',
  });
}

module.exports = {
  getHealth,
};
