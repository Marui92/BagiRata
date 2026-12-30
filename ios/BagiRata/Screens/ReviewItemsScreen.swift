import SwiftUI

struct ReviewItemsScreen: View {
    @ObservedObject var viewModel: BagiRataViewModel

    @State private var showAddSheet = false
    @State private var editingItem: BillItem? = nil
    @State private var showExtrasSheet = false
    @State private var showReceiptPreview = false

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                LazyVStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Nama Acara / Restoran")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(BagiRataColors.textMuted)

                        TextField("Makan Bareng", text: $viewModel.billTitle)
                            .bagiRataFieldStyle()
                    }

                    if let receiptImage = viewModel.scannedImage {
                        VStack(spacing: 8) {
                            Button {
                                withAnimation(.easeInOut(duration: 0.2)) {
                                    showReceiptPreview.toggle()
                                }
                            } label: {
                                HStack(spacing: 8) {
                                    Image(systemName: "photo")
                                    Text(
                                        showReceiptPreview
                                            ? "Sembunyikan Foto Struk Asli"
                                            : "Lihat Foto Struk Asli (untuk Cek)"
                                    )
                                    .font(.subheadline.weight(.medium))
                                }
                                .foregroundColor(BagiRataColors.cyanAccent)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12)
                                        .stroke(BagiRataColors.cyanAccent.opacity(0.45), lineWidth: 1)
                                )
                            }

                            if showReceiptPreview {
                                Image(uiImage: receiptImage)
                                    .resizable()
                                    .scaledToFit()
                                    .frame(maxWidth: .infinity)
                                    .clipShape(RoundedRectangle(cornerRadius: 14))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 14)
                                            .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
                                    )
                            }
                        }
                    }

                    if let notice = viewModel.scanError {
                        Text(notice)
                            .font(.caption)
                            .foregroundColor(BagiRataColors.cyanAccent)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(12)
                            .background(BagiRataColors.surfaceElevated)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(BagiRataColors.cyanAccent.opacity(0.4), lineWidth: 1)
                            )
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }

                    HStack {
                        Text("Daftar Pesanan (\(viewModel.items.count))")
                            .font(.headline.weight(.bold))
                            .foregroundColor(BagiRataColors.textPrimary)

                        Spacer()

                        Button {
                            showAddSheet = true
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "plus")
                                Text("Tambah Item")
                            }
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(BagiRataColors.emeraldPrimary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(BagiRataColors.emeraldPrimary.opacity(0.5), lineWidth: 1)
                            )
                        }
                    }
                    .padding(.top, 4)

                    if viewModel.items.isEmpty {
                        Text("Belum ada item. Ketuk 'Tambah Item' untuk memasukkan pesanan.")
                            .font(.subheadline)
                            .foregroundColor(BagiRataColors.textMuted)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(20)
                            .background(BagiRataColors.surfaceCard)
                            .overlay(
                                RoundedRectangle(cornerRadius: 16)
                                    .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
                            )
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                    } else {
                        ForEach(viewModel.items) { item in
                            itemRowCard(item)
                        }
                    }

                    extrasSummaryCard
                        .padding(.top, 4)
                }
                .padding(16)
            }

            Button {
                viewModel.goToStep(.mapping)
            } label: {
                HStack(spacing: 8) {
                    Text("Lanjut Mapping ke Teman")
                        .font(.headline.weight(.bold))
                    Image(systemName: "arrow.right")
                }
                .foregroundColor(BagiRataColors.background)
                .frame(maxWidth: .infinity)
                .frame(height: 54)
                .background(viewModel.items.isEmpty ? BagiRataColors.emeraldPrimary.opacity(0.35) : BagiRataColors.emeraldPrimary)
                .clipShape(RoundedRectangle(cornerRadius: 16))
            }
            .disabled(viewModel.items.isEmpty)
            .padding(16)
        }
        .sheet(isPresented: $showAddSheet) {
            ItemEditorSheet(
                title: "Tambah Item",
                initialName: "",
                initialQty: 1,
                initialPrice: 0,
                onSave: { name, qty, price in
                    viewModel.addItem(name: name, quantity: qty, totalPrice: price)
                    showAddSheet = false
                },
                onCancel: { showAddSheet = false }
            )
            .presentationDetents([.medium])
        }
        .sheet(item: $editingItem) { item in
            ItemEditorSheet(
                title: "Edit Item",
                initialName: item.name,
                initialQty: item.quantity,
                initialPrice: item.totalPrice,
                onSave: { name, qty, price in
                    viewModel.updateItem(id: item.id, name: name, quantity: qty, totalPrice: price)
                    editingItem = nil
                },
                onCancel: { editingItem = nil }
            )
            .presentationDetents([.medium])
        }
        .sheet(isPresented: $showExtrasSheet) {
            ExtrasEditorSheet(
                initialTax: viewModel.extras.taxAmount,
                initialService: viewModel.extras.serviceAmount,
                initialDiscount: viewModel.extras.discountAmount,
                onSave: { tax, service, discount in
                    viewModel.updateExtras(taxAmount: tax, serviceAmount: service, discountAmount: discount)
                    showExtrasSheet = false
                },
                onCancel: { showExtrasSheet = false }
            )
            .presentationDetents([.medium])
        }
    }

    private func itemRowCard(_ item: BillItem) -> some View {
        HStack(spacing: 10) {
            Text("\(item.quantity)x")
                .font(.caption.weight(.bold))
                .foregroundColor(BagiRataColors.emeraldPrimary)
                .padding(.horizontal, 9)
                .padding(.vertical, 5)
                .background(BagiRataColors.emeraldPrimary.opacity(0.14))
                .overlay(
                    RoundedRectangle(cornerRadius: 10)
                        .stroke(BagiRataColors.emeraldPrimary.opacity(0.35), lineWidth: 1)
                )
                .clipShape(RoundedRectangle(cornerRadius: 10))

            VStack(alignment: .leading, spacing: 2) {
                Text(item.name)
                    .font(.body.weight(.semibold))
                    .foregroundColor(BagiRataColors.textPrimary)

                Text(Formatters.formatRupiah(item.totalPrice))
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(BagiRataColors.emeraldPrimary)
            }

            Spacer()

            Button {
                editingItem = item
            } label: {
                Image(systemName: "pencil")
                    .font(.system(size: 16))
                    .foregroundColor(BagiRataColors.textMuted)
                    .frame(width: 34, height: 34)
            }
            .accessibilityLabel("Edit")

            Button {
                viewModel.deleteItem(id: item.id)
            } label: {
                Image(systemName: "trash")
                    .font(.system(size: 16))
                    .foregroundColor(BagiRataColors.errorSoft)
                    .frame(width: 34, height: 34)
            }
            .accessibilityLabel("Hapus")
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(BagiRataColors.surfaceCard)
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(BagiRataColors.borderSubtle, lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    private var extrasSummaryCard: some View {
        VStack(spacing: 8) {
            HStack {
                Text("Pajak, Service & Diskon")
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(BagiRataColors.textPrimary)

                Spacer()

                Button("Ubah") {
                    showExtrasSheet = true
                }
                .font(.subheadline.weight(.semibold))
                .foregroundColor(BagiRataColors.cyanAccent)
            }

            summaryRow("Subtotal Item", Formatters.formatRupiah(viewModel.itemsSubtotal))
            summaryRow("Pajak / PB1", Formatters.formatRupiah(viewModel.extras.taxAmount))
            summaryRow("Service Charge", Formatters.formatRupiah(viewModel.extras.serviceAmount))
            if viewModel.extras.discountAmount > 0 {
                summaryRow("Diskon", "-\(Formatters.formatRupiah(viewModel.extras.discountAmount))")
            }

            Divider()
                .overlay(BagiRataColors.borderSubtle)
                .padding(.vertical, 4)

            HStack {
                Text("Total Struk")
                    .font(.headline.weight(.bold))
                    .foregroundColor(BagiRataColors.textPrimary)

                Spacer()

                Text(Formatters.formatRupiah(viewModel.billGrandTotal))
                    .font(.title3.weight(.heavy))
                    .foregroundColor(BagiRataColors.emeraldPrimary)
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

    private func summaryRow(_ label: String, _ value: String) -> some View {
        HStack {
            Text(label)
                .font(.subheadline)
                .foregroundColor(BagiRataColors.textMuted)
            Spacer()
            Text(value)
                .font(.subheadline.weight(.medium))
                .foregroundColor(BagiRataColors.textPrimary)
        }
    }
}

private struct ItemEditorSheet: View {
    let title: String
    @State private var name: String
    @State private var qtyText: String
    @State private var priceText: String
    let onSave: (String, Int, Int64) -> Void
    let onCancel: () -> Void

    init(
        title: String,
        initialName: String,
        initialQty: Int,
        initialPrice: Int64,
        onSave: @escaping (String, Int, Int64) -> Void,
        onCancel: @escaping () -> Void
    ) {
        self.title = title
        _name = State(initialValue: initialName)
        _qtyText = State(initialValue: "\(initialQty)")
        _priceText = State(initialValue: initialPrice > 0 ? "\(initialPrice)" : "")
        self.onSave = onSave
        self.onCancel = onCancel
    }

    private var canSave: Bool {
        !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && (Int64(priceText) ?? 0) > 0
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Nama Menu / Item")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)
                    TextField("Contoh: Nasi Goreng", text: $name)
                        .bagiRataFieldStyle()
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Jumlah (Qty)")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)
                    TextField("1", text: $qtyText)
                        .keyboardType(.numberPad)
                        .onChange(of: qtyText) { newValue in
                            qtyText = newValue.filter(\.isNumber)
                        }
                        .bagiRataFieldStyle()
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Total Harga (Rp)")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(BagiRataColors.textMuted)
                    TextField("50000", text: $priceText)
                        .keyboardType(.numberPad)
                        .onChange(of: priceText) { newValue in
                            priceText = newValue.filter(\.isNumber)
                        }
                        .bagiRataFieldStyle()
                }

                Spacer()

                Button {
                    let qty = max(1, Int(qtyText) ?? 1)
                    let price = Int64(priceText) ?? 0
                    if canSave {
                        onSave(name, qty, price)
                    }
                } label: {
                    Text("Simpan")
                        .font(.headline.weight(.bold))
                        .foregroundColor(BagiRataColors.background)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(canSave ? BagiRataColors.emeraldPrimary : BagiRataColors.emeraldPrimary.opacity(0.35))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .disabled(!canSave)
            }
            .padding(20)
            .background(BagiRataColors.background.ignoresSafeArea())
            .navigationTitle(title)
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

private struct ExtrasEditorSheet: View {
    @State private var taxText: String
    @State private var serviceText: String
    @State private var discountText: String
    let onSave: (Int64, Int64, Int64) -> Void
    let onCancel: () -> Void

    init(
        initialTax: Int64,
        initialService: Int64,
        initialDiscount: Int64,
        onSave: @escaping (Int64, Int64, Int64) -> Void,
        onCancel: @escaping () -> Void
    ) {
        _taxText = State(initialValue: "\(initialTax)")
        _serviceText = State(initialValue: "\(initialService)")
        _discountText = State(initialValue: "\(initialDiscount)")
        self.onSave = onSave
        self.onCancel = onCancel
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                numericField("Pajak / PB1 (Rp)", text: $taxText)
                numericField("Service Charge (Rp)", text: $serviceText)
                numericField("Diskon (Rp)", text: $discountText)

                Spacer()

                Button {
                    onSave(
                        Int64(taxText) ?? 0,
                        Int64(serviceText) ?? 0,
                        Int64(discountText) ?? 0
                    )
                } label: {
                    Text("Terapkan")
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
            .navigationTitle("Pajak, Service & Diskon")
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

    private func numericField(_ label: String, text: Binding<String>) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(.caption.weight(.semibold))
                .foregroundColor(BagiRataColors.textMuted)
            TextField("0", text: text)
                .keyboardType(.numberPad)
                .onChange(of: text.wrappedValue) { newValue in
                    text.wrappedValue = newValue.filter(\.isNumber)
                }
                .bagiRataFieldStyle()
        }
    }
}
