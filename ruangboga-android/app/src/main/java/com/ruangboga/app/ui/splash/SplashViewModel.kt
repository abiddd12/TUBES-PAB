package com.ruangboga.app.ui.splash

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.util.Resource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashViewModel : ViewModel() {

    enum class Destination { LOGIN, CUSTOMER, ADMIN }

    private val repository = RuangBogaApp.instance.authRepository

    private val _destination = MutableLiveData<Destination>()
    val destination: LiveData<Destination> = _destination

    fun start() {
        viewModelScope.launch {
            delay(800) // memberi waktu logo tampil
            if (!repository.isLoggedIn) {
                _destination.value = Destination.LOGIN
                return@launch
            }
            // Cek token ke server. Kalau server tidak terjangkau, tetap pakai data akun tersimpan.
            val result = repository.refreshMe()
            val user = repository.currentUser
            _destination.value = when {
                result is Resource.Error && result.code == 401 -> Destination.LOGIN
                user == null -> Destination.LOGIN
                user.isAdmin -> Destination.ADMIN
                else -> Destination.CUSTOMER
            }
        }
    }
}
