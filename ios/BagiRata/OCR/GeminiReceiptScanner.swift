import Foundation
import UIKit

enum GeminiReceiptScanner {
    static func scanReceipt(image: UIImage, apiKey: String) async throws -> ParsedReceipt {
        guard let base64Image = encodeReceiptJpegBase64(image) else {
            throw GeminiParserError.apiError("Gagal membaca gambar struk")
        }

        let requestBody = try GeminiReceiptCodec.buildRequestBody(base64Jpeg: base64Image)

        var components = URLComponents(
            string: "https://generativelanguage.googleapis.com/v1beta/models/\(GeminiReceiptCodec.model):generateContent"
        )
        components?.queryItems = [URLQueryItem(name: "key", value: apiKey)]

        guard let url = components?.url else {
            throw GeminiParserError.apiError("URL endpoint Gemini tidak valid")
        }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 30
        request.setValue("application/json; charset=UTF-8", forHTTPHeaderField: "Content-Type")
        request.httpBody = requestBody

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw GeminiParserError.apiError("Respons jaringan tidak valid")
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let errMsg = GeminiReceiptCodec.extractApiErrorMessage(from: data, statusCode: httpResponse.statusCode)
            throw GeminiParserError.apiError(errMsg)
        }

        return try GeminiReceiptCodec.parseGeminiResponse(data)
    }

    private static func encodeReceiptJpegBase64(_ image: UIImage) -> String? {
        let maxDim: CGFloat = 1600
        let size = image.size
        guard size.width > 0, size.height > 0 else { return nil }

        let targetSize: CGSize
        if size.width > maxDim || size.height > maxDim {
            let scale = maxDim / max(size.width, size.height)
            targetSize = CGSize(width: floor(size.width * scale), height: floor(size.height * scale))
        } else {
            targetSize = size
        }

        // UIGraphicsImageRenderer normalizes EXIF orientation and scales cleanly.
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true
        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        let rendered = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: targetSize))
        }

        guard let jpegData = rendered.jpegData(compressionQuality: 0.88) else {
            return nil
        }
        return jpegData.base64EncodedString()
    }
}
