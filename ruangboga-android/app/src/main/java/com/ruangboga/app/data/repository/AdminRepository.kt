package com.ruangboga.app.data.repository

import com.google.gson.Gson
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.CategoryRequest
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.data.model.ReportExport
import com.ruangboga.app.data.model.SalesReport
import com.ruangboga.app.data.model.Summary
import com.ruangboga.app.data.remote.ApiClient.safeCall
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.requireData
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Isi form menu yang dikirim admin. */
data class ProductForm(
    val name: String,
    val description: String,
    val categoryId: Int,
    val isAvailable: Boolean,
    val variants: List<VariantInput>,
)

data class VariantInput(val label: String, val price: Int)

/** Data khusus admin: ringkasan, laporan penjualan, kelola kategori, dan kelola menu. */
class AdminRepository(private val api: ApiService) {

    suspend fun summary(): Resource<Summary> = safeCall { api.summary() }.requireData()

    // ---------- Laporan penjualan ----------

    suspend fun report(from: String, to: String): Resource<SalesReport> =
        safeCall { api.report(from, to) }.requireData()

    suspend fun exportReport(from: String, to: String): Resource<ReportExport> =
        safeCall { api.reportExport(from, to) }.requireData()

    // ---------- Kategori ----------

    /** id = null berarti tambah kategori baru, selain itu ubah kategori. */
    suspend fun saveCategory(id: Int?, name: String, sortOrder: Int?): Resource<Category> {
        val body = CategoryRequest(name, sortOrder)
        return if (id == null) safeCall { api.createCategory(body) }.requireData()
        else safeCall { api.updateCategory(id, body) }.requireData()
    }

    suspend fun deleteCategory(id: Int): Resource<Any?> = safeCall { api.deleteCategory(id) }

    // ---------- Menu ----------

    /** Tambah menu (foto wajib) atau ubah menu (foto opsional). Dikirim sebagai multipart/form-data. */
    suspend fun saveProduct(id: Int?, form: ProductForm, jpeg: ByteArray?): Resource<Product> {
        val fields = mapOf(
            "name" to form.name.toText(),
            "description" to form.description.toText(),
            "category_id" to form.categoryId.toString().toText(),
            "is_available" to (if (form.isAvailable) "1" else "0").toText(),
            "variants" to Gson().toJson(form.variants).toText(),
        )
        val image = jpeg?.let {
            MultipartBody.Part.createFormData("image", "menu.jpg", it.toRequestBody("image/jpeg".toMediaType()))
        }
        return if (id == null) {
            if (image == null) return Resource.Error("Foto menu wajib dipilih", mapOf("image" to "Foto menu wajib dipilih"))
            safeCall { api.createProduct(fields, image) }.requireData()
        } else {
            safeCall { api.updateProduct(id, fields, image) }.requireData()
        }
    }

    suspend fun deleteProduct(id: Int): Resource<Any?> = safeCall { api.deleteProduct(id) }

    private fun String.toText(): RequestBody = toRequestBody("text/plain".toMediaType())
}
