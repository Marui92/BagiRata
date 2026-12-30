# BagiRata iOS

Versi native iOS (SwiftUI, iOS 16+) dari aplikasi **BagiRata** — Smart Split Bill ke WhatsApp.

## Fitur (Parity dengan Android v1.2.2)

- **Scan Struk**: Foto langsung dari kamera (`UIImagePickerController`), pilih dari galeri (`PhotosUI`), input manual, atau muat contoh struk.
- **Dual OCR Engine**:
  - **Gemini AI Vision** (`gemini-3.5-flash-lite`) dengan API key tersimpan aman di iOS Keychain (`ApiKeyStore`).
  - **Offline On-Device OCR** menggunakan Apple **Vision** (`VNRecognizeTextRequest`) + preprocessing CoreImage (grayscale + contrast boost 1.45x) + row reconstruction untuk struk POS Indonesia (single-line & 2-line Moka/Pawoon/Majoo).
- **Review & Edit Item**: Ubah nama acara/restoran, lihat foto struk asli, tambah/edit/hapus item, atur Pajak/PB1, Service Charge, dan Diskon.
- **Mapping Kontak WhatsApp**: Pilih kontak langsung lewat `CNContactPickerViewController` (tanpa izin penuh Contacts) atau input nomor manual, toggle patungan per item, atau bagi rata semua item.
- **Kirim ke WhatsApp**: Buka chat WhatsApp langsung (`whatsapp://send` / fallback `https://api.whatsapp.com/send`), bagikan rincian beserta foto struk via iOS Share Sheet, salin pesan, atau bagikan ringkasan grup.

## Cara Menjalankan

### 1. Buka di Xcode
```bash
open ios/BagiRata.xcodeproj
```
Pilih target **BagiRata**, atur Development Team di **Signing & Capabilities** (untuk perangkat fisik), lalu tekan **⌘R**.

> **Catatan**: Fitur kamera & kirim langsung via skema `whatsapp://` memerlukan perangkat iPhone fisik; di Simulator gunakan galeri foto atau tombol **Contoh Struk**.

### 2. Jalankan Unit Test Core (tanpa perlu buka Xcode)
```bash
swift test --package-path ios
```
