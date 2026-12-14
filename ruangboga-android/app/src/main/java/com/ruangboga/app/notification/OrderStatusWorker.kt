package com.ruangboga.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.local.OrderChanges
import com.ruangboga.app.data.local.OrderSnapshot
import com.ruangboga.app.data.local.OrderStatusStore
import com.ruangboga.app.util.Resource

/**
 * Dijalankan WorkManager di latar belakang: mengambil daftar pesanan lewat API,
 * membandingkan dengan status yang tersimpan, lalu menampilkan notifikasi untuk yang berubah.
 * Pelanggan mendapat pesanannya sendiri, admin mendapat semua pesanan (sudah diatur API).
 */
class OrderStatusWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = RuangBogaApp.instance
        val user = app.session.user ?: return Result.success() // belum login: tidak ada yang dicek
        if (!app.session.isLoggedIn) return Result.success()

        val result = app.orderRepository.list()
        if (result !is Resource.Success) return Result.retry() // misalnya server mati / beda WiFi

        val current = result.data.map { OrderSnapshot(it.id, it.code, it.status) }
        val store = OrderStatusStore(applicationContext)
        if (store.isInitialized(user.id)) {
            OrderChanges.detect(store.load(user.id), current, forAdmin = user.isAdmin)
                .forEach { OrderNotifier.show(applicationContext, it) }
        }
        store.save(user.id, current.associate { it.id to it.status })
        return Result.success()
    }
}
