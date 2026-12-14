package com.ruangboga.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Tanggal untuk laporan penjualan. MaterialDatePicker memakai milidetik UTC tengah malam,
 * sedangkan API memakai teks yyyy-MM-dd. Semua fungsi di sini murni (bisa diuji di JVM).
 * Tidak memakai java.time karena minSdk 24 (java.time baru ada di API 26).
 */
object ReportPeriod {
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    private fun apiFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = UTC }

    /** 1764547200000 -> "2025-12-01" */
    fun toApiDate(utcMillis: Long): String = apiFormat().format(utcMillis)

    /** "2026-12-01" -> "01 Des 2026" */
    fun toLabel(apiDate: String): String = runCatching {
        val parsed = apiFormat().parse(apiDate)!!
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).apply { timeZone = UTC }.format(parsed)
    }.getOrDefault(apiDate)

    /** Tanggal lokal hari ini, dinyatakan sebagai tengah malam UTC (format yang dipakai MaterialDatePicker). */
    fun todayUtc(now: Calendar = Calendar.getInstance()): Long =
        Calendar.getInstance(UTC).apply {
            clear()
            set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis

    /** Tanggal 1 di bulan yang sama dengan [utcMillis]. */
    fun monthStart(utcMillis: Long): Long =
        Calendar.getInstance(UTC).apply {
            timeInMillis = utcMillis
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

    /** Jumlah hari dalam rentang, termasuk tanggal awal dan akhir. */
    fun dayCount(startUtc: Long, endUtc: Long): Int = ((endUtc - startUtc) / 86_400_000L).toInt() + 1
}
