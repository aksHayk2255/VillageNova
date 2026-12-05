const express = require('express');

function createNotificationRoutes({ notificationController, authenticate }) {
  const router = express.Router();

  router.use(authenticate);

  router.get('/', notificationController.listMine);
  router.patch('/read-all', notificationController.markAllRead);
  router.patch('/:id/read', notificationController.markRead);

  return router;
}

module.exports = {
  createNotificationRoutes,
};
