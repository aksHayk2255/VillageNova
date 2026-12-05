function createAnalyticsController(analyticsService) {
  return {
    async overview(req, res, next) {
      try {
        const data = await analyticsService.getOverview(req.user);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async demandForecast(req, res, next) {
      try {
        const data = await analyticsService.getDemandForecast(req.user);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async stockRecommendations(req, res, next) {
      try {
        const data = await analyticsService.getStockRecommendations(req.user);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async aiRecommendations(req, res, next) {
      try {
        const data = await analyticsService.getAiRecommendations(req.user);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = { createAnalyticsController };
