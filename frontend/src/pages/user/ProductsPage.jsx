import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';
import { buildAllowedOptions, calcLinePrice, formatQty, unitPriceSuffix } from '../../utils/units.js';

const FALLBACK_IMG =
    'data:image/svg+xml;utf8,' +
    encodeURIComponent(
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300"><rect width="400" height="300" fill="#F4F1EA"/><rect x="130" y="95" width="140" height="110" rx="14" fill="#DFD5BC" stroke="#B59F6B" stroke-width="4"/><text x="200" y="158" text-anchor="middle" font-family="sans-serif" font-size="18" font-weight="700" fill="#0E1726">CANTEEN ITEM</text></svg>'
    );

export default function ProductsPage({ previewMode = false, onCartUpdated }) {
  const { lang, t } = useI18n();
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [cartQtyByProduct, setCartQtyByProduct] = useState({});
  const [pendingUnitQty, setPendingUnitQty] = useState({});
  const [canteenStatus, setCanteenStatus] = useState({ status: 'OPEN', acceptingOrders: true, note: '', hours: '' });
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busyId, setBusyId] = useState(null);

  const syncCartMap = (cartData) => {
    const map = {};
    (cartData?.items || []).forEach((item) => {
      map[item.productId] = item.qty;
    });
    setCartQtyByProduct(map);
    if (onCartUpdated) onCartUpdated(cartData?.totalQty || 0);
  };

  useEffect(() => {
    const catPath = previewMode ? '/api/staff/categories' : '/api/user/categories';
    apiFetch(catPath)
        .then((data) => setCategories(previewMode ? data.filter((c) => c.active) : data))
        .catch((err) => setError(err.message));

    apiFetch('/api/canteen/status')
        .then(setCanteenStatus)
        .catch(() => {});

    if (!previewMode) {
      apiFetch('/api/user/cart')
          .then(syncCartMap)
          .catch(() => {});
    }
  }, [previewMode]);

  const fetchProducts = () => {
    setLoading(true);
    setError('');

    const params = new URLSearchParams();
    if (selectedCategory) params.set('categoryId', String(selectedCategory));
    if (query.trim()) params.set('q', query.trim());

    const basePath = previewMode ? '/api/staff/shop-preview/products' : '/api/user/products';
    const url = params.toString() ? `${basePath}?${params}` : basePath;

    return apiFetch(url)
        .then((data) => {
          setProducts(data);
          setPendingUnitQty((prev) => {
            const next = { ...prev };
            data.forEach((p) => {
              if (!next[p.id]) next[p.id] = p.minQty || 1;
            });
            return next;
          });
        })
        .catch((err) => setError(err.message))
        .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchProducts();
  }, [selectedCategory, query, previewMode]);

  useEffect(() => {
    if (!notice) return undefined;
    const timer = setTimeout(() => setNotice(''), 2200);
    return () => clearTimeout(timer);
  }, [notice]);

  const handleAddInitial = async (product, qtyToAdd) => {
    setError('');
    setNotice('');
    setBusyId(product.id);
    try {
      const cart = await apiFetch('/api/user/cart/items', {
        method: 'POST',
        body: JSON.stringify({ productId: product.id, qty: qtyToAdd })
      });
      syncCartMap(cart);
      setNotice(`${t('addedToCart')} (${formatQty(product.unitType, qtyToAdd)})`);
    } catch (err) {
      setError(err.message);
      fetchProducts();
    } finally {
      setBusyId(null);
    }
  };

  const handleUpdateCartQty = async (product, nextQty) => {
    setError('');
    setBusyId(product.id);
    try {
      const min = product.minQty || 1;
      const cart = nextQty < min
          ? await apiFetch(`/api/user/cart/items/${product.id}`, { method: 'DELETE' })
          : await apiFetch(`/api/user/cart/items/${product.id}`, {
            method: 'PUT',
            body: JSON.stringify({ productId: product.id, qty: nextQty })
          });
      syncCartMap(cart);
    } catch (err) {
      setError(err.message);
      fetchProducts();
    } finally {
      setBusyId(null);
    }
  };

  const inStockCount = products.filter((p) => p.stockQty > 0).length;
  const isClosed = canteenStatus && canteenStatus.acceptingOrders === false;

  return (
      <main className="main-container wide">
        {previewMode && <div className="preview-banner">{t('previewBanner')}</div>}

        {isClosed ? (
            <div className="alert alert-error" style={{ fontWeight: 600 }}>
              {canteenStatus.status === 'LUNCH_BREAK'
                  ? t('canteenLunchBanner')
                  : t('canteenHolidayBanner')}
              {canteenStatus.note ? ` — ${canteenStatus.note}` : ''}
            </div>
        ) : (
            canteenStatus.hours && (
                <div className="preview-banner" style={{ fontWeight: 500 }}>
                  {t('canteenHoursLabel')}: {canteenStatus.hours}
                </div>
            )
        )}

        <section className="page-hero-strip">
          <div>
            <span className="page-eyebrow">{t('appSubtitle')}</span>
            <h1 className="page-hero-title">{t('catalogTitle')}</h1>
            <p className="page-hero-sub">{t('catalogSub')}</p>
          </div>
          <div className="page-metrics">
            <div className="metric-box">
              <span className="metric-val">{products.length}</span>
              <span className="metric-lbl">{t('allCategories')}</span>
            </div>
            <div className="metric-box">
              <span className="metric-val">{inStockCount}</span>
              <span className="metric-lbl">{t('statusActive')}</span>
            </div>
            <div className="metric-box">
              <span className="metric-val">{categories.length}</span>
              <span className="metric-lbl">{t('colCategory')}</span>
            </div>
          </div>
        </section>

        <section className="filter-panel">
          <div className="toolbar" style={{ marginBottom: '0.85rem' }}>
            <input
                type="search"
                className="search-input"
                placeholder={t('searchPlaceholder')}
                value={query}
                onChange={(e) => setQuery(e.target.value)}
            />
          </div>

          <div className="chip-row" style={{ marginBottom: 0 }}>
            <button
                type="button"
                className={`chip${selectedCategory === null ? ' active' : ''}`}
                onClick={() => setSelectedCategory(null)}
            >
              {t('allCategories')}
            </button>
            {categories.map((cat) => (
                <button
                    key={cat.id}
                    type="button"
                    className={`chip${selectedCategory === cat.id ? ' active' : ''}`}
                    onClick={() => setSelectedCategory(cat.id)}
                >
                  {lang === 'ta' ? cat.nameTa : cat.nameEn}
                </button>
            ))}
          </div>
        </section>

        {error && <div className="alert alert-error">{error}</div>}

        {loading ? (
            <div className="empty-state">Loading...</div>
        ) : products.length === 0 ? (
            <div className="empty-state">{t('noProducts')}</div>
        ) : (
            <section className="product-grid">
              {products.map((p, idx) => {
                const unitType = p.unitType || 'UNIT';
                const min = p.minQty || 1;
                const step = p.stepQty || 1;
                const max = Math.min(p.maxQty || 100, p.stockQty);
                const inCartQty = cartQtyByProduct[p.id] || 0;
                const isOut = p.stockQty < min;
                const isLow = !isOut && Boolean(p.lowStock);
                const weightOrVolume = unitType === 'WEIGHT' || unitType === 'VOLUME';
                const options = weightOrVolume
                    ? buildAllowedOptions(unitType, min, step, p.maxQty || 1000, p.maxQty || 1000)
                    : [];
                const chosenUnitQty = pendingUnitQty[p.id] || min;
                const activeUnitQty = inCartQty > 0 ? inCartQty : chosenUnitQty;
                const activeUnitPrice = calcLinePrice(p.price, activeUnitQty, p.baseUnitQty);

                return (
                    <motion.article
                        key={p.id}
                        className="product-card"
                        initial={{ opacity: 0, y: 10 }}
                        animate={{ opacity: 1, y: 0 }}
                        transition={{ duration: 0.22, delay: Math.min(idx * 0.02, 0.24) }}
                    >
                      <div className="product-img-wrap">
                        <img
                            src={p.imageUrl || FALLBACK_IMG}
                            alt={lang === 'ta' ? p.nameTa : p.nameEn}
                            className="product-img"
                            onError={(e) => {
                              if (e.currentTarget.src !== FALLBACK_IMG) {
                                e.currentTarget.src = FALLBACK_IMG;
                              }
                            }}
                        />
                        <span
                            className={`stock-pill-float ${isOut ? 'out' : isLow ? 'low' : 'in'}`}
                            style={isLow ? { background: '#B45309', color: '#FFFFFF' } : undefined}
                        >
                    {isOut
                        ? t('outOfStock')
                        : isLow
                            ? t('lowStock', { qty: formatQty(unitType, p.stockQty) })
                            : t('inStock', { qty: formatQty(unitType, p.stockQty) })}
                  </span>
                      </div>
                      <div className="product-body">
                        <div className="product-cat">{lang === 'ta' ? p.categoryNameTa : p.categoryNameEn}</div>
                        <div className="product-name">{lang === 'ta' ? p.nameTa : p.nameEn}</div>

                        {!previewMode && !isOut && weightOrVolume && options.length > 0 && (
                            <div
                                role="group"
                                aria-label="Choose weight or volume"
                                style={{ display: 'flex', flexWrap: 'wrap', gap: '0.35rem', margin: '0.5rem 0 0.35rem' }}
                            >
                              {options.map((opt) => {
                                const selected = activeUnitQty === opt;
                                const disabledOpt = opt > p.stockQty || busyId === p.id || isClosed;
                                return (
                                    <button
                                        key={opt}
                                        type="button"
                                        disabled={disabledOpt}
                                        onClick={() => {
                                          if (inCartQty > 0) {
                                            handleUpdateCartQty(p, opt);
                                          } else {
                                            setPendingUnitQty((prev) => ({ ...prev, [p.id]: opt }));
                                          }
                                        }}
                                        style={{
                                          padding: '0.28rem 0.58rem',
                                          borderRadius: 999,
                                          fontSize: '0.78rem',
                                          fontWeight: 700,
                                          cursor: disabledOpt ? 'not-allowed' : 'pointer',
                                          border: selected ? '1px solid #0E1726' : '1px solid #CFC7B7',
                                          background: selected ? '#0E1726' : '#F4F1EA',
                                          color: selected ? '#FFFFFF' : '#0E1726',
                                          opacity: opt > p.stockQty ? 0.4 : 1
                                        }}
                                    >
                                      {formatQty(unitType, opt)}
                                    </button>
                                );
                              })}
                            </div>
                        )}

                        <div className="product-meta" style={{ alignItems: 'center', gap: '0.5rem' }}>
                          <div>
                      <span className="product-price">
                        ₹{(weightOrVolume ? activeUnitPrice : Number(p.price)).toFixed(2)}
                        {!weightOrVolume && unitPriceSuffix(unitType)}
                      </span>
                            <div style={{ fontSize: '0.78rem', color: isOut ? '#B91C1C' : isLow ? '#B45309' : 'var(--muted)' }}>
                              {isOut
                                  ? t('outOfStock')
                                  : weightOrVolume
                                      ? `₹${Number(p.price).toFixed(2)}${unitPriceSuffix(unitType)} · ${t('availableLabel')}: ${formatQty(unitType, p.stockQty)}`
                                      : `${t('availableLabel')}: ${formatQty(unitType, p.stockQty)}`}
                            </div>
                          </div>

                          {!previewMode && !isOut && !isClosed && inCartQty > 0 && !weightOrVolume && (
                              <div className="qty-control" style={{ marginLeft: 'auto' }}>
                                <button
                                    type="button"
                                    className="qty-btn"
                                    disabled={busyId === p.id}
                                    onClick={() => handleUpdateCartQty(p, inCartQty - step)}
                                >
                                  −
                                </button>
                                <span className="qty-val" style={{ minWidth: 26 }}>
                          {formatQty(unitType, inCartQty)}
                        </span>
                                <button
                                    type="button"
                                    className="qty-btn"
                                    disabled={busyId === p.id || inCartQty + step > max}
                                    onClick={() => handleUpdateCartQty(p, inCartQty + step)}
                                >
                                  +
                                </button>
                              </div>
                          )}

                          {!previewMode && !isOut && !isClosed && inCartQty > 0 && weightOrVolume && (
                              <button
                                  type="button"
                                  className="btn btn-outline-dark"
                                  style={{ marginLeft: 'auto', padding: '0.32rem 0.65rem', fontSize: '0.8rem', borderColor: '#B91C1C', color: '#B91C1C' }}
                                  disabled={busyId === p.id}
                                  onClick={() => handleUpdateCartQty(p, 0)}
                              >
                                {t('remove')}
                              </button>
                          )}

                          {!previewMode && (isOut || isClosed || inCartQty === 0) && (
                              <button
                                  type="button"
                                  className="btn btn-navy btn-add-compact"
                                  style={{ marginLeft: 'auto' }}
                                  disabled={isClosed || isOut || busyId === p.id}
                                  onClick={() => handleAddInitial(p, weightOrVolume ? chosenUnitQty : min)}
                              >
                                {busyId === p.id ? '...' : isClosed ? t('canteenClosedShort') : isOut ? t('outOfStock') : `+ ${t('addToCart')}`}
                              </button>
                          )}
                        </div>
                      </div>
                    </motion.article>
                );
              })}
            </section>
        )}

        {notice && (
            <div className="toast-banner" role="status">
              {notice}
            </div>
        )}
      </main>
  );
}
