# Stage 4 Manual Test Guide

| # | Test | Steps | Expected Result |
| --- | --- | --- | --- |
| 1 | Health check | Open `http://localhost:8080/api/health` | `"status":"UP"`, `"stage":"4"`, `"paymentMode":"MOCK"`. |
| 2 | Full order & pickup code | Log in as `POL1001` / `Demo@1234`, add 2 items, hold stock, upload `demo-card-POL1001.png`, click **Pay (MOCK Mode)** | Redirects to live **Order Status** showing `RECEIVED`, a **ZXing Pickup QR**, and a **6-digit numeric code**. |
| 3 | Failed payment blocked | Create another hold, verify card, click **Simulate Failed Payment** | Error shown; order **never** appears on staff Order Board! |
| 4 | Staff Order Board | Log in as `STAFF001` / `Staff@123` → **Order Board** | Only paid order appears under `RECEIVED`. Click **Start Packing** → moves to `PACKING`. |
| 5 | Partial refund (missing item) | In `PACKING`, click **Remove Missing** on 1 item | Quantity decreases and partial refund amount updates. |
| 6 | Mark Ready (green!) | Click **Mark Ready** | Order moves to `READY` with Ready-green `#2FA66A` accent. On user tab (within 5s) it turns green `READY`! |
| 7 | Pickup verification | In Staff → **Pickup Scan**, enter the Order # and 6-digit code (from user screen), click **Verify Manual Code**, then **Mark Collected** | Order moves to `COLLECTED`. |
| 8 | Cancel before packing | As `POL1001`, place an order (`RECEIVED`), click **Cancel Order (Before Packing)** | Order becomes `CANCELLED`, refunded, and stock returns. |
| 9 | Unit tests | In `backend/`, run `mvnw.cmd test` | All 6 test classes pass including `OrderManagementServiceTest`. |
