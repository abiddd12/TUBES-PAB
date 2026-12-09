package com.ruangboga.app

import com.ruangboga.app.util.ReportPeriod
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Unit test konversi tanggal laporan (MaterialDatePicker <-> API). */
class ReportPeriodTest {

    private fun utc(y: Int, m: Int, d: Int): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(y, m - 1, d)
    }.timeInMillis

    @Test
    fun formatTanggalApi() {
        assertEquals("2026-12-01", ReportPeriod.toApiDate(utc(2026, 12, 1)))
    }

    @Test
    fun awalBulan() {
        assertEquals(utc(2026, 12, 1), ReportPeriod.monthStart(utc(2026, 12, 10)))
    }

    @Test
    fun jumlahHariTermasukAwalDanAkhir() {
        assertEquals(10, ReportPeriod.dayCount(utc(2026, 12, 1), utc(2026, 12, 10)))
        assertEquals(1, ReportPeriod.dayCount(utc(2026, 12, 10), utc(2026, 12, 10)))
    }

    @Test
    fun hariIniMengikutiTanggalLokal() {
        val lokal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 23, 30) }
        assertEquals(utc(2026, 12, 10), ReportPeriod.todayUtc(lokal))
    }

    @Test
    fun labelTanggalIndonesia() {
        assertEquals("01 Des 2026", ReportPeriod.toLabel("2026-12-01"))
    }

    @Test
    fun labelTanggalTidakValid_dikembalikanApaAdanya() {
        assertEquals("kemarin", ReportPeriod.toLabel("kemarin"))
    }
}
