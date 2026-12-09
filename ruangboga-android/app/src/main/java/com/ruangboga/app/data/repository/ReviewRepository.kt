package com.ruangboga.app.data.repository

import com.ruangboga.app.data.model.Review
import com.ruangboga.app.data.model.ReviewList
import com.ruangboga.app.data.model.ReviewRequest
import com.ruangboga.app.data.remote.ApiClient.safeCall
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.requireData

/** Rating dan ulasan menu: lihat ulasan sebuah menu, beri ulasan dari pesanan selesai, hapus ulasan. */
class ReviewRepository(private val api: ApiService) {

    suspend fun list(productId: Int): Resource<ReviewList> =
        safeCall { api.reviews(productId) }.requireData()

    suspend fun create(orderId: Int, productId: Int, rating: Int, comment: String?): Resource<Review> =
        safeCall {
            api.createReview(orderId, ReviewRequest(productId, rating, comment?.takeIf { it.isNotBlank() }))
        }.requireData()

    suspend fun delete(id: Int): Resource<Any?> = safeCall { api.deleteReview(id) }
}
