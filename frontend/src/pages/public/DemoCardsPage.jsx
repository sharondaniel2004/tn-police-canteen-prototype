import React, { useEffect, useState } from 'react';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function DemoCardsPage() {
  const { t } = useI18n();
  const [cards, setCards] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    apiFetch('/api/demo/cards')
      .then(setCards)
      .catch((err) => setError(err.message));
  }, []);

  return (
    <main className="main-container wide">
      <div className="toolbar no-print" style={{ justifyContent: 'space-between' }}>
        <div>
          <h1 className="form-title">{t('demoCardsTitle')}</h1>
          <p className="form-sub" style={{ marginBottom: 0 }}>{t('demoCardsSub')}</p>
        </div>
        <button type="button" className="btn btn-navy" onClick={() => window.print()}>
          {t('printCards')}
        </button>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <section className="demo-cards-grid">
        {cards.map((card) => (
          <div key={card.govtIdCode} className="demo-id-card">
            <div className="role-pill">{card.rankCategory}</div>
            <h2 style={{ fontFamily: 'var(--font-display)', fontSize: '1.15rem', margin: '0.5rem 0 0.15rem' }}>
              {card.name}
            </h2>
            <div style={{ fontSize: '0.88rem', color: 'var(--muted)' }}>ID: {card.govtIdCode}</div>
            <img src={card.qrUrl} alt={`Demo card QR for ${card.govtIdCode}`} />
            <div className="no-print">
              <a
                href={card.qrUrl}
                download={`demo-card-${card.govtIdCode}.png`}
                className="btn btn-outline-dark"
                style={{ padding: '0.4rem 0.8rem', fontSize: '0.82rem' }}
              >
                Save QR PNG
              </a>
            </div>
          </div>
        ))}
      </section>
    </main>
  );
}
