package com.ruangboga.app.data.repository

import com.ruangboga.app.data.local.SessionManager
import com.ruangboga.app.data.model.LoginRequest
import com.ruangboga.app.data.model.RegisterRequest
import com.ruangboga.app.data.model.User
import com.ruangboga.app.data.remote.ApiClient.safeCall
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.requireData

/** Repository: satu-satunya tempat ViewModel mengambil data akun (dari API + session). */
class AuthRepository(private val api: ApiService, private val session: SessionManager) {

    val currentUser: User? get() = session.user
    val isLoggedIn: Boolean get() = session.isLoggedIn

    suspend fun login(email: String, password: String): Resource<User> {
        val result = safeCall { api.login(LoginRequest(email, password)) }.requireData()
        if (result is Resource.Success) session.save(result.data.token, result.data.user)
        return when (result) {
            is Resource.Success -> Resource.Success(result.data.user, result.message)
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }

    suspend fun register(name: String, email: String, phone: String, password: String): Resource<User> {
        val result = safeCall { api.register(RegisterRequest(name, email, phone, password)) }.requireData()
        if (result is Resource.Success) session.save(result.data.token, result.data.user)
        return when (result) {
            is Resource.Success -> Resource.Success(result.data.user, result.message)
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }

    /** Mengecek token masih berlaku dan memperbarui data akun yang tersimpan. */
    suspend fun refreshMe(): Resource<User> {
        val result = safeCall { api.me() }.requireData()
        when {
            result is Resource.Success -> session.updateUser(result.data)
            result is Resource.Error && result.code == 401 -> session.clear()
        }
        return result
    }

    suspend fun updateProfile(fields: Map<String, String>): Resource<User> {
        val result = safeCall { api.updateMe(fields) }.requireData()
        if (result is Resource.Success) session.updateUser(result.data)
        return result
    }

    /** Logout: token dihapus di server, lalu sesi di HP juga dihapus (walau server tidak terjangkau). */
    suspend fun logout() {
        safeCall { api.logout() }
        session.clear()
    }
}
