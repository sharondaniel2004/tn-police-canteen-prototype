import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Html5Qrcode } from 'html5-qrcode';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

function pickCameraId(cameras) {
  if (!cameras || cameras.length === 0) return null;
  const back = cameras.find((c) => /back|rear|environment/i.test(c.label || ''));
  return (back || cameras[0]).id;
}

function describeCameraError(err) {
  const msg = String(err?.message || err || '');
  if (/NotAllowedError|Permission/i.test(msg)) {
    return 'Camera permission was blocked. Click the lock/camera icon in the Chrome address bar and allow Camera, then try again.';
  }
  if (/NotFoundError|no camera|Requested device not found/i.test(msg)) {
    return 'No camera detected on this device. Use Upload QR Image (Laptop) instead.';
  }
  if (/NotReadableError|TrackStartError/i.test(msg)) {
    return 'Camera is already being used by another app or tab. Close it and try again.';
  }
  if (typeof window !== 'undefined' && !window.isSecureContext && window.location.hostname !== 'localhost') {
    return 'Phone cameras require HTTPS. Use Upload QR Image or open via HTTPS.';
  }
  return `Camera could not start (${msg || 'unknown error'}). You can still use Upload QR Image.`;
}

export default function CardScanPage({ onCartUpdated }) {
  const { orderId } = useParams();
  const navigate = useNavigate();
  const { t } = useI18n();

  const [hold, setHold] = useState(null);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [scanning, setScanning] = useState(false);
  const [cameras, setCameras] = useState([]);
  const [selectedCamId, setSelectedCamId] = useState('');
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

  const startCamera = async (overrideCamId) => {
    setError('');
    try {
      await stopCamera();
      let cameraList = cameras;
      if (cameraList.length === 0) {
        cameraList = await Html5Qrcode.getCameras();
        setCameras(cameraList || []);
      }
      const camId = overrideCamId || selectedCamId || pickCameraId(cameraList);
      if (!camId) {
        setError('No camera detected on this device. Use Upload QR Image (Laptop) instead.');
        return;
      }
      setSelectedCamId(camId);
      const scanner = new Html5Qrcode('qr-reader');
      scannerRef.current = scanner;
      setScanning(true);
      await scanner.start(
        camId,
        { fps: 10, qrbox: { width: 220, height: 220 } },
        (decodedText) => verifyToken(decodedText),
        () => {}
      );
    } catch (err) {
      setScanning(false);
      setError(describeCameraError(err));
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
    } finally {
      setPaying(false);
    }
  };

  const handleRelease = async () => {
    await stopCamera();
    try {
      await apiFetch(`/api/user/checkout/${orderId}/release`, { method: 'POST' });
      navigate('/user/cart', { replace: true });
    } catch (err) {
      setError(err.message);
    }
  };

  const mm = String(Math.floor(secondsLeft / 60)).padStart(2, '0');
  const ss = String(secondsLeft % 60).padStart(2, '0');

  return (
    <main className="main-container">
      <div className="card">
        <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.35rem' }}>
          <h1 className="form-title" style={{ margin: 0 }}>{t('cardScanTitle')}</h1>
          {hold && <span className="hold-timer" style={secondsLeft <= 60 ? { background: "#B45309", color: "#FFFFFF" } : undefined}>{t('holdTimeLeft')} {mm}:{ss}</span>}
        </div>
        <p className="form-sub">{t('cardScanSub')}</p>

        {error && <div className="alert alert-error">{error}</div>}

        {hold && (
          <div className="info-grid" style={{ marginTop: 0 }}>
            <div className="info-item">
              <div className="info-label">Order</div>
              <div className="info-value">{hold.orderNumber}</div>
            </div>
            <div className="info-item">
              <div className="info-label">{t('subtotal')}</div>
              <div className="info-value">₹{Number(hold.total).toFixed(2)}</div>
            </div>
          </div>
        )}

        {approval ? (
          <div>
            <div className="alert alert-success">
              <strong>{t('cardMatchedTitle')}</strong>
              <div style={{ marginTop: '0.25rem' }}>{t('cardMatchedSub')}</div>
            </div>
            <div className="btn-row" style={{ flexDirection: 'column', gap: '0.6rem' }}>
              <button type="button" className="btn btn-navy btn-large" disabled={paying} onClick={() => handlePay(false)}>
                {paying ? '...' : t('payNowBtn', { amount: hold ? Number(hold.total).toFixed(2) : '' })}
              </button>
              <button type="button" className="btn btn-outline-dark" disabled={paying} onClick={() => handlePay(true)}>
                {t('simulateFailBtn')}
              </button>
            </div>
          </div>
        ) : (
          <>
            <div id="qr-reader" className="qr-reader-box">
              {!scanning && <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>QR scanner preview</span>}
            </div>
            <div id="qr-file-reader" style={{ display: 'none' }} />

            {cameras.length > 1 && (
              <div className="field" style={{ maxWidth: 360, margin: '0 auto 0.8rem' }}>
                <label htmlFor="card-cam-select">Camera</label>
                <select
                  id="card-cam-select"
                  value={selectedCamId}
                  onChange={(e) => {
                    const id = e.target.value;
                    setSelectedCamId(id);
                    if (scanning) startCamera(id);
                  }}
                >
                  {cameras.map((c, idx) => (
                    <option key={c.id} value={c.id}>
                      {c.label || `Camera ${idx + 1}`}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div className="btn-row" style={{ justifyContent: 'center', marginBottom: '1rem' }}>
              {!scanning ? (
                <button type="button" className="btn btn-navy" onClick={() => startCamera()}>
                  {t('startCamera')}
                </button>
              ) : (
                <button type="button" className="btn btn-outline-dark" onClick={stopCamera}>
                  {t('stopCamera')}
                </button>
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
          </>
        )}

        <div className="btn-row" style={{ justifyContent: 'space-between', marginTop: '1.25rem' }}>
          <Link to="/demo-cards" className="btn btn-outline-dark">{t('navDemoCards')}</Link>
          <button type="button" className="btn" style={{ background: "#DC2626", color: "#FFFFFF", border: "1px solid #B91C1C" }} onClick={handleRelease}>
            {t('releaseHold')}
          </button>
        </div>
      </div>
    </main>
  );
}
