package com.ndregil.inchat.data.network

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.ndregil.inchat.core.AppRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleAdminAuthHelper {
    private const val TAG = "GoogleAdminAuth"

    suspend fun signInWithGoogle(
        activity: Activity,
        onSuccess: (FirebaseUser) -> Unit,
        onCancelled: (String?) -> Unit = {},
        onError: (String) -> Unit
    ) {
        val credentialManager = CredentialManager.create(activity)
        val webClientId = runCatching { AppRes.str(activity, "default_web_client_id") }.getOrNull()
        if (webClientId.isNullOrBlank()) {
            onError("Konfigurasi Google Sign-In (default_web_client_id) tidak ditemukan.")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        try {
            val result = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                if (user != null) {
                    onSuccess(user)
                } else {
                    onError("Autentikasi Firebase berhasil tanpa data pengguna.")
                }
            } else {
                onError("Jenis kredensial tidak didukung: ${credential.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled: ${e.message}", e)
            val cancelMsg = e.message?.takeIf { it.isNotBlank() }
            onCancelled(cancelMsg)
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            onError("Tidak ada akun Google aktif di perangkat ini. Tambahkan akun Google di setelan perangkat terlebih dahulu.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google sign-in failed", e)
            onError(e.errorMessage?.toString() ?: e.message ?: "Gagal masuk dengan akun Google.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in error", e)
            onError(e.message ?: "Terjadi kesalahan saat masuk dengan Google.")
        }
    }

    suspend fun signOutGoogle(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: ClearCredentialException) {
                Log.w(TAG, "clearCredentialState failed: ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "clearCredentialState unexpected error: ${e.message}")
            }
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseAuth signOut error: ${e.message}")
            }
        }
    }
}
