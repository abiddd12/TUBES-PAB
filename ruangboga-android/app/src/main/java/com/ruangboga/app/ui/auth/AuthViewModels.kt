package com.ruangboga.app.ui.auth

import android.util.Patterns
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.User
import com.ruangboga.app.util.Resource
import kotlinx.coroutines.launch

/** Logika layar Login: validasi input lalu memanggil API login. */
class LoginViewModel : ViewModel() {

    private val repository = RuangBogaApp.instance.authRepository

    private val _state = MutableLiveData<Resource<User>>()
    val state: LiveData<Resource<User>> = _state

    fun login(email: String, password: String) {
        val errors = mutableMapOf<String, String>()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) errors["email"] = "Format email tidak valid"
        if (password.isEmpty()) errors["password"] = "Password wajib diisi"
        if (errors.isNotEmpty()) {
            _state.value = Resource.Error("Periksa kembali isian", errors)
            return
        }
        _state.value = Resource.Loading
        viewModelScope.launch { _state.value = repository.login(email, password) }
    }
}

/** Logika layar Registrasi pelanggan. */
class RegisterViewModel : ViewModel() {

    private val repository = RuangBogaApp.instance.authRepository

    private val _state = MutableLiveData<Resource<User>>()
    val state: LiveData<Resource<User>> = _state

    fun register(name: String, email: String, phone: String, password: String, confirm: String) {
        val errors = mutableMapOf<String, String>()
        if (name.length < 2) errors["name"] = "Nama minimal 2 karakter"
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) errors["email"] = "Format email tidak valid"
        val digits = phone.filter { it.isDigit() }
        if (digits.length !in 10..15) errors["phone"] = "Nomor WhatsApp 10-15 angka, contoh 081234567890"
        if (password.length < 8) errors["password"] = "Password minimal 8 karakter"
        if (confirm != password) errors["confirm"] = "Password tidak sama"
        if (errors.isNotEmpty()) {
            _state.value = Resource.Error("Periksa kembali isian", errors)
            return
        }
        _state.value = Resource.Loading
        viewModelScope.launch { _state.value = repository.register(name, email, phone, password) }
    }
}
