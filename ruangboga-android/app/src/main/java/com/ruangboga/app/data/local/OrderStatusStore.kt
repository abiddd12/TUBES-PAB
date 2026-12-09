package com.ruangboga.app.data.local

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Menyimpan status terakhir setiap pesanan (id -> status) per akun, supaya pengecekan
 * berikutnya tahu mana yang berubah. Disimpan di SharedPreferences.
 */
class OrderStatusStore(context: Context) {
    private val prefs = context.getSharedPreferences("ruangboga_order_watch", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<Map<Int, String>>() {}.type

    /** false kalau akun ini belum pernah dicek: pengecekan pertama hanya menyimpan, tidak memberi notifikasi. */
    fun isInitialized(userId: Int): Boolean = prefs.contains(key(userId))

    fun load(userId: Int): Map<Int, String> =
        prefs.getString(key(userId), null)
            ?.let { runCatching { gson.fromJson<Map<Int, String>>(it, type) }.getOrNull() }
            .orEmpty()

    fun save(userId: Int, statuses: Map<Int, String>) {
        prefs.edit { putString(key(userId), gson.toJson(statuses)) }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private fun key(userId: Int) = "statuses_$userId"
}
