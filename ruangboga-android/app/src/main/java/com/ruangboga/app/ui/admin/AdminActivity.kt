package com.ruangboga.app.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.ruangboga.app.R
import com.ruangboga.app.databinding.ActivityMainBinding
import com.ruangboga.app.notification.OrderWatchScheduler
import com.ruangboga.app.ui.order.OrdersFragment
import com.ruangboga.app.ui.profile.ProfileFragment
import com.ruangboga.app.util.applySystemBarsPadding

/** Halaman utama ADMIN: Dashboard, Pesanan masuk, Kelola Menu, Kelola Kategori, Profil. */
class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.fragmentContainer.applySystemBarsPadding(top = true, bottom = false)

        binding.bottomNav.inflateMenu(R.menu.menu_admin)
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> show(DashboardFragment())
                R.id.nav_orders -> show(OrdersFragment())
                R.id.nav_manage_menu -> show(ManageMenuFragment())
                R.id.nav_categories -> show(CategoriesFragment())
                R.id.nav_profile -> show(ProfileFragment())
            }
            true
        }
        if (savedInstanceState == null) binding.bottomNav.selectedItemId = R.id.nav_dashboard
        startOrderWatch()
    }

    // Android 13+: izin menampilkan notifikasi diminta sekali; kalau ditolak aplikasi tetap jalan normal
    private val askNotification =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private fun startOrderWatch() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        OrderWatchScheduler.start(this)
    }

    override fun onStart() {
        super.onStart()
        OrderWatchScheduler.checkNow(this) // cek perubahan pesanan setiap aplikasi dibuka
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }
}
