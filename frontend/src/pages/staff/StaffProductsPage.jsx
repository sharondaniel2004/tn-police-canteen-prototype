import React, { useEffect, useState } from 'react';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';
import { formatQty, unitPriceSuffix } from '../../utils/units.js';

const EMPTY_FORM = {
  id: null,
  categoryId: '',
  nameEn: '',
  nameTa: '',
  price: '',
  stockQty: '0',
  unitType: 'UNIT',
  available: true
};

export default function StaffProductsPage() {
  const { lang, t } = useI18n();
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [query, setQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('');
  const [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [saving, setSaving] = useState(false);

  const loadProducts = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (selectedCategory) params.set('categoryId', selectedCategory);
      if (query.trim()) params.set('q', query.trim());
      const url = params.toString() ? `/api/staff/products?${params}` : '/api/staff/products';
      const data = await apiFetch(url);
      setProducts(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    apiFetch('/api/staff/categories')
      .then(setCategories)
      .catch((err) => setError(err.message));
  }, []);

  useEffect(() => {
    loadProducts();
  }, [selectedCategory, query]);

  const openAdd = () => {
    setError('');
    setNotice('');
    setForm({ ...EMPTY_FORM, categoryId: categories[0]?.id ? String(categories[0].id) : '' });
    setModalOpen(true);
  };

  const openEdit = (p) => {
    setError('');
    setNotice('');
    setForm({
      id: p.id,
      categoryId: String(p.categoryId),
      nameEn: p.nameEn,
      nameTa: p.nameTa,
      price: String(p.price),
      stockQty: String(p.stockQty),
      unitType: p.unitType || 'UNIT',
      available: p.available
    });
    setModalOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');
    try {
      const unitType = form.unitType || 'UNIT';
      const payload = {
        categoryId: Number(form.categoryId),
        nameEn: form.nameEn,
        nameTa: form.nameTa,
        price: Number(form.price),
        stockQty: Number(form.stockQty),
        unitType,
        minQty: unitType === 'WEIGHT' ? 500 : unitType === 'VOLUME' ? 250 : 1,
        stepQty: unitType === 'WEIGHT' ? 500 : unitType === 'VOLUME' ? 250 : 1,
        maxQty: unitType === 'UNIT' ? 100 : 1000,
        baseUnitQty: unitType === 'UNIT' ? 1 : 1000,
        available: Boolean(form.available)
      };
      if (form.id) {
        await apiFetch(`/api/staff/products/${form.id}`, {
          method: 'PUT',
          body: JSON.stringify(payload)
        });
      } else {
        await apiFetch('/api/staff/products', {
          method: 'POST',
          body: JSON.stringify(payload)
        });
      }
      setModalOpen(false);
      setNotice(t('savedMsg'));
      await loadProducts();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (p) => {
    setError('');
    setNotice('');
    try {
      await apiFetch(`/api/staff/products/${p.id}/availability`, {
        method: 'PATCH',
        body: JSON.stringify({ available: !p.available })
      });
      await loadProducts();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleImageUpload = async (productId, file) => {
    if (!file) return;
    setError('');
    setNotice('');
    const body = new FormData();
    body.append('file', file);
    try {
      await apiFetch(`/api/staff/products/${productId}/image`, {
        method: 'POST',
        body
      });
      setNotice(t('imageUploadedMsg'));
      await loadProducts();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <main className="main-container wide">
      <div className="toolbar" style={{ justifyContent: 'space-between' }}>
        <div>
          <h1 className="form-title">{t('staffProductsTitle')}</h1>
          <p className="form-sub" style={{ marginBottom: 0 }}>{t('staffProductsSub')}</p>
        </div>
        <button type="button" className="btn btn-navy" onClick={openAdd}>
          + {t('addProduct')}
        </button>
      </div>

      {notice && <div className="alert alert-success">{notice}</div>}
      {error && <div className="alert alert-error">{error}</div>}

      <div className="toolbar">
        <input
          type="search"
          className="search-input"
          placeholder={t('searchPlaceholder')}
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select
          className="search-input"
          style={{ flex: '0 0 210px' }}
          value={selectedCategory}
          onChange={(e) => setSelectedCategory(e.target.value)}
        >
          <option value="">{t('allCategories')}</option>
          {categories.map((c) => (
            <option key={c.id} value={String(c.id)}>
              {lang === 'ta' ? c.nameTa : c.nameEn}
            </option>
          ))}
        </select>
      </div>

      <div className="table-wrap">
        <table className="data-table">
          <thead>
            <tr>
              <th>{t('colImage')}</th>
              <th>{t('colProduct')}</th>
              <th>{t('colCategory')}</th>
              <th>{t('colPrice')}</th>
              <th>{t('colStock')}</th>
              <th>{t('colStatus')}</th>
              <th>{t('colActions')}</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={7}>Loading...</td></tr>
            ) : products.length === 0 ? (
              <tr><td colSpan={7}>{t('noProducts')}</td></tr>
            ) : (
              products.map((p) => (
                <tr key={p.id}>
                  <td>
                    {p.imageUrl ? (
                      <img src={p.imageUrl} alt={p.nameEn} className="thumb" />
                    ) : (
                      <div className="thumb" />
                    )}
                  </td>
                  <td>
                    <div style={{ fontWeight: 700 }}>{p.nameEn}</div>
                    <div style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>{p.nameTa}</div>
                  </td>
                  <td>{lang === 'ta' ? p.categoryNameTa : p.categoryNameEn}</td>
                  <td style={{ fontWeight: 700 }}>
                    ₹{Number(p.price).toFixed(2)}{unitPriceSuffix(p.unitType)}
                  </td>
                  <td>{formatQty(p.unitType || 'UNIT', p.stockQty)}</td>
                  <td>
                    <button
                      type="button"
                      className={`switch-btn ${p.available ? 'switch-on' : 'switch-off'}`}
                      onClick={() => handleToggle(p)}
                    >
                      {p.available ? t('statusActive') : t('statusHidden')}
                    </button>
                  </td>
                  <td>
                    <div className="btn-row" style={{ gap: '0.4rem' }}>
                      <button type="button" className="btn btn-outline-dark" style={{ padding: '0.35rem 0.65rem', fontSize: '0.82rem' }} onClick={() => openEdit(p)}>
                        {t('edit')}
                      </button>
                      <label className="btn btn-outline-dark" style={{ padding: '0.35rem 0.65rem', fontSize: '0.82rem' }}>
                        {t('uploadImage')}
                        <input
                          type="file"
                          accept="image/jpeg,image/png,image/webp"
                          style={{ display: 'none' }}
                          onChange={(e) => {
                            const file = e.target.files?.[0];
                            e.target.value = '';
                            handleImageUpload(p.id, file);
                          }}
                        />
                      </label>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {modalOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h2 className="form-title">{form.id ? t('editProduct') : t('addProduct')}</h2>
            <form onSubmit={handleSave}>
              <div className="field">
                <label>{t('fieldCategory')}</label>
                <select
                  value={form.categoryId}
                  onChange={(e) => setForm({ ...form, categoryId: e.target.value })}
                  required
                >
                  {categories.map((c) => (
                    <option key={c.id} value={String(c.id)}>
                      {c.nameEn} / {c.nameTa}
                    </option>
                  ))}
                </select>
              </div>

              <div className="field">
                <label>{t('fieldNameEn')}</label>
                <input
                  type="text"
                  value={form.nameEn}
                  onChange={(e) => setForm({ ...form, nameEn: e.target.value })}
                  required
                />
              </div>

              <div className="field">
                <label>{t('fieldNameTa')}</label>
                <input
                  type="text"
                  value={form.nameTa}
                  onChange={(e) => setForm({ ...form, nameTa: e.target.value })}
                  required
                />
              </div>

              <div className="field">
                <label>Unit Type</label>
                <select
                  value={form.unitType}
                  onChange={(e) => setForm({ ...form, unitType: e.target.value })}
                >
                  <option value="UNIT">Packaged / Pieces (1, 2, 3...)</option>
                  <option value="WEIGHT">Weight — 500 g / 1 kg (price per 1 kg, stock in grams)</option>
                  <option value="VOLUME">Liquid — 250 ml to 1 L (price per 1 L, stock in ml)</option>
                </select>
              </div>

              <div className="row-2">
                <div className="field">
                  <label>
                    {t('fieldPrice')}
                    {form.unitType === 'WEIGHT' ? ' (per 1 kg)' : form.unitType === 'VOLUME' ? ' (per 1 L)' : ''}
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    value={form.price}
                    onChange={(e) => setForm({ ...form, price: e.target.value })}
                    required
                  />
                </div>
                <div className="field">
                  <label>
                    {t('fieldStock')}
                    {form.unitType === 'WEIGHT' ? ' (grams)' : form.unitType === 'VOLUME' ? ' (ml)' : ''}
                  </label>
                  <input
                    type="number"
                    min="0"
                    value={form.stockQty}
                    onChange={(e) => setForm({ ...form, stockQty: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="field" style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                <input
                  id="prod-avail"
                  type="checkbox"
                  style={{ width: 'auto' }}
                  checked={form.available}
                  onChange={(e) => setForm({ ...form, available: e.target.checked })}
                />
                <label htmlFor="prod-avail" style={{ marginBottom: 0 }}>{t('fieldAvailable')}</label>
              </div>

              <div className="btn-row">
                <button type="submit" className="btn btn-navy" disabled={saving}>
                  {saving ? '...' : t('save')}
                </button>
                <button type="button" className="btn btn-outline-dark" onClick={() => setModalOpen(false)}>
                  {t('cancel')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </main>
  );
}
