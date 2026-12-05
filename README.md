# VillageNova – AI-Powered Smart Rural E-Commerce and Barter Platform

**Tagline:** Connecting Villages, Empowering Communities.

VillageNova is a full-stack rural commerce and community barter marketplace built with a native Android client (Kotlin, Jetpack Compose, Material 3, MVVM) and a Node.js/Express + MongoDB + Cloudinary + Google Gemini backend.

---

## Project Architecture

- **Android App (`app/`)**:
  - Kotlin, Jetpack Compose, Material 3 (dark-green visual identity `#0D1B14`, `#245C3A`, `#79C99A`, `#17291F`, `#E8B84A`), Navigation Compose, MVVM, Retrofit/OkHttp, Coil, SQLite (`VillageNovaDatabaseHelper`), and Android Keystore AES-GCM (`KeystoreTokenStorage`).
  - Covers Splash, Onboarding, Role Selection & Auth (`CUSTOMER` / `SELLER`), Customer Discovery & Search, Barter Exchange, SQLite-persisted Shopping Cart, Multi-Seller Checkout, Order History & Timeline, Notifications, Seller Dashboard & Inventory/Order Management, and Phase 8 Gemini AI features.
- **Backend API (`backend/`)**:
  - Node.js, Express.js, MongoDB/Mongoose, JWT, bcrypt, Cloudinary + Multer, CORS, `express-rate-limit`, and Google Gemini REST integration.

---

## Backend Setup & Environment Configuration

1. Copy the environment template:
   ```bash
   cd backend
   cp .env.example .env
   ```
2. Install dependencies:
   ```bash
   npm install
   ```
3. Configure `backend/.env`:
   ```env
   PORT=5000
   NODE_ENV=development

   # MongoDB Atlas Connection String
   MONGODB_URI=mongodb+srv://<username>:<password>@<cluster-url>/villagenova?retryWrites=true&w=majority

   # JWT Authentication
   JWT_SECRET=replace_with_a_long_random_secret_at_least_32_characters
   JWT_EXPIRES_IN=7d

   # CORS
   CORS_ORIGIN=http://localhost:3000,http://10.0.2.2:5000

   # Cloudinary Image Storage
   CLOUDINARY_CLOUD_NAME=your_cloudinary_cloud_name
   CLOUDINARY_API_KEY=your_cloudinary_api_key
   CLOUDINARY_API_SECRET=your_cloudinary_api_secret
   CLOUDINARY_FOLDER=villagenova/products

   # Google Gemini AI (Server-Side Only — Never Expose in Mobile Code)
   GEMINI_API_KEY=your_gemini_api_key
   GEMINI_MODEL=gemini-2.5-flash
   GEMINI_TIMEOUT_MS=20000
   ```
4. Start the backend server:
   ```bash
   npm run dev
   ```

---

## AI Features (Phase 8)

All Gemini API calls run exclusively through `backend/src/services/geminiService.js` and `backend/src/services/aiService.js` with authentication, input sanitization, rate limiting (`aiRateLimiter`), request timeouts, and privacy guards (passwords, tokens, and unnecessary PII are never sent to Gemini). A server-side `GEMINI_API_KEY` is required for live generation; without it, AI endpoints return a configuration error. Assistant product cards are checked against live listings, while assistant explanatory text and suggested prompts use fixed localized copy rather than unverified model prose.

### Endpoints

| Endpoint | Role / Auth | Purpose |
|---|---|---|
| `POST /api/ai/generate-description` | Authenticated `SELLER` / `ADMIN` | Generates title, short & detailed descriptions, highlights, and tags grounded only in seller-provided details. |
| `POST /api/ai/chat` | Authenticated user | **VillageNova Assistant** conversational shopping guide grounded strictly in published in-stock MongoDB listings. |
| `GET /api/ai/recommendations` | Authenticated user | Personalized & deduplicated marketplace sections (*Recommended for You*, *Popular in Your Area*, *You May Also Like*, *Recently Viewed*). |
| `POST /api/ai/analyze-product-image` | Authenticated `SELLER` / `ADMIN` | Optional visual-only photo assessment (`image` multipart upload) reporting visible observations and image quality feedback without auto-rejecting listings or certifying purity. |

---

## Barter & Goods Exchange System (Phase 9)

- **Seller Product Barter Settings**: Sellers can enable barter per listing and configure preferred exchange categories (`barterPreferredCategories`), specific desired items (`barterPreferredItems`), exchange notes (`barterPreferences`), and whether partial cash adjustments are allowed (`barterPartialCashAllowed`).
- **Customer & Seller Barter Flows**:
  - **Barter Hub** (`GET /api/barter/products`): Displays published in-stock `barterAvailable` listings with category, location, keyword, nearby, and recency filters.
  - **Propose Exchange** (`POST /api/barter/requests`): Validates requester ownership of offered item, stock sufficiency, non-self exchange, and optional cash adjustment proposals (no payment processing).
  - **Negotiation & Lifecycle**: Supports `PENDING`, `ACCEPTED` (explicit confirmation required), `REJECTED`, `COUNTER_OFFERED` (with expiry and `offerHistory` audit trail), `CANCELLED`, and `COMPLETED` (marked completed and atomically updates both inventories only after both parties confirm receipt).
  - **Coordination & Dispute Review**: `ACCEPTED` exchanges support pickup/meetup/delivery coordination (`PATCH /api/barter/requests/:id/coordinate`) and flagging issues for admin review (`PATCH /api/barter/requests/:id/flag`), backed by real-time in-app notifications.

---

## Running Tests & Builds

### Backend Tests
```bash
cd backend
npm test
```

### Android Unit Tests, Lint & Debug APK
```powershell
.\gradlew.bat testDebugUnitTest lintDebug compileDebugAndroidTestKotlin assembleDebug
```

---

## Demo Payments & Delivery Maps (Phase 12)

- Online checkout creates the normal order, then uses `/api/payments/demo/*` to record a simulated payment attempt. `PENDING`, `SUCCESS`, and `FAILED` are backend-owned statuses; retrying a failed attempt does not create another order. All online transactions are labeled **DEMO** and transfer no money. COD remains `COD_PENDING` until the owning seller or an administrator marks it collected.
- Payment history is available at `GET /api/payments/my-transactions`. No Razorpay or real payment gateway is integrated.
- Google Maps selection is optional. Configure `MAPS_API_KEY` through a local Gradle property, environment variable, or the root `local.properties`; do not commit a key. Restrict a configured Android Maps key to the app package and signing certificate. Without a key, checkout continues with manual address entry and optional coordinates.
- The debug API URL defaults to `http://10.0.2.2:5000/api/` for an Android emulator. For a physical device, set `DEBUG_API_BASE_URL` to a reachable backend URL using a Gradle property, environment variable, or root `local.properties`. Over USB, you can use `http://127.0.0.1:5000/api/` and run `adb reverse tcp:5000 tcp:5000`; on Wi-Fi, use the computer's reachable LAN address.
