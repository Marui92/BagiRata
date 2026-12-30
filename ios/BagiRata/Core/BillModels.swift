import Foundation

public struct BillItem: Identifiable, Hashable, Sendable {
    public let id: String
    public var name: String
    public var quantity: Int
    public var totalPrice: Int64
    public var assignedPersonIds: Set<String>

    public init(
        id: String = UUID().uuidString,
        name: String,
        quantity: Int = 1,
        totalPrice: Int64,
        assignedPersonIds: Set<String> = []
    ) {
        self.id = id
        self.name = name
        self.quantity = quantity
        self.totalPrice = totalPrice
        self.assignedPersonIds = assignedPersonIds
    }
}

public struct Person: Identifiable, Hashable, Sendable {
    public let id: String
    public var name: String
    public var phoneNumber: String
    public var isSent: Bool

    public init(
        id: String = UUID().uuidString,
        name: String,
        phoneNumber: String,
        isSent: Bool = false
    ) {
        self.id = id
        self.name = name
        self.phoneNumber = phoneNumber
        self.isSent = isSent
    }
}

public struct BillExtras: Equatable, Sendable {
    public var taxAmount: Int64
    public var serviceAmount: Int64
    public var discountAmount: Int64

    public init(
        taxAmount: Int64 = 0,
        serviceAmount: Int64 = 0,
        discountAmount: Int64 = 0
    ) {
        self.taxAmount = taxAmount
        self.serviceAmount = serviceAmount
        self.discountAmount = discountAmount
    }
}

public struct AssignedItemShare: Equatable, Sendable {
    public let item: BillItem
    public let shareAmount: Int64
    public let splitCount: Int

    public init(item: BillItem, shareAmount: Int64, splitCount: Int) {
        self.item = item
        self.shareAmount = shareAmount
        self.splitCount = splitCount
    }
}

public struct PersonBillSummary: Identifiable, Equatable, Sendable {
    public var id: String { person.id }
    public let person: Person
    public let items: [AssignedItemShare]
    public let subtotal: Int64
    public let taxShare: Int64
    public let serviceShare: Int64
    public let discountShare: Int64
    public let grandTotal: Int64

    public init(
        person: Person,
        items: [AssignedItemShare],
        subtotal: Int64,
        taxShare: Int64,
        serviceShare: Int64,
        discountShare: Int64,
        grandTotal: Int64
    ) {
        self.person = person
        self.items = items
        self.subtotal = subtotal
        self.taxShare = taxShare
        self.serviceShare = serviceShare
        self.discountShare = discountShare
        self.grandTotal = grandTotal
    }
}

public enum Formatters {
    private static func makeIndonesianNumberFormatter() -> NumberFormatter {
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "id_ID")
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = "."
        formatter.decimalSeparator = ","
        formatter.usesGroupingSeparator = true
        formatter.maximumFractionDigits = 0
        return formatter
    }

    public static func formatRupiah(_ amount: Int64) -> String {
        let formatter = makeIndonesianNumberFormatter()
        if amount < 0 {
            let formatted = formatter.string(from: NSNumber(value: -amount)) ?? "\(-amount)"
            return "-Rp \(formatted)"
        } else {
            let formatted = formatter.string(from: NSNumber(value: amount)) ?? "\(amount)"
            return "Rp \(formatted)"
        }
    }

    /// Normalizes an Indonesian or international phone number into digits-only format
    /// suitable for WhatsApp links (e.g. `0812-3456-7890` -> `6281234567890`).
    public static func normalizeWhatsAppNumber(_ raw: String) -> String {
        let digits = raw.filter { $0.isNumber && $0.isASCII }
        if digits.isEmpty { return "" }
        if digits.hasPrefix("0") {
            return "62" + digits.dropFirst()
        } else if digits.hasPrefix("8") {
            return "62" + digits
        } else {
            return digits
        }
    }

    public static func formatDisplayPhone(_ raw: String) -> String {
        let normalized = normalizeWhatsAppNumber(raw)
        return normalized.isEmpty ? raw : "+\(normalized)"
    }
}
