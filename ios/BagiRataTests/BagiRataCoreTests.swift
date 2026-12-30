import Foundation
import Testing
#if canImport(BagiRataCore)
@testable import BagiRataCore
#else
@testable import BagiRata
#endif

struct BagiRataCoreTests {

    @Test func normalizeWhatsAppNumberHandlesIndonesianFormats() {
        #expect(Formatters.normalizeWhatsAppNumber("0812-3456-7890") == "6281234567890")
        #expect(Formatters.normalizeWhatsAppNumber("+62 812 3456 7890") == "6281234567890")
        #expect(Formatters.normalizeWhatsAppNumber("81234567890") == "6281234567890")
        #expect(Formatters.formatDisplayPhone("0812-3456-7890") == "+6281234567890")
    }

    @Test func formatRupiah() {
        #expect(Formatters.formatRupiah(70_000) == "Rp 70.000")
        #expect(Formatters.formatRupiah(0) == "Rp 0")
        #expect(Formatters.formatRupiah(-5_500) == "-Rp 5.500")
    }

    @Test func receiptParserExtractsItemsAndExtrasAndIgnoresTotals() {
        let lines = [
            "WARUNG KOPI NUSANTARA",
            "Jl. Sudirman No. 10",
            "2x Nasi Goreng Spesial 70.000",
            "Es Teh Manis Rp 10.000",
            "Subtotal 80.000",
            "PB1 10% 8.000",
            "Service 4.000",
            "Diskon 2.000",
            "Total 90.000",
            "QRIS 90.000",
        ]

        let parsed = ReceiptParser.parse(lines)

        #expect(parsed.items.count == 2)
        #expect(parsed.items[0].name == "Nasi Goreng Spesial")
        #expect(parsed.items[0].quantity == 2)
        #expect(parsed.items[0].totalPrice == 70_000)

        #expect(parsed.items[1].name == "Es Teh Manis")
        #expect(parsed.items[1].quantity == 1)
        #expect(parsed.items[1].totalPrice == 10_000)

        #expect(parsed.extras.taxAmount == 8_000)
        #expect(parsed.extras.serviceAmount == 4_000)
        #expect(parsed.extras.discountAmount == 2_000)
    }

    @Test func receiptParserHandlesTwoLineMokaPosAndOcrNoise() {
        let lines = [
            "Jakarta - Veteran",
            "Jalan RC Veteran No 6, Pesanggrahan",
            "087836375058",
            "30 Des 2026 13:05",
            "Receipt Number EWHNHQ",
            "Order ID 3WE0043",
            "Collected By Sate Pak Manto",
            "*Dine in*",
            "Sate Kambing",
            "1x 870.000 70.800",
            "Nasi Goreng Kambing",
            "1x @48.000 48.000",
            "Nasi Goreng Polos",
            "3x 820. 000 60.008",
            "Thengkleng Rica",
            "4x 70.000 280.000",
            "Thengkleng Seger",
            "1x Q70.000 70.000",
            "Nasi Putih",
            "4x 88. D80 32.000",
            "Es Teh Manis",
            "2x @7.000 14.000",
            "Es Jeruk Manis",
            "5x 012.000 62.000",
            "Jeruk Hangat Manis",
            "1x @12.000 12.000",
            "Air Mineral",
            "2x @7.000 14.000",
            "Kerupuk Terung",
            "5x Q3.000 16.800",
            "----------------------",
            "Subtota1 Rp 675.000",
            "Tax(10%)",
            "Rp 67.500",
            "T0tal Rp 742.500",
            "0ther Rp 742.500",
            "QRIS Bank MANDIRI",
        ]

        let parsed = ReceiptParser.parse(lines)

        #expect(parsed.detectedMerchant == "Sate Pak Manto")
        #expect(parsed.items.count == 11)
        #expect(parsed.items[0].name == "Sate Kambing")
        #expect(parsed.items[0].quantity == 1)
        #expect(parsed.items[0].totalPrice == 70_000)

        #expect(parsed.items[2].name == "Nasi Goreng Polos")
        #expect(parsed.items[2].quantity == 3)
        #expect(parsed.items[2].totalPrice == 60_000)

        #expect(parsed.items[3].name == "Thengkleng Rica")
        #expect(parsed.items[3].quantity == 4)
        #expect(parsed.items[3].totalPrice == 280_000)

        #expect(parsed.items[10].name == "Kerupuk Terung")
        #expect(parsed.items[10].quantity == 5)
        #expect(parsed.items[10].totalPrice == 15_000)

        #expect(parsed.items.reduce(0) { $0 + $1.totalPrice } == 675_000)
        #expect(parsed.extras.taxAmount == 67_500)
    }

    @Test func billCalculatorSplitsSharedItemsAndProportionalExtras() throws {
        let budi = Person(id: "p1", name: "Budi", phoneNumber: "0811111111")
        let ani = Person(id: "p2", name: "Ani", phoneNumber: "0822222222")

        let items = [
            BillItem(id: "i1", name: "Nasi Goreng", quantity: 1, totalPrice: 40_000, assignedPersonIds: ["p1"]),
            BillItem(id: "i2", name: "Pizza Sharing", quantity: 1, totalPrice: 60_000, assignedPersonIds: ["p1", "p2"]),
        ]
        let extras = BillExtras(taxAmount: 10_000, serviceAmount: 0, discountAmount: 0)

        let summaries = BillCalculator.calculatePersonSummaries(items: items, people: [budi, ani], extras: extras)
        let budiSummary = try #require(summaries.first { $0.person.id == "p1" })
        let aniSummary = try #require(summaries.first { $0.person.id == "p2" })

        #expect(budiSummary.subtotal == 70_000)
        #expect(budiSummary.taxShare == 7_000)
        #expect(budiSummary.grandTotal == 77_000)

        #expect(aniSummary.subtotal == 30_000)
        #expect(aniSummary.taxShare == 3_000)
        #expect(aniSummary.grandTotal == 33_000)

        let msg = BillCalculator.buildWhatsAppMessage(summary: budiSummary, billTitle: "Makan Siang")
        #expect(msg.contains("Budi"))
        #expect(msg.contains("Pizza Sharing (patungan 1/2)"))
        #expect(msg.contains("77.000"))

        let groupMsg = BillCalculator.buildGroupSummaryMessage(summaries: summaries, billTitle: "Makan Siang")
        #expect(groupMsg.contains("Makan Siang"))
        #expect(groupMsg.contains("110.000"))
    }

    @Test func geminiReceiptCodecParsesStructuredResponseAndFiltersSummaryLines() throws {
        let innerJSON = """
        {
          "merchant": "Sate Pak Manto",
          "items": [
            {"name": "Sate Kambing", "quantity": 2, "total_price": 140000},
            {"name": "Subtotal", "quantity": 1, "total_price": 140000},
            {"name": "Es Teh Manis", "quantity": 2, "total_price": 14000}
          ],
          "tax": 15400,
          "service": 0,
          "discount": 5000
        }
        """

        let envelope: [String: Any] = [
            "candidates": [
                [
                    "content": [
                        "parts": [
                            ["text": innerJSON]
                        ]
                    ]
                ]
            ]
        ]
        let responseData = try JSONSerialization.data(withJSONObject: envelope)
        let parsed = try GeminiReceiptCodec.parseGeminiResponse(responseData)

        #expect(parsed.detectedMerchant == "Sate Pak Manto")
        #expect(parsed.items.count == 2)
        #expect(parsed.items[0].name == "Sate Kambing")
        #expect(parsed.items[0].totalPrice == 140_000)
        #expect(parsed.items[1].name == "Es Teh Manis")
        #expect(parsed.extras.taxAmount == 15_400)
        #expect(parsed.extras.discountAmount == 5_000)
    }
}
