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

## Prerequisites

Install the following before running the project on a newly cloned machine:

- **Git**
- **Node.js** (v18+ or v20+ recommended for `node --watch` and `node --test`) & **npm**
- **MongoDB**: either a **MongoDB Atlas** cluster (recommended for multi-laptop sync) or a local **MongoDB Community Server** (`127.0.0.1:27017`)
- **Java JDK 17** (or Android Studio's bundled JBR)
- **Android Studio** / **Android SDK** (Compile SDK 37, Platform Tools with `adb`)

---

## Quick Start After GitHub Clone

### 1. Clone the Repository

```bash
git clone https://github.com/aksHayk2255/VillageNova.git
cd VillageNova
```

---

### 2. Backend Setup & Run (`backend/`)

1. Navigate to the backend folder and install dependencies:
   ```bash
   cd backend
   npm install
   ```

2. Create your `.env` file from `.env.example`:
   - **Windows (PowerShell)**:
     ```powershell
     Copy-Item .env.example .env
     ```
   - **macOS / Linux / Git Bash**:
     ```bash
     cp .env.example .env
     ```

3. Edit `backend/.env` with your credentials and database URI:
   ```env
   # Server
   PORT=5000
   NODE_ENV=development

   # MongoDB Atlas Connection String (or mongodb://127.0.0.1:27017/villagenova for local MongoDB)
   MONGODB_URI=mongodb+srv://<username>:<password>@<cluster-url>/villagenova?retryWrites=true&w=majority

   # JWT Authentication
   JWT_SECRET=replace_with_a_long_random_secret_at_least_32_characters
   JWT_EXPIRES_IN=7d

   # CORS Allowed Origins (comma-separated, or * for local development only)
   CORS_ORIGIN=*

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
   > **Note (MongoDB Atlas on multiple laptops):** Ensure each laptop's public IP address is added under **Network Access** in your MongoDB Atlas dashboard.

4. *(Optional — only if starting with an empty database)* Seed the Kerala demo catalogue or create an admin user:
   ```bash
   npm run seed:kerala
   node scripts/createAdmin.js <admin-email> <password-min-6-chars>
   ```

5. Start the backend server:
   - **Development mode (auto-reload)**:
     ```bash
     npm run dev
     ```
   - **Standard mode**:
     ```bash
     npm start
     ```

6. Verify the backend is running:
   - **Windows (PowerShell)**:
     ```powershell
     Invoke-RestMethod -Uri "http://127.0.0.1:5000/api/health"
     ```
   - **macOS / Linux / Git Bash**:
     ```bash
     curl http://127.0.0.1:5000/api/health
     ```
   Expected response:
   ```json
   {"success":true,"message":"VillageNova API is running"}
   ```

---

### 3. Android App Setup & Run (`app/`)

Open a **new terminal** in the repository root (`VillageNova/`), keeping the backend running in the first terminal.

1. Ensure `local.properties` exists in the project root with your Android SDK path (Android Studio generates this automatically when you open the project):
   ```properties
   sdk.dir=C\:\\Users\\<YourUser>\\AppData\\Local\\Android\\Sdk
   MAPS_API_KEY=
   ```
   *(On macOS/Linux, use `sdk.dir=/Users/<YourUser>/Library/Android/sdk` or `~/Android/Sdk`.)*

2. Choose **Option A (Emulator)** or **Option B (Physical Mobile Device via USB)**:

#### Option A: Run on Android Emulator

The debug build defaults to `http://10.0.2.2:5000/api/`, which routes from the Android emulator to port `5000` on your host machine.

- **Windows (PowerShell)**:
  ```powershell
  .\gradlew.bat installDebug
  adb shell am start -n com.villagenova.app/.MainActivity
  ```
- **macOS / Linux**:
  ```bash
  ./gradlew installDebug
  adb shell am start -n com.villagenova.app/.MainActivity
  ```

#### Option B: Run on a Physical Mobile Phone (USB + `adb reverse`)

Debug builds allow cleartext HTTP to `10.0.2.2`, `localhost`, and `127.0.0.1` via `app/src/debug/res/xml/network_security_config.xml`. Over USB, `adb reverse` forwards `127.0.0.1:5000` on your phone to port `5000` on your laptop:

1. Enable **Developer Options** and **USB Debugging** on your phone, connect via USB, and allow the USB debugging prompt.
2. Verify the device is detected:
   ```bash
   adb devices
   ```
3. Forward port `5000` from the phone to your laptop:
   ```bash
   adb reverse tcp:5000 tcp:5000
   ```
4. Build and install the debug APK pointing to `http://127.0.0.1:5000/api/`:
   - **Windows (PowerShell)**:
     ```powershell
     .\gradlew.bat installDebug -PDEBUG_API_BASE_URL=http://127.0.0.1:5000/api/
     adb shell am start -n com.villagenova.app/.MainActivity
     ```
   - **macOS / Linux**:
     ```bash
     ./gradlew installDebug -PDEBUG_API_BASE_URL=http://127.0.0.1:5000/api/
     adb shell am start -n com.villagenova.app/.MainActivity
     ```
   > **Tip:** To avoid passing `-PDEBUG_API_BASE_URL=...` every time, add `DEBUG_API_BASE_URL=http://127.0.0.1:5000/api/` to `local.properties` (which is gitignored). Re-run `adb reverse tcp:5000 tcp:5000` whenever you reconnect the USB cable.

#### Common Windows Setup Tips
- If Gradle reports `JAVA_HOME is not set`, point it to Android Studio's bundled JBR in PowerShell before running `.\gradlew.bat`:
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
  ```
- If `adb` is not in your `PATH`, invoke it from your Android SDK:
  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
  ```

---

## Running Tests & Builds

### Backend Tests
```bash
cd backend
npm test
```

### Android Unit Tests, Lint & Debug APK
- **Windows (PowerShell)**:
  ```powershell
  .\gradlew.bat testDebugUnitTest lintDebug compileDebugAndroidTestKotlin assembleDebug
  ```
- **macOS / Linux**:
  ```bash
  ./gradlew testDebugUnitTest lintDebug compileDebugAndroidTestKotlin assembleDebug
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

## Demo Payments & Delivery Maps (Phase 12)

- Online checkout creates the normal order, then uses `/api/payments/demo/*` to record a simulated payment attempt. `PENDING`, `SUCCESS`, and `FAILED` are backend-owned statuses; retrying a failed attempt does not create another order. All online transactions are labeled **DEMO** and transfer no money. COD remains `COD_PENDING` until the owning seller or an administrator marks it collected.
- Payment history is available at `GET /api/payments/my-transactions`. No Razorpay or real payment gateway is integrated.
- Google Maps selection is optional. Configure `MAPS_API_KEY` through a local Gradle property, environment variable, or the root `local.properties`; do not commit a key. Restrict a configured Android Maps key to the app package and signing certificate. Without a key, checkout continues with manual address entry and optional coordinates.
- The debug API URL defaults to `http://10.0.2.2:5000/api/` for an Android emulator. For a physical device over USB, use `http://127.0.0.1:5000/api/` and run `adb reverse tcp:5000 tcp:5000`.
