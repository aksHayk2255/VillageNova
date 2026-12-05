const { assertValidImageBuffers } = require('../middleware/uploadMiddleware');
const AppError = require('../utils/AppError');

function createProductController(productService, riskDetectionService = null) {
  return {
    async create(req, res, next) {
      try {
        assertValidImageBuffers(req.files);
        const product = await productService.createProduct(req.user, req.body, req.files);
        return res.status(201).json({
          success: true,
          message: 'Product created successfully.',
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async listPublished(req, res, next) {
      try {
        const result = await productService.listPublishedProducts(req.query);
        return res.status(200).json({
          success: true,
          data: result,
        });
      } catch (err) {
        return next(err);
      }
    },

    async getById(req, res, next) {
      try {
        const product = await productService.getProductById(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async listMyProducts(req, res, next) {
      try {
        const products = await productService.getSellerProducts(req.user, req.query);
        return res.status(200).json({
          success: true,
          data: { products },
        });
      } catch (err) {
        return next(err);
      }
    },

    async update(req, res, next) {
      try {
        assertValidImageBuffers(req.files);
        const product = await productService.updateProduct(
          req.params.id,
          req.user,
          req.body,
          req.files
        );
        return res.status(200).json({
          success: true,
          message: 'Product updated successfully.',
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async remove(req, res, next) {
      try {
        const deleted = await productService.deleteProduct(req.params.id, req.user);
        return res.status(200).json({
          success: true,
          message: 'Product deleted successfully.',
          data: deleted,
        });
      } catch (err) {
        return next(err);
      }
    },

    async updateAvailability(req, res, next) {
      try {
        const product = await productService.updateAvailability(
          req.params.id,
          req.user,
          req.body
        );
        return res.status(200).json({
          success: true,
          message: 'Product availability updated.',
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async updateStock(req, res, next) {
      try {
        const product = await productService.updateStock(req.params.id, req.user, req.body);
        return res.status(200).json({
          success: true,
          message: 'Product stock updated.',
          data: { product },
        });
      } catch (err) {
        return next(err);
      }
    },

    async reportListing(req, res, next) {
      try {
        if (!riskDetectionService) {
          throw new AppError('Listing reporting service is unavailable.', 503);
        }
        const result = await riskDetectionService.reportListing(
          req.user,
          req.params.id,
          req.body?.reason
        );
        return res.status(201).json({ success: true, data: result });
      } catch (err) {
        return next(err);
      }
    },
  };
}

module.exports = {
  createProductController,
};
