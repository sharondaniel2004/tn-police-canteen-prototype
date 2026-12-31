import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function ProfilePage() {
  const { t } = useI18n();
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    apiFetch('/api/user/profile')
      .then(setProfile)
      .catch((err) => setError(err.message));
  }, []);

  if (error) {
    return (
      <main className="main-container">
        <div className="alert alert-error">{error}</div>
      </main>
    );
  }

  if (!profile) {
    return (
      <main className="main-container">
        <div className="empty-state">Loading...</div>
      </main>
    );
  }

  const limit = Number(profile.monthlyLimit || 0);
  const spent = Number(profile.monthlySpent || 0);
  const remaining = Number(profile.remainingLimit || 0);
  const pct = limit > 0 ? Math.min(100, Math.round((spent / limit) * 100)) : 0;
  const memberSince = profile.createdAt
    ? new Date(profile.createdAt).toLocaleDateString('en-IN', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        timeZone: 'Asia/Kolkata'
      })
    : '—';

  return (
    <main className="main-container">
      <div className="card">
        <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.25rem' }}>
          <h1 className="form-title" style={{ margin: 0 }}>{t('profileTitle')}</h1>
          <span className={`status-badge ${profile.active ? 'READY' : 'CANCELLED'}`}>
            {profile.active ? t('profileActive') : t('profileInactive')}
          </span>
        </div>
        <p className="form-sub">{t('profileSub')}</p>

        <div className="info-grid">
          <div className="info-item">
            <div className="info-label">{t('profileName')}</div>
            <div className="info-value">{profile.name}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('govtIdLabel')}</div>
            <div className="info-value">{profile.govtIdCode}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('mobileLabel')}</div>
            <div className="info-value">{profile.mobile}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('profileRank')}</div>
            <div className="info-value">{profile.rankCategory.replace(/_/g, ' ')}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('profileMemberSince')}</div>
            <div className="info-value">{memberSince}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('profileOrderSummary')}</div>
            <div className="info-value">
              {profile.totalOrders} ({profile.activeOrders} {t('profileActiveOrders')} · {profile.collectedOrders} {t('profileCollectedOrders')})
            </div>
          </div>
        </div>

        <div className="limit-card" style={{ marginTop: '1.25rem' }}>
          <div className="summary-row" style={{ marginBottom: 0 }}>
            <strong>{t('limitTitle')}</strong>
            <span>₹{limit.toFixed(2)}</span>
          </div>
          <div className="limit-track">
            <div className="limit-fill" style={{ width: `${pct}%` }} />
          </div>
          <div className="summary-row" style={{ fontSize: '0.85rem', color: 'var(--muted)', marginBottom: 0 }}>
            <span>{t('limitUsed')}: ₹{spent.toFixed(2)}</span>
            <span>{t('limitRemaining')}: ₹{remaining.toFixed(2)}</span>
          </div>
        </div>

        <div className="btn-row" style={{ marginTop: '1.25rem' }}>
          <Link to="/user/orders" className="btn btn-navy">{t('orderHistoryTitle')}</Link>
          <Link to="/user" className="btn btn-outline-dark">{t('browseProducts')}</Link>
        </div>
      </div>
    </main>
  );
}
