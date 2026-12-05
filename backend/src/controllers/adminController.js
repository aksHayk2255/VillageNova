function createAdminController(adminService, notificationService = null) {
  return {
    async getDashboard(req, res, next) {
      try {
        const data = await adminService.getDashboardOverview(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async listUsers(req, res, next) {
      try {
        const data = await adminService.listUsers(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async getUserDetails(req, res, next) {
      try {
        const data = await adminService.getUserDetails(req.params.id);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async updateUserStatus(req, res, next) {
      try {
        const data = await adminService.updateUserAccountStatus(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: data.user.isActive
            ? 'User account activated.'
            : 'User account suspended.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async listProducts(req, res, next) {
      try {
        const data = await adminService.listProductsForModeration(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async approveProduct(req, res, next) {
      try {
        const data = await adminService.moderateProduct(
          req.params.id,
          req.user,
          'APPROVED',
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Product listing approved.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async rejectProduct(req, res, next) {
      try {
        const data = await adminService.moderateProduct(
          req.params.id,
          req.user,
          'REJECTED',
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Product listing rejected.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async removeProduct(req, res, next) {
      try {
        const data = await adminService.moderateProduct(
          req.params.id,
          req.user,
          'REMOVED',
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Product listing removed.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async listOrders(req, res, next) {
      try {
        const data = await adminService.listOrders(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async listBarter(req, res, next) {
      try {
        const data = await adminService.listBarterRequests(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async addBarterNote(req, res, next) {
      try {
        const data = await adminService.addBarterAdminNote(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Administrative note added.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async resolveBarterDispute(req, res, next) {
      try {
        const data = await adminService.resolveBarterDispute(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Barter dispute resolved.',
          data,
        });
      } catch (err) {
        return next(err);
      }
    },

    async getAnalytics(req, res, next) {
      try {
        const data = await adminService.getAnalyticsReports(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async exportReport(req, res, next) {
      try {
        const { filename, csv } = await adminService.exportCsvReport(req.query);
        const safeFilename = String(filename || 'villagenova-report.csv').replace(/[^a-zA-Z0-9._-]/g, '_');
        res.setHeader('Content-Type', 'text/csv; charset=utf-8');
        res.setHeader('Content-Disposition', `attachment; filename="${safeFilename}"`);
        return res.status(200).send(csv);
      } catch (err) {
        return next(err);
      }
    },

    async listNotifications(req, res, next) {
      try {
        if (!notificationService) {
          return res.status(200).json({ success: true, data: { notifications: [], unreadCount: 0 } });
        }
        const data = await notificationService.listForUser(req.user._id || req.user.id);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },

    async listAuditLogs(req, res, next) {
      try {
        const data = await adminService.listAuditLogs(req.query);
        return res.status(200).json({ success: true, data });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = { createAdminController };
