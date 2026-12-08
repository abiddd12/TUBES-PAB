package com.ruangboga.app.data.repository

import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.data.remote.ApiClient.safeCall
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.requireData

/** Data menu dan kategori. */
class MenuRepository(private val api: ApiService) {

    suspend fun categories(): Resource<List<Category>> =
        safeCall { api.categories() }.requireData()

    suspend fun products(search: String?, categoryId: Int?, onlyAvailable: Boolean): Resource<List<Product>> =
        safeCall {
            api.products(
                search = search?.takeIf { it.isNotBlank() },
                categoryId = categoryId,
                available = if (onlyAvailable) 1 else null,
            )
        }.requireData()

    suspend fun product(id: Int): Resource<Product> =
        safeCall { api.product(id) }.requireData()
}
