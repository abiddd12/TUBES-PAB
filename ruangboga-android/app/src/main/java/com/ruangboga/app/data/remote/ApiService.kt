package com.ruangboga.app.data.remote

import com.ruangboga.app.data.model.AuthData
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.CategoryRequest
import com.ruangboga.app.data.model.CreateOrderRequest
import com.ruangboga.app.data.model.LoginRequest
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.data.model.RegisterRequest
import com.ruangboga.app.data.model.ReportExport
import com.ruangboga.app.data.model.Review
import com.ruangboga.app.data.model.ReviewList
import com.ruangboga.app.data.model.ReviewRequest
import com.ruangboga.app.data.model.SalesReport
import com.ruangboga.app.data.model.StatusRequest
import com.ruangboga.app.data.model.Summary
import com.ruangboga.app.data.model.User
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

/** Daftar endpoint Ruang Boga API (lihat README di folder ruangboga-api). */
interface ApiService {

    // ---------- Auth ----------
    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiResponse<AuthData>>

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiResponse<AuthData>>

    @POST("api/auth/logout")
    suspend fun logout(): Response<ApiResponse<Any>>

    @GET("api/auth/me")
    suspend fun me(): Response<ApiResponse<User>>

    @PUT("api/auth/me")
    suspend fun updateMe(@Body body: Map<String, String>): Response<ApiResponse<User>>

    // ---------- Kategori ----------
    @GET("api/categories")
    suspend fun categories(): Response<ApiResponse<List<Category>>>

    @POST("api/categories")
    suspend fun createCategory(@Body body: CategoryRequest): Response<ApiResponse<Category>>

    @PUT("api/categories/{id}")
    suspend fun updateCategory(@Path("id") id: Int, @Body body: CategoryRequest): Response<ApiResponse<Category>>

    @DELETE("api/categories/{id}")
    suspend fun deleteCategory(@Path("id") id: Int): Response<ApiResponse<Any>>

    // ---------- Menu ----------
    @GET("api/products")
    suspend fun products(
        @Query("search") search: String? = null,
        @Query("category_id") categoryId: Int? = null,
        @Query("available") available: Int? = null,
    ): Response<ApiResponse<List<Product>>>

    @GET("api/products/{id}")
    suspend fun product(@Path("id") id: Int): Response<ApiResponse<Product>>

    @Multipart
    @POST("api/products")
    suspend fun createProduct(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part image: MultipartBody.Part,
    ): Response<ApiResponse<Product>>

    @Multipart
    @PUT("api/products/{id}")
    suspend fun updateProduct(
        @Path("id") id: Int,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part image: MultipartBody.Part?,
    ): Response<ApiResponse<Product>>

    @DELETE("api/products/{id}")
    suspend fun deleteProduct(@Path("id") id: Int): Response<ApiResponse<Any>>

    // ---------- Pesanan ----------
    @POST("api/orders")
    suspend fun createOrder(@Body body: CreateOrderRequest): Response<ApiResponse<Order>>

    @GET("api/orders")
    suspend fun orders(
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
    ): Response<ApiResponse<List<Order>>>

    @GET("api/orders/{id}")
    suspend fun order(@Path("id") id: Int): Response<ApiResponse<Order>>

    @PUT("api/orders/{id}/status")
    suspend fun updateStatus(@Path("id") id: Int, @Body body: StatusRequest): Response<ApiResponse<Order>>

    @PUT("api/orders/{id}/cancel")
    suspend fun cancelOrder(@Path("id") id: Int): Response<ApiResponse<Order>>

    @DELETE("api/orders/{id}")
    suspend fun deleteOrder(@Path("id") id: Int): Response<ApiResponse<Any>>

    @Multipart
    @POST("api/orders/{id}/proof")
    suspend fun uploadProof(@Path("id") id: Int, @Part image: MultipartBody.Part): Response<ApiResponse<Order>>

    // ---------- Rating & ulasan ----------
    @GET("api/products/{id}/reviews")
    suspend fun reviews(@Path("id") productId: Int): Response<ApiResponse<ReviewList>>

    @POST("api/orders/{id}/reviews")
    suspend fun createReview(@Path("id") orderId: Int, @Body body: ReviewRequest): Response<ApiResponse<Review>>

    @DELETE("api/reviews/{id}")
    suspend fun deleteReview(@Path("id") id: Int): Response<ApiResponse<Any>>

    // ---------- Admin ----------
    @GET("api/admin/summary")
    suspend fun summary(): Response<ApiResponse<Summary>>

    /** from / to berformat yyyy-MM-dd. */
    @GET("api/admin/report")
    suspend fun report(@Query("from") from: String, @Query("to") to: String): Response<ApiResponse<SalesReport>>

    @GET("api/admin/report/export")
    suspend fun reportExport(@Query("from") from: String, @Query("to") to: String): Response<ApiResponse<ReportExport>>
}
