import React, { Suspense, lazy, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion } from 'motion/react';
import { useAuth } from '../../context/AuthContext.jsx';
import { useI18n } from '../../i18n/I18nContext.jsx';
import WebGLErrorBoundary, { canUseWebGL, prefersReducedMotion } from '../../scene/WebGLErrorBoundary.jsx';

const LoginScene = lazy(() => import('../../scene/LoginScene.jsx'));

export default function LoginPage() {
  const { login } = useAuth();
  const { t } = useI18n();
  const navigate = useNavigate();

  const [govtIdCode, setGovtIdCode] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [enable3D, setEnable3D] = useState(false);

  useEffect(() => {
    setEnable3D(canUseWebGL() && !prefersReducedMotion());
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = await login(govtIdCode, password);
      navigate(user.role === 'STAFF' ? '/staff' : '/user', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="login-stage">
      {enable3D && (
        <div className="login-scene-bg" aria-hidden="true">
          <WebGLErrorBoundary fallback={null}>
            <Suspense fallback={null}>
              <LoginScene />
            </Suspense>
          </WebGLErrorBoundary>
        </div>
      )}

      <motion.div
        className="card login-card"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3, ease: 'easeOut' }}
      >
        <h1 className="form-title">{t('loginTitle')}</h1>
        <p className="form-sub">{t('loginSub')}</p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="govtIdCode">{t('govtIdLabel')}</label>
            <input
              id="govtIdCode"
              type="text"
              autoComplete="username"
              placeholder={t('govtIdPlaceholder')}
              value={govtIdCode}
              onChange={(e) => setGovtIdCode(e.target.value)}
              required
            />
          </div>

          <div className="field">
            <label htmlFor="password">{t('passwordLabel')}</label>
            <input
              id="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>

          <button type="submit" className="btn btn-navy" disabled={submitting} style={{ width: '100%' }}>
            {submitting ? '...' : t('login')}
          </button>
        </form>

        <p className="form-footer-link">
          {t('newHere')} <Link to="/register">{t('register')}</Link>
        </p>
      </motion.div>
    </main>
  );
}
