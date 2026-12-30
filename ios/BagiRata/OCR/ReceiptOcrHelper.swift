import CoreImage
import Foundation
import UIKit
import Vision

enum ReceiptOcrHelper {
    private static let ciContext = CIContext(options: nil)

    static func scanReceipt(from image: UIImage) async throws -> ParsedReceipt {
        try await Task.detached(priority: .userInitiated) {
            guard let processedCGImage = preprocessHighContrastCGImage(from: image) else {
                throw NSError(
                    domain: "com.bagirata.ocr",
                    code: -1,
                    userInfo: [NSLocalizedDescriptionKey: "Gagal memproses gambar struk"]
                )
            }

            let imageWidth = Double(processedCGImage.width)
            let imageHeight = Double(processedCGImage.height)

            let observations: [VNRecognizedTextObservation] = try await withCheckedThrowingContinuation { continuation in
                let request = VNRecognizeTextRequest { req, error in
                    if let error {
                        continuation.resume(throwing: error)
                        return
                    }
                    let results = (req.results as? [VNRecognizedTextObservation]) ?? []
                    continuation.resume(returning: results)
                }
                request.recognitionLevel = .accurate
                request.usesLanguageCorrection = true
                request.recognitionLanguages = ["id-ID", "en-US"]

                let handler = VNImageRequestHandler(cgImage: processedCGImage, options: [:])
                do {
                    try handler.perform([request])
                } catch {
                    continuation.resume(throwing: error)
                }
            }

            let mergedLines = mergeLinesByRow(
                observations: observations,
                imageWidth: imageWidth,
                imageHeight: imageHeight
            )
            return ReceiptParser.parse(mergedLines)
        }.value
    }

    /// Normalizes EXIF orientation, upscales to >= 1600px width for crisp Vision recognition,
    /// and applies grayscale + 1.45x contrast boost to sharpen faded thermal receipt ink.
    private static func preprocessHighContrastCGImage(from image: UIImage) -> CGImage? {
        let size = image.size
        guard size.width > 0, size.height > 0 else { return nil }

        let targetWidth: CGFloat = 1600
        let targetSize: CGSize
        if size.width < targetWidth {
            let ratio = targetWidth / size.width
            targetSize = CGSize(width: targetWidth, height: floor(size.height * ratio))
        } else {
            targetSize = size
        }

        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true
        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        let upright = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: targetSize))
        }

        guard let baseCG = upright.cgImage else { return nil }
        let ciInput = CIImage(cgImage: baseCG)
        if let filter = CIFilter(name: "CIColorControls") {
            filter.setValue(ciInput, forKey: kCIInputImageKey)
            filter.setValue(0.0, forKey: kCIInputSaturationKey)
            filter.setValue(1.45, forKey: kCIInputContrastKey)
            if let output = filter.outputImage,
               let cgResult = ciContext.createCGImage(output, from: output.extent) {
                return cgResult
            }
        }
        return baseCG
    }

    /// Reconstructs horizontal receipt rows from Vision text observations.
    /// - Lines in the SAME horizontal column (overlapping X ranges) are only merged if nearly identical Y,
    ///   preventing stacked lines like "Sate Kambing" and "1x @70.000" from merging together.
    /// - Lines in DIFFERENT columns (no X overlap, e.g. left item/qty and right price) allow larger Y tolerance
    ///   to handle tilted receipt photos.
    private static func mergeLinesByRow(
        observations: [VNRecognizedTextObservation],
        imageWidth: Double,
        imageHeight: Double
    ) -> [String] {
        struct PositionedLine {
            let text: String
            let centerY: Double
            let leftX: Double
            let rightX: Double
            let height: Double
        }

        let allLines: [PositionedLine] = observations.compactMap { observation in
            guard let topCandidate = observation.topCandidates(1).first else { return nil }
            let text = topCandidate.string.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !text.isEmpty else { return nil }

            // Vision boundingBox is normalized with origin at bottom-left; convert to top-left pixels.
            let box = observation.boundingBox
            let leftX = Double(box.minX) * imageWidth
            let rightX = Double(box.maxX) * imageWidth
            let boxHeight = max(Double(box.height) * imageHeight, 12.0)
            let topY = (1.0 - Double(box.maxY)) * imageHeight
            let centerY = topY + (boxHeight / 2.0)

            return PositionedLine(
                text: text,
                centerY: centerY,
                leftX: leftX,
                rightX: rightX,
                height: boxHeight
            )
        }

        guard !allLines.isEmpty else { return [] }

        let sortedByY = allLines.sorted { $0.centerY < $1.centerY }
        var rows: [[PositionedLine]] = []

        for line in sortedByY {
            var bestRowIndex: Int?
            var bestDelta = Double.greatestFiniteMagnitude

            for (index, row) in rows.enumerated() {
                let avgY = row.map(\.centerY).reduce(0, +) / Double(row.count)
                let avgHeight = row.map(\.height).reduce(0, +) / Double(row.count)

                let overlapsX = row.contains { existing in
                    let overlap = min(existing.rightX, line.rightX) - max(existing.leftX, line.leftX)
                    let minWidth = max(min(existing.rightX - existing.leftX, line.rightX - line.leftX), 1.0)
                    return overlap > minWidth * 0.25
                }

                let tolerance: Double
                if overlapsX {
                    tolerance = min(max(avgHeight * 0.35, 6.0), 16.0)
                } else {
                    tolerance = min(max(avgHeight * 1.45, 18.0), 65.0)
                }

                let delta = abs(line.centerY - avgY)
                if delta <= tolerance && delta < bestDelta {
                    bestDelta = delta
                    bestRowIndex = index
                }
            }

            if let idx = bestRowIndex {
                rows[idx].append(line)
            } else {
                rows.append([line])
            }
        }

        return rows
            .sorted { lhs, rhs in
                let lhsY = lhs.map(\.centerY).reduce(0, +) / Double(lhs.count)
                let rhsY = rhs.map(\.centerY).reduce(0, +) / Double(rhs.count)
                return lhsY < rhsY
            }
            .map { row in
                row.sorted { $0.leftX < $1.leftX }
                    .map(\.text)
                    .joined(separator: " ")
            }
    }
}
