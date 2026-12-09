package com.ruangboga.app

import com.ruangboga.app.data.local.CartItem
import com.ruangboga.app.data.local.Promo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit test aturan promo beli 5 Soft Cookies gratis 1 (berjalan di JVM, tanpa emulator). */
class PromoTest {

    private fun cookie(variantId: Int, qty: Int, price: Int = Promo.FREE_PRICE) = CartItem(
        productId = variantId, variantId = variantId, categoryId = Promo.CATEGORY_ID,
        name = "Soft Cookies $variantId", variantLabel = "Satuan", price = price, imageUrl = null, qty = qty,
    )

    private fun brownie(qty: Int) = CartItem(
        productId = 99, variantId = 99, categoryId = 2,
        name = "Brownie", variantLabel = "10x10", price = 45000, imageUrl = null, qty = qty,
    )

    @Test
    fun kurangDariLimaCookies_tidakDapatGratis() {
        assertEquals(0, Promo.earnedFree(listOf(cookie(1, 4))))
    }

    @Test
    fun limaCookies_dapatSatuGratis() {
        assertEquals(1, Promo.earnedFree(listOf(cookie(1, 2), cookie(2, 3))))
    }

    @Test
    fun sebelasCookies_dapatDuaGratis() {
        assertEquals(2, Promo.earnedFree(listOf(cookie(1, 11))))
    }

    @Test
    fun menuBukanSoftCookies_tidakDihitung() {
        assertEquals(0, Promo.earnedFree(listOf(cookie(1, 4), brownie(10))))
    }

    @Test
    fun sisaGratis_tidakPernahNegatif() {
        val items = listOf(cookie(1, 5))
        val free = listOf(cookie(2, 3))
        assertEquals(0, Promo.remainingFree(items, free))
    }

    @Test
    fun checkoutDitahan_kalauGratisBelumDipilih() {
        // Skenario TC-KRJ-06 / BUG-01.
        val items = listOf(cookie(1, 5))
        assertFalse(Promo.canCheckout(items, emptyList(), hasFreeChoices = true))
    }

    @Test
    fun checkoutBoleh_setelahGratisDipilih() {
        val items = listOf(cookie(1, 5))
        assertTrue(Promo.canCheckout(items, listOf(cookie(2, 1)), hasFreeChoices = true))
    }

    @Test
    fun checkoutBoleh_kalauTidakAdaPilihanGratis() {
        val items = listOf(cookie(1, 5))
        assertTrue(Promo.canCheckout(items, emptyList(), hasFreeChoices = false))
    }

    @Test
    fun keranjangKosong_tidakBolehCheckout() {
        assertFalse(Promo.canCheckout(emptyList(), emptyList(), hasFreeChoices = true))
    }

    @Test
    fun trimFree_memotongGratisanTerakhirSaatCookiesDikurangi() {
        val free = listOf(cookie(2, 1), cookie(3, 2))
        val trimmed = Promo.trimFree(free, earned = 1)
        assertEquals(listOf(cookie(2, 1)), trimmed)
    }

    @Test
    fun trimFree_mengurangiJumlahTanpaMenghapusBaris() {
        val free = listOf(cookie(2, 3))
        val trimmed = Promo.trimFree(free, earned = 2)
        assertEquals(listOf(cookie(2, 2)), trimmed)
    }

    @Test
    fun trimFree_tidakBerubahKalauMasihDalamJatah() {
        val free = listOf(cookie(2, 1))
        assertEquals(free, Promo.trimFree(free, earned = 2))
    }
}
