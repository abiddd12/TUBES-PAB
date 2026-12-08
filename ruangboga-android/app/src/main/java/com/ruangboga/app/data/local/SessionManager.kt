package com.ruangboga.app.data.local

import android.content.Context
import androidx.core.content.edit
import com.ruangboga.app.data.model.User

/**
 * Menyimpan token login dan data akun di SharedPreferences,
 * supaya pengguna tidak perlu login ulang setiap membuka aplikasi.
 */
class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("ruangboga_session", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString(KEY_TOKEN, null)

    val isLoggedIn: Boolean get() = token != null

    val user: User?
        get() {
            val id = prefs.getInt(KEY_ID, -1)
            if (id == -1) return null
            return User(
                id = id,
                name = prefs.getString(KEY_NAME, "").orEmpty(),
                email = prefs.getString(KEY_EMAIL, "").orEmpty(),
                phone = prefs.getString(KEY_PHONE, "").orEmpty(),
                role = prefs.getString(KEY_ROLE, "pelanggan").orEmpty(),
            )
        }

    fun save(token: String, user: User) {
        prefs.edit {
            putString(KEY_TOKEN, token)
            saveUser(user)
        }
    }

    fun updateUser(user: User) {
        prefs.edit { saveUser(user) }
    }

    private fun android.content.SharedPreferences.Editor.saveUser(user: User) {
        putInt(KEY_ID, user.id)
        putString(KEY_NAME, user.name)
        putString(KEY_EMAIL, user.email)
        putString(KEY_PHONE, user.phone)
        putString(KEY_ROLE, user.role)
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_EMAIL = "email"
        const val KEY_PHONE = "phone"
        const val KEY_ROLE = "role"
    }
}
