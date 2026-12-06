const express = require('express');
const path = require('path');
const cors = require('cors');
const { env } = require('./config/env');
const healthRoutes = require('./routes/healthRoutes');
const { createAuthRoutes } = require('./routes/authRoutes');
const { createProductRoutes } = require('./routes/productRoutes');
const { createOrderRoutes } = require('./routes/orderRoutes');
const { createPaymentRoutes } = require('./routes/paymentRoutes');
const { createNotificationRoutes } = require('./routes/notificationRoutes');
const { createAiRoutes } = require('./routes/aiRoutes');
const { createBarterRoutes } = require('./routes/barterRoutes');
const { createAnalyticsRoutes } = require('./routes/analyticsRoutes');
const { createAdminRoutes } = require('./routes/adminRoutes');
const { createAuthService } = require('./services/authService');
const { createProductService } = require('./services/productService');
const { createNotificationService } = require('./services/notificationService');
const { createOrderService } = require('./services/orderService');
const { createPaymentService } = require('./services/paymentService');
const { createAiService } = require('./services/aiService');
const { createBarterService } = require('./services/barterService');
const { createAnalyticsService } = require('./services/analyticsService');
const { createRiskDetectionService } = require('./services/riskDetectionService');
const { createAdminService } = require('./services/adminService');
const { AdminAuditLog } = require('./models/AdminAuditLog');
const { createAuthController } = require('./controllers/authController');
const { createProductController } = require('./controllers/productController');
const { createOrderController } = require('./controllers/orderController');
const { createPaymentController } = require('./controllers/paymentController');
const { createNotificationController } = require('./controllers/notificationController');
const { createAiController } = require('./controllers/aiController');
const { createBarterController } = require('./controllers/barterController');
const { createAnalyticsController } = require('./controllers/analyticsController');
const { createRiskFlagController } = require('./controllers/riskFlagController');
const { createAdminController } = require('./controllers/adminController');
const { authenticate, optionalAuthenticate } = require('./middleware/authMiddleware');
const { aiRateLimiter } = require('./middleware/rateLimitMiddleware');
const { notFoundHandler, errorHandler } = require('./middleware/errorMiddleware');

function createApp(overrides = {}) {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);

  app.use((_req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
    res.setHeader('X-XSS-Protection', '0');
    next();
  });

  const corsOrigins =
    env.corsOrigin === '*'
      ? '*'
      : env.corsOrigin
          .split(',')
          .map((o) => o.trim())
          .filter(Boolean);

  app.use(
    cors({
      origin: corsOrigins,
      methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
      allowedHeaders: ['Content-Type', 'Authorization'],
    })
  );

  app.use(express.json({ limit: '1mb' }));
  app.use(express.urlencoded({ extended: true }));

  const notificationService = overrides.notificationService || createNotificationService();
  const authService = overrides.authService || createAuthService(undefined, { notificationService });
  const riskDetectionService =
    overrides.riskDetectionService ||
    createRiskDetectionService({ notificationService, auditLogModel: AdminAuditLog });
  const productService =
    overrides.productService || createProductService({ riskDetectionService, notificationService });
  const paymentService = overrides.paymentService || createPaymentService();
  const orderService =
    overrides.orderService || createOrderService({
      notificationService,
      riskDetectionService,
      paymentService,
    });
  const aiService = overrides.aiService || createAiService();
  const barterService =
    overrides.barterService || createBarterService({ notificationService, riskDetectionService });
  const analyticsService =
    overrides.analyticsService || createAnalyticsService({ aiService });
  const adminService =
    overrides.adminService || createAdminService({ notificationService });

  const authController = createAuthController(authService);
  const productController = createProductController(productService, riskDetectionService);
  const orderController = createOrderController(orderService, paymentService);
  const paymentController = createPaymentController(paymentService);
  const notificationController = createNotificationController(notificationService);
  const aiController = createAiController(aiService);
  const barterController = createBarterController(barterService);
  const analyticsController = createAnalyticsController(analyticsService);
  const riskFlagController = createRiskFlagController(riskDetectionService);
  const adminController = createAdminController(adminService, notificationService);

  const authMiddleware = overrides.authenticate || authenticate;
  const optionalAuthMiddleware = overrides.optionalAuthenticate || optionalAuthenticate;
  const aiLimiter = overrides.aiRateLimiter || aiRateLimiter;
  const analyticsLimiter = overrides.analyticsRateLimiter || aiLimiter;

  app.use(
    '/images',
    express.static(path.join(__dirname, '..', 'public', 'images'), {
      maxAge: '7d',
    })
  );

  app.use('/api/health', healthRoutes);
  app.use(
    '/api/auth',
    createAuthRoutes({
      authController,
      authenticate: authMiddleware,
    })
  );
  app.use(
    '/api/products',
    createProductRoutes({
      productController,
      authenticate: authMiddleware,
      optionalAuthenticate: optionalAuthMiddleware,
    })
  );
  app.use(
    '/api/orders',
    createOrderRoutes({
      orderController,
      authenticate: authMiddleware,
    })
  );
  app.use(
    '/api/payments',
    createPaymentRoutes({
      paymentController,
      authenticate: authMiddleware,
    })
  );
  app.use(
    '/api/notifications',
    createNotificationRoutes({
      notificationController,
      authenticate: authMiddleware,
    })
  );
  app.use(
    '/api/ai',
    createAiRoutes({
      aiController,
      authMiddleware,
      rateLimiter: aiLimiter,
    })
  );
  app.use(
    '/api/barter',
    createBarterRoutes({
      barterController,
      authMiddleware,
      optionalAuthMiddleware,
    })
  );
  app.use(
    '/api/analytics',
    createAnalyticsRoutes({
      analyticsController,
      authenticate: authMiddleware,
      rateLimiter: analyticsLimiter,
    })
  );
  app.use(
    '/api/admin',
    createAdminRoutes({
      riskFlagController,
      adminController,
      authenticate: authMiddleware,
    })
  );

  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}

module.exports = {
  createApp,
};
