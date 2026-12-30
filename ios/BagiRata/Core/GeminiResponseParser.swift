import Foundation

public enum GeminiParserError: LocalizedError, Equatable {
    case invalidJSON
    case missingContent
    case apiError(String)

    public var errorDescription: String? {
        switch self {
        case .invalidJSON:
            return "Format respons Gemini AI tidak valid"
        case .missingContent:
            return "Respons Gemini AI kosong"
        case .apiError(let message):
            return "Gemini API error: \(message)"
        }
    }
}

public enum GeminiReceiptCodec {
    public static let model = "gemini-3.5-flash-lite"

    public static let receiptPrompt = """
    Kamu adalah pembaca struk belanja/restoran Indonesia.
    Ekstrak semua item pesanan, jumlah (qty), harga total per baris item (dalam Rupiah integer tanpa titik/koma), nama restoran/merchant, pajak (tax/PB1/PPN), service charge, dan diskon.
    Perhatikan format struk 2 baris (mis. baris 1 nama menu, baris 2 '1x @70.000   70.000') -> harga item adalah total per item di sebelah kanan (70000), bukan harga satuan.
    Jangan masukkan Subtotal, Total, Tunai, Kembalian, atau QRIS sebagai item.
    """

    private static let blockedItemNames: [String] = [
        "subtotal", "sub total", "total", "grand total",
        "tax", "pb1", "ppn", "pajak", "service",
        "diskon", "discount", "tunai", "cash",
        "kembalian", "change", "qris", "other",
    ]

    public static func buildRequestBody(base64Jpeg: String) throws -> Data {
        let responseSchema: [String: Any] = [
            "type": "OBJECT",
            "properties": [
                "merchant": ["type": "STRING"],
                "items": [
                    "type": "ARRAY",
                    "items": [
                        "type": "OBJECT",
                        "properties": [
                            "name": ["type": "STRING"],
                            "quantity": ["type": "INTEGER"],
                            "total_price": ["type": "INTEGER"],
                        ],
                        "required": ["name", "quantity", "total_price"],
                    ],
                ],
                "tax": ["type": "INTEGER"],
                "service": ["type": "INTEGER"],
                "discount": ["type": "INTEGER"],
            ],
            "required": ["items", "tax", "service", "discount"],
        ]

        let body: [String: Any] = [
            "contents": [
                [
                    "parts": [
                        ["text": receiptPrompt],
                        [
                            "inline_data": [
                                "mime_type": "image/jpeg",
                                "data": base64Jpeg,
                            ]
                        ],
                    ]
                ]
            ],
            "generationConfig": [
                "temperature": 0.0,
                "responseMimeType": "application/json",
                "responseSchema": responseSchema,
            ],
        ]

        return try JSONSerialization.data(withJSONObject: body, options: [])
    }

    public static func extractApiErrorMessage(from data: Data, statusCode: Int) -> String {
        if let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
           let errorObj = json["error"] as? [String: Any],
           let message = errorObj["message"] as? String,
           !message.isEmpty {
            return message
        }
        return "HTTP \(statusCode)"
    }

    public static func parseGeminiResponse(_ responseData: Data) throws -> ParsedReceipt {
        guard let root = try JSONSerialization.jsonObject(with: responseData) as? [String: Any],
              let candidates = root["candidates"] as? [[String: Any]],
              let firstCandidate = candidates.first,
              let content = firstCandidate["content"] as? [String: Any],
              let parts = content["parts"] as? [[String: Any]],
              let rawJsonText = parts.first?["text"] as? String else {
            throw GeminiParserError.missingContent
        }

        let jsonText = rawJsonText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let innerData = jsonText.data(using: .utf8),
              let data = try JSONSerialization.jsonObject(with: innerData) as? [String: Any] else {
            throw GeminiParserError.invalidJSON
        }

        let merchantRaw = (data["merchant"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let merchant = merchantRaw.isEmpty ? nil : merchantRaw
        let tax = max(0, int64Value(data["tax"]))
        let service = max(0, int64Value(data["service"]))
        let discount = max(0, int64Value(data["discount"]))

        var items: [BillItem] = []
        if let itemsArray = data["items"] as? [[String: Any]] {
            for obj in itemsArray {
                let name = (obj["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                let nameLower = name.lowercased()
                let qty = max(1, Int(int64Value(obj["quantity"], default: 1)))
                let totalPrice = max(0, int64Value(obj["total_price"]))
                let isSummaryLine = blockedItemNames.contains { nameLower == $0 || nameLower.hasPrefix("\($0) ") }
                if !name.isEmpty && totalPrice > 0 && !isSummaryLine {
                    items.append(BillItem(name: name, quantity: qty, totalPrice: totalPrice))
                }
            }
        }

        return ParsedReceipt(
            items: items,
            extras: BillExtras(taxAmount: tax, serviceAmount: service, discountAmount: discount),
            rawLines: [jsonText],
            detectedMerchant: merchant
        )
    }

    private static func int64Value(_ value: Any?, default defaultValue: Int64 = 0) -> Int64 {
        if let intVal = value as? Int64 { return intVal }
        if let intVal = value as? Int { return Int64(intVal) }
        if let doubleVal = value as? Double { return Int64(doubleVal.rounded()) }
        if let num = value as? NSNumber { return num.int64Value }
        if let str = value as? String, let parsed = Int64(str.trimmingCharacters(in: .whitespacesAndNewlines)) {
            return parsed
        }
        return defaultValue
    }
}
