import Contacts
import ContactsUI
import SwiftUI
import UIKit

struct PickedContact {
    let name: String
    let phoneNumber: String
}

enum WhatsAppSender {
    /// Opens WhatsApp chat to `phoneNumber` with `message` pre-filled.
    /// Uses the native `whatsapp://` scheme when installed and falls back to `https://api.whatsapp.com/send`.
    @MainActor
    static func openWhatsAppChat(phoneNumber: String, message: String) async -> Bool {
        let normalized = Formatters.normalizeWhatsAppNumber(phoneNumber)
        guard !normalized.isEmpty else { return false }

        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "&+=?")
        let encodedMessage = message.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""

        let candidateStrings = [
            "whatsapp://send?phone=\(normalized)&text=\(encodedMessage)",
            "https://api.whatsapp.com/send?phone=\(normalized)&text=\(encodedMessage)",
        ]

        for urlString in candidateStrings {
            guard let url = URL(string: urlString) else { continue }
            if url.scheme == "whatsapp" && !UIApplication.shared.canOpenURL(url) {
                continue
            }
            let opened = await UIApplication.shared.open(url)
            if opened {
                return true
            }
        }
        return false
    }
}

// MARK: - Native iOS Share Sheet

struct ActivityShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

// MARK: - Native iOS Contact Picker

struct ContactPickerView: UIViewControllerRepresentable {
    let onSelect: (PickedContact) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator {
        Coordinator(onSelect: onSelect, dismiss: dismiss)
    }

    func makeUIViewController(context: Context) -> CNContactPickerViewController {
        let picker = CNContactPickerViewController()
        picker.delegate = context.coordinator
        picker.displayedPropertyKeys = [CNContactPhoneNumbersKey]
        picker.predicateForEnablingContact = NSPredicate(format: "phoneNumbers.@count > 0")
        picker.predicateForSelectionOfProperty = NSPredicate(format: "key == 'phoneNumbers'")
        return picker
    }

    func updateUIViewController(_ uiViewController: CNContactPickerViewController, context: Context) {}

    final class Coordinator: NSObject, CNContactPickerDelegate {
        let onSelect: (PickedContact) -> Void
        let dismiss: DismissAction

        init(onSelect: @escaping (PickedContact) -> Void, dismiss: DismissAction) {
            self.onSelect = onSelect
            self.dismiss = dismiss
        }

        func contactPicker(_ picker: CNContactPickerViewController, didSelect contactProperty: CNContactProperty) {
            if let phone = contactProperty.value as? CNPhoneNumber {
                let rawNumber = phone.stringValue.trimmingCharacters(in: .whitespacesAndNewlines)
                let formattedName = CNContactFormatter.string(from: contactProperty.contact, style: .fullName)?
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                let name = (formattedName?.isEmpty == false) ? formattedName! : rawNumber
                if !rawNumber.isEmpty {
                    onSelect(PickedContact(name: name, phoneNumber: rawNumber))
                }
            }
            dismiss()
        }

        func contactPicker(_ picker: CNContactPickerViewController, didSelect contact: CNContact) {
            if let firstPhone = contact.phoneNumbers.first?.value.stringValue.trimmingCharacters(in: .whitespacesAndNewlines),
               !firstPhone.isEmpty {
                let formattedName = CNContactFormatter.string(from: contact, style: .fullName)?
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                let name = (formattedName?.isEmpty == false) ? formattedName! : firstPhone
                onSelect(PickedContact(name: name, phoneNumber: firstPhone))
            }
            dismiss()
        }

        func contactPickerDidCancel(_ picker: CNContactPickerViewController) {
            dismiss()
        }
    }
}

// MARK: - Native iOS Camera Picker

struct CameraPickerView: UIViewControllerRepresentable {
    let onImageCaptured: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator {
        Coordinator(onImageCaptured: onImageCaptured, dismiss: dismiss)
    }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.cameraCaptureMode = .photo
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let onImageCaptured: (UIImage) -> Void
        let dismiss: DismissAction

        init(onImageCaptured: @escaping (UIImage) -> Void, dismiss: DismissAction) {
            self.onImageCaptured = onImageCaptured
            self.dismiss = dismiss
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let image = (info[.editedImage] ?? info[.originalImage]) as? UIImage {
                onImageCaptured(image)
            }
            dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            dismiss()
        }
    }
}
