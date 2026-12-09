package com.ruangboga.app.data.local

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** Satu baris di keranjang. Harga disalin saat dimasukkan, total tetap dihitung ulang di server. */
data class CartItem(
    val productId: Int,
    val variantId: Int,
    val categoryId: Int,
    val name: String,
    val variantLabel: String,
    val price: Int,
    val imageUrl: String?,
    val qty: Int,
)

/**
 * Aturan promo, sama dengan web service: setiap 5 Soft Cookies gratis 1 Soft Cookies Rp17.000.
 * Semua fungsi di sini murni (tidak memakai Android), jadi bisa diuji dengan unit test biasa.
 */
object Promo {
    const val CATEGORY_ID = 1
    const val EVERY = 5
    const val FREE_PRICE = 17000

    /** Jumlah Soft Cookies berbayar di keranjang. */
    fun promoQty(items: List<CartItem>): Int =
        items.filter { it.categoryId == CATEGORY_ID }.sumOf { it.qty }

    /** Jatah gratis yang didapat: 1 untuk setiap [EVERY] Soft Cookies. */
    fun earnedFree(items: List<CartItem>): Int = promoQty(items) / EVERY

    /** Jumlah gratisan yang sudah dipilih. */
    fun usedFree(free: List<CartItem>): Int = free.sumOf { it.qty }

    /** Sisa jatah gratis yang belum dipilih (tidak pernah negatif). */
    fun remainingFree(items: List<CartItem>, free: List<CartItem>): Int =
        (earnedFree(items) - usedFree(free)).coerceAtLeast(0)

    /**
     * Boleh lanjut ke checkout? Keranjang harus berisi, dan kalau masih ada jatah gratis
     * sementara pilihan gratisnya tersedia, pelanggan wajib memilih dulu (perbaikan BUG-01).
     * Kalau tidak ada Soft Cookies Rp17.000 yang tersedia, checkout tetap boleh supaya
     * pelanggan tidak terkunci.
     */
    fun canCheckout(items: List<CartItem>, free: List<CartItem>, hasFreeChoices: Boolean): Boolean =
        items.isNotEmpty() && (remainingFree(items, free) == 0 || !hasFreeChoices)

    /** Memangkas gratisan yang melebihi [earned], mulai dari yang terakhir dipilih. */
    fun trimFree(free: List<CartItem>, earned: Int): List<CartItem> {
        var extra = usedFree(free) - earned
        if (extra <= 0) return free
        val list = free.toMutableList()
        while (extra > 0 && list.isNotEmpty()) {
            val last = list.last()
            val cut = minOf(extra, last.qty)
            extra -= cut
            if (last.qty - cut == 0) list.removeAt(list.lastIndex)
            else list[list.lastIndex] = last.copy(qty = last.qty - cut)
        }
        return list
    }
}

/**
 * Keranjang belanja. Disimpan di SharedPreferences (format JSON) supaya isinya
 * tidak hilang walau aplikasi ditutup. Perubahan diamati tampilan lewat LiveData.
 */
class CartManager(context: Context) {

    private val prefs = context.getSharedPreferences("ruangboga_cart", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<CartItem>>() {}.type

    private val _items = MutableLiveData(load(KEY_ITEMS))
    val items: LiveData<List<CartItem>> = _items

    private val _freeItems = MutableLiveData(load(KEY_FREE))
    val freeItems: LiveData<List<CartItem>> = _freeItems

    private val itemList get() = _items.value.orEmpty()
    private val freeList get() = _freeItems.value.orEmpty()

    val count: Int get() = itemList.sumOf { it.qty }
    val subtotal: Int get() = itemList.sumOf { it.price * it.qty }
    val promoQty: Int get() = Promo.promoQty(itemList)
    val earnedFree: Int get() = Promo.earnedFree(itemList)
    val usedFree: Int get() = Promo.usedFree(freeList)
    val remainingFree: Int get() = Promo.remainingFree(itemList, freeList)

    fun canCheckout(hasFreeChoices: Boolean): Boolean = Promo.canCheckout(itemList, freeList, hasFreeChoices)

    /** Menambah menu; kalau varian yang sama sudah ada, jumlahnya digabung (maks 99). */
    fun add(item: CartItem) {
        val existing = itemList.find { it.variantId == item.variantId }
        val updated = if (existing != null) {
            itemList.map { if (it.variantId == item.variantId) it.copy(qty = (it.qty + item.qty).coerceAtMost(99)) else it }
        } else {
            itemList + item
        }
        saveItems(updated)
    }

    fun setQty(variantId: Int, qty: Int) {
        val updated = if (qty <= 0) itemList.filterNot { it.variantId == variantId }
        else itemList.map { if (it.variantId == variantId) it.copy(qty = qty.coerceAtMost(99)) else it }
        saveItems(updated)
    }

    fun remove(variantId: Int) = setQty(variantId, 0)

    /** Menambah 1 menu gratis, hanya kalau jatah promo masih ada. */
    fun addFree(item: CartItem): Boolean {
        if (usedFree >= earnedFree) return false
        val existing = freeList.find { it.variantId == item.variantId }
        val updated = if (existing != null) freeList.map {
            if (it.variantId == item.variantId) it.copy(qty = it.qty + 1) else it
        } else freeList + item.copy(qty = 1)
        saveFree(updated)
        return true
    }

    fun removeFree(variantId: Int) = saveFree(freeList.filterNot { it.variantId == variantId })

    fun clear() {
        saveItems(emptyList())
        saveFree(emptyList())
    }

    private fun saveItems(list: List<CartItem>) {
        _items.value = list
        prefs.edit { putString(KEY_ITEMS, gson.toJson(list)) }
        trimFree()
    }

    private fun saveFree(list: List<CartItem>) {
        _freeItems.value = list
        prefs.edit { putString(KEY_FREE, gson.toJson(list)) }
    }

    /** Kalau Soft Cookies dikurangi, gratisan yang melebihi jatah ikut dihapus. */
    private fun trimFree() {
        val trimmed = Promo.trimFree(freeList, earnedFree)
        if (trimmed != freeList) saveFree(trimmed)
    }

    private fun load(key: String): List<CartItem> =
        prefs.getString(key, null)?.let { runCatching { gson.fromJson<List<CartItem>>(it, listType) }.getOrNull() }
            .orEmpty()

    private companion object {
        const val KEY_ITEMS = "items"
        const val KEY_FREE = "free"
    }
}
