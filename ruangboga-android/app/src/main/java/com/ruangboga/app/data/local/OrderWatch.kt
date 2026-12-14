package com.ruangboga.app.data.local

import com.ruangboga.app.util.OrderStatus

/** Ringkasan satu pesanan yang disimpan untuk dibandingkan pada pengecekan berikutnya. */
data class OrderSnapshot(val id: Int, val code: String, val status: String)

/** Satu perubahan yang perlu diberitahukan. oldStatus = null berarti pesanan baru (untuk admin). */
data class OrderChange(val id: Int, val code: String, val oldStatus: String?, val newStatus: String) {
    val isNewOrder: Boolean get() = oldStatus == null
}

/**
 * Logika notifikasi pesanan. Fungsi murni (tidak memakai Android) supaya bisa diuji dengan unit test.
 * - Pelanggan: diberi tahu kalau status pesanannya berubah (misalnya diproses -> selesai).
 * - Admin: diberi tahu kalau ada pesanan baru yang belum pernah dilihat.
 */
object OrderChanges {

    fun detect(known: Map<Int, String>, current: List<OrderSnapshot>, forAdmin: Boolean): List<OrderChange> =
        current.mapNotNull { o ->
            val old = known[o.id]
            when {
                old == null && forAdmin && o.status == "baru" -> OrderChange(o.id, o.code, null, o.status)
                old != null && old != o.status && !forAdmin -> OrderChange(o.id, o.code, old, o.status)
                else -> null
            }
        }

    /** Judul dan isi notifikasi. */
    fun message(change: OrderChange): kotlin.Pair<String, String> =
        if (change.isNewOrder) {
            "Pesanan baru masuk" to "${change.code} menunggu diproses."
        } else {
            val body = when (change.newStatus) {
                "dibayar" -> "Pembayaran ${change.code} sudah dikonfirmasi admin."
                "diproses" -> "${change.code} sedang disiapkan."
                "selesai" -> "${change.code} sudah selesai. Jangan lupa beri ulasan, ya!"
                "dibatalkan" -> "${change.code} dibatalkan. Hubungi admin lewat WhatsApp kalau ada pertanyaan."
                else -> "Status ${change.code} sekarang ${OrderStatus.label(change.newStatus)}."
            }
            "Pesanan ${OrderStatus.label(change.newStatus).lowercase()}" to body
        }
}
