package com.ruangboga.app.data.model

import com.google.gson.annotations.SerializedName

// Model data sesuai respons JSON dari Ruang Boga API.
// Field yang bisa kosong (null) dari server dibuat nullable (pakai tanda ?).

data class User(
    val id: Int,
    val name: String,
    val email: String,
    val phone: String,
    val role: String,
) {
    val isAdmin: Boolean get() = role == "admin"
}

data class AuthData(
    val token: String,
    @SerializedName("expires_at") val expiresAt: String,
    val user: User,
)

data class Category(
    val id: Int,
    val name: String,
    @SerializedName("sort_order") val sortOrder: Int,
    @SerializedName("product_count") val productCount: Int,
)

data class Variant(
    val id: Int,
    val label: String,
    val price: Int,
)

data class Product(
    val id: Int,
    @SerializedName("category_id") val categoryId: Int,
    @SerializedName("category_name") val categoryName: String,
    val name: String,
    val description: String?,
    @SerializedName("image_url") val imageUrl: String?,
    @SerializedName("is_available") val isAvailable: Boolean,
    @SerializedName("price_min") val priceMin: Int,
    @SerializedName("price_max") val priceMax: Int,
    val variants: List<Variant>,
    // Rata-rata rating 1-5 (null kalau belum ada ulasan) dan jumlah ulasan
    @SerializedName("rating_avg") val ratingAvg: Double? = null,
    @SerializedName("rating_count") val ratingCount: Int = 0,
)

data class Customer(
    val id: Int,
    val name: String,
    val phone: String,
)

data class OrderItem(
    @SerializedName("product_id") val productId: Int?,
    @SerializedName("variant_id") val variantId: Int?,
    @SerializedName("product_name") val productName: String,
    @SerializedName("variant_label") val variantLabel: String,
    @SerializedName("unit_price") val unitPrice: Int,
    val qty: Int,
    @SerializedName("line_total") val lineTotal: Int,
    @SerializedName("is_free") val isFree: Boolean,
    // true kalau menu ini sudah diulas untuk pesanan ini (hanya ada di detail pesanan)
    val reviewed: Boolean = false,
)

data class PaymentProof(
    val id: Int,
    @SerializedName("image_url") val imageUrl: String,
    @SerializedName("created_at") val createdAt: String,
)

data class Order(
    val id: Int,
    val code: String,
    val status: String,
    val customer: Customer,
    val fulfillment: String,
    val address: String?,
    @SerializedName("payment_method") val paymentMethod: String,
    val note: String?,
    val subtotal: Int,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String,
    // Hanya ada di detail pesanan
    val items: List<OrderItem>? = null,
    @SerializedName("payment_proofs") val paymentProofs: List<PaymentProof>? = null,
    @SerializedName("qris_image_url") val qrisImageUrl: String? = null,
    // Hanya ada di daftar pesanan
    @SerializedName("item_count") val itemCount: Int? = null,
    @SerializedName("proof_count") val proofCount: Int? = null,
    // true kalau pesanan sudah selesai dan dilihat oleh pemesannya -> boleh memberi ulasan
    @SerializedName("can_review") val canReview: Boolean = false,
)

data class Review(
    val id: Int,
    @SerializedName("product_id") val productId: Int,
    @SerializedName("order_id") val orderId: Int,
    @SerializedName("user_id") val userId: Int,
    @SerializedName("user_name") val userName: String,
    val rating: Int,
    val comment: String?,
    @SerializedName("created_at") val createdAt: String,
)

/** Respons GET /api/products/{id}/reviews: ringkasan rating + daftar ulasan. */
data class ReviewList(
    @SerializedName("product_id") val productId: Int,
    @SerializedName("rating_avg") val ratingAvg: Double?,
    @SerializedName("rating_count") val ratingCount: Int,
    val reviews: List<Review>,
)

data class Stat(val orders: Int, val revenue: Int)

data class TopProduct(val name: String, val qty: Int)

data class Summary(
    @SerializedName("orders_by_status") val ordersByStatus: Map<String, Int>,
    val today: Stat,
    @SerializedName("this_month") val thisMonth: Stat,
    @SerializedName("top_products") val topProducts: List<TopProduct>,
)

// ---------- Laporan penjualan (admin) ----------

data class DailySales(val date: String, val orders: Int, val revenue: Int)

data class ProductSales(val name: String, val qty: Int, val revenue: Int)

data class SalesReport(
    val from: String,
    val to: String,
    val orders: Int,
    val revenue: Int,
    @SerializedName("average_order") val averageOrder: Int,
    val daily: List<DailySales>,
    @SerializedName("top_products") val topProducts: List<ProductSales>,
    @SerializedName("by_payment") val byPayment: Map<String, Stat>,
)

/** Isi file CSV dikirim server di dalam JSON; aplikasi yang menyimpannya menjadi file. */
data class ReportExport(val filename: String, val rows: Int, val csv: String)

// ---------- Isi request (body) ----------

data class LoginRequest(val email: String, val password: String)

data class RegisterRequest(
    val name: String,
    val email: String,
    val phone: String,
    val password: String,
)

data class CategoryRequest(
    val name: String,
    @SerializedName("sort_order") val sortOrder: Int? = null,
)

data class OrderLine(
    @SerializedName("variant_id") val variantId: Int,
    val qty: Int,
)

data class CreateOrderRequest(
    val fulfillment: String,
    val address: String?,
    @SerializedName("payment_method") val paymentMethod: String,
    val note: String?,
    val items: List<OrderLine>,
    @SerializedName("free_items") val freeItems: List<OrderLine>,
)

data class StatusRequest(val status: String)

data class ReviewRequest(
    @SerializedName("product_id") val productId: Int,
    val rating: Int,
    val comment: String?,
)
