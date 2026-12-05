const { assertValidImageBuffers } = require('../middleware/uploadMiddleware');

function createBarterController(barterService) {
  return {
    async listBarterProducts(req, res, next) {
      try {
        const result = await barterService.listBarterProducts(req.query);
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async listMyProducts(req, res, next) {
      try {
        const result = await barterService.listUserOwnedProducts(req.user);
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async createMyProduct(req, res, next) {
      try {
        assertValidImageBuffers(req.files);
        const product = await barterService.createUserBarterProduct(
          req.user,
          req.body,
          req.files || []
        );
        return res.status(201).json({
          success: true,
          message: 'Barter item added to your offerings.',
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async createRequest(req, res, next) {
      try {
        assertValidImageBuffers(req.files);
        const barterRequest = await barterService.createBarterRequest(
          req.user,
          req.body,
          req.files || []
        );
        return res.status(201).json({
          success: true,
          message: 'Barter request submitted.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getSentRequests(req, res, next) {
      try {
        const requests = await barterService.getSentRequests(req.user, req.query);
        return res.status(200).json({
          success: true,
          data: { requests },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getReceivedRequests(req, res, next) {
      try {
        const requests = await barterService.getReceivedRequests(req.user, req.query);
        return res.status(200).json({
          success: true,
          data: { requests },
        });
      } catch (err) {
        return next(err);
      }
    },

    async getRequestById(req, res, next) {
      try {
        const barterRequest = await barterService.getRequestById(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async acceptRequest(req, res, next) {
      try {
        const barterRequest = await barterService.acceptRequest(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Barter request accepted.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async rejectRequest(req, res, next) {
      try {
        const barterRequest = await barterService.rejectRequest(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Barter request rejected.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async cancelRequest(req, res, next) {
      try {
        const barterRequest = await barterService.cancelRequest(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Barter request cancelled.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async sendCounterOffer(req, res, next) {
      try {
        const barterRequest = await barterService.sendCounterOffer(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Counter-offer sent.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async respondToCounterOffer(req, res, next) {
      try {
        const barterRequest = await barterService.respondToCounterOffer(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Counter-offer response recorded.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async updateCoordination(req, res, next) {
      try {
        const barterRequest = await barterService.updateDeliveryCoordination(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Exchange coordination updated.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async completeRequest(req, res, next) {
      try {
        const barterRequest = await barterService.confirmCompletion(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          message:
            barterRequest.status === 'COMPLETED'
              ? 'Barter exchange completed.'
              : 'Completion confirmation recorded. Awaiting the other party.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },

    async flagRequest(req, res, next) {
      try {
        const barterRequest = await barterService.flagForReview(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Exchange flagged for admin review.',
          data: { request: barterRequest },
        });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = {
  createBarterController,
};
