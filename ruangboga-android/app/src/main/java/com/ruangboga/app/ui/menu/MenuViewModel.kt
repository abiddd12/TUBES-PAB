package com.ruangboga.app.ui.menu

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.util.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Logika daftar menu: ambil kategori, ambil menu, cari, dan filter kategori. */
class MenuViewModel : ViewModel() {

    private val repository = RuangBogaApp.instance.menuRepository

    private val _categories = MutableLiveData<List<Category>>(emptyList())
    val categories: LiveData<List<Category>> = _categories

    private val _products = MutableLiveData<Resource<List<Product>>>()
    val products: LiveData<Resource<List<Product>>> = _products

    private var query = ""
    var selectedCategoryId: Int? = null
        private set
    private var searchJob: Job? = null

    init {
        loadCategories()
        loadProducts()
    }

    private fun loadCategories() {
        viewModelScope.launch {
            val result = repository.categories()
            if (result is Resource.Success) _categories.value = result.data
        }
    }

    fun loadProducts() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _products.value = Resource.Loading
            _products.value = repository.products(query, selectedCategoryId, onlyAvailable = false)
        }
    }

    /** Dipanggil setiap teks pencarian berubah. Menunggu 400 ms supaya tidak memanggil API tiap huruf. */
    fun search(text: String) {
        if (text.trim() == query) return
        query = text.trim()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            _products.value = Resource.Loading
            _products.value = repository.products(query, selectedCategoryId, onlyAvailable = false)
        }
    }

    fun selectCategory(categoryId: Int?) {
        if (categoryId == selectedCategoryId) return
        selectedCategoryId = categoryId
        loadProducts()
    }

    fun refresh() {
        if (_categories.value.isNullOrEmpty()) loadCategories()
        loadProducts()
    }
}
