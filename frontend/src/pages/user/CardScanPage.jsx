import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Html5Qrcode } from 'html5-qrcode';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function CardScanPage({ onCartUpdated }) {
  const { orderId } = useParams();
  const navigate = useNavigate();
  const { t } = useI18n();

  const [hold, setHold] = useState(null);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');
  const [approval, setApproval] = useState(null);
  const [paying, setPaying] = useState(false);
  const scannerRef = useRef(null);

  useEffect(() => {
    apiFetch(`/api/user/checkout/${orderId}`)
      .then((data) => {
        setHold(data);
        if (data.expiresAt) {
          setSecondsLeft(Math.max(0, Math.floor((new Date(data.expiresAt).getTime() - Date.now()) / 1000)));
        }
      })
      .catch((err) => setError(err.message));

    return () => {
      stopCamera();
    };
  }, [orderId]);

  useEffect(() => {
    if (secondsLeft <= 0) return;
    const timer = setInterval(() => {
      setSecondsLeft((s) => Math.max(0, s - 1));
    }, 1000);
    return () => clearInterval(timer);
  }, [secondsLeft > 0]);

  const stopCamera = async () => {
    if (scannerRef.current) {
      try {
        await scannerRef.current.stop();
        scannerRef.current.clear();
      } catch {
        // ignore
      }
      scannerRef.current = null;
    }
    setScanning(false);
  };

  const verifyToken = async (cardToken) => {
    setError('');
    try {
      const result = await apiFetch('/api/user/card/verify', {
        method: 'POST',
        body: JSON.stringify({ orderId: Number(orderId), cardToken })
      });
      setApproval(result);
      await stopCamera();
    } catch (err) {
      setError(err.message);
    }
  };

  const startCamera = async () => {
    setError('');
    try {
      const scanner = new Html5Qrcode('qr-reader');
      scannerRef.current = scanner;
      setScanning(true);
      await scanner.start(
        { facingMode: 'environment' },
        { fps: 10, qrbox: { width: 220, height: 220 } },
        (decodedText) => verifyToken(decodedText),
        () => {}
      );
    } catch {
      setScanning(false);
      setError('Camera could not start (phones require HTTPS). Use Upload QR Image for laptop testing.');
    }
  };

  const handleFileUpload = async (file) => {
    if (!file) return;
    setError('');
    try {
      await stopCamera();
      const scanner = new Html5Qrcode('qr-file-reader');
      const decodedText = await scanner.scanFile(file, true);
      scanner.clear();
      await verifyToken(decodedText);
    } catch {
      setError('Could not read a QR code from that image. Please upload a clear canteen card QR PNG.');
    }
  };

  const handlePay = async (simulateFail = false) => {
    if (!approval?.approvalToken) return;
    setError('');
    setPaying(true);
    try {
      const idempotencyKey = simulateFail
        ? `fail_${orderId}_${Date.now()}`
        : `pay_${orderId}_${Date.now()}`;
      const result = await apiFetch('/api/user/payments/pay', {
        method: 'POST',
        headers: { 'Idempotency-Key': idempotencyKey },
        body: JSON.stringify({
          orderId: Number(orderId),
          approvalToken: approval.approvalToken,
          signature: simulateFail ? 'SIMULATE_FAIL' : 'MOCK_OK'
        })
      });
      if (result.pickupCode) {
        sessionStorage.setItem(`pickup_code_${orderId}`, result.pickupCode);
      }
      if (onCartUpdated) onCartUpdated(0);
      navigate(`/user/orders/${orderId}`, { replace: true });
    } catch (err) {
      setError(err.message);
      if (err.code === 'PAYMENT_FAILED') {
        setApproval(null);
      }
    } finally {
      setPaying(false);
    }
  };

  const handleRelease = async () => {
    await stopCamera();
    try {
      await apiFetch(`/api/user/checkout/${orderId}/release`, { method: 'POST' });
    } catch {
      // ignore
    }
    navigate('/user/cart');
  };

  const mins = Math.floor(secondsLeft / 60);
  const secs = String(secondsLeft % 60).padStart(2, '0');

  return (
    <main className="main-container">
      <div className="card">
        <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.5rem' }}>
          <h1 className="form-title" style={{ margin: 0 }}>{t('cardScanTitle')}</h1>
          {hold && <span className="hold-timer">{t('holdTimeLeft')} {mins}:{secs}</span>}
        </div>
        <p className="form-sub">{t('cardScanSub')}</p>

        {hold && (
          <div className="alert alert-info">
            Order <strong>{hold.orderNumber}</strong> · Total <strong>₹{Number(hold.total).toFixed(2)}</strong>
          </div>
        )}

        {error && <div className="alert alert-error">{error}</div>}

        {approval && hold ? (
          <div className="alert alert-success">
            <div style={{ fontWeight: 700, marginBottom: '0.35rem' }}>{t('cardMatchedTitle')}</div>
            <div style={{ marginBottom: '1rem' }}>No 3D runs on payment screens. Server verifies payment before sending your order to staff.</div>
            <div className="btn-row">
              <button type="button" className="btn btn-navy btn-large" disabled={paying} onClick={() => handlePay(false)}>
                {paying ? '...' : t('payNowBtn', { amount: Number(hold.total).toFixed(2) })}
              </button>
              <button type="button" className="btn btn-outline-dark" disabled={paying} onClick={() => handlePay(true)}>
                {t('simulateFailBtn')}
              </button>
            </div>
          </div>
        ) : (
          <>
            <div id="qr-reader" className="qr-reader-box">
              {!scanning && <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>Camera preview</span>}
            </div>
            <div id="qr-file-reader" style={{ display: 'none' }} />

            <div className="btn-row" style={{ justifyContent: 'center' }}>
              {!scanning ? (
                <button type="button" className="btn btn-navy" onClick={startCamera}>{t('startCamera')}</button>
              ) : (
                <button type="button" className="btn btn-outline-dark" onClick={stopCamera}>{t('stopCamera')}</button>
              )}
              <label className="btn btn-primary">
                {t('uploadQrImage')}
                <input
                  type="file"
                  accept="image/*"
                  style={{ display: 'none' }}
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    e.target.value = '';
                    handleFileUpload(file);
                  }}
                />
              </label>
            </div>

            <p className="muted-note" style={{ textAlign: 'center' }}>
              Need a test card QR? Open <Link to="/demo-cards" style={{ textDecoration: 'underline', fontWeight: 600 }}>{t('navDemoCards')}</Link> to save or print one.
            </p>
          </>
        )}

        <div className="btn-row" style={{ marginTop: '1.25rem', justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-outline-dark" onClick={handleRelease}>
            {t('releaseHold')}
          </button>
        </div>
      </div>
    </main>
  );
}
