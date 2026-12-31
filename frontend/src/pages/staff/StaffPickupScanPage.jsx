import React, { useEffect, useRef, useState } from 'react';
import { Html5Qrcode, Html5QrcodeSupportedFormats } from 'html5-qrcode';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';
import { formatQty } from '../../utils/units.js';

function pickCameraId(cameras) {
  if (!cameras || cameras.length === 0) return null;
  const back = cameras.find((c) => /back|rear|environment/i.test(c.label || ''));
  return (back || cameras[0]).id;
}

function describeCameraError(err) {
  const msg = String(err?.message || err || '');
  if (/NotAllowedError|Permission/i.test(msg)) {
    return 'Camera permission was blocked. Allow Camera access in your browser settings and try again.';
  }
  if (/NotFoundError|no camera|Requested device not found/i.test(msg)) {
    return 'No camera detected on this device. Use Upload QR Image or Manual Fallback.';
  }
  if (/NotReadableError|TrackStartError/i.test(msg)) {
    return 'Camera is already being used by another app or tab. Close it and try again.';
  }
  if (typeof window !== 'undefined' && !window.isSecureContext && window.location.hostname !== 'localhost') {
    return 'Phone cameras require HTTPS. Open via your HTTPS demo link or use Upload QR Image.';
  }
  return `Camera could not start (${msg || 'unknown error'}). Use Upload QR Image or Manual Fallback.`;
}

export default function StaffPickupScanPage() {
  const { lang, t } = useI18n();
  const [orderNumber, setOrderNumber] = useState('');
  const [pickupCode, setPickupCode] = useState('');
  const [showManual, setShowManual] = useState(false);
  const [verifiedOrder, setVerifiedOrder] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [scanning, setScanning] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [cameras, setCameras] = useState([]);
  const [selectedCamId, setSelectedCamId] = useState('');
  const scannerRef = useRef(null);
  const scanBusyRef = useRef(false);

  useEffect(() => {
    return () => {
      stopCamera();
    };
  }, []);

  const stopCamera = async () => {
    if (scannerRef.current) {
      try {
        await scannerRef.current.stop();
        scannerRef.current.clear();
      } catch {
        // ignore cleanup errors
      }
      scannerRef.current = null;
    }
    setScanning(false);
  };

  const verifyPayload = async (body, fromCamera = false) => {
    if (fromCamera && scanBusyRef.current) return;
    scanBusyRef.current = true;
    setVerifying(true);
    setError('');
    setNotice('');
    setVerifiedOrder(null);
    try {
      const order = await apiFetch('/api/staff/pickup/verify', {
        method: 'POST',
        body: JSON.stringify(body)
      });
      setVerifiedOrder(order);
      setNotice(`QR verified: ${order.orderNumber} is READY for pickup.`);
      await stopCamera();
    } catch (err) {
      setError(err.message);
      if (fromCamera) {
        await stopCamera();
      }
    } finally {
      setVerifying(false);
      setTimeout(() => {
        scanBusyRef.current = false;
      }, 1200);
    }
  };

  const startCamera = async (overrideCamId) => {
    setError('');
    setNotice('');
    scanBusyRef.current = false;
    try {
      await stopCamera();
      let cameraList = cameras;
      if (cameraList.length === 0) {
        cameraList = await Html5Qrcode.getCameras();
        setCameras(cameraList || []);
      }
      const camId = overrideCamId || selectedCamId || pickCameraId(cameraList);
      if (!camId) {
        setError('No camera detected on this device. Use Upload QR Image or Manual Fallback.');
        return;
      }
      setSelectedCamId(camId);
      const scanner = new Html5Qrcode('pickup-qr-reader', {
        formatsToSupport: [Html5QrcodeSupportedFormats.QR_CODE],
        verbose: false
      });
      scannerRef.current = scanner;
      setScanning(true);
      await scanner.start(
        camId,
        {
          fps: 10,
          qrbox: (viewW, viewH) => {
            const size = Math.max(160, Math.min(240, Math.floor(Math.min(viewW, viewH) * 0.7)));
            return { width: size, height: size };
          }
        },
        (decodedText) => verifyPayload({ qrPayload: decodedText }, true),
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
    setNotice('');
    try {
      await stopCamera();
      const scanner = new Html5Qrcode('pickup-file-reader', {
        formatsToSupport: [Html5QrcodeSupportedFormats.QR_CODE],
        verbose: false
      });
      const decodedText = await scanner.scanFile(file, true);
      scanner.clear();
      await verifyPayload({ qrPayload: decodedText }, false);
    } catch {
      setError('Could not read a valid pickup QR code from that image.');
    }
  };

  const markCollected = async () => {
    if (!verifiedOrder) return;
    setError('');
    try {
      const updated = await apiFetch(`/api/staff/orders/${verifiedOrder.id}/status`, {
        method: 'POST',
        body: JSON.stringify({ status: 'COLLECTED', note: 'Collected at counter via QR verification' })
      });
      setVerifiedOrder(updated);
      setNotice(`Order ${updated.orderNumber} marked COLLECTED. Pickup QR invalidated.`);
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <main className="main-container">
      <div className="card">
        <h1 className="form-title">{t('pickupScanTitle')}</h1>
        <p className="form-sub">{t('pickupScanSub')}</p>

        {notice && <div className="alert alert-success">{notice}</div>}
        {error && <div className="alert alert-error">{error}</div>}
        {verifying && <div className="preview-banner">Verifying pickup QR with server...</div>}

        <div id="pickup-qr-reader" className="qr-reader-box">
          {!scanning && <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>Pickup QR scanner</span>}
        </div>
        <div id="pickup-file-reader" style={{ display: 'none' }} />

        {cameras.length > 1 && (
          <div className="field" style={{ maxWidth: 360, margin: '0 auto 0.8rem' }}>
            <label htmlFor="pickup-cam-select">Camera</label>
            <select
              id="pickup-cam-select"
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

        {verifiedOrder && (
          <div className={`order-card${verifiedOrder.status === 'READY' ? ' ready-border' : ''}`} style={{ marginBottom: '1.25rem' }}>
            <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.4rem' }}>
              <div>
                <strong>{verifiedOrder.orderNumber}</strong>
                <div style={{ fontSize: '0.85rem', color: 'var(--muted)' }}>
                  {verifiedOrder.userName} ({verifiedOrder.userGovtId}) · Total ₹{Number(verifiedOrder.total).toFixed(2)}
                </div>
              </div>
              <span className={`status-badge ${verifiedOrder.status}`}>{verifiedOrder.status}</span>
            </div>
            {verifiedOrder.items && verifiedOrder.items.length > 0 && (
              <ul style={{ margin: '0.5rem 0 0.75rem', paddingLeft: '1.2rem', fontSize: '0.86rem' }}>
                {verifiedOrder.items.map((it) => (
                  <li key={it.id}>
                    {lang === 'ta' ? it.nameTa : it.nameEn} — {formatQty(it.unitType || 'UNIT', it.qty - (it.removedQty || 0))}
                  </li>
                ))}
              </ul>
            )}
            {verifiedOrder.status === 'READY' && (
              <button type="button" className="btn btn-ready btn-large" style={{ width: '100%' }} onClick={markCollected}>
                {t('markCollected')}
              </button>
            )}
          </div>
        )}

        <div style={{ borderTop: '1px solid #E2DDD0', paddingTop: '0.9rem', marginTop: '0.75rem' }}>
          <button
            type="button"
            className="btn btn-outline-dark"
            style={{ width: '100%' }}
            onClick={() => setShowManual((prev) => !prev)}
          >
            {showManual ? t('hideManualFallback') : t('showManualFallback')}
          </button>

          {showManual && (
            <form
              style={{ marginTop: '0.9rem' }}
              onSubmit={(e) => {
                e.preventDefault();
                verifyPayload({ orderNumber, pickupCode }, false);
              }}
            >
              <div className="row-2">
                <div className="field">
                  <label htmlFor="orderNum">Order Number</label>
                  <input
                    id="orderNum"
                    type="text"
                    placeholder="ORD-123456789 or 123456789"
                    value={orderNumber}
                    onChange={(e) => setOrderNumber(e.target.value)}
                    required
                  />
                </div>
                <div className="field">
                  <label htmlFor="pickupCode">6-digit Pickup Code</label>
                  <input
                    id="pickupCode"
                    type="text"
                    maxLength={6}
                    placeholder="123456"
                    value={pickupCode}
                    onChange={(e) => setPickupCode(e.target.value)}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn btn-outline-dark" style={{ width: '100%' }}>
                Verify Manual Code
              </button>
            </form>
          )}
        </div>
      </div>
    </main>
  );
}
