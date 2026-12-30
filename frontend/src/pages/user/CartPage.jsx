import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function CartPage({ onCartUpdated }) {
  const { lang, t } = useI18n();
  const navigate = useNavigate();
  const [cart, setCart] = useState(null);
  const [canteenStatus, setCanteenStatus] = useState({ status: 'OPEN', acceptingOrders: true, note: '', hours: '' });
  const [error, setError] = useState('');
  const [holding, setHolding] = useState(false);

  const loadCart = async () => {
    try {
      const data = await apiFetch('/api/user/cart');
      setCart(data);
      if (onCartUpdated) onCartUpdated(data.totalQty);
    } catch (err) {
      setError(err.message);
    }
  };

  useEffect(() => {
    loadCart();
    apiFetch('/api/canteen/status')
      .then(setCanteenStatus)
      .catch(() => {});
  }, []);

  const updateQty = async (productId, qty) => {
    setError('');
    try {
      if (qty <= 0) {
        const data = await apiFetch(`/api/user/cart/items/${productId}`, { method: 'DELETE' });
        setCart(data);
        if (onCartUpdated) onCartUpdated(data.totalQty);
        return;
      }
      const data = await apiFetch(`/api/user/cart/items/${productId}`, {
        method: 'PUT',
        body: JSON.stringify({ productId, qty })
      });
      setCart(data);
      if (onCartUpdated) onCartUpdated(data.totalQty);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleCheckoutHold = async () => {
    setError('');
    setHolding(true);
    try {
      const idempotencyKey = (crypto.randomUUID ? crypto.randomUUID() : String(Date.now()));
      const hold = await apiFetch('/api/user/checkout/hold', {
        method: 'POST',
        headers: { 'Idempotency-Key': idempotencyKey }
      });
      navigate(`/user/checkout/${hold.id}/card`);
    } catch (err) {
      setError(err.message);
    } finally {
      setHolding(false);
    }
  };

  if (!cart) {
    return <main className="main-container"><div className="empty-state">Loading...</div></main>;
  }

  const limit = Number(cart.monthlyLimit || 0);
  const spent = Number(cart.monthlySpent || 0);
  const subtotal = Number(cart.subtotal || 0);
  const remaining = Number(cart.remainingLimit || 0);
  const pct = limit > 0 ? Math.min(100, Math.round(((spent + subtotal) / limit) * 100)) : 0;
  const isClosed = canteenStatus && canteenStatus.acceptingOrders === false;

  return (
    <main className="main-container">
      <h1 className="form-title">{t('cartTitle')}</h1>
      <p className="form-sub">{t('cartSub')}</p>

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

      {error && <div className="alert alert-error">{error}</div>}

      <div className="limit-card">
        <div className="summary-row" style={{ marginBottom: 0 }}>
          <strong>{t('limitTitle')}</strong>
          <span>₹{limit.toFixed(2)}</span>
        </div>
        <div className="limit-track">
          <div className={`limit-fill${!cart.withinLimit ? ' over' : ''}`} style={{ width: `${pct}%` }} />
        </div>
        <div className="summary-row" style={{ fontSize: '0.85rem', color: 'var(--muted)', marginBottom: 0 }}>
          <span>{t('limitUsed')}: ₹{spent.toFixed(2)}</span>
          <span>{t('limitRemaining')}: ₹{remaining.toFixed(2)}</span>
        </div>
      </div>

      {cart.items.length === 0 ? (
        <div className="empty-state">
          <p>{t('cartEmpty')}</p>
          <Link to="/user" className="btn btn-navy">{t('browseProducts')}</Link>
        </div>
      ) : (
        <>
          <div className="table-wrap">
            <table className="data-table">
              <tbody>
                {cart.items.map((item) => (
                  <tr key={item.productId}>
                    <td style={{ width: 68 }}>
                      {item.imageUrl && <img src={item.imageUrl} alt={item.nameEn} className="thumb" />}
                    </td>
                    <td>
                      <div style={{ fontWeight: 700 }}>{lang === 'ta' ? item.nameTa : item.nameEn}</div>
                      <div style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>
                        ₹{Number(item.unitPrice).toFixed(2)} each
                      </div>
                    </td>
                    <td>
                      <div className="qty-control">
                        <button type="button" className="qty-btn" onClick={() => updateQty(item.productId, item.qty - 1)}>−</button>
                        <span className="qty-val">{item.qty}</span>
                        <button type="button" className="qty-btn" onClick={() => updateQty(item.productId, item.qty + 1)}>+</button>
                      </div>
                    </td>
                    <td style={{ fontWeight: 700 }}>₹{Number(item.lineTotal).toFixed(2)}</td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline-dark"
                        style={{ padding: '0.3rem 0.6rem', fontSize: '0.78rem' }}
                        onClick={() => updateQty(item.productId, 0)}
                      >
                        {t('remove')}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="cart-summary">
            {!cart.withinLimit && <div className="alert alert-error">{t('limitExceeded')}</div>}
            <div className="summary-row summary-total">
              <span>{t('subtotal')}</span>
              <span>₹{subtotal.toFixed(2)}</span>
            </div>
            <button
              type="button"
              className="btn btn-navy"
              style={{ width: '100%', marginTop: '0.75rem' }}
              disabled={isClosed || !cart.withinLimit || !cart.stockOk || holding}
              onClick={handleCheckoutHold}
            >
              {isClosed ? t('canteenClosedShort') : (holding ? '...' : t('proceedCardScan'))}
            </button>
          </div>
        </>
      )}
    </main>
  );
}
