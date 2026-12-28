import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function OrderHistoryPage() {
  const { t } = useI18n();
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    apiFetch('/api/user/orders')
      .then(setOrders)
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, []);

  return (
    <main className="main-container">
      <h1 className="form-title">{t('orderHistoryTitle')}</h1>
      {error && <div className="alert alert-error">{error}</div>}
      {loading ? (
        <div className="empty-state">Loading...</div>
      ) : orders.length === 0 ? (
        <div className="empty-state">
          <p>{t('noOrders')}</p>
          <Link to="/user" className="btn btn-navy">{t('browseProducts')}</Link>
        </div>
      ) : (
        orders.map((o) => (
          <div key={o.id} className={`order-card${o.status === 'READY' ? ' ready-border' : ''}`}>
            <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.4rem' }}>
              <strong>{o.orderNumber}</strong>
              <span className={`status-badge ${o.status}`}>{o.status}</span>
            </div>
            <div style={{ fontSize: '0.88rem', color: 'var(--muted)' }}>
              {o.items.length} item(s) · Total ₹{Number(o.total).toFixed(2)}
              {Number(o.refundedAmount) > 0 && ` · Refunded ₹${Number(o.refundedAmount).toFixed(2)}`}
            </div>
            <div style={{ marginTop: '0.7rem' }}>
              <Link to={`/user/orders/${o.id}`} className="btn btn-outline-dark" style={{ padding: '0.4rem 0.85rem', fontSize: '0.85rem' }}>
                {t('orderStatusTitle')}
              </Link>
            </div>
          </div>
        ))
      )}
    </main>
  );
}
