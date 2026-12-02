# Easy Billing Supermarket POS — Android 1.3.6 (vendor activation)

Aurevix Solution. Android 8+ (API 26); Android 12 phone and tablet are within the intended OS range. This project reuses the V1.3.4 Windows UI, assets, translations, Code 128 layout and business handlers in a native Android WebView with a private Android SQLite database. No Windows executable, Node server, cloud database or internet connection is needed for local use. Local network is only needed for LAN peripherals; Android print service may have its own requirements.

## Build a test APK on GitHub
1. Extract the ZIP. Create a new private repository and upload the project contents **including `.github/workflows/android.yml`**, preserving the folders. The root must contain `settings.gradle`, `build.gradle`, `app/` and `.github/`. Do not upload only the ZIP itself.
2. In repository Settings → Secrets and variables → Actions → New repository secret, add `EASYBILLING_DEVELOPER_PASSWORD` with your private password (at least 12 characters). Never commit the password. Then open **Actions → Build Easy Billing Android APK → Run workflow** (select main/master). A push to main/master also triggers the build.
3. After a successful job, download the **EasyBilling-Android-v1.3.6** artifact. Extract that artifact to get `EasyBilling-Android-v1.3.6.apk`.
4. Copy the APK to the phone, open it and allow installation from that source if prompted. This is a debug-signed test APK, not a production release. Do not uninstall an existing version before exporting its database. Different CI debug signing keys can prevent updates; use a consistent private release keystore for distribution.

Alternative: Android Studio (JDK 17, SDK 35, Gradle 8.9) open the project; build debug APK. With Gradle 8.9 installed, set environment variable `EASYBILLING_DEVELOPER_PASSWORD` privately, then run `gradle :app:assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`. A Gradle wrapper is not bundled; the Actions workflow installs Gradle.

## First launch and local data
Enter the vendor password configured at build time, then create the first administrator (at least 8 characters). The build fails if the secret is missing or shorter than 12 characters. Only a random salt and PBKDF2-HMAC-SHA256 verifier (210,000 iterations) are included in the APK; the native bridge checks the entered password. Existing V1.3.4 users retain their login/data and developer settings require the new build password. New installations require verification before admin creation. Clearing data requires verification again. Existing installations with users do not require reactivation. Shop setup remains in protected Settings. Keep the same private password across builds unless intentionally rotating it. Offline checks are not tamper-proof or a per-device licensing service. Settings, users, products, stock, FIFO batches, sales and other records are stored in the private `pos.sqlite` database. The original Windows scrypt password format and SQLite backup format are not directly compatible with this port. CSV product imports are supported, not full Windows database migration. No cross-device sync.

Export an Android JSON backup through Settings → Developer Settings → Backup to a chosen document location. This contains sensitive business data and password hashes; keep it secure. Restore requires developer verification and creates an internal pre-restore snapshot. Auto/scheduled Windows backup folders are not supported. Uninstalling or clearing app data deletes local data.

## Port coverage and hardware limits
All 15 original module pages and core business handlers are retained: Overview, Checkout, Products, Stock, GRN, Suppliers, Customers, Finance, Billing history, Users & roles, Settings, Daily settlement, Audit logs, Categories & brands, Supplier returns. Hold/resume, FIFO costing, loss warning, retail/wholesale, returns, supplier invoice outstanding and reports are carried over. Mobile CSS adds viewport sizing, 44px touch controls, responsive grids, scrollable data tables, drawer navigation and compact login. Visual parity is not pixel-identical on a phone.

- USB OTG HID, Bluetooth HID and wireless receiver scanners: pair/connect in Android, select connection type, list paired Bluetooth devices or keyboard input devices, save and test. Device selection is informational; HID input is routed by Android, not restricted to the selected MAC. Configure Enter suffix. Camera scanning uses bundled ZXing in Checkout, GRN, Products and Settings. USB serial/COM, direct BLE and SPP scanner input are not implemented.
- Receipts: direct classic Bluetooth SPP ESC/POS raster printing (58 mm / 384 dots or 80 mm / 576 dots), or Android Print Service. Reports retain Android Print Service. Pair printer in Android, select it from the paired list, test connection and save profile. Direct USB receipts are not implemented.
- Code 128 labels: Android Print Service or direct ESC/POS LAN / classic Bluetooth SPP. Select paired printer or LAN IP and port. Raster output uses 24-row blocks. Gap sensing and hardware compatibility are unverified.
- Cash drawer: LAN or selected Bluetooth bill printer ESC/POS pulse; cash/split trigger retained. Hardware support depends on printer.
- CSV product import/export and templates, PNG/JPEG/WebP logo/image picker, Android JSON backup/restore. XLSX and Windows file paths/auto-backup are not implemented.

## Verification status
`node tests/business-smoke.cjs` runs original business handlers with a mocked native bridge (not real Android SQLite or native crypto). It checks setup/login, GRN, FIFO sale, hold/resume, loss warning, stock, backup/restore, and access guard. JavaScript syntax and archive integrity checked. Android SDK/Gradle and network unavailable in the authoring environment: APK compilation, installation, device layout, actual SQLite bridge, Android print service, scanner and physical hardware tests remain outstanding. This is a test source port, not a verified production APK. Do not use live shop data until end-to-end testing and security review are complete.

V1.3.6: camera permission is requested by the bundled ZXing capture activity; Nearby Devices permission is required on Android 12+. No internet is needed for camera decoding after installation. Android compilation and physical tests have not been performed. GitHub build downloads ZXing dependency.

### v1.3.7 Mobile layout update
- Mobile top bar, permission-aware bottom navigation and dashboard shortcuts.
- Mobile login card, uncropped setup artwork (contain), vertically scrollable authentication including keyboard resize.
- Responsive table row cards, forms and dialogs at widths up to 850 CSS px; tablet layout at larger widths.
- Checkout product browser collapses on narrow screens; camera and barcode field share a row. Existing payment and stock logic retained.
- No horizontal scrolling intended for phone data grids. Long pages retain vertical scrolling so controls stay reachable.
- SDK-fix workflow retained, output `EasyBilling-Android-v1.3.7.apk`.
- Native-bridge smoke tests and JS syntax pass. Browser navigation was blocked by the test environment; Android compilation and device visual/hardware validation not performed.

### v1.3.9 Camera fix
Barcode scan uses explicit in-app ZXing activity and requests camera permission before launch. Product photo/document pickers remain separate. Physical camera and APK compilation require testing. Artifact: EasyBilling-Android-v1.3.9.apk.
