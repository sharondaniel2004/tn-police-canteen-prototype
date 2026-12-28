import React, { useEffect, useState } from 'react';
import { apiFetch } from '../../api/client.js';
import { useAuth } from '../../context/AuthContext.jsx';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function UserHomePage() {
  const { user } = useAuth();
  const { t } = useI18n();
  const [serverMsg, setServerMsg] = useState('');

  useEffect(() => {
    apiFetch('/api/user/dashboard')
      .then((res) => setServerMsg(res.message))
      .catch((err) => setServerMsg(err.message));
  }, []);

  return (
    <main className="main-container">
      <div className="card">
        <span className="role-pill">{user.role}</span>
        <h1 className="form-title" style={{ marginTop: '0.6rem' }}>{t('userDashboardTitle')}</h1>

        <div className="info-grid">
          <div className="info-item">
            <div className="info-label">{t('labelName')}</div>
            <div className="info-value">{user.name}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('labelId')}</div>
            <div className="info-value">{user.govtIdCode}</div>
          </div>
          <div className="info-item">
            <div className="info-label">{t('labelRank')}</div>
            <div className="info-value">{user.rankCategory}</div>
          </div>
        </div>

        {serverMsg && (
          <div className="alert alert-info">
            {t('serverVerified')} {serverMsg}
          </div>
        )}

        <p className="muted-note">{t('stage1UserNext')}</p>
      </div>
    </main>
  );
}
