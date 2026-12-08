package com.ruangboga.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import com.ruangboga.app.R
import com.ruangboga.app.data.model.Order
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/** Teks dan warna status pesanan (sama dengan website). */
object OrderStatus {
    val ALL = listOf("baru", "dibayar", "diproses", "selesai", "dibatalkan")

    fun label(status: String) = when (status) {
        "baru" -> "Baru"
        "dibayar" -> "Dibayar"
        "diproses" -> "Diproses"
        "selesai" -> "Selesai"
        "dibatalkan" -> "Dibatalkan"
        else -> status
    }

    /** Pasangan (warna latar, warna teks) untuk label status. */
    fun colors(status: String): Pair<Int, Int> = when (status) {
        "baru" -> R.color.coral to R.color.white
        "dibayar", "diproses" -> R.color.wait_bg to R.color.wait_ink
        "selesai" -> R.color.ok_bg to R.color.ok_ink
        else -> R.color.line to R.color.ink_soft
    }
}

/** "2026-12-08T12:04:49" -> "08 Des 2026, 12:04" */
fun formatDate(iso: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso)!!
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(parsed)
}.getOrDefault(iso)

/** Nomor WhatsApp admin Ruang Boga (sama dengan website). */
object Contacts {
    val ADMINS = listOf("Admin 1" to "6285811646294", "Admin 2" to "6285777783118")

    /** Membuka WhatsApp dengan pesan konfirmasi pesanan yang sudah terisi. */
    fun openWhatsApp(context: Context, number: String, order: Order) {
        val lines = order.items.orEmpty().joinToString("\n") {
            val variant = if (it.variantLabel.isNotBlank()) " (${it.variantLabel})" else ""
            val price = if (it.isFree) "GRATIS" else it.lineTotal.toRupiah()
            "- ${it.qty}x ${it.productName}$variant = $price"
        }
        val text = buildString {
            append("Halo Ruang Boga, saya mau konfirmasi pesanan.\n\n")
            append("Kode: ${order.code}\nNama: ${order.customer.name}\n\nPesanan:\n$lines\n\n")
            append("Total: ${order.subtotal.toRupiah()}\n")
            append(if (order.fulfillment == "delivery") "Diantar ke: ${order.address}\n" else "Diambil sendiri\n")
            append("Pembayaran: ${if (order.paymentMethod == "qris") "QRIS" else "Tunai"}")
        }
        val uri = "https://wa.me/$number?text=${Uri.encode(text)}".toUri()
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

/**
 * Membaca foto dari galeri lalu memperkecil ke sisi terpanjang 1600 px dan JPEG kualitas 85,
 * supaya di bawah batas 3 MB dari server dan cepat dikirim.
 */
fun compressImage(context: Context, uri: Uri, maxSide: Int = 1600): ByteArray {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxSide || bounds.outHeight / (sample * 2) >= maxSide) sample *= 2
    val bitmap = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Foto tidak bisa dibaca")
    val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height)
    val scaled = if (scale < 1f) {
        Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    } else bitmap
    return ByteArrayOutputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    }
}
