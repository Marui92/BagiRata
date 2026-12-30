import PhotosUI
import SwiftUI
import UIKit

struct ScanBillScreen: View {
    @ObservedObject var viewModel: BagiRataViewModel
    let onOpenSettings: () -> Void

    @State private var showCamera = false
    @State private var showCameraUnavailableAlert = false
    @State private var selectedPhotoItem: PhotosPickerItem? = nil

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                heroCard
                    .padding(.top, 4)

                modeIndicatorBanner

                if viewModel.isScanning {
                    scanningCard
                } else {
                    actionButtons
                }

                if let scanError = viewModel.scanError {
                    Text(scanError)
                        .font(.subheadline)
                        .foregroundColor(BagiRataColors.onErrorContainer)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(16)
                        .background(BagiRataColors.errorBg)
                        .overlay(
                            RoundedRectangle(cornerRadius: 14)
                                .stroke(BagiRataColors.errorSoft.opacity(0.4), lineWidth: 1)
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding(20)
        }
        .fullScreenCover(isPresented: $showCamera) {
            CameraPickerView { image in
                viewModel.scanReceiptImage(image)
            }
            .ignoresSafeArea()
        }
        .alert("Kamera Tidak Tersedia", isPresented: $showCameraUnavailableAlert) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Perangkat ini tidak memiliki kamera aktif. Silakan pilih foto struk dari galeri atau gunakan Contoh Struk.")
        }
        .onChange(of: selectedPhotoItem) { newItem in
            guard let newItem else { return }
            Task {
                if let data = try? await newItem.loadTransferable(type: Data.self),
                   let image = UIImage(data: data) {
                    viewModel.scanReceiptImage(image)
                }
                selectedPhotoItem = nil
            }
        }
    }

    private var heroCard: some View {
        VStack(spacing: 14) {
            ZStack {
                Circle()
                    .fill(BagiRataColors.emeraldPrimary.opacity(0.18))
                    .frame(width: 68, height: 68)
                    .overlay(
                        Circle()
                            .stroke(BagiRataColors.emeraldPrimary.opacity(0.5), lineWidth: 1)
                    )

                Image(systemName: "doc.viewfinder")
                    .font(.system(size: 32, weight: .semibold))
                    .foregroundColor(BagiRataColors.emeraldPrimary)
            }

            Text("Smart Split Bill ke WhatsApp")
                .font(.title2.weight(.bold))
                .foregroundColor(BagiRataColors.textPrimary)
                .multilineTextAlignment(.center)

            Text("Scan struk secara instan, mapping pesanan ke kontak WhatsApp teman, lalu kirim rincian tagihan otomatis.")
                .font(.subheadline)
                .foregroundColor(BagiRataColors.textMuted)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(24)
        .background(
            LinearGradient(
                colors: [
                    BagiRataColors.emeraldPrimary.opacity(0.16),
                    BagiRataColors.cyanAccent.opacity(0.08),
                    BagiRataColors.surfaceCard,
                ],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .overlay(
            RoundedRectangle(cornerRadius: 24)
                .stroke(
                    LinearGradient(
                        colors: [
                            BagiRataColors.emeraldPrimary.opacity(0.55),
                            BagiRataColors.cyanAccent.opacity(0.25),
                        ],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    private var modeIndicatorBanner: some View {
        Button(action: onOpenSettings) {
            HStack(spacing: 8) {
                Image(systemName: "sparkles")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(viewModel.hasGeminiKey ? BagiRataColors.emeraldPrimary : BagiRataColors.cyanAccent)

                Text(
                    viewModel.hasGeminiKey
                        ? "Mode: Gemini AI Vision (Aktif) • Ketuk untuk ubah"
                        : "Mode: OCR Offline • Ketuk untuk set Gemini API Key"
                )
                .font(.caption.weight(.medium))
                .foregroundColor(viewModel.hasGeminiKey ? BagiRataColors.emeraldPrimary : BagiRataColors.cyanAccent)
                .multilineTextAlignment(.leading)

                Spacer()
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .background(BagiRataColors.surfaceElevated)
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(
                        viewModel.hasGeminiKey
                            ? BagiRataColors.emeraldPrimary.opacity(0.45)
                            : BagiRataColors.cyanAccent.opacity(0.35),
                        lineWidth: 1
                    )
            )
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
    }

    private var scanningCard: some View {
        VStack(spacing: 14) {
            ProgressView()
                .progressViewStyle(CircularProgressViewStyle(tint: BagiRataColors.emeraldPrimary))
                .scaleEffect(1.3)

            Text("Menganalisis struk belanja...")
                .font(.headline)
                .foregroundColor(BagiRataColors.textPrimary)
        }
        .frame(maxWidth: .infinity)
        .padding(28)
        .background(BagiRataColors.surfaceCard)
        .overlay(
            RoundedRectangle(cornerRadius: 20)
                .stroke(BagiRataColors.emeraldPrimary.opacity(0.35), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var actionButtons: some View {
        VStack(spacing: 14) {
            Button {
                if UIImagePickerController.isSourceTypeAvailable(.camera) {
                    showCamera = true
                } else {
                    showCameraUnavailableAlert = true
                }
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: "camera.fill")
                    Text("Foto Struk Sekarang")
                        .font(.headline.weight(.bold))
                }
                .foregroundColor(BagiRataColors.background)
                .frame(maxWidth: .infinity)
                .frame(height: 58)
                .background(BagiRataColors.emeraldPrimary)
                .clipShape(RoundedRectangle(cornerRadius: 16))
            }

            PhotosPicker(selection: $selectedPhotoItem, matching: .images, photoLibrary: .shared()) {
                HStack(spacing: 10) {
                    Image(systemName: "photo.on.rectangle.angled")
                    Text("Pilih Foto Struk dari Galeri")
                        .font(.subheadline.weight(.semibold))
                }
                .foregroundColor(BagiRataColors.cyanAccent)
                .frame(maxWidth: .infinity)
                .frame(height: 54)
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(BagiRataColors.cyanAccent.opacity(0.5), lineWidth: 1)
                )
            }

            HStack(spacing: 12) {
                Button {
                    viewModel.startManualBill()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "square.and.pencil")
                            .font(.subheadline)
                        Text("Input Manual")
                            .font(.subheadline.weight(.medium))
                    }
                    .foregroundColor(BagiRataColors.textPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .overlay(
                        RoundedRectangle(cornerRadius: 14)
                            .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
                    )
                }

                Button {
                    viewModel.loadDemoReceipt()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "flask")
                            .font(.subheadline)
                        Text("Contoh Struk")
                            .font(.subheadline.weight(.medium))
                    }
                    .foregroundColor(BagiRataColors.textPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .overlay(
                        RoundedRectangle(cornerRadius: 14)
                            .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
                    )
                }
            }
        }
    }
}
