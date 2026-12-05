const DAY_MS = 24 * 60 * 60 * 1000;

function calculateForecast(dailySales, currentStock) {
  const nonZeroDays = dailySales.filter((quantity) => quantity > 0).length;
  if (nonZeroDays < 3) {
    return {
      sufficientData: false,
      observationDays: nonZeroDays,
      estimated7DayDemand: null,
      estimated30DayDemand: null,
      trend: 'INSUFFICIENT_DATA',
      recommendation: 'Not enough sales history to estimate demand reliably.',
    };
  }

  const average = dailySales.reduce((sum, qty) => sum + qty, 0) / dailySales.length;
  const recent = dailySales.slice(-7);
  const weights = recent.map((_, index) => index + 1);
  const weightedAverage =
    recent.reduce((sum, qty, index) => sum + qty * weights[index], 0) /
    weights.reduce((sum, weight) => sum + weight, 0);
  const alpha = 0.35;
  const smoothed = dailySales.reduce((value, quantity) => alpha * quantity + (1 - alpha) * value, 0);
  const dailyEstimate = Math.max(0, (weightedAverage + smoothed) / 2);
  const estimated7DayDemand = Math.round(dailyEstimate * 7 * 100) / 100;
  const estimated30DayDemand = Math.round(dailyEstimate * 30 * 100) / 100;
  const trend = weightedAverage > average * 1.15
    ? 'INCREASING'
    : weightedAverage < average * 0.85
      ? 'DECREASING'
      : 'STABLE';

  let recommendation = 'Current stock appears adequate for the estimated 7-day demand.';
  if (currentStock <= estimated7DayDemand) {
    recommendation = 'Consider restocking soon; current stock is at or below estimated 7-day demand.';
  } else if (currentStock < estimated30DayDemand) {
    recommendation = 'Monitor stock; it is below estimated 30-day demand.';
  }

  return {
    sufficientData: true,
    observationDays: nonZeroDays,
    estimated7DayDemand,
    estimated30DayDemand,
    trend,
    recommendation,
  };
}

function getDailySeries(orders, productId, now = Date.now(), days = 30) {
  const series = Array(days).fill(0);
  const start = now - (days - 1) * DAY_MS;
  for (const order of orders) {
    if (['CANCELLED', 'REJECTED'].includes(String(order.orderStatus).toUpperCase())) continue;
    const timestamp = new Date(order.createdAt || order.updatedAt || now).getTime();
    if (timestamp < start || timestamp > now) continue;
    const index = Math.floor((timestamp - start) / DAY_MS);
    for (const item of order.items || []) {
      if (String(item.productId?._id || item.productId) === String(productId)) {
        series[Math.min(days - 1, index)] += Number(item.quantity) || 0;
      }
    }
  }
  return series;
}

module.exports = { calculateForecast, getDailySeries, DAY_MS };
