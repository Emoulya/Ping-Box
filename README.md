# PingBox

Aplikasi Android pribadi berbasis luring (*offline-only*) untuk mengarsipkan dan mencatat riwayat notifikasi secara otomatis agar informasi penting tidak ikut hilang saat panel notifikasi sistem dibersihkan (*Clear All*).

## Fitur Utama

- **Pencatatan Otomatis & Utuh:** Menyimpan nama dan ikon aplikasi pengirim, judul, isi lengkap (`BigTextStyle`, `InboxStyle`), serta tanggal dan jam masuk. Untuk aplikasi pesan (`MessagingStyle`), pesan beruntun digabungkan secara inkremental sehingga seluruh untaian percakapan tetap utuh.
- **Pengelompokan Per Tanggal:** Ringkasan jumlah notifikasi per hari beserta daftar kronologis dari yang terbaru ke terlama serta tampilan detail lengkap dan salin cepat kode OTP.
- **Filter Sumber Opt-In:** Secara default seluruh aplikasi tidak dicatat. Pengguna memilih langsung aplikasi yang diizinkan pada halaman **Sumber** dilengkapi pencarian nama dan paket aplikasi.
- **Pencarian & Filter Multi-Kriteria:** Pencarian instan berbasis SQLite **FTS4** mencakup judul, isi pesan, pesan chat beruntun, serta filter berdasarkan aplikasi, rentang tanggal, dan item terpin.
- **Filter Anti-Sampah & Deduplikasi:** Mengabaikan notifikasi sementara/berjalan (pemutar musik, progress unduhan, timer), ringkasan grup kosong, serta mencegah pencatatan ganda dalam rentang waktu berdekatan.
- **Privasi Penuh di Perangkat:**
  - Tanpa izin jaringan (`INTERNET` dan `ACCESS_NETWORK_STATE` dihapus melalui `tools:node="remove"` di `AndroidManifest.xml`).
  - Database **Room + FTS4** dienkripsi dengan **SQLCipher (AES-256)** dan kunci acak yang dibungkus oleh **Android Keystore (`AES/GCM/NoPadding`)**.
  - Mendukung kunci akses aplikasi via **Biometrik / Kredensial Perangkat** serta pemblokiran pratinjau di *Recent Apps* (`FLAG_SECURE`).
- **Indikator Status Layanan:** Pemantauan izin akses notifikasi, koneksi binder `NotificationListenerService`, dan pengecualian optimasi baterai langsung di halaman utama.

## Tumpukan Teknologi

- **Bahasa & UI:** Kotlin, Jetpack Compose (`compose-bom:2026.09.00`), Material 3 Adaptive, Navigation 3 (`1.2.2`)
- **Arsitektur & DI:** Clean Architecture, Hilt (`2.60.1`), Coroutines & Flow
- **Penyimpanan & Keamanan:** Room (`2.8.5`), SQLCipher (`4.21.0`), Jetpack DataStore (`1.3.0`), Android Keystore, Biometric Compose (`1.4.0`), WorkManager (`2.12.0`)
- **Build System:** Android Gradle Plugin `9.5.0` (built-in Kotlin), Gradle `9.6.0`, KSP `2.3.14`, `minSdk 29`, `targetSdk 37`, `compileSdk 37`

## Catatan Penting Android 13+ & Android 15+

1. **Restricted Settings (Android 13+):** Jika APK dipasang langsung (*sideload*), sistem mengunci sakelar Akses Notifikasi secara default. Buka **Info Aplikasi PingBox > menu kanan atas > Izinkan setelan terbatas** terlebih dahulu.
2. **Redaksi OTP Sistem (Android 15+):** Pada Android 15 ke atas, OS menyembunyikan isi notifikasi OTP dari aplikasi pendengar pihak ketiga (`RECEIVE_SENSITIVE_NOTIFICATIONS`). Untuk penggunaan pribadi pada perangkat sendiri, akses dapat diberikan via ADB:
   ```bash
   adb shell cmd appops set --user 0 com.pingbox.app RECEIVE_SENSITIVE_NOTIFICATIONS allow
   ```

## Menjalankan Build & Pengujian

```bash
# Kompilasi debug APK
./gradlew :app:assembleDebug

# Jalankan seluruh unit test dan pengujian UI Robolectric
./gradlew :app:testDebugUnitTest

# Jalankan pemeriksaan Android Lint
./gradlew :app:lintDebug

# Jalankan pengujian database terenkripsi SQLCipher di perangkat/emulator
./gradlew :app:connectedDebugAndroidTest
```
