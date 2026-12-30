import SwiftUI

struct MappingScreen: View {
    @ObservedObject var viewModel: BagiRataViewModel

    @State private var showContactPicker = false
    @State private var showManualPersonSheet = false

    private var canProceed: Bool {
        !viewModel.people.isEmpty && viewModel.items.contains { !$0.assignedPersonIds.isEmpty }
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                LazyVStack(spacing: 12) {
                    contactsCard

                    HStack {
                        Text("Mapping Pesanan")
                            .font(.headline.weight(.bold))
                            .foregroundColor(BagiRataColors.textPrimary)

                        Spacer()

                        if viewModel.unassignedCount > 0 {
                            Text("\(viewModel.unassignedCount) belum dipilih")
                                .font(.caption.weight(.semibold))
                                .foregroundColor(BagiRataColors.errorSoft)
                        }
                    }
                    .padding(.top, 2)

                    ForEach(viewModel.items) { item in
                        mappingItemCard(item)
                    }
                }
                .padding(16)
            }

            Button {
                viewModel.goToStep(.sendWhatsApp)
            } label: {
                HStack(spacing: 8) {
                    Text("Lihat Ringkasan & Kirim WA")
                        .font(.headline.weight(.bold))
                    Image(systemName: "arrow.right")
                }
                .foregroundColor(BagiRataColors.background)
                .frame(maxWidth: .infinity)
                .frame(height: 54)
                .background(canProceed ? BagiRataColors.emeraldPrimary : BagiRataColors.emeraldPrimary.opacity(0.35))
                .clipShape(RoundedRectangle(cornerRadius: 16))
            }
            .disabled(!canProceed)
            .padding(16)
        }
        .sheet(isPresented: $showContactPicker) {
            ContactPickerView { picked in
                viewModel.addPerson(name: picked.name, phoneNumber: picked.phoneNumber)
            }
        }
        .sheet(isPresented: $showManualPersonSheet) {
            AddPersonSheet(
                onAdd: { name, phone in
                    viewModel.addPerson(name: name, phoneNumber: phone)
                    showManualPersonSheet = false
                },
                onCancel: { showManualPersonSheet = false }
            )
            .presentationDetents([.medium])
        }
    }

    private var contactsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Kontak WhatsApp Teman (\(viewModel.people.count))")
                .font(.headline.weight(.bold))
                .foregroundColor(BagiRataColors.textPrimary)

            HStack(spacing: 8) {
                Button {
                    showContactPicker = true
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "person.crop.circle.badge.plus")
                        Text("Pilih Kontak")
                            .font(.subheadline.weight(.semibold))
                    }
                    .foregroundColor(BagiRataColors.emeraldPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(BagiRataColors.emeraldPrimary.opacity(0.5), lineWidth: 1)
                    )
                }

                Button {
                    showManualPersonSheet = true
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "person.badge.plus")
                        Text("Input Nomor")
                            .font(.subheadline.weight(.semibold))
                    }
                    .foregroundColor(BagiRataColors.cyanAccent)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(BagiRataColors.cyanAccent.opacity(0.5), lineWidth: 1)
                    )
                }
            }

            if !viewModel.people.isEmpty {
                FlowLayout(horizontalSpacing: 8, verticalSpacing: 8) {
                    ForEach(viewModel.people) { person in
                        HStack(spacing: 6) {
                            ZStack {
                                Circle()
                                    .fill(BagiRataColors.emeraldPrimary)
                                    .frame(width: 20, height: 20)
                                Text(person.name.first.map { String($0).uppercased() } ?? "?")
                                    .font(.system(size: 11, weight: .bold))
                                    .foregroundColor(BagiRataColors.background)
                            }

                            Text("\(person.name) (\(Formatters.formatDisplayPhone(person.phoneNumber)))")
                                .font(.caption.weight(.medium))
                                .foregroundColor(BagiRataColors.textPrimary)
                                .lineLimit(1)

                            Button {
                                viewModel.removePerson(personId: person.id)
                            } label: {
                                Image(systemName: "xmark")
                                    .font(.system(size: 10, weight: .bold))
                                    .foregroundColor(BagiRataColors.textMuted)
                                    .padding(4)
                            }
                            .accessibilityLabel("Hapus \(person.name)")
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(BagiRataColors.emeraldPrimary.opacity(0.14))
                        .overlay(
                            Capsule()
                                .stroke(BagiRataColors.emeraldPrimary.opacity(0.35), lineWidth: 1)
                        )
                        .clipShape(Capsule())
                    }
                }

                Button {
                    viewModel.splitAllEqually()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "person.3.fill")
                            .font(.caption)
                        Text("Bagi Rata Semua Item ke Semua Teman")
                            .font(.subheadline.weight(.medium))
                    }
                    .foregroundColor(BagiRataColors.cyanAccent)
                }
                .padding(.top, 2)
            } else {
                Text("Tambahkan minimal 1 kontak WhatsApp untuk mulai mapping pesanan.")
                    .font(.caption)
                    .foregroundColor(BagiRataColors.textMuted)
            }
        }
        .padding(16)
        .background(BagiRataColors.surfaceElevated)
        .overlay(
            RoundedRectangle(cornerRadius: 18)
                .stroke(BagiRataColors.emeraldPrimary.opacity(0.35), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func mappingItemCard(_ item: BillItem) -> some View {
        let isAssigned = !item.assignedPersonIds.isEmpty

        return VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text("\(item.quantity)x \(item.name)")
                    .font(.body.weight(.semibold))
                    .foregroundColor(BagiRataColors.textPrimary)

                Spacer()

                Text(Formatters.formatRupiah(item.totalPrice))
                    .font(.body.weight(.bold))
                    .foregroundColor(BagiRataColors.emeraldPrimary)
            }

            if item.assignedPersonIds.count > 1 {
                let perPerson = item.totalPrice / Int64(item.assignedPersonIds.count)
                Text("Patungan \(item.assignedPersonIds.count) orang (~\(Formatters.formatRupiah(perPerson))/orang)")
                    .font(.caption)
                    .foregroundColor(BagiRataColors.cyanAccent)
            }

            if !viewModel.people.isEmpty {
                FlowLayout(horizontalSpacing: 8, verticalSpacing: 8) {
                    ForEach(viewModel.people) { person in
                        let selected = item.assignedPersonIds.contains(person.id)
                        Button {
                            viewModel.toggleItemAssignee(itemId: item.id, personId: person.id)
                        } label: {
                            HStack(spacing: 5) {
                                if selected {
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 11, weight: .bold))
                                }
                                Text(person.name)
                                    .font(.caption.weight(selected ? .bold : .regular))
                            }
                            .foregroundColor(selected ? BagiRataColors.emeraldPrimary : BagiRataColors.textPrimary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(selected ? BagiRataColors.emeraldPrimary.opacity(0.2) : BagiRataColors.surfaceElevated)
                            .overlay(
                                RoundedRectangle(cornerRadius: 10)
                                    .stroke(
                                        selected ? BagiRataColors.emeraldPrimary.opacity(0.6) : BagiRataColors.borderSubtle,
                                        lineWidth: 1
                                    )
                            )
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding(14)
        .background(BagiRataColors.surfaceCard)
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(
                    isAssigned ? BagiRataColors.emeraldPrimary.opacity(0.35) : BagiRataColors.borderSubtle,
                    lineWidth: 1
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }
}

private struct AddPersonSheet: View {
    @State private var name = ""
    @State private var phone = ""
    let onAdd: (String, String) -> Void
    let onCancel: () -> Void

    private var canAdd: Bool {
        !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !Formatters.normalizeWhatsAppNumber(phone).isEmpty
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Nama Teman")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)
                    TextField("Contoh: Budi", text: $name)
                        .bagiRataFieldStyle()
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Nomor WhatsApp (cth: 08123456789)")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)
                    TextField("08123456789", text: $phone)
                        .keyboardType(.phonePad)
                        .bagiRataFieldStyle()
                }

                Spacer()

                Button {
                    if canAdd {
                        onAdd(name, phone)
                    }
                } label: {
                    Text("Tambah")
                        .font(.headline.weight(.bold))
                        .foregroundColor(BagiRataColors.background)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(canAdd ? BagiRataColors.emeraldPrimary : BagiRataColors.emeraldPrimary.opacity(0.35))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .disabled(!canAdd)
            }
            .padding(20)
            .background(BagiRataColors.background.ignoresSafeArea())
            .navigationTitle("Tambah Kontak WhatsApp")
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
