function createAuthController(authService) {
  return {
    async register(req, res, next) {
      try {
        const result = await authService.register(req.body);
        return res.status(201).json({
          success: true,
          message: 'Account registered successfully.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async login(req, res, next) {
      try {
        const result = await authService.login(req.body);
        return res.status(200).json({
          success: true,
          message: 'Login successful.',
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async getMe(req, res, next) {
      try {
        const user = authService.getCurrentUser(req.user);
        return res.status(200).json({
          success: true,
          data: { user },
        });
      } catch (err) {
        return next(err);
      }
    },

    async updatePreferences(req, res, next) {
      try {
        const user = await authService.updatePreferences(req.user, req.body);
        return res.status(200).json({
          success: true,
          message: 'Language and voice preferences saved.',
          data: { user },
        });
      } catch (err) {
        return next(err);
      }
    },

    async logout(_req, res) {
      return res.status(200).json({
        success: true,
        message: 'Logged out successfully.',
      });
    },
  };
}

module.exports = {
  createAuthController,
};
