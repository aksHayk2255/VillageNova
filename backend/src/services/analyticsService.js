const { Order } = require('../models/Order');
const { Product } = require('../models/Product');
const AppError = require('../utils/AppError');
const { maybeLean, maybeSelect } = require('../utils/validators');
const { calculateForecast, getDailySeries, DAY_MS } = require('./forecasting');

function idOf(value) {
  return String(value?._id || value?.id || value || '');
}

function createAnalyticsService({
  orderModel = Order,
  productModel = Product,
  aiService,
  now = () => Date.now(),
} = {}) {
  async function getSellerData(seller, { sinceDate = null } = {}) {
    const sellerId = idOf(seller);
    if (!sellerId) throw new AppError('Authentication required.', 401);
    const orderFilter = { sellerId };
    if (sinceDate && orderModel?.schema) {
      orderFilter.createdAt = { $gte: sinceDate };
    }
    const [orders, products] = await Promise.all([
      maybeLean(
        maybeSelect(
          orderModel.find(orderFilter),
          'orderStatus paymentStatus createdAt updatedAt items.productId items.productName items.quantity items.totalPrice items.unitPrice'
        )
          .sort({ createdAt: 1 })
          .limit(5000)
      ),
      maybeLean(
        maybeSelect(productModel.find({ sellerId }), 'name category quantity unit')
          .sort({ createdAt: -1 })
          .limit(500)
      ),
    ]);
    return { sellerId, orders, products };
  }

  function getValidSales(orders) {
    return orders.filter((order) =>
      !['CANCELLED', 'REJECTED'].includes(String(order.orderStatus).toUpperCase())
    );
  }

  function getCompletedSales(orders) {
    return orders.filter((order) =>
      String(order.orderStatus).toUpperCase() === 'DELIVERED' ||
      ['SUCCESS', 'PAID'].includes(String(order.paymentStatus).toUpperCase())
    );
  }

  function buildForecasts({ orders, products }) {
    const nowMs = now();
    const sales = getValidSales(orders);
    const unitsByProduct = new Map();
    for (const order of sales) {
      for (const item of order.items || []) {
        const pid = idOf(item.productId);
        if (!pid) continue;
        unitsByProduct.set(pid, (unitsByProduct.get(pid) || 0) + (Number(item.quantity) || 0));
      }
    }
    return products.map((product) => {
      const pid = idOf(product);
      const dailySeries = getDailySeries(sales, pid, nowMs);
      const forecast = calculateForecast(dailySeries, Number(product.quantity) || 0);
      return {
        productId: pid,
        productName: product.name,
        category: product.category,
        currentStock: Number(product.quantity) || 0,
        unit: product.unit,
        quantitySold: unitsByProduct.get(pid) || 0,
        ...forecast,
      };
    });
  }

  async function getOverview(seller) {
    const data = await getSellerData(seller);
    const completed = getCompletedSales(data.orders);
    const productMap = new Map(data.products.map((product) => [idOf(product), product]));
    const productSales = new Map();
    const categorySales = new Map();
    let totalProductsSold = 0;
    let totalRevenue = 0;
    for (const order of completed) {
      for (const item of order.items || []) {
        const quantity = Number(item.quantity) || 0;
        const revenue = Number(item.totalPrice) || quantity * (Number(item.unitPrice) || 0);
        const product = productMap.get(idOf(item.productId));
        totalProductsSold += quantity;
        totalRevenue += revenue;
        const key = idOf(item.productId);
        const current = productSales.get(key) || {
          productId: key,
          productName: item.productName || product?.name || 'Product no longer listed',
          category: product?.category || 'Other',
          quantitySold: 0,
          revenue: 0,
        };
        current.quantitySold += quantity;
        current.revenue += revenue;
        productSales.set(key, current);
        const category = product?.category || 'Other';
        categorySales.set(category, (categorySales.get(category) || 0) + quantity);
      }
    }

    const forecasts = buildForecasts(data);
    const salesDays = new Set(getValidSales(data.orders).map((order) =>
      new Date(order.createdAt || order.updatedAt || now()).toISOString().slice(0, 10)
    ));
    const seasonalDataAvailable = data.orders.some((order) =>
      now() - new Date(order.createdAt || now()).getTime() >= 90 * DAY_MS
    );
    return {
      totalProductsSold,
      totalRevenue: Math.round(totalRevenue * 100) / 100,
      bestSellingProducts: [...productSales.values()]
        .sort((a, b) => b.quantitySold - a.quantitySold)
        .slice(0, 5),
      popularCategories: [...categorySales.entries()]
        .map(([category, quantitySold]) => ({ category, quantitySold }))
        .sort((a, b) => b.quantitySold - a.quantitySold)
        .slice(0, 5),
      orderFrequency: {
        qualifyingOrders: getValidSales(data.orders).length,
        activeSalesDays: salesDays.size,
      },
      forecasts,
      seasonalPatterns: seasonalDataAvailable
        ? 'Historical data spans at least 90 days; seasonal comparison can be explored.'
        : 'Insufficient history for a seasonal pattern estimate (requires at least 90 days).',
      forecastDisclaimer: 'Demand figures are estimates based on recent order history, not guarantees.',
    };
  }

  async function getDemandForecast(seller) {
    const data = await getSellerData(seller, {
      sinceDate: new Date(now() - 35 * DAY_MS),
    });
    const forecasts = buildForecasts(data);
    return {
      forecasts,
      sufficientData: forecasts.some((forecast) => forecast.sufficientData),
      disclaimer: 'Demand figures are estimates based on recent order history, not guarantees.',
    };
  }

  async function getStockRecommendations(seller) {
    const result = await getDemandForecast(seller);
    return {
      recommendations: result.forecasts.map((forecast) => ({
        productId: forecast.productId,
        productName: forecast.productName,
        currentStock: forecast.currentStock,
        unit: forecast.unit,
        estimated7DayDemand: forecast.estimated7DayDemand,
        sufficientData: forecast.sufficientData,
        recommendation: forecast.recommendation,
      })),
      sufficientData: result.sufficientData,
      disclaimer: result.disclaimer,
    };
  }

  async function getAiRecommendations(seller) {
    if (!aiService || typeof aiService.generateSellerRecommendations !== 'function') {
      throw new AppError('Seller AI recommendations are unavailable.', 503);
    }
    const overview = await getOverview(seller);
    const verifiedMetrics = {
      totalProductsSold: overview.totalProductsSold,
      totalRevenue: overview.totalRevenue,
      bestSellingProducts: overview.bestSellingProducts,
      popularCategories: overview.popularCategories,
      stockRecommendations: overview.forecasts.map((entry) => ({
        productName: entry.productName,
        currentStock: entry.currentStock,
        estimated7DayDemand: entry.estimated7DayDemand,
        sufficientData: entry.sufficientData,
        trend: entry.trend,
      })),
    };
    return aiService.generateSellerRecommendations(verifiedMetrics);
  }

  return { getOverview, getDemandForecast, getStockRecommendations, getAiRecommendations };
}

module.exports = { createAnalyticsService };
