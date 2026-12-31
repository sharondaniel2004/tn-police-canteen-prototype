export function formatQty(unitType, qty) {
  const n = Number(qty || 0);
  if (unitType === 'WEIGHT') {
    if (n >= 1000 && n % 1000 === 0) return `${n / 1000} kg`;
    if (n >= 1000) return `${Number((n / 1000).toFixed(2))} kg`;
    return `${n} g`;
  }
  if (unitType === 'VOLUME') {
    if (n >= 1000 && n % 1000 === 0) return `${n / 1000} L`;
    if (n >= 1000) return `${Number((n / 1000).toFixed(2))} L`;
    return `${n} ml`;
  }
  return `${n}`;
}

export function unitPriceSuffix(unitType) {
  if (unitType === 'WEIGHT') return ' / kg';
  if (unitType === 'VOLUME') return ' / L';
  return '';
}

export function buildAllowedOptions(unitType, minQty, stepQty, maxQty, stockQty) {
  const min = Math.max(1, Number(minQty || 1));
  const step = Math.max(1, Number(stepQty || 1));
  const max = Math.min(Math.max(min, Number(maxQty || min)), Number(stockQty || 0));
  if (Number(stockQty || 0) < min) return [];
  const options = [];
  for (let q = min; q <= max; q += step) {
    options.push(q);
    if (options.length >= 20) break;
  }
  return options;
}

export function calcLinePrice(price, qty, baseUnitQty) {
  const base = Math.max(1, Number(baseUnitQty || 1));
  return (Number(price || 0) * Number(qty || 0)) / base;
}
