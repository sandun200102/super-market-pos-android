# Easy Billing Supermarket POS — Android 1.3.4 (port source)

Aurevix Solution. Android 8+ (API 26); Android 12 phone and tablet are within the intended OS range. This project reuses the V1.3.4 Windows UI, assets, translations, Code 128 layout and business handlers in a native Android WebView with a private Android SQLite database. No Windows executable, Node server, cloud database or internet connection is needed for local use. Local network is only needed for LAN peripherals; Android print service may have its own requirements.

## Build a test APK on GitHub
1. Extract the ZIP. Create a new private repository and upload the project contents **including `.github/workflows/android.yml`**, preserving the folders. The root must contain `settings.gradle`, `build.gradle`, `app/` and `.github/`. Do not upload only the ZIP itself.
2. Open **Actions → Build Easy Billing Android APK → Run workflow** (select main/master). A push to main/master also triggers the build.
3. After a successful job, download the **EasyBilling-Android-v1.3.4** artifact. Extract that artifact to get `EasyBilling-Android-v1.3.4.apk`.
4. Copy the APK to the phone, open it and allow installation from that source if prompted. This is a debug-signed test APK, not a production release. Do not uninstall an existing version before exporting its database. Different CI debug signing keys can prevent updates; use a consistent private release keystore for distribution.

Alternative: Android Studio (JDK 17, SDK 35, Gradle 8.9) open the project; build debug APK. With Gradle 8.9 installed: `gradle :app:assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`. A Gradle wrapper is not bundled; the Actions workflow installs Gradle.

## First launch and local data
Choose a developer password (at least 12 characters) on the first launch, then create your administrator account (at least 8 characters). Keep both passwords safe. The developer password is stored as a salted PBKDF2 hash. User passwords use the same method (210,000 iterations). This is local first-install provisioning, not a vendor licensing system. Settings, users, products, stock, FIFO batches, sales and other records are stored in the private `pos.sqlite` database. The original Windows scrypt password format and SQLite backup format are not directly compatible with this port. CSV product imports are supported, not full Windows database migration. No cross-device sync.

Export an Android JSON backup through Settings → Developer Settings → Backup to a chosen document location. This contains sensitive business data and password hashes; keep it secure. Restore requires developer verification and creates an internal pre-restore snapshot. Auto/scheduled Windows backup folders are not supported. Uninstalling or clearing app data deletes local data.

## Port coverage and hardware limits
All 15 original module pages and core business handlers are retained: Overview, Checkout, Products, Stock, GRN, Suppliers, Customers, Finance, Billing history, Users & roles, Settings, Daily settlement, Audit logs, Categories & brands, Supplier returns. Hold/resume, FIFO costing, loss warning, retail/wholesale, returns, supplier invoice outstanding and reports are carried over. Mobile CSS adds viewport sizing, 44px touch controls, responsive grids, scrollable data tables, drawer navigation and compact login. Visual parity is not pixel-identical on a phone.

- USB OTG HID, Bluetooth HID and wireless receiver scanners: pair/connect in Android, choose scanner type and test in Settings. Android device list shows connected keyboard-class input devices; selection is informational. Configure Enter suffix. USB serial/COM, direct BLE, Bluetooth SPP scanner, and camera barcode scanning are not implemented.
- Receipts/reports: Android system print service/print dialog (not silent Windows printing). Thermal printer needs a compatible Android print service; custom paper selection depends on the service. Direct raw receipt printing over Bluetooth/USB is not implemented.
- Code 128 labels: Android print service or direct ESC/POS LAN / classic Bluetooth SPP. Pair printer in Android, enter MAC address in Bluetooth printer field, or set IP and port for LAN. The direct raster path uses 24-row blocks. Gap sensing and hardware compatibility not verified. Raw printer writes do not prove the physical print completed.
- Cash drawer: configured LAN ESC/POS printer; original cash/split trigger retained. USB/Bluetooth drawer pulses not implemented.
- CSV product import/export and templates, PNG/JPEG/WebP logo/image picker, Android JSON backup/restore. XLSX and Windows file paths/auto-backup are not implemented.

## Verification status
`node tests/business-smoke.cjs` runs original business handlers with a mocked native bridge (not real Android SQLite or native crypto). It checks setup/login, GRN, FIFO sale, hold/resume, loss warning, stock, backup/restore, and access guard. JavaScript syntax and archive integrity checked. Android SDK/Gradle and network unavailable in the authoring environment: APK compilation, installation, device layout, actual SQLite bridge, Android print service, scanner and physical hardware tests remain outstanding. This is a test source port, not a verified production APK. Do not use live shop data until end-to-end testing and security review are complete.
