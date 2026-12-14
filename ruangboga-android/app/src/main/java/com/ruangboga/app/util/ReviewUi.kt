package com.ruangboga.app.util

import java.util.Locale

/** 4 -> "★★★★☆" */
fun ratingStars(rating: Int): String {
    val r = rating.coerceIn(0, 5)
    return "★".repeat(r) + "☆".repeat(5 - r)
}

/** 4.75 -> "4,8" (format Indonesia, satu angka di belakang koma). */
fun formatRating(avg: Double): String = String.format(Locale.forLanguageTag("id-ID"), "%.1f", avg)

/** Ringkasan rating, contoh "★ 4,8 · 12 ulasan" atau "Belum ada ulasan". */
fun ratingSummary(avg: Double?, count: Int): String =
    if (avg == null || count == 0) "Belum ada ulasan" else "★ ${formatRating(avg)} · $count ulasan"
