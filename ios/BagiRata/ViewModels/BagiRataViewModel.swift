import Foundation
import SwiftUI
import UIKit

enum SplitStep: Int, CaseIterable, Identifiable {
    case scan = 1
    case reviewItems = 2
    case mapping = 3
    case sendWhatsApp = 4

    var id: Int { rawValue }
    var stepNumber: Int { rawValue }

    var title: String {
        switch self {
        case .scan: return "Scan Struk"
        case .reviewItems: return "Cek Item"
        case .mapping: return "Mapping WA"
        case .sendWhatsApp: return "Kirim WA"
        }
    }

    var shortTitle: String {
        title.components(separatedBy: " ").first ?? title
    }
}

@MainActor
final class BagiRataViewModel: ObservableObject {
    @Published var currentStep: SplitStep = .scan
    @Published var billTitle: String = "Makan Bareng"
    @Published var scannedImage: UIImage? = nil
    @Published var isScanning: Bool = false
    @Published var scanError: String? = nil
    @Published var items: [BillItem] = []
    @Published var extras: BillExtras = BillExtras()
    @Published var people: [Person] = []
    @Published var rawOcrLines: [String] = []
    @Published var hasGeminiKey: Bool = false

    init() {
        hasGeminiKey = !ApiKeyStore.getGeminiApiKey().isEmpty
    }

    var itemsSubtotal: Int64 {
        items.reduce(0) { $0 + $1.totalPrice }
    }

    var billGrandTotal: Int64 {
        max(0, itemsSubtotal + extras.taxAmount + extras.serviceAmount - extras.discountAmount)
    }

    var unassignedCount: Int {
        items.filter { $0.assignedPersonIds.isEmpty }.count
    }

    var summaries: [PersonBillSummary] {
        BillCalculator.calculatePersonSummaries(items: items, people: people, extras: extras)
    }

    func goToStep(_ step: SplitStep) {
        currentStep = step
        scanError = nil
    }

    func navigateBack() {
        switch currentStep {
        case .scan:
            break
        case .reviewItems:
            goToStep(.scan)
        case .mapping:
            goToStep(.reviewItems)
        case .sendWhatsApp:
            goToStep(.mapping)
        }
    }

    func saveGeminiApiKey(_ newKey: String) {
        ApiKeyStore.setGeminiApiKey(newKey)
        hasGeminiKey = !newKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    func currentGeminiApiKey() -> String {
        ApiKeyStore.getGeminiApiKey()
    }

    func scanReceiptImage(_ image: UIImage) {
        scannedImage = image
        isScanning = true
        scanError = nil

        Task {
            let geminiKey = ApiKeyStore.getGeminiApiKey()
            var fallbackNotice: String? = nil

            do {
                let parsed: ParsedReceipt
                if !geminiKey.isEmpty {
                    do {
                        let geminiParsed = try await GeminiReceiptScanner.scanReceipt(image: image, apiKey: geminiKey)
                        if !geminiParsed.items.isEmpty {
                            parsed = geminiParsed
                        } else {
                            fallbackNotice = "Gemini AI gagal (hasil kosong), beralih ke OCR offline."
                            parsed = try await ReceiptOcrHelper.scanReceipt(from: image)
                        }
                    } catch {
                        fallbackNotice = "Gemini AI gagal (\(error.localizedDescription)), beralih ke OCR offline."
                        parsed = try await ReceiptOcrHelper.scanReceipt(from: image)
                    }
                } else {
                    parsed = try await ReceiptOcrHelper.scanReceipt(from: image)
                }

                isScanning = false
                if let merchant = parsed.detectedMerchant, !merchant.isEmpty {
                    billTitle = merchant
                }
                items = parsed.items
                extras = parsed.extras
                rawOcrLines = parsed.rawLines
                currentStep = .reviewItems
                if let notice = fallbackNotice {
                    scanError = notice
                } else if parsed.items.isEmpty {
                    scanError = "Struk terbaca, tapi item belum terdeteksi otomatis. Silakan tambah manual."
                } else {
                    scanError = nil
                }
            } catch {
                isScanning = false
                scanError = "Gagal membaca struk: \(error.localizedDescription)"
            }
        }
    }

    func startManualBill() {
        items = []
        extras = BillExtras()
        scanError = nil
        currentStep = .reviewItems
    }

    func loadDemoReceipt() {
        billTitle = "Warung Kopi Nusantara"
        items = [
            BillItem(name: "Nasi Goreng Spesial", quantity: 2, totalPrice: 70_000),
            BillItem(name: "Ayam Bakar Madu", quantity: 1, totalPrice: 45_000),
            BillItem(name: "Pizza Margherita (Sharing)", quantity: 1, totalPrice: 96_000),
            BillItem(name: "Es Teh Manis", quantity: 3, totalPrice: 30_000),
            BillItem(name: "Kopi Susu Gula Aren", quantity: 1, totalPrice: 28_000),
        ]
        extras = BillExtras(taxAmount: 26_900, serviceAmount: 13_450, discountAmount: 0)
        scannedImage = nil
        scanError = nil
        currentStep = .reviewItems
    }

    func addItem(name: String, quantity: Int, totalPrice: Int64) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, totalPrice > 0 else { return }
        items.append(BillItem(name: trimmed, quantity: max(1, quantity), totalPrice: totalPrice))
    }

    func updateItem(id: String, name: String, quantity: Int, totalPrice: Int64) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, totalPrice > 0 else { return }
        guard let index = items.firstIndex(where: { $0.id == id }) else { return }
        items[index].name = trimmed
        items[index].quantity = max(1, quantity)
        items[index].totalPrice = totalPrice
    }

    func deleteItem(id: String) {
        items.removeAll { $0.id == id }
    }

    func updateExtras(taxAmount: Int64, serviceAmount: Int64, discountAmount: Int64) {
        extras = BillExtras(
            taxAmount: max(0, taxAmount),
            serviceAmount: max(0, serviceAmount),
            discountAmount: max(0, discountAmount)
        )
    }

    func addPerson(name: String, phoneNumber: String) {
        let cleanName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedPhone = Formatters.normalizeWhatsAppNumber(phoneNumber)
        guard !cleanName.isEmpty, !normalizedPhone.isEmpty else { return }

        let alreadyExists = people.contains {
            Formatters.normalizeWhatsAppNumber($0.phoneNumber) == normalizedPhone
        }
        guard !alreadyExists else { return }

        people.append(Person(name: cleanName, phoneNumber: phoneNumber.trimmingCharacters(in: .whitespacesAndNewlines)))
    }

    func removePerson(personId: String) {
        people.removeAll { $0.id == personId }
        for idx in items.indices {
            items[idx].assignedPersonIds.remove(personId)
        }
    }

    func toggleItemAssignee(itemId: String, personId: String) {
        guard let idx = items.firstIndex(where: { $0.id == itemId }) else { return }
        if items[idx].assignedPersonIds.contains(personId) {
            items[idx].assignedPersonIds.remove(personId)
        } else {
            items[idx].assignedPersonIds.insert(personId)
        }
    }

    func splitAllEqually() {
        let allIds = Set(people.map(\.id))
        guard !allIds.isEmpty else { return }
        for idx in items.indices {
            items[idx].assignedPersonIds = allIds
        }
    }

    func markPersonSent(personId: String, sent: Bool = true) {
        guard let idx = people.firstIndex(where: { $0.id == personId }) else { return }
        people[idx].isSent = sent
    }

    func resetAll() {
        currentStep = .scan
        billTitle = "Makan Bareng"
        scannedImage = nil
        isScanning = false
        scanError = nil
        items = []
        extras = BillExtras()
        people = []
        rawOcrLines = []
    }
}
