import React, { useRef, useState } from 'react';
import { Html5Qrcode } from 'html5-qrcode';
import { apiFetch } from '../../api/client.js';
import { useI18n } from '../../i18n/I18nContext.jsx';

export default function StaffPickupScanPage() {
  const { t } = useI18n();
  const [orderNumber, setOrderNumber] = useState('');
  const [pickupCode, setPickupCode] = useState('');
  const [verifiedOrder, setVerifiedOrder] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [scanning, setScanning] = useState(false);
  const scannerRef = useRef(null);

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

  const verifyPayload = async (body) => {
    setError('');
    setNotice('');
    try {
      const order = await apiFetch('/api/staff/pickup/verify', {
        method: 'POST',
        body: JSON.stringify(body)
      });
      setVerifiedOrder(order);
      await stopCamera();
    } catch (err) {
      setError(err.message);
    }
  };

  const startCamera = async () => {
    setError('');
    try {
      const scanner = new Html5Qrcode('pickup-qr-reader');
      scannerRef.current = scanner;
      setScanning(true);
      await scanner.start(
        { facingMode: 'environment' },
        { fps: 10, qrbox: { width: 220, height: 220 } },
        (decodedText) => verifyPayload({ qrPayload: decodedText }),
        () => {}
      );
    } catch {
      setScanning(false);
      setError('Camera could not start (phones require HTTPS). Use manual code entry or QR image upload.');
    }
  };

  const handleFileUpload = async (file) => {
    if (!file) return;
    setError('');
    try {
      await stopCamera();
      const scanner = new Html5Qrcode('pickup-file-reader');
      const decodedText = await scanner.scanFile(file, true);
      scanner.clear();
      await verifyPayload({ qrPayload: decodedText });
    } catch {
      setError('Could not read a QR code from that image.');
    }
  };

  const markCollected = async () => {
    if (!verifiedOrder) return;
    setError('');
    try {
      const updated = await apiFetch(`/api/staff/orders/${verifiedOrder.id}/status`, {
        method: 'POST',
        body: JSON.stringify({ status: 'COLLECTED', note: 'Collected at counter with card check' })
      });
      setVerifiedOrder(updated);
      setNotice(`Order ${updated.orderNumber} marked COLLECTED.`);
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

        <div id="pickup-qr-reader" className="qr-reader-box">
          {!scanning && <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>Pickup QR scanner</span>}
        </div>
        <div id="pickup-file-reader" style={{ display: 'none' }} />

        <div className="btn-row" style={{ justifyContent: 'center', marginBottom: '1.25rem' }}>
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

        <form onSubmit={(e) => {
          e.preventDefault();
          verifyPayload({ orderNumber, pickupCode });
        }}>
          <div className="row-2">
            <div className="field">
              <label>Order Number</label>
              <input
                type="text"
                placeholder="e.g. ORD-123456"
                value={orderNumber}
                onChange={(e) => setOrderNumber(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label>6-digit Pickup Code</label>
              <input
                type="text"
                inputMode="numeric"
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

        {verifiedOrder && (
          <div className="order-card" style={{ marginTop: '1.25rem' }}>
            <div className="toolbar" style={{ justifyContent: 'space-between', marginBottom: '0.4rem' }}>
              <strong>{verifiedOrder.orderNumber}</strong>
              <span className={`status-badge ${verifiedOrder.status}`}>{verifiedOrder.status}</span>
            </div>
            <div style={{ fontSize: '0.88rem', color: 'var(--muted)', marginBottom: '0.75rem' }}>
              {verifiedOrder.userName} ({verifiedOrder.userGovtId}) · Total ₹{Number(verifiedOrder.total).toFixed(2)}
            </div>
            {verifiedOrder.status === 'READY' && (
              <button type="button" className="btn btn-ready btn-large" onClick={markCollected}>
                {t('markCollected')}
              </button>
            )}
          </div>
        )}
      </div>
    </main>
  );
}
