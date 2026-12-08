package com.ruangboga.app.ui.main

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.ui.cart.CartFragment
import com.ruangboga.app.ui.order.OrdersFragment
import com.ruangboga.app.databinding.ActivityMainBinding
import com.ruangboga.app.ui.menu.MenuFragment
import com.ruangboga.app.ui.profile.ProfileFragment
import com.ruangboga.app.util.applySystemBarsPadding

/** Halaman utama PELANGGAN dengan menu bawah: Menu, Keranjang, Pesanan, Profil. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.fragmentContainer.applySystemBarsPadding(top = true, bottom = false)

        binding.bottomNav.inflateMenu(R.menu.menu_customer)
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_menu -> show(MenuFragment())
                R.id.nav_cart -> show(CartFragment())
                R.id.nav_orders -> show(OrdersFragment())
                R.id.nav_profile -> show(ProfileFragment())
            }
            true
        }
        if (savedInstanceState == null) binding.bottomNav.selectedItemId = R.id.nav_menu

        // Angka kecil di ikon Keranjang = jumlah menu di keranjang
        RuangBogaApp.instance.cart.items.observe(this) { items ->
            val count = items.sumOf { it.qty }
            if (count > 0) binding.bottomNav.getOrCreateBadge(R.id.nav_cart).number = count
            else binding.bottomNav.removeBadge(R.id.nav_cart)
        }
    }

    /** Dipanggil saat MainActivity dibuka lagi dari layar lain (misalnya "Selesaikan pemesanan"). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        when (intent.getIntExtra(EXTRA_TAB, -1)) {
            TAB_MENU -> binding.bottomNav.selectedItemId = R.id.nav_menu
            TAB_ORDERS -> binding.bottomNav.selectedItemId = R.id.nav_orders
        }
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }

    companion object {
        private const val EXTRA_TAB = "tab"
        const val TAB_MENU = 0
        const val TAB_ORDERS = 2

        /** Kembali ke halaman utama di tab tertentu dan menutup layar-layar di atasnya. */
        fun open(context: Context, tab: Int = TAB_MENU) {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .putExtra(EXTRA_TAB, tab)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
    }
}
