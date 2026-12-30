import SwiftUI

enum BagiRataColors {
    static let background = Color(hex: 0x0A0F14)
    static let surfaceCard = Color(hex: 0x121A22)
    static let surfaceElevated = Color(hex: 0x18222C)
    static let borderSubtle = Color(hex: 0x22313F)
    static let emeraldPrimary = Color(hex: 0x00E599)
    static let emeraldDeep = Color(hex: 0x003824)
    static let cyanAccent = Color(hex: 0x38BDF8)
    static let textPrimary = Color(hex: 0xF1F5F9)
    static let textMuted = Color(hex: 0x94A3B8)
    static let errorSoft = Color(hex: 0xF87171)
    static let errorBg = Color(hex: 0x3B1518)
    static let onErrorContainer = Color(hex: 0xFECACA)
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

/// Wrapping horizontal flow layout for chips (iOS 16+ SwiftUI Layout protocol).
struct FlowLayout: Layout {
    var horizontalSpacing: CGFloat = 8
    var verticalSpacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var currentX: CGFloat = 0
        var currentY: CGFloat = 0
        var rowHeight: CGFloat = 0
        var totalWidth: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if currentX > 0 && currentX + size.width > maxWidth {
                currentX = 0
                currentY += rowHeight + verticalSpacing
                rowHeight = 0
            }
            currentX += size.width + horizontalSpacing
            rowHeight = max(rowHeight, size.height)
            totalWidth = max(totalWidth, currentX - horizontalSpacing)
        }

        return CGSize(
            width: proposal.width ?? totalWidth,
            height: currentY + rowHeight
        )
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var currentX = bounds.minX
        var currentY = bounds.minY
        var rowHeight: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if currentX > bounds.minX && currentX + size.width > bounds.maxX {
                currentX = bounds.minX
                currentY += rowHeight + verticalSpacing
                rowHeight = 0
            }
            subview.place(
                at: CGPoint(x: currentX, y: currentY),
                proposal: ProposedViewSize(width: size.width, height: size.height)
            )
            currentX += size.width + horizontalSpacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}

struct BagiRataTextFieldStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .foregroundColor(BagiRataColors.textPrimary)
            .background(BagiRataColors.surfaceCard)
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 14))
    }
}

extension View {
    func bagiRataFieldStyle() -> some View {
        modifier(BagiRataTextFieldStyle())
    }
}
