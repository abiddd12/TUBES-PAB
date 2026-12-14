package com.ruangboga.app.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ruangboga.app.data.local.OrderStatusStore
import java.util.concurrent.TimeUnit

/**
 * Menjadwalkan pengecekan pesanan.
 * - Berkala tiap 15 menit (batas minimum WorkManager), tetap jalan walau aplikasi ditutup.
 * - Sekali langsung setiap aplikasi dibuka, supaya perubahan cepat terlihat saat demo.
 */
object OrderWatchScheduler {
    private const val PERIODIC = "order-watch"
    private const val NOW = "order-watch-now"

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(context: Context) {
        val request = PeriodicWorkRequestBuilder<OrderStatusWorker>(15, TimeUnit.MINUTES)
            .setConstraints(online)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun checkNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<OrderStatusWorker>().setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }

    /** Dipanggil saat logout: hentikan pengecekan dan lupakan status akun sebelumnya. */
    fun stop(context: Context) {
        WorkManager.getInstance(context).run {
            cancelUniqueWork(PERIODIC)
            cancelUniqueWork(NOW)
        }
        OrderStatusStore(context).clear()
    }
}
