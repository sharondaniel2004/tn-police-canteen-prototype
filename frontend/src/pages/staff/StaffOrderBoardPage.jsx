import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

const TABS = ['RECEIVED', 'PACKING', 'READY', 'COLLECTED', 'CANCELLED', 'EXPIRED'];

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

export default function StaffOrderBoardPage() {
  const { lang, t } = useI18n();
  const [orders, setOrders] = useState([]);
  const [activeTab, setActiveTab] = useState('RECEIVED');
  const [searchQuery, setSearchQuery] = useState('');
  const [searchAllStatuses, setSearchAllStatuses] = useState(false);
  const [canteenStatus, setCanteenStatus] = useState({ status: 'OPEN', note: '', hours: '' });
  const [statusNote, setStatusNote] = useState('');
  const [updatingStatus, setUpdatingStatus] = useState(false);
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

  const loadCanteenStatus = async () => {
    try {
      const data = await apiFetch('/api/canteen/status');
      setCanteenStatus(data);
      if (data.note) setStatusNote(data.note);
    } catch {
      // ignore transient errors
    }
  };

  useEffect(() => {
    loadOrders();
    loadCanteenStatus();
    const timer = setInterval(loadOrders, 5000);
    return () => clearInterval(timer);
  }, []);

  const changeCanteenStatus = async (target) => {
    setError('');
    setNotice('');
    setUpdatingStatus(true);
    try {
      const updated = await apiFetch('/api/staff/canteen/status', {
        method: 'POST',
        body: JSON.stringify({
          status: target,
          note: target === 'OPEN' ? '' : statusNote.trim()
        })
      });
      setCanteenStatus(updated);
      setNotice(`Canteen status set to ${updated.status.replace('_', ' ')}.`);
    } catch (err) {
      setError(err.message);
    } finally {
      setUpdatingStatus(false);
    }
  };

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

  const normalizedQ = searchQuery.trim().toLowerCase();
  const filtered = orders.filter((o) => {
    if (!searchAllStatuses && o.status !== activeTab) return false;
    if (!normalizedQ) return true;
    const hay = [
      o.orderNumber,
      o.orderNumber?.replace(/^ORD-/i, ''),
      o.userGovtId,
      o.userName,
      o.status,
      ...(o.items || []).flatMap((i) => [i.nameEn, i.nameTa])
    ]
      .filter(Boolean)
      .join(' ')
      .toLowerCase();
    return hay.includes(normalizedQ);
  });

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

      {/* Staff Canteen Availability Control (Open / Lunch Break / Holiday) */}
      <section className="filter-panel" style={{ marginBottom: '1rem' }}>
        <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.6rem' }}>
          <div>
            <strong style={{ fontSize: '0.96rem' }}>{t('canteenControlTitle')}</strong>
            <div style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>
              {canteenStatus.hours || '9:00 AM - 1:00 PM | Lunch 1:00 PM - 3:00 PM | 3:00 PM - 6:00 PM'}
            </div>
          </div>
          <span className={`status-badge ${canteenStatus.status === 'OPEN' ? 'READY' : 'CANCELLED'}`}>
            {canteenStatus.status === 'OPEN'
              ? t('canteenOpen')
              : canteenStatus.status === 'LUNCH_BREAK'
              ? t('canteenLunch')
              : t('canteenHoliday')}
          </span>
        </div>

        <div className="toolbar" style={{ marginBottom: 0 }}>
          <input
            type="text"
            className="search-input"
            placeholder={t('canteenNotePlaceholder')}
            value={statusNote}
            onChange={(e) => setStatusNote(e.target.value)}
            style={{ maxWidth: 320 }}
          />
          <button
            type="button"
            className={`btn ${canteenStatus.status === 'OPEN' ? 'btn-ready' : 'btn-outline-dark'}`}
            disabled={updatingStatus}
            onClick={() => changeCanteenStatus('OPEN')}
          >
            {t('canteenOpen')}
          </button>
          <button
            type="button"
            className={`btn ${canteenStatus.status === 'LUNCH_BREAK' ? 'btn-primary' : 'btn-outline-dark'}`}
            disabled={updatingStatus}
            onClick={() => changeCanteenStatus('LUNCH_BREAK')}
          >
            {t('canteenLunch')}
          </button>
          <button
            type="button"
            className={`btn ${canteenStatus.status === 'HOLIDAY' ? 'btn-danger' : 'btn-outline-dark'}`}
            disabled={updatingStatus}
            onClick={() => changeCanteenStatus('HOLIDAY')}
          >
            {t('canteenHoliday')}
          </button>
        </div>
      </section>

      <div className="kpi-lane-grid" style={{ gridTemplateColumns: 'repeat(6, minmax(0, 1fr))' }}>
        {TABS.map((tab) => {
          const count = orders.filter((o) => o.status === tab).length;
          const isReady = tab === 'READY';
          return (
            <button
              key={tab}
              type="button"
              className={`kpi-lane-card${!searchAllStatuses && activeTab === tab ? ' active' : ''}${isReady ? ' ready-lane' : ''}`}
              onClick={() => {
                setSearchAllStatuses(false);
                setActiveTab(tab);
              }}
            >
              <span className="kpi-lane-count">{count}</span>
              <span className="kpi-lane-label">{tab}</span>
            </button>
          );
        })}
      </div>

      {/* Order Board Search Bar */}
      <section className="filter-panel" style={{ marginBottom: '1.1rem' }}>
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <input
            type="search"
            className="search-input"
            placeholder={t('orderSearchPlaceholder')}
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
          <label style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.88rem', fontWeight: 600, cursor: 'pointer' }}>
            <input
              type="checkbox"
              checked={searchAllStatuses}
              onChange={(e) => setSearchAllStatuses(e.target.checked)}
            />
            {t('searchAllStatuses')}
          </label>
        </div>
      </section>

      {notice && <div className="alert alert-success">{notice}</div>}
      {error && <div className="alert alert-error">{error}</div>}

      {filtered.length === 0 ? (
        <div className="empty-state">
          {searchQuery ? `No orders match "${searchQuery}".` : `No orders in ${activeTab}.`}
        </div>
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
                  {o.status === 'READY' && o.expiresAt && (
                    <div style={{ fontSize: '0.82rem', color: '#1A5E3B', fontWeight: 700, marginTop: '0.2rem' }}>
                      {t('collectBefore')}: {formatIst(o.expiresAt)}
                    </div>
                  )}
                  {o.cancelReason && (o.status === 'CANCELLED' || o.status === 'EXPIRED') && (
                    <div style={{ fontSize: '0.8rem', color: 'var(--danger)', marginTop: '0.2rem' }}>
                      {o.cancelReason}
                    </div>
                  )}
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
