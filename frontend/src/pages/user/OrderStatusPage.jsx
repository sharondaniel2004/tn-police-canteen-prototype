import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { motion } from 'motion/react';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

const STEPS = ['RECEIVED', 'PACKING', 'READY', 'COLLECTED'];

function formatIst(iso) {
  if (!iso) return '';
  try {
    return new Intl.DateTimeFormat('en-IN', {
      timeZone: 'Asia/Kolkata',
      day: '2-digit',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
      hour12: true
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export default function OrderStatusPage() {
  const { orderId } = useParams();
  const { lang, t } = useI18n();
  const [order, setOrder] = useState(null);
  const [error, setError] = useState('');
  const [cancelling, setCancelling] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const loadOrder = async () => {
    try {
      const data = await apiFetch(`/api/user/orders/${orderId}`);
      setOrder(data);
    } catch (err) {
      setError(err.message);
    }
  };

  useEffect(() => {
    loadOrder();
    const timer = setInterval(loadOrder, 5000);
    return () => clearInterval(timer);
  }, [orderId]);

  const handleCancel = async () => {
    setCancelling(true);
    setError('');
    try {
      const updated = await apiFetch(`/api/user/orders/${orderId}/cancel`, { method: 'POST' });
      setOrder(updated);
    } catch (err) {
      setError(err.message);
    } finally {
      setCancelling(false);
    }
  };

  const activePickupCode =
    order?.pickupCode || sessionStorage.getItem(`pickup_code_${orderId}`) || '';

  const handleDownloadQr = async () => {
    if (!order) return;
    setDownloading(true);
    setError('');
    try {
      const query = activePickupCode
        ? `?code=${encodeURIComponent(activePickupCode)}&download=true`
        : '?download=true';
      const res = await fetch(`/api/user/orders/${order.id}/pickup-qr${query}`, {
        credentials: 'include',
      });
      if (!res.ok) {
        throw new Error('Could not download Pickup QR image.');
      }
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `pickup-qr-${order.orderNumber}.png`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err.message);
    } finally {
      setDownloading(false);
    }
  };

  if (!order) {
    return <main className="main-container"><div className="empty-state">{error || 'Loading...'}</div></main>;
  }

  const stepIndex = STEPS.indexOf(order.status);
  const showPickup = activePickupCode && ['RECEIVED', 'PACKING', 'READY'].includes(order.status);

  return (
    <main className="main-container">
      <motion.div
        className="card"
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.28, ease: 'easeOut' }}
      >
        <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.35rem' }}>
          <h1 className="form-title" style={{ margin: 0 }}>{order.orderNumber}</h1>
          <span className={`status-badge ${order.status}`}>{order.status}</span>
        </div>
        <p className="form-sub">Auto-updates every 5 seconds · Payment: {order.paymentMode} ({order.paymentStatus})</p>

        {error && <div className="alert alert-error">{error}</div>}

        {stepIndex >= 0 && (
          <div className="progress-track">
            {STEPS.map((st, idx) => {
              const isReadyNow = st === 'READY' && order.status === 'READY';
              const isDone = idx <= stepIndex && !isReadyNow;
              return (
                <div key={st} className={`progress-step${isReadyNow ? ' ready-active' : isDone ? ' done' : ''}`}>
                  {st}
                </div>
              );
            })}
          </div>
        )}

        {order.status === 'READY' && order.expiresAt && (
          <div className="alert alert-success" style={{ fontWeight: 600 }}>
            {t('collectBefore')}: <strong>{formatIst(order.expiresAt)}</strong> · {t('lunchSkipNote')}
          </div>
        )}

        {showPickup && (
          <div className="pickup-box">
            <div style={{ fontWeight: 700 }}>{t('pickupQrTitle')}</div>
            <img
              src={`/api/user/orders/${order.id}/pickup-qr?code=${encodeURIComponent(activePickupCode)}`}
              alt="Pickup QR"
            />
            <div className="pickup-code-display">{activePickupCode}</div>
            <div style={{ fontSize: '0.85rem', color: 'var(--muted)', marginBottom: '0.75rem' }}>
              {t('pickupQrSub')}
            </div>
            <button
              type="button"
              className="btn btn-outline-dark"
              disabled={downloading}
              onClick={handleDownloadQr}
            >
              {downloading ? '...' : t('savePickupQr')}
            </button>
          </div>
        )}

        <div className="table-wrap" style={{ marginTop: '1rem' }}>
          <table className="data-table">
            <thead>
              <tr>
                <th>Item</th>
                <th>Qty</th>
                <th>Price</th>
              </tr>
            </thead>
            <tbody>
              {order.items.map((item) => (
                <tr key={item.id}>
                  <td>
                    <div style={{ fontWeight: 700 }}>{lang === 'ta' ? item.nameTa : item.nameEn}</div>
                    {item.removedQty > 0 && (
                      <div style={{ fontSize: '0.8rem', color: 'var(--danger)' }}>
                        Removed: {item.removedQty} (Refund ₹{Number(item.refundedAmount).toFixed(2)})
                      </div>
                    )}
                  </td>
                  <td>{item.qty - item.removedQty} / {item.qty}</td>
                  <td>₹{Number(item.unitPrice).toFixed(2)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        <div className="cart-summary">
          <div className="summary-row">
            <span>Total Paid</span>
            <strong>₹{Number(order.total).toFixed(2)}</strong>
          </div>
          {Number(order.refundedAmount) > 0 && (
            <div className="summary-row" style={{ color: 'var(--danger)' }}>
              <span>Refunded</span>
              <strong>₹{Number(order.refundedAmount).toFixed(2)}</strong>
            </div>
          )}
          {order.cancelReason && (
            <div className="muted-note" style={{ marginTop: '0.5rem' }}>Reason: {order.cancelReason}</div>
          )}
        </div>

        <div className="btn-row" style={{ marginTop: '1rem', justifyContent: 'space-between' }}>
          <Link to="/user/orders" className="btn btn-outline-dark">{t('orderHistoryTitle')}</Link>
          {order.status === 'RECEIVED' && (
            <button type="button" className="btn btn-danger" disabled={cancelling} onClick={handleCancel}>
              {cancelling ? '...' : t('cancelOrder')}
            </button>
          )}
        </div>
      </motion.div>
    </main>
  );
}
