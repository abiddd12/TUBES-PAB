package com.ruangboga.app.data.repository

import com.ruangboga.app.data.model.CreateOrderRequest
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.data.model.StatusRequest
import com.ruangboga.app.data.remote.ApiClient.safeCall
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.requireData
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Data pesanan: buat, lihat, batalkan, unggah bukti bayar, dan (admin) ubah status / hapus. */
class OrderRepository(private val api: ApiService) {

    suspend fun create(body: CreateOrderRequest): Resource<Order> =
        safeCall { api.createOrder(body) }.requireData()

    suspend fun list(status: String? = null, search: String? = null): Resource<List<Order>> =
        safeCall { api.orders(status, search?.takeIf { it.isNotBlank() }) }.requireData()

    suspend fun detail(id: Int): Resource<Order> = safeCall { api.order(id) }.requireData()

    suspend fun cancel(id: Int): Resource<Order> = safeCall { api.cancelOrder(id) }.requireData()

    suspend fun updateStatus(id: Int, status: String): Resource<Order> =
        safeCall { api.updateStatus(id, StatusRequest(status)) }.requireData()

    suspend fun delete(id: Int): Resource<Any?> = safeCall { api.deleteOrder(id) }

    /** Mengirim foto bukti bayar (JPEG) sebagai multipart/form-data dengan nama field "image". */
    suspend fun uploadProof(id: Int, jpeg: ByteArray): Resource<Order> {
        val part = MultipartBody.Part.createFormData(
            "image", "bukti.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()),
        )
        return safeCall { api.uploadProof(id, part) }.requireData()
    }
}
