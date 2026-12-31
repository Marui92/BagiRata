package com.bagirata.app.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Launches Android Credential Manager to obtain a Google ID Token for server-side verification
 * at `/api/auth/google`.
 */
object GoogleSignInHelper {

  suspend fun requestGoogleIdToken(
    context: Context,
    webClientId: String,
  ): Result<String> {
    val cleanClientId = webClientId.trim()
    if (cleanClientId.isBlank()) {
      return Result.failure(
        IllegalStateException(
          "Google Web Client ID belum diatur. Isi Google Web Client ID di Profil → Pengaturan Server atau masuk menggunakan Email & Password."
        )
      )
    }

    return runCatching {
      val credentialManager = CredentialManager.create(context)
      val googleIdOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(false)
          .setServerClientId(cleanClientId)
          .setAutoSelectEnabled(false)
          .build()

      val request =
        GetCredentialRequest.Builder()
          .addCredentialOption(googleIdOption)
          .build()

      val result = credentialManager.getCredential(context = context, request = request)
      val credential = result.credential
      if (
        credential is CustomCredential &&
          credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
        googleCred.idToken
      } else {
        error("Jenis kredensial Google tidak dikenali.")
      }
    }.recoverCatching { err ->
      when (err) {
        is GetCredentialCancellationException -> throw IllegalStateException("Login Google dibatalkan.")
        is NoCredentialException ->
          throw IllegalStateException(
            "Tidak ada akun Google tersedia di perangkat atau Web Client ID belum terdaftar di Google Cloud Console."
          )
        else -> throw err
      }
    }
  }
}
