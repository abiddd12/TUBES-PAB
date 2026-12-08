package com.ruangboga.app.util

import android.content.Context
import android.view.View
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import java.text.NumberFormat
import java.util.Locale

private val idr = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))

/** 17000 -> "Rp17.000" */
fun Int.toRupiah(): String = "Rp" + idr.format(this)

/** Harga satu menu: "Rp17.000" atau rentang "Rp25.000 – Rp28.000" kalau ada beberapa varian. */
fun priceRange(min: Int, max: Int): String =
    if (min == max) min.toRupiah() else "${min.toRupiah()} – ${max.toRupiah()}"

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

/**
 * Android 15+ menggambar aplikasi sampai ke balik status bar dan navigation bar.
 * Fungsi ini menambahkan jarak (padding) supaya isi layar tidak tertutup.
 */
fun View.applySystemBarsPadding(top: Boolean = true, bottom: Boolean = true) {
    val start = paddingTop
    val end = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        v.updatePadding(
            left = bars.left,
            right = bars.right,
            top = if (top) start + bars.top else start,
            bottom = if (bottom) end + bars.bottom else end,
        )
        insets
    }
}

/** Efek "memantul" singkat, misalnya saat menu berhasil masuk keranjang. */
fun View.bounce() {
    animate().cancel()
    scaleX = 0.9f
    scaleY = 0.9f
    animate()
        .scaleX(1f).scaleY(1f)
        .setDuration(380)
        .setInterpolator(android.view.animation.OvershootInterpolator(3f))
        .start()
}
