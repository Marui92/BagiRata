import Foundation

public enum BillCalculator {
    public static func calculatePersonSummaries(
        items: [BillItem],
        people: [Person],
        extras: BillExtras
    ) -> [PersonBillSummary] {
        guard !people.isEmpty else { return [] }

        let validPeopleIds = Set(people.map(\.id))
        let assignedSubtotalTotal: Int64 = items.reduce(0) { acc, item in
            let hasValidAssignee = item.assignedPersonIds.contains { validPeopleIds.contains($0) }
            return acc + (hasValidAssignee ? item.totalPrice : 0)
        }

        return people.map { person in
            var personShares: [AssignedItemShare] = []
            var personSubtotal: Int64 = 0

            for item in items {
                let validAssignees = item.assignedPersonIds.filter { validPeopleIds.contains($0) }
                if validAssignees.contains(person.id) {
                    let splitCount = validAssignees.count
                    let share = Int64((Double(item.totalPrice) / Double(splitCount)).rounded(.toNearestOrAwayFromZero))
                    personShares.append(
                        AssignedItemShare(item: item, shareAmount: share, splitCount: splitCount)
                    )
                    personSubtotal += share
                }
            }

            let ratio: Double = assignedSubtotalTotal > 0
                ? Double(personSubtotal) / Double(assignedSubtotalTotal)
                : 0.0

            let taxShare = Int64((Double(extras.taxAmount) * ratio).rounded(.toNearestOrAwayFromZero))
            let serviceShare = Int64((Double(extras.serviceAmount) * ratio).rounded(.toNearestOrAwayFromZero))
            let discountShare = Int64((Double(extras.discountAmount) * ratio).rounded(.toNearestOrAwayFromZero))
            let grandTotal = max(0, personSubtotal + taxShare + serviceShare - discountShare)

            return PersonBillSummary(
                person: person,
                items: personShares,
                subtotal: personSubtotal,
                taxShare: taxShare,
                serviceShare: serviceShare,
                discountShare: discountShare,
                grandTotal: grandTotal
            )
        }
    }

    public static func buildWhatsAppMessage(
        summary: PersonBillSummary,
        billTitle: String
    ) -> String {
        let trimmedTitle = billTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        let title = trimmedTitle.isEmpty ? "Split Bill BagiRata" : billTitle

        var lines: [String] = []
        lines.append("Halo \(summary.person.name)! Ini rincian patungan *\(title)*:")
        lines.append("")

        if summary.items.isEmpty {
            lines.append("(Belum ada item yang di-assign)")
        } else {
            for share in summary.items {
                let patunganNote = share.splitCount > 1 ? " (patungan 1/\(share.splitCount))" : ""
                lines.append("• \(share.item.name)\(patunganNote): \(Formatters.formatRupiah(share.shareAmount))")
            }
        }

        lines.append("")
        lines.append("Subtotal: \(Formatters.formatRupiah(summary.subtotal))")
        if summary.taxShare > 0 {
            lines.append("Pajak/PB1: \(Formatters.formatRupiah(summary.taxShare))")
        }
        if summary.serviceShare > 0 {
            lines.append("Service: \(Formatters.formatRupiah(summary.serviceShare))")
        }
        if summary.discountShare > 0 {
            lines.append("Diskon: -\(Formatters.formatRupiah(summary.discountShare))")
        }
        lines.append("*Total Tagihan: \(Formatters.formatRupiah(summary.grandTotal))*")
        lines.append("")
        lines.append("Dikirim via BagiRata")
        return lines.joined(separator: "\n")
    }

    public static func buildGroupSummaryMessage(
        summaries: [PersonBillSummary],
        billTitle: String
    ) -> String {
        let trimmedTitle = billTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        let title = trimmedTitle.isEmpty ? "Split Bill BagiRata" : billTitle

        var lines: [String] = []
        lines.append("*Ringkasan \(title)*")
        lines.append("")

        var grandAll: Int64 = 0
        for summary in summaries {
            grandAll += summary.grandTotal
            lines.append("• *\(summary.person.name)*: \(Formatters.formatRupiah(summary.grandTotal))")
        }

        lines.append("")
        lines.append("Total Keseluruhan: *\(Formatters.formatRupiah(grandAll))*")
        return lines.joined(separator: "\n")
    }
}
