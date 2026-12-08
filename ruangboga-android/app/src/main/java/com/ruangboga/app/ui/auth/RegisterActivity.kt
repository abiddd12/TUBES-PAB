package com.ruangboga.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.ruangboga.app.data.model.User
import com.ruangboga.app.databinding.ActivityRegisterBinding
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.toast

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: RegisterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.registerButton.setOnClickListener {
            viewModel.register(
                name = binding.nameInput.text.toString().trim(),
                email = binding.emailInput.text.toString().trim(),
                phone = binding.phoneInput.text.toString().trim(),
                password = binding.passwordInput.text.toString(),
                confirm = binding.confirmInput.text.toString(),
            )
        }
        viewModel.state.observe(this) { render(it) }
    }

    private fun render(state: Resource<User>) {
        val loading = state is Resource.Loading
        binding.progress.visibility = if (loading) View.VISIBLE else View.GONE
        binding.registerButton.isEnabled = !loading
        val layouts = mapOf(
            "name" to binding.nameLayout,
            "email" to binding.emailLayout,
            "phone" to binding.phoneLayout,
            "password" to binding.passwordLayout,
            "confirm" to binding.confirmLayout,
        )
        layouts.values.forEach { it.error = null }
        binding.errorText.visibility = View.GONE

        when (state) {
            is Resource.Success -> {
                toast("Akun berhasil dibuat. Selamat datang, ${state.data.name}!")
                LoginActivity.openHome(this, state.data)
            }
            is Resource.Error -> {
                // Pesan per kolom, baik dari validasi di HP maupun dari server (status 422)
                state.fieldErrors.forEach { (field, message) -> layouts[field]?.error = message }
                if (state.fieldErrors.isEmpty()) {
                    binding.errorText.text = state.message
                    binding.errorText.visibility = View.VISIBLE
                }
            }
            Resource.Loading -> Unit
        }
    }
}
