import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext.jsx';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function RegisterPage() {
  const { requestOtp, completeRegistration } = useAuth();
  const { t } = useI18n();
  const navigate = useNavigate();

  const [step, setStep] = useState(1);
  const [govtIdCode, setGovtIdCode] = useState('');
  const [mobile, setMobile] = useState('');
  const [otp, setOtp] = useState('');
  const [password, setPassword] = useState('');
  const [otpInfo, setOtpInfo] = useState(null);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleRequestOtp = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const res = await requestOtp(govtIdCode, mobile);
      setOtpInfo(res);
      setStep(2);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleComplete = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = await completeRegistration(govtIdCode, otp, password);
      navigate(user.role === 'STAFF' ? '/staff' : '/user', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="main-container">
      <div className="card">
        <h1 className="form-title">{t('registerTitle')}</h1>
        <p className="form-sub">{t('registerSub')}</p>

        {error && <div className="alert alert-error">{error}</div>}

        {step === 1 ? (
          <form onSubmit={handleRequestOtp}>
            <div className="field">
              <label htmlFor="regId">{t('govtIdLabel')}</label>
              <input
                id="regId"
                type="text"
                placeholder="e.g. POL1004"
                value={govtIdCode}
                onChange={(e) => setGovtIdCode(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="regMobile">{t('mobileLabel')}</label>
              <input
                id="regMobile"
                type="tel"
                inputMode="numeric"
                maxLength={10}
                placeholder={t('mobilePlaceholder')}
                value={mobile}
                onChange={(e) => setMobile(e.target.value)}
                required
              />
            </div>

            <button type="submit" className="btn btn-navy" disabled={submitting} style={{ width: '100%' }}>
              {submitting ? '...' : t('requestOtpBtn')}
            </button>
          </form>
        ) : (
          <form onSubmit={handleComplete}>
            {otpInfo?.simulatedOtp && (
              <div className="demo-otp-box">
                <div>{t('demoOtpBanner', { min: otpInfo.expiresInMinutes })}</div>
                <div className="demo-otp-code">{otpInfo.simulatedOtp}</div>
              </div>
            )}

            <div className="field">
              <label htmlFor="otp">{t('otpLabel')}</label>
              <input
                id="otp"
                type="text"
                inputMode="numeric"
                maxLength={6}
                value={otp}
                onChange={(e) => setOtp(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="newPassword">{t('newPasswordLabel')}</label>
              <input
                id="newPassword"
                type="password"
                minLength={8}
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
            </div>

            <div className="btn-row">
              <button type="submit" className="btn btn-navy" disabled={submitting} style={{ flex: 1 }}>
                {submitting ? '...' : t('completeRegBtn')}
              </button>
              <button
                type="button"
                className="btn btn-outline-dark"
                onClick={() => {
                  setStep(1);
                  setOtpInfo(null);
                  setError('');
                }}
              >
                {t('backToStep1')}
              </button>
            </div>
          </form>
        )}

        <p className="form-footer-link">
          {t('alreadyRegistered')} <Link to="/login">{t('login')}</Link>
        </p>
      </div>
    </main>
  );
}
