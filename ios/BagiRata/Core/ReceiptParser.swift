import Foundation

public struct ParsedReceipt: Equatable, Sendable {
    public let items: [BillItem]
    public let extras: BillExtras
    public let rawLines: [String]
    public let detectedMerchant: String?

    public init(
        items: [BillItem],
        extras: BillExtras,
        rawLines: [String],
        detectedMerchant: String? = nil
    ) {
        self.items = items
        self.extras = extras
        self.rawLines = rawLines
        self.detectedMerchant = detectedMerchant
    }
}

/// Parses OCR text lines from Indonesian restaurant/cafe receipts into structured items and extras.
/// Supports both single-line ("2x Nasi Goreng 70.000") and two-line POS formats (Moka/Pawoon/Majoo):
///   Line 1: "Sate Kambing"
///   Line 2: "1x  @70.000   70.000"
public enum ReceiptParser {

    private static let ignoreKeywords: [String] = [
        "subtotal",
        "sub total",
        "sub-total",
        "total",
        "grand total",
        "tunai",
        "cash",
        "kembali",
        "kembalian",
        "change",
        "qris",
        "debit",
        "credit",
        "bca",
        "mandiri",
        "bni",
        "bri",
        "gopay",
        "ovo",
        "dana",
        "shopeepay",
        "other",
        "terima kasih",
        "thank you",
        "kasir",
        "cashier",
        "meja",
        "table",
        "receipt number",
        "order id",
        "collected by",
        "dine in",
        "take away",
        "takeaway",
        "delivery",
        "struk",
        "receipt",
        "npwp",
        "telp",
        "jl.",
        "jalan ",
        "pesanggrahan",
        "jakarta",
        "dki",
        "ig:",
        "wifi",
        "password",
    ]

    private static let taxKeywords = ["tax", "pb1", "pb 1", "ppn", "pajak", "vat", "rest. tax"]
    private static let serviceKeywords = ["service", "svc", "layanan", "biaya layanan"]
    private static let discountKeywords = ["diskon", "discount", "disc", "promo", "voucher", "potongan"]

    // Matches trailing price like "70.000", "70, 000", "70, Ø00", "Rp 67.500", "60.008", "12.D00"
    private static let trailingPriceRegex = makeRegex(
        #"(?:rp\.?\s*)?(-?[\dØOoD]{1,3}(?:\s*[.,]\s*[\dØOoBD]{3})+|-?\d{4,})(?:\s*[.,]-)?\s*$"#,
        options: [.caseInsensitive]
    )

    private static let percentRegex = makeRegex(#"(\d{1,2})\s*%"#)

    // Matches qty + @unitPrice line like "1x @70.000", "3x @20.000", "4x e70.000", "1x Q70.000", "4x 88. D80"
    private static let qtyAndUnitPriceRegex = makeRegex(
        #"^(\d{1,2})\s*[xX*]\s*(?:[@8eEQqCG]?\s*([\dØOoBD.,\s]+))?$"#,
        options: [.caseInsensitive]
    )

    // Matches leading qty like "2x Nasi Goreng" or "2 Nasi Goreng"
    private static let leadingQtyRegex = makeRegex(#"^(\d{1,2})\s*[xX*]?\s+(.+)$"#)

    // Matches inline qty like "Nasi Goreng x2" or "Nasi Goreng 2x"
    private static let inlineQtyRegex = makeRegex(
        #"^(.+?)\s+(?:x\s*(\d{1,2})|(\d{1,2})\s*x)$"#,
        options: [.caseInsensitive]
    )

    // Strips stray qty + @unitPrice artifacts if two lines got merged, e.g. "Nasi Goreng Kambing 1x 848. 000"
    private static let embeddedQtyUnitRegex = makeRegex(#"\b\d{1,2}\s*[xX*]\s*[@8]?\s*[\dØOoB.,\s]{3,}$"#)

    private static let leadingUnitPriceRegex = makeRegex(#"^[@]?\s*[\dØOoB]{1,3}\s*[.,]\s*[\dØOoB]{3}\s+(.+)$"#)

    // Matches separator lines like "----------------" or "========"
    private static let separatorRegex = makeRegex(#"^[-=_*.\s]{3,}$"#)

    // Matches noisy OCR variants of Subtotal/Total/Payment lines
    private static let footerTotalRegex = makeRegex(
        #"\b(?:sub\s*[-]?\s*t[o0]t[a4][l1i]|grand\s*t[o0]t[a4][l1i]|t[o0]t[a4][l1i]|pembulatan|rounding|tagihan|amount\s*due|0ther|other|qris|tunai|kembalian)\b"#,
        options: [.caseInsensitive]
    )

    // Matches phone numbers, dates, timestamps, postal codes
    private static let metadataLineRegex = makeRegex(#"^(?:\+?\d[\d\s-]{7,}|.*\b\d{1,2}:\d{2}\b.*|.*\b20\d{2}\b.*)$"#)

    private static let multiWhitespaceRegex = makeRegex(#"\s+"#)

    private enum PendingExtraType {
        case tax
        case service
        case discount
    }

    public static func parse(_ lines: [String]) -> ParsedReceipt {
        var items: [BillItem] = []
        var taxAmount: Int64 = 0
        var serviceAmount: Int64 = 0
        var discountAmount: Int64 = 0
        var taxPercentHint: Int? = nil
        var pendingItemName: String? = nil
        var pendingExtraType: PendingExtraType? = nil
        var inFooterSection = false
        var detectedMerchant: String? = nil

        for rawLine in lines {
            let line = rawLine.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.count < 2 { continue }
            if matchesEntire(separatorRegex, line) {
                pendingItemName = nil
                continue
            }

            let lower = line.lowercased()

            // Capture merchant name if "Collected By <Merchant>" appears
            if lower.hasPrefix("collected by") {
                let dropped = String(line.dropFirst("collected by".count))
                let merchant = dropped.trimmingCharacters(in: CharacterSet(charactersIn: " :-"))
                if !merchant.isEmpty {
                    detectedMerchant = merchant
                }
                pendingItemName = nil
                continue
            }

            if matchesEntire(metadataLineRegex, line) {
                pendingItemName = nil
                continue
            }

            guard let priceMatch = firstMatch(trailingPriceRegex, in: line) else {
                if taxKeywords.contains(where: { lower.contains($0) }) {
                    pendingExtraType = .tax
                    if let pctMatch = firstMatch(percentRegex, in: line),
                       let pctStr = group(pctMatch, at: 1, in: line),
                       let pct = Int(pctStr),
                       (1...30).contains(pct) {
                        taxPercentHint = pct
                    }
                    pendingItemName = nil
                    continue
                } else if serviceKeywords.contains(where: { lower.contains($0) }) {
                    pendingExtraType = .service
                    pendingItemName = nil
                    continue
                } else if discountKeywords.contains(where: { lower.contains($0) }) {
                    pendingExtraType = .discount
                    pendingItemName = nil
                    continue
                }

                pendingExtraType = nil
                let letterCount = line.filter(\.isLetter).count
                let digitCount = line.filter(\.isNumber).count
                let isMetadata =
                    ignoreKeywords.contains(where: { lower.contains($0) }) ||
                    matchesEntire(metadataLineRegex, line) ||
                    letterCount == 0 ||
                    digitCount > letterCount
                if !isMetadata {
                    pendingItemName = cleanItemName(line)
                } else {
                    pendingItemName = nil
                }
                continue
            }

            guard let rawPriceToken = group(priceMatch, at: 1, in: line),
                  var parsedPrice = parseRupiahNumber(rawPriceToken),
                  parsedPrice != 0 else {
                continue
            }

            let nsLine = line as NSString
            let labelPart = nsLine.substring(to: priceMatch.range.location).trimmingCharacters(in: .whitespacesAndNewlines)
            let labelLower = labelPart.lowercased()

            if let extraType = pendingExtraType,
               labelLower.isEmpty || labelLower == "rp" || labelLower == "rp." {
                switch extraType {
                case .tax:
                    taxAmount += abs(parsedPrice)
                case .service:
                    serviceAmount += abs(parsedPrice)
                case .discount:
                    discountAmount += abs(parsedPrice)
                }
                pendingExtraType = nil
                continue
            }
            pendingExtraType = nil

            if taxKeywords.contains(where: { labelLower.contains($0) }) {
                taxAmount += abs(parsedPrice)
                inFooterSection = true
                pendingItemName = nil
            } else if serviceKeywords.contains(where: { labelLower.contains($0) }) {
                serviceAmount += abs(parsedPrice)
                inFooterSection = true
                pendingItemName = nil
            } else if discountKeywords.contains(where: { labelLower.contains($0) }) {
                discountAmount += abs(parsedPrice)
                inFooterSection = true
                pendingItemName = nil
            } else if ignoreKeywords.contains(where: { lower.contains($0) }) || containsMatch(footerTotalRegex, in: lower) {
                if !items.isEmpty && (lower.contains("total") || containsMatch(footerTotalRegex, in: lower)) {
                    inFooterSection = true
                }
                pendingItemName = nil
            } else if inFooterSection {
                pendingItemName = nil
            } else {
                if abs(parsedPrice) < 100 { continue }
                parsedPrice = snapOcrPriceNoise(abs(parsedPrice))

                let qtyUnitMatch = entireMatch(qtyAndUnitPriceRegex, in: labelPart)
                if qtyUnitMatch != nil || labelPart.isEmpty {
                    if labelPart.isEmpty && pendingItemName == nil { continue }
                    let rawQty = qtyUnitMatch.flatMap { group($0, at: 1, in: labelPart) }.flatMap(Int.init) ?? 1
                    let qty = min(max(rawQty, 1), 99)
                    let itemName = pendingItemName ?? "Item \(items.count + 1)"
                    pendingItemName = nil

                    let rawUnit = qtyUnitMatch.flatMap { group($0, at: 2, in: labelPart) } ?? ""
                    let unitPrice = parseRupiahNumber(rawUnit).map { snapOcrPriceNoise(abs($0)) }
                    let finalPrice = resolveTotalPrice(qty: qty, unitPrice: unitPrice, parsedTotal: parsedPrice)

                    items.append(
                        BillItem(
                            name: itemName,
                            quantity: qty,
                            totalPrice: finalPrice
                        )
                    )
                } else {
                    let (qty, cleanName) = extractQuantityAndName(labelPart)
                    let digitCount = cleanName.filter(\.isNumber).count
                    let letterCount = cleanName.filter(\.isLetter).count
                    let isCorruptedLabel =
                        cleanName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                        letterCount == 0 ||
                        (cleanName.count <= 2 && pendingItemName != nil) ||
                        (digitCount >= letterCount && pendingItemName != nil)

                    if isCorruptedLabel {
                        let fallbackName = pendingItemName
                        pendingItemName = nil
                        if let fallbackName, !fallbackName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            items.append(
                                BillItem(
                                    name: fallbackName,
                                    quantity: qty,
                                    totalPrice: parsedPrice
                                )
                            )
                        }
                        continue
                    }

                    pendingItemName = nil
                    items.append(
                        BillItem(
                            name: cleanName,
                            quantity: qty,
                            totalPrice: parsedPrice
                        )
                    )
                }
            }
        }

        if taxAmount == 0, let hint = taxPercentHint, !items.isEmpty {
            let subtotal = items.reduce(Int64(0)) { $0 + $1.totalPrice }
            taxAmount = Int64((Double(subtotal) * (Double(hint) / 100.0)).rounded(.toNearestOrAwayFromZero))
        }

        return ParsedReceipt(
            items: items,
            extras: BillExtras(
                taxAmount: taxAmount,
                serviceAmount: serviceAmount,
                discountAmount: discountAmount
            ),
            rawLines: lines,
            detectedMerchant: detectedMerchant
        )
    }

    private static func resolveTotalPrice(qty: Int, unitPrice: Int64?, parsedTotal: Int64) -> Int64 {
        if let unitPrice, unitPrice >= 500, qty >= 1 {
            let expected = Int64(qty) * unitPrice
            if expected == parsedTotal { return parsedTotal }

            // If unitPrice was misread with leading '8' instead of '@' (e.g. 870.000 -> 70.000)
            if unitPrice > parsedTotal * 2 {
                let unitStr = String(unitPrice)
                if unitStr.hasPrefix("8"), unitStr.count >= 5,
                   let stripped = Int64(unitStr.dropFirst()),
                   abs(Int64(qty) * stripped - parsedTotal) <= 1000,
                   stripped % 500 == 0 {
                    return Int64(qty) * stripped
                }
                return parsedTotal
            }

            if unitPrice > parsedTotal { return parsedTotal }

            // If qty >= 2 and expected is within 25% of parsedTotal (e.g. 5 * 12.000 = 60.000 vs OCR 62.000), prefer expected
            let threshold = max(Int64(Double(parsedTotal) * 0.25), 3000)
            if qty >= 2 && expected % 500 == 0 && abs(expected - parsedTotal) <= threshold {
                return expected
            }

            if abs(expected - parsedTotal) <= 1000 && expected % 500 == 0 {
                return expected
            }
        }
        return parsedTotal
    }

    /// Fixes common thermal-receipt OCR errors in Indonesian Rupiah amounts,
    /// such as trailing "008" -> "000" (e.g. 60008 -> 60000).
    private static func snapOcrPriceNoise(_ price: Int64) -> Int64 {
        let remainder = price % 1000
        if price >= 1000 && remainder >= 1 && remainder <= 9 {
            return (price / 1000) * 1000
        }
        return price
    }

    private static let trimChars = CharacterSet(charactersIn: " -:. *").union(.whitespacesAndNewlines)

    private static func cleanItemName(_ raw: String) -> String {
        let collapsed = replacingMatches(multiWhitespaceRegex, in: raw, with: " ")
        var s = collapsed.trimmingCharacters(in: trimChars)
        s = replacingMatches(embeddedQtyUnitRegex, in: s, with: "").trimmingCharacters(in: .whitespacesAndNewlines)
        if let match = entireMatch(leadingUnitPriceRegex, in: s),
           let rest = group(match, at: 1, in: s)?.trimmingCharacters(in: .whitespacesAndNewlines),
           rest.contains(where: \.isLetter) {
            s = rest
        }
        return s.trimmingCharacters(in: trimChars)
    }

    private static func extractQuantityAndName(_ rawLabel: String) -> (Int, String) {
        let cleaned = cleanItemName(rawLabel)
        if let match = entireMatch(leadingQtyRegex, in: cleaned),
           let qtyStr = group(match, at: 1, in: cleaned),
           let name = group(match, at: 2, in: cleaned)?.trimmingCharacters(in: .whitespacesAndNewlines),
           name.contains(where: \.isLetter) {
            let qty = min(max(Int(qtyStr) ?? 1, 1), 99)
            return (qty, name)
        }
        if let match = entireMatch(inlineQtyRegex, in: cleaned),
           let name = group(match, at: 1, in: cleaned)?.trimmingCharacters(in: .whitespacesAndNewlines),
           name.contains(where: \.isLetter) {
            let qtyStr = group(match, at: 2, in: cleaned) ?? group(match, at: 3, in: cleaned) ?? "1"
            let qty = min(max(Int(qtyStr) ?? 1, 1), 99)
            return (qty, name)
        }
        return (1, cleaned)
    }

    public static func parseRupiahNumber(_ token: String) -> Int64? {
        let trimmed = token.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let isNegative = trimmed.hasPrefix("-")
        var normalizedDigits = ""
        normalizedDigits.reserveCapacity(trimmed.count)
        for ch in trimmed {
            if ch.isNumber && ch.isASCII {
                normalizedDigits.append(ch)
            } else if ch == "Ø" || ch == "ø" || ch == "O" || ch == "o" || ch == "D" || ch == "B" {
                normalizedDigits.append("0")
            }
        }
        guard let value = Int64(normalizedDigits) else { return nil }
        return isNegative ? -value : value
    }

    // MARK: - Regex helpers

    private static func makeRegex(_ pattern: String, options: NSRegularExpression.Options = []) -> NSRegularExpression {
        // Patterns are compile-time constants tested by unit tests.
        try! NSRegularExpression(pattern: pattern, options: options)
    }

    private static func firstMatch(_ regex: NSRegularExpression, in text: String) -> NSTextCheckingResult? {
        let range = NSRange(location: 0, length: (text as NSString).length)
        return regex.firstMatch(in: text, options: [], range: range)
    }

    private static func containsMatch(_ regex: NSRegularExpression, in text: String) -> Bool {
        firstMatch(regex, in: text) != nil
    }

    private static func entireMatch(_ regex: NSRegularExpression, in text: String) -> NSTextCheckingResult? {
        let nsText = text as NSString
        let fullRange = NSRange(location: 0, length: nsText.length)
        guard let match = regex.firstMatch(in: text, options: [], range: fullRange),
              match.range.location == 0 && match.range.length == nsText.length else {
            return nil
        }
        return match
    }

    private static func matchesEntire(_ regex: NSRegularExpression, _ text: String) -> Bool {
        entireMatch(regex, in: text) != nil
    }

    private static func group(_ match: NSTextCheckingResult, at index: Int, in text: String) -> String? {
        guard index < match.numberOfRanges else { return nil }
        let range = match.range(at: index)
        guard range.location != NSNotFound else { return nil }
        return (text as NSString).substring(with: range)
    }

    private static func replacingMatches(_ regex: NSRegularExpression, in text: String, with template: String) -> String {
        let range = NSRange(location: 0, length: (text as NSString).length)
        return regex.stringByReplacingMatches(in: text, options: [], range: range, withTemplate: template)
    }
}
