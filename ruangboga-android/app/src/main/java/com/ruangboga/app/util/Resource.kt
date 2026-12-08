package com.ruangboga.app.util

/**
 * Status sebuah proses (misalnya memanggil API) yang diamati oleh tampilan:
 * Loading -> tampilkan progress, Success -> tampilkan data, Error -> tampilkan pesan.
 */
sealed class Resource<out T> {
    data object Loading : Resource<Nothing>()

    data class Success<out T>(val data: T, val message: String = "") : Resource<T>()

    data class Error(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
        val code: Int = 0,
    ) : Resource<Nothing>()
}

/** Mengubah Resource<T?> menjadi Resource<T>; data kosong dari server dianggap error. */
fun <T> Resource<T?>.requireData(): Resource<T> = when (this) {
    is Resource.Success -> if (data != null) Resource.Success(data, message)
    else Resource.Error("Respons kosong dari server")
    is Resource.Error -> this
    Resource.Loading -> Resource.Loading
}
