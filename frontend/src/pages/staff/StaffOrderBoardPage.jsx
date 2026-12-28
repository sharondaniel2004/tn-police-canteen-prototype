import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

const TABS = ['RECEIVED', 'PACKING', 'READY', 'COLLECTED', 'CANCELLED'];

export default function StaffOrderBoardPage() {
  const { lang, t } = useI18n();
  const [orders, setOrders] = useState([]);
  const [activeTab, setActiveTab] = useState('RECEIVED');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadOrders = async () => {
    try {
      const data = await apiFetch('/api/staff/orders');
      setOrders(data);
    } catch (err) {
      setError(err.message);
    }
  };

  useEffect(() => {
    loadOrders();
    const timer = setInterval(loadOrders, 5000);
    return () => clearInterval(timer);
  }, []);

  const moveOrder = async (orderId, targetStatus, note = '') => {
    setError('');
    setNotice('');
    try {
      await apiFetch(`/api/staff/orders/${orderId}/status`, {
        method: 'POST',
        body: JSON.stringify({ status: targetStatus, note })
      });
      setNotice(`Order moved to ${targetStatus}.`);
      await loadOrders();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleCancel = async (orderId) => {
    const reason = window.prompt('Enter cancellation reason:');
    if (!reason || !reason.trim()) return;
    await moveOrder(orderId, 'CANCELLED', reason.trim());
  };

  const handleRemoveItem = async (orderId, item) => {
    const maxQty = item.qty - item.removedQty;
    if (maxQty <= 0) return;
    const raw = window.prompt(`Remove how many of "${item.nameEn}"? (1-${maxQty})`, '1');
    const qty = Number(raw);
    if (!qty || qty < 1 || qty > maxQty) return;
    setError('');
    setNotice('');
    try {
      await apiFetch(`/api/staff/orders/${orderId}/items/${item.id}/remove`, {
        method: 'POST',
        body: JSON.stringify({ removeQty: qty })
      });
      setNotice(`Removed ${qty} x ${item.nameEn} and issued partial refund.`);
      await loadOrders();
    } catch (err) {
      setError(err.message);
    }
  };

  const filtered = orders.filter((o) => o.status === activeTab);

  return (
    <main className="main-container wide">
      <section className="page-hero-strip staff-strip">
        <div>
          <span className="page-eyebrow">{t('appTitle')}</span>
          <h1 className="page-hero-title">{t('orderBoardTitle')}</h1>
          <p className="page-hero-sub">{t('orderBoardSub')}</p>
        </div>
        <Link to="/staff/pickup" className="btn btn-primary">
          {t('navPickupScan')}
        </Link>
      </section>

      <div className="kpi-lane-grid">
        {TABS.map((tab) => {
          const count = orders.filter((o) => o.status === tab).length;
          const isReady = tab === 'READY';
          return (
            <button
              key={tab}
              type="button"
              className={`kpi-lane-card${activeTab === tab ? ' active' : ''}${isReady ? ' ready-lane' : ''}`}
              onClick={() => setActiveTab(tab)}
            >
              <span className="kpi-lane-count">{count}</span>
              <span className="kpi-lane-label">{tab}</span>
            </button>
          );
        })}
      </div>

      {notice && <div className="alert alert-success">{notice}</div>}
      {error && <div className="alert alert-error">{error}</div>}

      {filtered.length === 0 ? (
        <div className="empty-state">No orders in {activeTab}.</div>
      ) : (
        <div className="staff-orders-grid">
          {filtered.map((o) => (
            <div key={o.id} className={`order-card${o.status === 'READY' ? ' ready-border' : ''}`}>
              <div className="order-card-head">
                <div>
                  <strong className="order-card-num">{o.orderNumber}</strong>
                  <div className="order-card-meta">
                    {o.userName} ({o.userGovtId}) · ₹{Number(o.total).toFixed(2)}
                    {Number(o.refundedAmount) > 0 && ` · Refunded ₹${Number(o.refundedAmount).toFixed(2)}`}
                  </div>
                </div>
                <span className={`status-badge ${o.status}`}>{o.status}</span>
              </div>

              <div className="table-wrap" style={{ marginBottom: '0.9rem', boxShadow: 'none' }}>
                <table className="data-table">
                  <tbody>
                    {o.items.map((item) => (
                      <tr key={item.id}>
                        <td>
                          {lang === 'ta' ? item.nameTa : item.nameEn}
                          {item.removedQty > 0 && (
                            <span style={{ color: 'var(--danger)', fontSize: '0.8rem', marginLeft: '0.4rem' }}>
                              (Removed {item.removedQty})
                            </span>
                          )}
                        </td>
                        <td style={{ width: 82 }}>Qty: {item.qty - item.removedQty}</td>
                        <td style={{ width: 132, textAlign: 'right' }}>
                          {(o.status === 'RECEIVED' || o.status === 'PACKING') && item.qty - item.removedQty > 0 && (
                            <button
                              type="button"
                              className="btn btn-outline-dark"
                              style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                              onClick={() => handleRemoveItem(o.id, item)}
                            >
                              {t('removeMissing')}
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {o.status === 'RECEIVED' && (
                <div className="btn-row">
                  <button type="button" className="btn btn-navy btn-large" style={{ flex: 2 }} onClick={() => moveOrder(o.id, 'PACKING')}>
                    {t('startPacking')}
                  </button>
                  <button type="button" className="btn btn-outline-dark" style={{ flex: 1 }} onClick={() => handleCancel(o.id)}>
                    {t('cancelWithReason')}
                  </button>
                </div>
              )}
              {o.status === 'PACKING' && (
                <div className="btn-row">
                  <button type="button" className="btn btn-ready btn-large" style={{ flex: 2 }} onClick={() => moveOrder(o.id, 'READY')}>
                    {t('markReady')}
                  </button>
                  <button type="button" className="btn btn-outline-dark" style={{ flex: 1 }} onClick={() => handleCancel(o.id)}>
                    {t('cancelWithReason')}
                  </button>
                </div>
              )}
              {o.status === 'READY' && (
                <Link to="/staff/pickup" className="btn btn-ready btn-large">
                  {t('verifyPickup')}
                </Link>
              )}
            </div>
          ))}
        </div>
      )}
    </main>
  );
}
