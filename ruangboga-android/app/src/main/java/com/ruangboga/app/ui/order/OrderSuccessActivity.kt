package com.ruangboga.app.ui.order

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Animatable
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.ruangboga.app.databinding.ActivityOrderSuccessBinding
import com.ruangboga.app.ui.main.MainActivity
import com.ruangboga.app.util.applySystemBarsPadding

/**
 * Layar "Pesanan diterima" dengan animasi:
 * lingkaran membesar (memantul), centang tergambar, lalu teks dan tombol naik bergantian.
 */
class OrderSuccessActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderSuccessBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOrderSuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        binding.code.text = intent.getStringExtra(EXTRA_CODE).orEmpty()
        binding.code.visibility = if (binding.code.text.isNullOrBlank()) View.GONE else View.VISIBLE

        binding.menuButton.setOnClickListener { leave(MainActivity.TAB_MENU) }
        binding.ordersButton.setOnClickListener { leave(MainActivity.TAB_ORDERS) }
        // Tombol Back juga kembali ke menu (tidak balik ke detail pesanan)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leave(MainActivity.TAB_MENU)
        })

        if (savedInstanceState == null) playIntro()
    }

    private fun playIntro() {
        val rise = listOf(binding.title, binding.code, binding.message, binding.actions)
        rise.forEach {
            it.alpha = 0f
            it.translationY = 40f
        }
        binding.badge.scaleX = 0f
        binding.badge.scaleY = 0f

        // 1. Lingkaran hijau muncul dengan efek memantul
        binding.badge.animate()
            .scaleX(1f).scaleY(1f)
            .setDuration(450)
            .setInterpolator(OvershootInterpolator(2.2f))
            .withEndAction { (binding.check.drawable as? Animatable)?.start() } // 2. centang tergambar
            .start()

        // 3. Teks dan tombol naik satu per satu
        rise.forEachIndexed { i, view ->
            view.animate()
                .alpha(1f).translationY(0f)
                .setStartDelay(650L + i * 110L)
                .setDuration(380)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun leave(tab: Int) {
        MainActivity.open(this, tab)
        finish()
    }

    companion object {
        private const val EXTRA_CODE = "code"

        fun start(context: Context, orderCode: String?) {
            context.startActivity(Intent(context, OrderSuccessActivity::class.java).putExtra(EXTRA_CODE, orderCode))
        }
    }
}
