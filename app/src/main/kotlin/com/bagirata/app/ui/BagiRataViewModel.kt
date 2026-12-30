package com.bagirata.app.ui

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bagirata.app.data.ApiKeyStore
import com.bagirata.app.domain.BillCalculator
import com.bagirata.app.model.BillExtras
import com.bagirata.app.model.BillItem
import com.bagirata.app.model.Formatters
import com.bagirata.app.model.Person
import com.bagirata.app.model.PersonBillSummary
import com.bagirata.app.ocr.GeminiReceiptScanner
import com.bagirata.app.ocr.ReceiptOcrHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SplitStep(val title: String, val stepNumber: Int) {
  SCAN("Scan Struk", 1),
  REVIEW_ITEMS("Cek Item", 2),
  MAPPING("Mapping WA", 3),
  SEND_WHATSAPP("Kirim WA", 4),
}

data class BagiRataUiState(
  val currentStep: SplitStep = SplitStep.SCAN,
  val billTitle: String = "Makan Bareng",
  val scannedImageUri: Uri? = null,
  val isScanning: Boolean = false,
  val scanError: String? = null,
  val items: List<BillItem> = emptyList(),
  val extras: BillExtras = BillExtras(),
  val people: List<Person> = emptyList(),
  val rawOcrLines: List<String> = emptyList(),
) {
  val itemsSubtotal: Long
    get() = items.sumOf { it.totalPrice }

  val billGrandTotal: Long
    get() = (itemsSubtotal + extras.taxAmount + extras.serviceAmount - extras.discountAmount).coerceAtLeast(0L)

  val unassignedCount: Int
    get() = items.count { it.assignedPersonIds.isEmpty() }

  val summaries: List<PersonBillSummary>
    get() = BillCalculator.calculatePersonSummaries(items, people, extras)
}

class BagiRataViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(BagiRataUiState())
  val uiState: StateFlow<BagiRataUiState> = _uiState.asStateFlow()

  fun goToStep(step: SplitStep) {
    _uiState.update { it.copy(currentStep = step, scanError = null) }
  }

  fun updateBillTitle(title: String) {
    _uiState.update { it.copy(billTitle = title) }
  }

  fun scanReceiptImage(context: Context, uri: Uri) {
    _uiState.update {
      it.copy(
        scannedImageUri = uri,
        isScanning = true,
        scanError = null,
      )
    }

    viewModelScope.launch {
      val shareableUri = copyToShareableReceiptUri(context, uri)
      val geminiKey = ApiKeyStore.getGeminiApiKey(context)

      var fallbackNotice: String? = null
      val result =
        if (geminiKey.isNotBlank()) {
          val geminiResult = GeminiReceiptScanner.scanReceipt(context, shareableUri, geminiKey)
          if (geminiResult.isSuccess && geminiResult.getOrNull()?.items?.isNotEmpty() == true) {
            geminiResult
          } else {
            val reason = geminiResult.exceptionOrNull()?.localizedMessage ?: "hasil kosong"
            fallbackNotice = "Gemini AI gagal ($reason), beralih ke OCR offline."
            ReceiptOcrHelper.scanReceiptFromUri(context, shareableUri)
          }
        } else {
          ReceiptOcrHelper.scanReceiptFromUri(context, shareableUri)
        }

      result
        .onSuccess { parsed ->
          _uiState.update { state ->
            state.copy(
              isScanning = false,
              scannedImageUri = shareableUri,
              billTitle = parsed.detectedMerchant ?: state.billTitle,
              items = parsed.items,
              extras = parsed.extras,
              rawOcrLines = parsed.rawLines,
              currentStep = SplitStep.REVIEW_ITEMS,
              scanError =
                fallbackNotice
                  ?: if (parsed.items.isEmpty()) {
                    "Struk terbaca, tapi item belum terdeteksi otomatis. Silakan tambah manual."
                  } else {
                    null
                  },
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isScanning = false,
              scanError = "Gagal membaca struk: ${error.localizedMessage ?: "Coba foto ulang lebih jelas"}",
            )
          }
        }
    }
  }

  private suspend fun copyToShareableReceiptUri(context: Context, sourceUri: Uri): Uri =
    withContext(Dispatchers.IO) {
      runCatching {
        val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
        val targetFile = File(imagesDir, "bill_latest.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
          targetFile.outputStream().use { output -> input.copyTo(output) }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
      }.getOrDefault(sourceUri)
    }

  fun startManualBill() {
    _uiState.update {
      it.copy(
        items = emptyList(),
        extras = BillExtras(),
        scanError = null,
        currentStep = SplitStep.REVIEW_ITEMS,
      )
    }
  }

  fun loadDemoReceipt() {
    val demoItems =
      listOf(
        BillItem(name = "Nasi Goreng Spesial", quantity = 2, totalPrice = 70000L),
        BillItem(name = "Ayam Bakar Madu", quantity = 1, totalPrice = 45000L),
        BillItem(name = "Pizza Margherita (Sharing)", quantity = 1, totalPrice = 96000L),
        BillItem(name = "Es Teh Manis", quantity = 3, totalPrice = 30000L),
        BillItem(name = "Kopi Susu Gula Aren", quantity = 1, totalPrice = 28000L),
      )
    _uiState.update {
      it.copy(
        billTitle = "Warung Kopi Nusantara",
        items = demoItems,
        extras = BillExtras(taxAmount = 26900L, serviceAmount = 13450L, discountAmount = 0L),
        scanError = null,
        currentStep = SplitStep.REVIEW_ITEMS,
      )
    }
  }

  fun addItem(name: String, quantity: Int, totalPrice: Long) {
    if (name.isBlank() || totalPrice <= 0L) return
    val newItem = BillItem(name = name.trim(), quantity = quantity.coerceAtLeast(1), totalPrice = totalPrice)
    _uiState.update { it.copy(items = it.items + newItem) }
  }

  fun updateItem(id: String, name: String, quantity: Int, totalPrice: Long) {
    if (name.isBlank() || totalPrice <= 0L) return
    _uiState.update { state ->
      state.copy(
        items =
          state.items.map { item ->
            if (item.id == id) {
              item.copy(name = name.trim(), quantity = quantity.coerceAtLeast(1), totalPrice = totalPrice)
            } else {
              item
            }
          }
      )
    }
  }

  fun deleteItem(id: String) {
    _uiState.update { state ->
      state.copy(items = state.items.filterNot { it.id == id })
    }
  }

  fun updateExtras(taxAmount: Long, serviceAmount: Long, discountAmount: Long) {
    _uiState.update {
      it.copy(
        extras =
          BillExtras(
            taxAmount = taxAmount.coerceAtLeast(0L),
            serviceAmount = serviceAmount.coerceAtLeast(0L),
            discountAmount = discountAmount.coerceAtLeast(0L),
          )
      )
    }
  }

  fun addPerson(name: String, phoneNumber: String) {
    val cleanName = name.trim()
    val normalizedPhone = Formatters.normalizeWhatsAppNumber(phoneNumber)
    if (cleanName.isBlank() || normalizedPhone.isBlank()) return

    val alreadyExists =
      _uiState.value.people.any {
        Formatters.normalizeWhatsAppNumber(it.phoneNumber) == normalizedPhone
      }
    if (alreadyExists) return

    val person = Person(name = cleanName, phoneNumber = phoneNumber.trim())
    _uiState.update { it.copy(people = it.people + person) }
  }

  fun removePerson(personId: String) {
    _uiState.update { state ->
      state.copy(
        people = state.people.filterNot { it.id == personId },
        items =
          state.items.map { item ->
            item.copy(assignedPersonIds = item.assignedPersonIds - personId)
          },
      )
    }
  }

  fun toggleItemAssignee(itemId: String, personId: String) {
    _uiState.update { state ->
      state.copy(
        items =
          state.items.map { item ->
            if (item.id == itemId) {
              val updated =
                if (personId in item.assignedPersonIds) {
                  item.assignedPersonIds - personId
                } else {
                  item.assignedPersonIds + personId
                }
              item.copy(assignedPersonIds = updated)
            } else {
              item
            }
          }
      )
    }
  }

  fun splitAllEqually() {
    val allPersonIds = _uiState.value.people.map { it.id }.toSet()
    if (allPersonIds.isEmpty()) return
    _uiState.update { state ->
      state.copy(
        items = state.items.map { it.copy(assignedPersonIds = allPersonIds) }
      )
    }
  }

  fun markPersonSent(personId: String, sent: Boolean = true) {
    _uiState.update { state ->
      state.copy(
        people =
          state.people.map { person ->
            if (person.id == personId) person.copy(isSent = sent) else person
          }
      )
    }
  }

  fun resetAll() {
    _uiState.value = BagiRataUiState()
  }
}
