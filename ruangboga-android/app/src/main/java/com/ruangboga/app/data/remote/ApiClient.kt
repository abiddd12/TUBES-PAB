package com.ruangboga.app.data.remote

import com.google.gson.Gson
import com.ruangboga.app.BuildConfig
import com.ruangboga.app.data.local.SessionManager
import com.ruangboga.app.util.Resource
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Membuat satu objek Retrofit untuk seluruh aplikasi. */
object ApiClient {

    private val gson = Gson()

    fun create(session: SessionManager): ApiService {
        // Setiap request otomatis membawa header "Authorization: Bearer <token>" kalau sudah login
        val authInterceptor = okhttp3.Interceptor { chain ->
            val token = session.token
            val request = if (token != null) {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            } else {
                chain.request()
            }
            chain.proceed(request)
        }
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    /**
     * Menjalankan panggilan API dan mengubah hasilnya menjadi Resource:
     * - berhasil -> Resource.Success(data)
     * - ditolak server (401, 422, dll.) -> Resource.Error dengan pesan dari server
     * - tidak ada koneksi -> Resource.Error dengan pesan yang jelas
     */
    suspend fun <T> safeCall(call: suspend () -> Response<ApiResponse<T>>): Resource<T?> {
        return try {
            val response = call()
            val body = response.body()
            if (response.isSuccessful && body != null && body.success) {
                Resource.Success(body.data, body.message)
            } else {
                val error = response.errorBody()?.string()?.let {
                    runCatching { gson.fromJson(it, ApiResponse::class.java) }.getOrNull()
                }
                @Suppress("UNCHECKED_CAST")
                Resource.Error(
                    message = error?.message ?: body?.message ?: "Terjadi kesalahan (${response.code()})",
                    fieldErrors = (error?.errors as? Map<String, String>).orEmpty(),
                    code = response.code(),
                )
            }
        } catch (e: IOException) {
            Resource.Error(
                "Tidak bisa terhubung ke server. Pastikan API di laptop menyala " +
                    "dan HP memakai WiFi yang sama.",
            )
        } catch (e: Exception) {
            Resource.Error("Terjadi kesalahan: ${e.message}")
        }
    }
}
