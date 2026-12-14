package com.ruangboga.app

import com.ruangboga.app.data.local.OrderChange
import com.ruangboga.app.data.local.OrderChanges
import com.ruangboga.app.data.local.OrderSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit test logika notifikasi pesanan (pelanggan: status berubah, admin: pesanan baru). */
class OrderChangesTest {

    private fun order(id: Int, status: String) = OrderSnapshot(id, "RB2612-$id", status)

    @Test
    fun pelanggan_dapatNotifikasiSaatStatusBerubah() {
        val changes = OrderChanges.detect(mapOf(1 to "dibayar"), listOf(order(1, "diproses")), forAdmin = false)
        assertEquals(listOf(OrderChange(1, "RB2612-1", "dibayar", "diproses")), changes)
    }

    @Test
    fun pelanggan_tidakDapatNotifikasiKalauStatusSama() {
        assertTrue(OrderChanges.detect(mapOf(1 to "baru"), listOf(order(1, "baru")), forAdmin = false).isEmpty())
    }

    @Test
    fun pelanggan_tidakDiberiTahuPesananYangDibuatSendiri() {
        assertTrue(OrderChanges.detect(emptyMap(), listOf(order(2, "baru")), forAdmin = false).isEmpty())
    }

    @Test
    fun admin_dapatNotifikasiPesananBaru() {
        val changes = OrderChanges.detect(mapOf(1 to "selesai"), listOf(order(1, "selesai"), order(2, "baru")), forAdmin = true)
        assertEquals(1, changes.size)
        assertTrue(changes[0].isNewOrder)
        assertEquals(2, changes[0].id)
    }

    @Test
    fun admin_tidakDiberiTahuPerubahanStatusYangDiaLakukanSendiri() {
        assertTrue(OrderChanges.detect(mapOf(1 to "baru"), listOf(order(1, "diproses")), forAdmin = true).isEmpty())
    }

    @Test
    fun pesanSelesai_mengingatkanUlasan() {
        val (title, body) = OrderChanges.message(OrderChange(1, "RB1", "diproses", "selesai"))
        assertEquals("Pesanan selesai", title)
        assertTrue(body.contains("ulasan"))
    }

    @Test
    fun pesanPesananBaruUntukAdmin() {
        val (title, body) = OrderChanges.message(OrderChange(7, "RB7", null, "baru"))
        assertEquals("Pesanan baru masuk", title)
        assertTrue(body.startsWith("RB7"))
    }
}
