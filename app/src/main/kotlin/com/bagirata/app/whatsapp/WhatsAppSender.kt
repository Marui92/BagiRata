package com.bagirata.app.whatsapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import com.bagirata.app.model.Formatters

data class PickedContact(
  val name: String,
  val phoneNumber: String,
)

object WhatsAppSender {

  /**
   * Opens WhatsApp chat to [phoneNumber] with [message] pre-filled,
   * and attaches [imageUri] (the captured receipt) when available.
   */
  fun openWhatsAppChat(
    context: Context,
    phoneNumber: String,
    message: String,
    imageUri: Uri? = null,
  ): Boolean {
    val normalized = Formatters.normalizeWhatsAppNumber(phoneNumber)
    if (normalized.isEmpty()) return false

    if (imageUri != null) {
      val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
      for (pkg in packagesToTry) {
        val sendIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra("jid", "$normalized@s.whatsapp.net")
            setPackage(pkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        try {
          context.grantUriPermission(pkg, imageUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
          context.startActivity(sendIntent)
          return true
        } catch (_: ActivityNotFoundException) {
          // Try next WhatsApp package
        } catch (_: SecurityException) {
          // Fallback to text-only link if URI permission fails
        }
      }
    }

    val encodedMessage = Uri.encode(message)
    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$normalized&text=$encodedMessage")

    val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b", null)
    for (pkg in packagesToTry) {
      val intent =
        Intent(Intent.ACTION_VIEW, uri).apply {
          if (pkg != null) setPackage(pkg)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        context.startActivity(intent)
        return true
      } catch (_: ActivityNotFoundException) {
        // Try next option
      }
    }
    return false
  }

  /**
   * Opens Android share sheet to send group summary (with receipt image if available).
   */
  fun shareSummary(context: Context, message: String, imageUri: Uri? = null) {
    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        if (imageUri != null) {
          type = "image/*"
          putExtra(Intent.EXTRA_STREAM, imageUri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
          type = "text/plain"
        }
        putExtra(Intent.EXTRA_TEXT, message)
      }
    val chooser =
      Intent.createChooser(sendIntent, "Bagikan Ringkasan Bill").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  /**
   * Extracts display name and phone number from a picked contact URI
   * returned by ActivityResultContracts.PickContact / Phone.CONTENT_URI.
   */
  fun extractPickedContact(context: Context, contactUri: Uri): PickedContact? {
    val projection =
      arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
      )
    context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
        val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
        if (number.isNotBlank()) {
          return PickedContact(
            name = name.ifBlank { number },
            phoneNumber = number,
          )
        }
      }
    }
    return null
  }
}
