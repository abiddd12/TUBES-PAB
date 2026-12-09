package com.ruangboga.app

import android.app.Application
import com.ruangboga.app.data.local.CartManager
import com.ruangboga.app.data.local.SessionManager
import com.ruangboga.app.data.remote.ApiClient
import com.ruangboga.app.data.remote.ApiService
import com.ruangboga.app.data.repository.AdminRepository
import com.ruangboga.app.data.repository.AuthRepository
import com.ruangboga.app.data.repository.MenuRepository
import com.ruangboga.app.data.repository.OrderRepository
import com.ruangboga.app.data.repository.ReviewRepository
import com.ruangboga.app.notification.OrderNotifier

/**
 * Application: dibuat sekali saat aplikasi dibuka.
 * Menyimpan objek yang dipakai bersama (session, API, repository),
 * supaya setiap ViewModel tidak membuat koneksi sendiri.
 */
class RuangBogaApp : Application() {

    lateinit var session: SessionManager
        private set
    lateinit var api: ApiService
        private set

    val authRepository by lazy { AuthRepository(api, session) }
    val menuRepository by lazy { MenuRepository(api) }
    val adminRepository by lazy { AdminRepository(api) }
    val orderRepository by lazy { OrderRepository(api) }
    val reviewRepository by lazy { ReviewRepository(api) }
    val cart by lazy { CartManager(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        session = SessionManager(this)
        api = ApiClient.create(session)
        OrderNotifier.createChannel(this)
    }

    companion object {
        lateinit var instance: RuangBogaApp
            private set
    }
}
