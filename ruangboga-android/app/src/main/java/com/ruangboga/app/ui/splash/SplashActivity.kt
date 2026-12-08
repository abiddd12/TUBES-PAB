package com.ruangboga.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.ruangboga.app.databinding.ActivitySplashBinding
import com.ruangboga.app.ui.admin.AdminActivity
import com.ruangboga.app.ui.auth.LoginActivity
import com.ruangboga.app.ui.main.MainActivity

/** Layar pembuka: menentukan pengguna diarahkan ke Login, halaman Pelanggan, atau Admin. */
class SplashActivity : AppCompatActivity() {

    private val viewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(ActivitySplashBinding.inflate(layoutInflater).root)

        viewModel.destination.observe(this) { target ->
            val activity = when (target) {
                SplashViewModel.Destination.LOGIN -> LoginActivity::class.java
                SplashViewModel.Destination.ADMIN -> AdminActivity::class.java
                SplashViewModel.Destination.CUSTOMER -> MainActivity::class.java
            }
            startActivity(Intent(this, activity))
            finish()
        }
        if (savedInstanceState == null) viewModel.start()
    }
}
