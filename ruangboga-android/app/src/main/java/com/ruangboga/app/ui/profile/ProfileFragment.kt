package com.ruangboga.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.databinding.FragmentProfileBinding
import com.ruangboga.app.notification.OrderWatchScheduler
import com.ruangboga.app.ui.auth.LoginActivity
import kotlinx.coroutines.launch

class ProfileViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.authRepository

    val user = repository.currentUser

    private val _loggedOut = MutableLiveData(false)
    val loggedOut: LiveData<Boolean> = _loggedOut

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            RuangBogaApp.instance.cart.clear() // keranjang tidak terbawa ke akun lain
            OrderWatchScheduler.stop(RuangBogaApp.instance) // notifikasi berhenti untuk akun ini
            _loggedOut.value = true
        }
    }
}

/** Profil akun yang sedang login + tombol keluar. Dipakai pelanggan dan admin. */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewModel.user?.let { user ->
            binding.initial.text = user.name.take(1).uppercase()
            binding.name.text = user.name
            binding.role.text = if (user.isAdmin) "Admin" else "Pelanggan"
            binding.email.text = user.email
            binding.phone.text = user.phone
        }
        binding.logoutButton.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari akun?")
                .setMessage("Kamu perlu login lagi untuk memesan.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ -> viewModel.logout() }
                .show()
        }
        viewModel.loggedOut.observe(viewLifecycleOwner) { done ->
            if (done) {
                startActivity(
                    Intent(requireContext(), LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
