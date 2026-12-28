# Stage 3 API Reference

All state-changing requests require `X-XSRF-TOKEN` matching the `XSRF-TOKEN` cookie.

## Demo Cards (`demo` profile)
- `GET /api/demo/cards` — lists dummy demo canteen cards.
- `GET /api/demo/cards/{govtIdCode}/qr` — generates a ZXing QR PNG image.

## User Cart & Checkout (`ROLE_USER`)
- `GET /api/user/cart` — server-calculated cart, stock check, and monthly purchase limit.
- `POST /api/user/cart/items` — add item `{ productId, qty }`.
- `PUT /api/user/cart/items/{productId}` — update quantity `{ productId, qty }`.
- `DELETE /api/user/cart/items/{productId}` — remove item.
- `DELETE /api/user/cart` — clear cart.
- `POST /api/user/checkout/hold` — creates `PENDING_PAYMENT` order with `PESSIMISTIC_WRITE` row locks (10-min hold, supports `Idempotency-Key` header).
- `GET /api/user/checkout/{orderId}` — reads active hold.
- `POST /api/user/checkout/{orderId}/release` — cancels hold and restores stock.
- `POST /api/user/card/verify` — verifies `{ orderId, cardToken }` belongs to logged-in user and issues single-use `card_approvals` token.
