function createNotificationController(notificationService) {
  return {
    async listMine(req, res, next) {
      try {
        const result = await notificationService.listForUser(req.user._id || req.user.id);
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async markRead(req, res, next) {
      try {
        const notification = await notificationService.markAsRead(
          req.params.id,
          req.user._id || req.user.id
        );
        return res.status(200).json({
          success: true,
          data: { notification },
        });
      } catch (err) {
        return next(err);
      }
    },

    async markAllRead(req, res, next) {
      try {
        await notificationService.markAllAsRead(req.user._id || req.user.id);
        return res.status(200).json({
          success: true,
          message: 'All notifications marked as read.',
        });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = {
  createNotificationController,
};
