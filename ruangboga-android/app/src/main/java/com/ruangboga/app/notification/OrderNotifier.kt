package com.ruangboga.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ruangboga.app.R
import com.ruangboga.app.data.local.OrderChange
import com.ruangboga.app.data.local.OrderChanges
import com.ruangboga.app.ui.order.OrderDetailActivity

/** Membuat saluran notifikasi dan menampilkan notifikasi perubahan pesanan. */
object OrderNotifier {
    private const val CHANNEL_ID = "order_status"

    /** Wajib sejak Android 8: notifikasi harus masuk ke sebuah saluran (channel). */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Status pesanan", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Pemberitahuan saat status pesanan berubah atau ada pesanan baru"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Android 13+ butuh izin POST_NOTIFICATIONS; versi lama cukup cek pengaturan notifikasi aplikasi. */
    fun canNotify(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(context: Context, change: OrderChange) {
        if (!canNotify(context)) return
        val (title, body) = OrderChanges.message(change)
        // Ketuk notifikasi -> buka detail pesanan tersebut
        val open = PendingIntent.getActivity(
            context, change.id, OrderDetailActivity.intent(context, change.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_receipt)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            // id notifikasi = id pesanan, jadi notifikasi lama untuk pesanan yang sama diganti
            NotificationManagerCompat.from(context).notify(change.id, notification)
        } catch (_: SecurityException) {
            // Izin dicabut tepat sebelum notifikasi dikirim: abaikan saja
        }
    }
}
