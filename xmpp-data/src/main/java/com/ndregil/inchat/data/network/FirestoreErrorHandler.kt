package com.ndregil.inchat.data.network

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

object FirestoreErrorHandler {

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): Exception {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        val payload = JSONObject().apply {
            put("error", error.message ?: "Unknown Firestore error")
            put("operationType", operationType.name)
            put("path", path)
            put("authInfo", JSONObject().apply {
                put("userId", currentUser?.uid ?: JSONObject.NULL)
                put("email", currentUser?.email ?: JSONObject.NULL)
                put("emailVerified", currentUser?.isEmailVerified ?: false)
                put(
                    "provider",
                    currentUser?.providerData?.firstOrNull { it.providerId != "firebase" }?.providerId
                        ?: JSONObject.NULL
                )
            })
        }
        Log.e("FirestoreError", payload.toString())
        return Exception(userFriendlyMessage(error), error)
    }

    fun userFriendlyMessage(error: Throwable): String {
        val code = (error as? FirebaseFirestoreException)?.code
        return when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Akses ditolak. Pastikan Anda login dengan akun Google Admin atau tidak sedang diblokir."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Layanan Jelajah sementara tidak terjangkau. Periksa koneksi internet Anda."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "Data postingan atau laporan tidak ditemukan."
            else -> error.message ?: "Terjadi kesalahan pada layanan Jelajah."
        }
    }
}
