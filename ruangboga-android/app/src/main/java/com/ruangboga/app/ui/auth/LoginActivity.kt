package com.ruangboga.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.ruangboga.app.data.model.User
import com.ruangboga.app.databinding.ActivityLoginBinding
import com.ruangboga.app.ui.admin.AdminActivity
import com.ruangboga.app.ui.main.MainActivity
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        binding.loginButton.setOnClickListener { submit() }
        binding.passwordInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) submit()
            false
        }
        binding.registerLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        viewModel.state.observe(this) { render(it) }
    }

    private fun submit() {
        viewModel.login(
            binding.emailInput.text.toString().trim(),
            binding.passwordInput.text.toString(),
        )
    }

    private fun render(state: Resource<User>) {
        val loading = state is Resource.Loading
        binding.progress.visibility = if (loading) View.VISIBLE else View.GONE
        binding.loginButton.isEnabled = !loading
        binding.emailLayout.error = null
        binding.passwordLayout.error = null
        binding.errorText.visibility = View.GONE

        when (state) {
            is Resource.Success -> openHome(this, state.data)
            is Resource.Error -> {
                binding.emailLayout.error = state.fieldErrors["email"]
                binding.passwordLayout.error = state.fieldErrors["password"]
                if (state.fieldErrors.isEmpty()) {
                    binding.errorText.text = state.message
                    binding.errorText.visibility = View.VISIBLE
                }
            }
            Resource.Loading -> Unit
        }
    }

    companion object {
        /** Membuka halaman utama sesuai peran akun, lalu menutup semua layar login/daftar. */
        fun openHome(activity: AppCompatActivity, user: User) {
            val target = if (user.isAdmin) AdminActivity::class.java else MainActivity::class.java
            activity.startActivity(
                Intent(activity, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            )
        }
    }
}
