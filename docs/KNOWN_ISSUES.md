# Known Issues & Scope (Stage 3)

- **Scope:** Stage 3 adds server-side cart, monthly purchase limits, 10-minute row-locked stock holds, printable dummy canteen card QR codes (ZXing), and card QR scan (camera + image upload). Payment (`MOCK` + `RAZORPAY_TEST`), live order status polling, staff order board, and pickup QR arrive in Stage 4!
- **Camera on phones:** Mobile browsers require HTTPS for camera access. On a laptop without HTTPS, use **Upload QR Image (Laptop)** with a PNG saved from **Demo Cards**.
- **Upgrading from Stage 2:** Copy your `application-local.yml` into Stage 3, run `setup.bat` (installs `html5-qrcode@2.3.9`), then run `start.bat`. No new SQL command needed (schema stays at `v1`).
