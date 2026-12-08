package com.ruangboga.app.ui.checkout

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.CreateOrderRequest
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.data.model.OrderLine
import com.ruangboga.app.databinding.ActivityCheckoutBinding
import com.ruangboga.app.ui.order.OrderDetailActivity
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.toRupiah
import kotlinx.coroutines.launch

class CheckoutViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.orderRepository
    val cart = RuangBogaApp.instance.cart
    val user = RuangBogaApp.instance.session.user

    private val _state = MutableLiveData<Resource<Order>>()
    val state: LiveData<Resource<Order>> = _state

    fun submit(delivery: Boolean, address: String, qris: Boolean, note: String) {
        if (delivery && address.length < 10) {
            _state.value = Resource.Error("Alamat terlalu pendek", mapOf("address" to "Tulis alamat lengkap (minimal 10 karakter)"))
            return
        }
        val items = cart.items.value.orEmpty()
        if (items.isEmpty()) {
            _state.value = Resource.Error("Keranjang masih kosong")
            return
        }
        val body = CreateOrderRequest(
            fulfillment = if (delivery) "delivery" else "pickup",
            address = if (delivery) address else null,
            paymentMethod = if (qris) "qris" else "cash",
            note = note.ifBlank { null },
            items = items.map { OrderLine(it.variantId, it.qty) },
            freeItems = cart.freeItems.value.orEmpty().map { OrderLine(it.variantId, it.qty) },
        )
        _state.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.create(body)
            if (result is Resource.Success) cart.clear()
            _state.value = result
        }
    }
}

/** Isi data pengambilan & pembayaran, lalu kirim pesanan ke server. */
class CheckoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCheckoutBinding
    private val viewModel: CheckoutViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        viewModel.user?.let { binding.customer.text = "${it.name}\n${it.phone}" }
        val cart = viewModel.cart
        val lines = cart.items.value.orEmpty().map {
            val variant = if (it.variantLabel.isNotBlank()) " (${it.variantLabel})" else ""
            "${it.qty}× ${it.name}$variant  ${(it.price * it.qty).toRupiah()}"
        } + cart.freeItems.value.orEmpty().map { "${it.qty}× ${it.name}  Gratis" }
        binding.summaryLines.text = lines.joinToString("\n")
        binding.total.text = cart.subtotal.toRupiah()

        binding.fulfillmentGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                binding.addressLayout.visibility =
                    if (checkedId == R.id.delivery_button) View.VISIBLE else View.GONE
            }
        }
        binding.orderButton.setOnClickListener {
            viewModel.submit(
                delivery = binding.fulfillmentGroup.checkedButtonId == R.id.delivery_button,
                address = binding.addressInput.text.toString().trim(),
                qris = binding.paymentGroup.checkedButtonId == R.id.qris_button,
                note = binding.noteInput.text.toString().trim(),
            )
        }
        viewModel.state.observe(this) { render(it) }
    }

    private fun render(state: Resource<Order>) {
        val loading = state is Resource.Loading
        binding.progress.visibility = if (loading) View.VISIBLE else View.GONE
        binding.orderButton.isEnabled = !loading
        binding.addressLayout.error = null
        binding.errorText.visibility = View.GONE
        when (state) {
            is Resource.Success -> {
                OrderDetailActivity.start(this, state.data.id, justCreated = true)
                finish()
            }
            is Resource.Error -> {
                binding.addressLayout.error = state.fieldErrors["address"]
                // Pesan dari server, misalnya gratisan melebihi jatah atau menu habis
                val detail = state.fieldErrors.filterKeys { it != "address" }.values.joinToString("\n")
                binding.errorText.text = listOf(state.message, detail).filter { it.isNotBlank() }.joinToString("\n")
                binding.errorText.visibility = View.VISIBLE
            }
            Resource.Loading -> Unit
        }
    }

    companion object {
        fun start(context: Context) = context.startActivity(Intent(context, CheckoutActivity::class.java))
    }
}
