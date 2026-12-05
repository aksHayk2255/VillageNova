# VillageNova Backend API Documentation

Base URL (local): `http://localhost:5000/api`  
Android Emulator loopback: `http://10.0.2.2:5000/api`

## Environment Variables (`.env`)
Copy `.env.example` to `.env` and fill in your credentials:
- `PORT`: Server port (default `5000`)
- `NODE_ENV`: `development` or `production`
- `MONGODB_URI`: MongoDB Atlas connection string
- `JWT_SECRET`: Strong random secret for signing JWTs
- `JWT_EXPIRES_IN`: Token lifetime (default `7d`)
- `CORS_ORIGIN`: Allowed origins (comma-separated)
- `CLOUDINARY_CLOUD_NAME`: Cloudinary cloud name
- `CLOUDINARY_API_KEY`: Cloudinary API key
- `CLOUDINARY_API_SECRET`: Cloudinary API secret
- `CLOUDINARY_FOLDER`: Target upload folder (default `villagenova/products`)

## Endpoints

### Health
- `GET /api/health` -> `{ "success": true, "message": "VillageNova API is running" }`

### Authentication (`/api/auth`)
- `POST /api/auth/register` — Public registration for `CUSTOMER` or `SELLER` (`ADMIN` blocked with `403`). Returns `{ token, user }`.
- `POST /api/auth/login` — Login using `identifier` (email or mobile number) and `password`. Returns `{ token, user }`.
- `GET /api/auth/me` — Bearer JWT required. Returns `{ user }`.
- `POST /api/auth/logout` — Bearer JWT required.

### Products (`/api/products`)
- `GET /api/products` — Public catalog of `PUBLISHED` products. Query params: `page`, `limit`, `category`, `search`, `location`, `minPrice`, `maxPrice`, `barterAvailable`, `sort` (`popularity`, `price_asc`, `price_desc`, `rating`, `newest`).
- `GET /api/products/:id` — Product detail (`PUBLISHED` publicly, or `DRAFT`/`UNAVAILABLE` for owning seller).
- `GET /api/products/seller/my-products` — `SELLER` role required. Returns all seller-owned listings.
- `POST /api/products` — `SELLER` role required (`multipart/form-data` with up to 5 JPEG/PNG/WebP images <= 5 MB each). Uploads images to Cloudinary and persists URLs in MongoDB.
- `PUT /api/products/:id` — `SELLER` role + product ownership required. Replaces/adds images and deletes removed Cloudinary assets.
- `DELETE /api/products/:id` — `SELLER` role + product ownership required. Deletes product and associated Cloudinary images.
- `PATCH /api/products/:id/availability` — `SELLER` role + ownership required. Sets or toggles `listingStatus` (`DRAFT`, `PUBLISHED`, `UNAVAILABLE`).
- `PATCH /api/products/:id/stock` — `SELLER` role + ownership required. Updates non-negative integer `quantity`.

### Orders (`/api/orders`)
- `POST /api/orders` — Authenticated user. Validates stock & availability, recalculates totals on backend, splits multi-seller items into seller-specific orders sharing `checkoutGroupId`, decrements stock atomically, supports `idempotencyKey`, and records `ORDER_PLACED` notifications.
- `GET /api/orders/my-orders` — Authenticated customer's orders (optional `status` query).
- `GET /api/orders/seller/orders` — `SELLER` role required. Seller's incoming orders (optional `status` query).
- `GET /api/orders/:id` — Authenticated customer owner or seller owner. Returns full order and `statusHistory`.
- `PATCH /api/orders/:id/status` — `SELLER` role + seller ownership required. Enforces transitions (`PENDING -> CONFIRMED|REJECTED`, `CONFIRMED -> PROCESSING|SHIPPED`, `PROCESSING -> SHIPPED`, `SHIPPED -> DELIVERED`). Restores stock on `REJECTED`.
- `PATCH /api/orders/:id/cancel` — Authenticated customer owner. Permitted only while `PENDING` or `CONFIRMED`; restores stock atomically.

### Notifications (`/api/notifications`)
- `GET /api/notifications` — Authenticated user's in-app order notifications and `unreadCount`.
- `PATCH /api/notifications/:id/read` — Mark single notification as read.
- `PATCH /api/notifications/read-all` — Mark all notifications as read.

## AI Integration (Phase 8)

All AI routes require a valid JWT Bearer token (`Authorization: Bearer <token>`) and are protected by rate limiting (`aiRateLimiter`). Gemini credentials stay strictly server-side (`GEMINI_API_KEY`, `GEMINI_MODEL`).

- `POST /api/ai/generate-description` (`SELLER`, `ADMIN`) — Generates product title, short description, detailed description, highlights, and tags strictly from seller-provided details.
- `POST /api/ai/chat` (Authenticated customer/user) — VillageNova Assistant grounded strictly in published in-stock database listings. Never invents products or mutates orders/accounts.
- `GET /api/ai/recommendations` (Authenticated customer/user) — Returns deduplicated recommendation sections (`Recommended for You`, `Popular in Your Area`, `You May Also Like`, `Recently Viewed`) from live MongoDB products and history signals.
- `POST /api/ai/analyze-product-image` (`SELLER`, `ADMIN`, `multipart/form-data` field `image`) — Optional visual-only inspection of product photos; does not verify purity/organic status or auto-reject listings.

## Barter & Goods Exchange (Phase 9)

- `GET /api/barter/products` — Published, in-stock, barter-eligible products with category/location/search/sort (`recent`, `nearby`, `popular`).
- `GET /api/barter/my-products` — Authenticated user's own published available products for offering in exchange.
- `POST /api/barter/my-products` — Create a barter-ready item owned by the authenticated user.
- `POST /api/barter/requests` — Submit a barter proposal (validates ownership, availability, non-self exchange, optional cash adjustment, optional offered item images).
- `GET /api/barter/requests/sent` — Requester's sent barter requests.
- `GET /api/barter/requests/received` — Product owner's received barter requests.
- `GET /api/barter/requests/:id` — Single barter request detail (participant-only).
- `PATCH /api/barter/requests/:id/accept` — Owner accepts a `PENDING` request (`{ "confirmed": true }`).
- `PATCH /api/barter/requests/:id/reject` — Owner rejects a `PENDING` or `COUNTER_OFFERED` request.
- `PATCH /api/barter/requests/:id/cancel` — Requester cancels a `PENDING` or `COUNTER_OFFERED` request.
- `POST /api/barter/requests/:id/counter-offer` — Owner proposes alternative quantities, cash adjustment, message, and expiry date.
- `PATCH /api/barter/requests/:id/respond-counter` — Requester accepts (`{ "action": "ACCEPT", "confirmed": true }`) or rejects (`{ "action": "REJECT" }`) a counter-offer.
- `PATCH /api/barter/requests/:id/coordinate` — Participants coordinate pickup/meetup/delivery details on `ACCEPTED` requests.
- `PATCH /api/barter/requests/:id/complete` — Each party confirms receipt; marks `COMPLETED` and atomically decrements both inventories once both confirm.
- `PATCH /api/barter/requests/:id/flag` — Flag an exchange for admin review with reason.

## Multilingual & Voice Support (Phase 10)

- `PATCH /api/auth/preferences` (Authenticated) — Saves `preferredLanguage` (`en`, `ml`, `hi`, `ta`, `kn`, `te`), `voiceInputEnabled`, and `ttsEnabled` on the user's profile.
- `POST /api/ai/translate` (Authenticated, rate-limited) — Translates seller product descriptions into `targetLanguage` (`en`, `ml`, `hi`, `ta`, `kn`, `te`), keeping the original text untouched and marking the response `aiGenerated: true`.
- `POST /api/ai/chat` — Upgraded to accept `targetLanguage`, normalize regional/mixed-language product queries (e.g. Malayalam/Hindi/Tamil/Kannada/Telugu search keywords & price bounds), and reply in the selected language.
- `GET /api/products?search=...` — Extended with regional keyword and price-phrase normalization for voice search queries.
