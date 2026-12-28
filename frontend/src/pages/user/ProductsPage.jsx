import React, { useEffect, useState } from 'react';
import { motion } from 'motion/react';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function ProductsPage({ previewMode = false, onCartUpdated }) {
  const { lang, t } = useI18n();
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [addingId, setAddingId] = useState(null);

  useEffect(() => {
    const catPath = previewMode ? '/api/staff/categories' : '/api/user/categories';
    apiFetch(catPath)
      .then((data) => setCategories(previewMode ? data.filter((c) => c.active) : data))
      .catch((err) => setError(err.message));
  }, [previewMode]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');

    const params = new URLSearchParams();
    if (selectedCategory) params.set('categoryId', String(selectedCategory));
    if (query.trim()) params.set('q', query.trim());

    const basePath = previewMode ? '/api/staff/shop-preview/products' : '/api/user/products';
    const url = params.toString() ? `${basePath}?${params}` : basePath;

    apiFetch(url)
      .then((data) => {
        if (!cancelled) setProducts(data);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [selectedCategory, query, previewMode]);

  useEffect(() => {
    if (!notice) return undefined;
    const timer = setTimeout(() => setNotice(''), 2600);
    return () => clearTimeout(timer);
  }, [notice]);

  const handleAdd = async (productId) => {
    setError('');
    setNotice('');
    setAddingId(productId);
    try {
      const cart = await apiFetch('/api/user/cart/items', {
        method: 'POST',
        body: JSON.stringify({ productId, qty: 1 })
      });
      if (onCartUpdated) onCartUpdated(cart.totalQty);
      setNotice(t('addedToCart'));
    } catch (err) {
      setError(err.message);
    } finally {
      setAddingId(null);
    }
  };

  const inStockCount = products.filter((p) => p.stockQty > 0).length;

  return (
    <main className="main-container wide">
      {previewMode && <div className="preview-banner">{t('previewBanner')}</div>}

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
          {products.map((p, idx) => (
            <motion.article
              key={p.id}
              className="product-card"
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.22, delay: Math.min(idx * 0.02, 0.24) }}
            >
              <div className="product-img-wrap">
                {p.imageUrl && (
                  <img
                    src={p.imageUrl}
                    alt={lang === 'ta' ? p.nameTa : p.nameEn}
                    className="product-img"
                    loading="lazy"
                  />
                )}
                <span className={`stock-pill-float ${p.stockQty > 0 ? 'in' : 'out'}`}>
                  {p.stockQty > 0 ? t('inStock', { qty: p.stockQty }) : t('outOfStock')}
                </span>
              </div>
              <div className="product-body">
                <div className="product-cat">{lang === 'ta' ? p.categoryNameTa : p.categoryNameEn}</div>
                <div className="product-name">{lang === 'ta' ? p.nameTa : p.nameEn}</div>
                <div className="product-meta">
                  <span className="product-price">₹{Number(p.price).toFixed(2)}</span>
                  {!previewMode && (
                    <button
                      type="button"
                      className="btn btn-navy btn-add-compact"
                      disabled={p.stockQty <= 0 || addingId === p.id}
                      onClick={() => handleAdd(p.id)}
                    >
                      {addingId === p.id ? '...' : `+ ${t('addToCart')}`}
                    </button>
                  )}
                </div>
              </div>
            </motion.article>
          ))}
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
