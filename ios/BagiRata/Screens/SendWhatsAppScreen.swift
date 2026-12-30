import SwiftUI
import UIKit

private struct SharePayload: Identifiable {
    let id = UUID()
    let items: [Any]
}

struct SendWhatsAppScreen: View {
    @ObservedObject var viewModel: BagiRataViewModel

    @State private var sharePayload: SharePayload? = nil
    @State private var toastMessage: String? = nil

    var body: some View {
        let summaries = viewModel.summaries

        ZStack(alignment: .top) {
            VStack(spacing: 0) {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        headerCard(personCount: summaries.count)

                        ForEach(summaries) { summary in
                            personSummaryCard(summary)
                        }
                    }
                    .padding(16)
                }

                VStack(spacing: 8) {
                    Button {
                        let groupText = BillCalculator.buildGroupSummaryMessage(
                            summaries: summaries,
                            billTitle: viewModel.billTitle
                        )
                        var shareItems: [Any] = [groupText]
                        if let image = viewModel.scannedImage {
                            shareItems.append(image)
                        }
                        sharePayload = SharePayload(items: shareItems)
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "square.and.arrow.up")
                            Text("Bagikan Ringkasan ke Grup")
                                .font(.subheadline.weight(.semibold))
                        }
                        .foregroundColor(BagiRataColors.cyanAccent)
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                        .overlay(
                            RoundedRectangle(cornerRadius: 14)
                                .stroke(BagiRataColors.cyanAccent.opacity(0.5), lineWidth: 1)
                        )
                    }

                    Button {
                        viewModel.resetAll()
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "arrow.clockwise")
                            Text("Scan Struk Baru")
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
                .padding(16)
            }

            if let toastMessage {
                Text(toastMessage)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(BagiRataColors.background)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(BagiRataColors.emeraldPrimary)
                    .clipShape(Capsule())
                    .shadow(radius: 8)
                    .padding(.top, 12)
                    .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .sheet(item: $sharePayload) { payload in
            ActivityShareSheet(items: payload.items)
        }
    }

    private func headerCard(personCount: Int) -> some View {
        let title = viewModel.billTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        return VStack(alignment: .leading, spacing: 4) {
            Text(title.isEmpty ? "Ringkasan Tagihan" : viewModel.billTitle)
                .font(.title3.weight(.heavy))
                .foregroundColor(BagiRataColors.textPrimary)

            Text("Total Struk: \(Formatters.formatRupiah(viewModel.billGrandTotal))  •  \(personCount) Orang")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(BagiRataColors.emeraldPrimary)

            if viewModel.scannedImage != nil {
                Text("Gunakan tombol bagikan untuk mengirim foto struk beserta rincian tagihan.")
                    .font(.caption)
                    .foregroundColor(BagiRataColors.cyanAccent)
                    .padding(.top, 2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .background(
            LinearGradient(
                colors: [
                    BagiRataColors.emeraldPrimary.opacity(0.2),
                    BagiRataColors.surfaceElevated,
                ],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .overlay(
            RoundedRectangle(cornerRadius: 20)
                .stroke(BagiRataColors.emeraldPrimary.opacity(0.45), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private func personSummaryCard(_ summary: PersonBillSummary) -> some View {
        let message = BillCalculator.buildWhatsAppMessage(summary: summary, billTitle: viewModel.billTitle)

        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(BagiRataColors.emeraldPrimary.opacity(0.16))
                        .frame(width: 40, height: 40)
                        .overlay(
                            Circle()
                                .stroke(BagiRataColors.emeraldPrimary.opacity(0.45), lineWidth: 1)
                        )
                    Text(summary.person.name.first.map { String($0).uppercased() } ?? "?")
                        .font(.headline.weight(.bold))
                        .foregroundColor(BagiRataColors.emeraldPrimary)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(summary.person.name)
                        .font(.headline.weight(.bold))
                        .foregroundColor(BagiRataColors.textPrimary)

                    Text(Formatters.formatDisplayPhone(summary.person.phoneNumber))
                        .font(.caption)
                        .foregroundColor(BagiRataColors.textMuted)
                }

                Spacer()

                if summary.person.isSent {
                    HStack(spacing: 4) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.caption)
                        Text("Terkirim")
                            .font(.caption.weight(.semibold))
                    }
                    .foregroundColor(BagiRataColors.emeraldPrimary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(BagiRataColors.emeraldPrimary.opacity(0.14))
                    .clipShape(Capsule())
                }
            }

            Divider()
                .overlay(BagiRataColors.borderSubtle)

            if summary.items.isEmpty {
                Text("Belum ada item untuk orang ini.")
                    .font(.caption)
                    .foregroundColor(BagiRataColors.textMuted)
            } else {
                ForEach(Array(summary.items.enumerated()), id: \.offset) { _, share in
                    let note = share.splitCount > 1 ? " (1/\(share.splitCount))" : ""
                    HStack {
                        Text("\(share.item.name)\(note)")
                            .font(.subheadline)
                            .foregroundColor(BagiRataColors.textPrimary)
                        Spacer()
                        Text(Formatters.formatRupiah(share.shareAmount))
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(BagiRataColors.textPrimary)
                    }
                }
            }

            if summary.taxShare > 0 {
                detailRow("Pajak/PB1", Formatters.formatRupiah(summary.taxShare))
            }
            if summary.serviceShare > 0 {
                detailRow("Service", Formatters.formatRupiah(summary.serviceShare))
            }
            if summary.discountShare > 0 {
                detailRow("Diskon", "-\(Formatters.formatRupiah(summary.discountShare))")
            }

            Divider()
                .overlay(BagiRataColors.borderSubtle)

            HStack {
                Text("Total Tagihan")
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(BagiRataColors.textPrimary)

                Spacer()

                Text(Formatters.formatRupiah(summary.grandTotal))
                    .font(.title3.weight(.heavy))
                    .foregroundColor(BagiRataColors.emeraldPrimary)
            }

            HStack(spacing: 8) {
                Button {
                    Task {
                        let launched = await WhatsAppSender.openWhatsAppChat(
                            phoneNumber: summary.person.phoneNumber,
                            message: message
                        )
                        if launched {
                            viewModel.markPersonSent(personId: summary.person.id)
                        } else {
                            showToast("WhatsApp tidak ditemukan di perangkat")
                        }
                    }
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "paperplane.fill")
                            .font(.subheadline)
                        Text(summary.person.isSent ? "Kirim Ulang WA" : "Kirim ke WhatsApp")
                            .font(.subheadline.weight(.bold))
                    }
                    .foregroundColor(BagiRataColors.background)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(BagiRataColors.emeraldPrimary)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                if let receiptImage = viewModel.scannedImage {
                    Button {
                        sharePayload = SharePayload(items: [message, receiptImage])
                        viewModel.markPersonSent(personId: summary.person.id)
                    } label: {
                        Image(systemName: "photo.badge.arrow.down")
                            .font(.system(size: 17))
                            .foregroundColor(BagiRataColors.emeraldPrimary)
                            .frame(width: 44, height: 44)
                            .background(BagiRataColors.surfaceElevated)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .accessibilityLabel("Bagikan dengan Foto Struk")
                }

                Button {
                    UIPasteboard.general.string = message
                    showToast("Pesan disalin")
                } label: {
                    Image(systemName: "doc.on.doc")
                        .font(.system(size: 17))
                        .foregroundColor(BagiRataColors.cyanAccent)
                        .frame(width: 44, height: 44)
                        .background(BagiRataColors.surfaceElevated)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .accessibilityLabel("Salin Pesan")
            }
        }
        .padding(16)
        .background(BagiRataColors.surfaceCard)
        .overlay(
            RoundedRectangle(cornerRadius: 18)
                .stroke(
                    summary.person.isSent ? BagiRataColors.emeraldPrimary.opacity(0.5) : BagiRataColors.borderSubtle,
                    lineWidth: 1
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func detailRow(_ label: String, _ value: String) -> some View {
        HStack {
            Text(label)
                .font(.caption)
                .foregroundColor(BagiRataColors.textMuted)
            Spacer()
            Text(value)
                .font(.caption)
                .foregroundColor(BagiRataColors.textMuted)
        }
    }

    private func showToast(_ message: String) {
        withAnimation(.easeInOut(duration: 0.2)) {
            toastMessage = message
        }
        Task {
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            withAnimation(.easeInOut(duration: 0.2)) {
                if toastMessage == message {
                    toastMessage = nil
                }
            }
        }
    }
}
