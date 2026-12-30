import SwiftUI

@main
struct BagiRataMainApp: App {
    var body: some Scene {
        WindowGroup {
            BagiRataRootView()
                .preferredColorScheme(.dark)
        }
    }
}

struct BagiRataRootView: View {
    @StateObject private var viewModel = BagiRataViewModel()
    @State private var showSettingsSheet = false

    var body: some View {
        VStack(spacing: 0) {
            topChrome

            Group {
                switch viewModel.currentStep {
                case .scan:
                    ScanBillScreen(
                        viewModel: viewModel,
                        onOpenSettings: { showSettingsSheet = true }
                    )
                case .reviewItems:
                    ReviewItemsScreen(viewModel: viewModel)
                case .mapping:
                    MappingScreen(viewModel: viewModel)
                case .sendWhatsApp:
                    SendWhatsAppScreen(viewModel: viewModel)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(BagiRataColors.background.ignoresSafeArea())
        .sheet(isPresented: $showSettingsSheet) {
            GeminiApiKeySheet(
                initialKey: viewModel.currentGeminiApiKey(),
                onSave: { newKey in
                    viewModel.saveGeminiApiKey(newKey)
                    showSettingsSheet = false
                },
                onCancel: {
                    showSettingsSheet = false
                }
            )
            .presentationDetents([.medium])
        }
    }

    private var topChrome: some View {
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                if viewModel.currentStep != .scan {
                    Button {
                        withAnimation(.easeInOut(duration: 0.2)) {
                            viewModel.navigateBack()
                        }
                    } label: {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundColor(BagiRataColors.textPrimary)
                            .frame(width: 34, height: 34)
                    }
                    .accessibilityLabel("Kembali")
                }

                HStack(spacing: 10) {
                    Text("BagiRata")
                        .font(.title2.weight(.heavy))
                        .foregroundColor(BagiRataColors.textPrimary)

                    Text(viewModel.currentStep.title)
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.emeraldPrimary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(BagiRataColors.emeraldPrimary.opacity(0.14))
                        .overlay(
                            Capsule()
                                .stroke(BagiRataColors.emeraldPrimary.opacity(0.35), lineWidth: 1)
                        )
                        .clipShape(Capsule())
                }

                Spacer()

                Button {
                    showSettingsSheet = true
                } label: {
                    Image(systemName: "gearshape.fill")
                        .font(.system(size: 19))
                        .foregroundColor(viewModel.hasGeminiKey ? BagiRataColors.emeraldPrimary : BagiRataColors.textMuted)
                        .frame(width: 36, height: 36)
                }
                .accessibilityLabel("Pengaturan API Key")
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)

            StepIndicatorRow(currentStep: viewModel.currentStep)
                .padding(.horizontal, 16)
                .padding(.bottom, 10)
        }
        .background(
            LinearGradient(
                colors: [BagiRataColors.surfaceCard, BagiRataColors.background],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea(edges: .top)
        )
    }
}

private struct StepIndicatorRow: View {
    let currentStep: SplitStep

    var body: some View {
        HStack(spacing: 8) {
            ForEach(SplitStep.allCases) { step in
                let isActive = step == currentStep
                let isCompleted = step.stepNumber < currentStep.stepNumber

                let pillColor: Color = {
                    if isActive { return BagiRataColors.emeraldPrimary.opacity(0.16) }
                    if isCompleted { return BagiRataColors.emeraldPrimary.opacity(0.08) }
                    return BagiRataColors.surfaceElevated
                }()

                let borderColor: Color = {
                    if isActive { return BagiRataColors.emeraldPrimary }
                    if isCompleted { return BagiRataColors.emeraldPrimary.opacity(0.45) }
                    return BagiRataColors.borderSubtle
                }()

                let textColor: Color = (isActive || isCompleted)
                    ? BagiRataColors.emeraldPrimary
                    : BagiRataColors.textMuted

                HStack(spacing: 5) {
                    ZStack {
                        Circle()
                            .fill((isActive || isCompleted) ? BagiRataColors.emeraldPrimary : BagiRataColors.borderSubtle)
                            .frame(width: 18, height: 18)

                        Text("\(step.stepNumber)")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor((isActive || isCompleted) ? BagiRataColors.background : BagiRataColors.textPrimary)
                    }

                    Text(step.shortTitle)
                        .font(.system(size: 11, weight: isActive ? .bold : .medium))
                        .foregroundColor(textColor)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 6)
                .padding(.horizontal, 6)
                .background(pillColor)
                .overlay(
                    RoundedRectangle(cornerRadius: 10)
                        .stroke(borderColor, lineWidth: 1)
                )
                .clipShape(RoundedRectangle(cornerRadius: 10))
            }
        }
    }
}

private struct GeminiApiKeySheet: View {
    @State private var keyInput: String
    let onSave: (String) -> Void
    let onCancel: () -> Void

    init(initialKey: String, onSave: @escaping (String) -> Void, onCancel: @escaping () -> Void) {
        _keyInput = State(initialValue: initialKey)
        self.onSave = onSave
        self.onCancel = onCancel
    }

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Text("Masukkan Gemini API Key dari Google AI Studio (aistudio.google.com/apikey) untuk scan struk dengan akurasi AI. Kosongkan untuk memakai OCR offline.")
                    .font(.footnote)
                    .foregroundColor(BagiRataColors.textMuted)

                VStack(alignment: .leading, spacing: 6) {
                    Text("Gemini API Key")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)

                    TextField("AIza...", text: $keyInput)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .bagiRataFieldStyle()
                }

                Spacer()

                Button {
                    onSave(keyInput)
                } label: {
                    Text("Simpan")
                        .font(.headline.weight(.bold))
                        .foregroundColor(BagiRataColors.background)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(BagiRataColors.emeraldPrimary)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding(20)
            .background(BagiRataColors.background.ignoresSafeArea())
            .navigationTitle("Pengaturan Gemini AI")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Batal") { onCancel() }
                        .foregroundColor(BagiRataColors.textMuted)
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}
