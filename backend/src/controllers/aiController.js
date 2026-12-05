const { assertValidImageBuffers } = require('../middleware/uploadMiddleware');

function createAiController(aiService) {
  return {
    async generateDescription(req, res, next) {
      try {
        const result = await aiService.generateProductDescription(req.body);
        return res.status(200).json({
          success: true,
          message: 'AI product description generated.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async chat(req, res, next) {
      try {
        const result = await aiService.chatWithAssistant({
          message: req.body?.message,
          history: req.body?.history,
          targetLanguage: req.body?.targetLanguage || req.user?.preferredLanguage || 'en',
        });
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async translate(req, res, next) {
      try {
        const result = await aiService.translateText({
          text: req.body?.text,
          targetLanguage: req.body?.targetLanguage,
        });
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async recommendations(req, res, next) {
      try {
        const userId = req.user ? req.user._id || req.user.id : undefined;
        const userVillage = req.query?.location || req.user?.village || '';
        const result = await aiService.getRecommendations({
          userId,
          userVillage,
          recentProductIds: req.query?.recentProductIds,
          recentCategories: req.query?.recentCategories,
          searchQueries: req.query?.searchQueries,
        });
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async analyzeProductImage(req, res, next) {
      try {
        assertValidImageBuffers(req.file);
        const result = await aiService.analyzeProductImage({
          file: req.file,
          productName: req.body?.productName,
          category: req.body?.category,
        });
        return res.status(200).json({
          success: true,
          message: 'Visual assessment completed.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = {
  createAiController,
};
