package com.ruangboga.app.ui.cart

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
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.local.CartItem
import com.ruangboga.app.data.local.Promo
import com.ruangboga.app.databinding.FragmentCartBinding
import com.ruangboga.app.ui.checkout.CheckoutActivity
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.toRupiah
import com.ruangboga.app.util.toast
import kotlinx.coroutines.launch

class CartViewModel : ViewModel() {
    val cart = RuangBogaApp.instance.cart
    private val menuRepository = RuangBogaApp.instance.menuRepository

    /** Pilihan gratisan: Soft Cookies yang tersedia dan harganya Rp17.000. */
    private val _freeChoices = MutableLiveData<List<CartItem>>(emptyList())
    val freeChoices: LiveData<List<CartItem>> = _freeChoices

    init {
        viewModelScope.launch {
            val result = menuRepository.products(null, Promo.CATEGORY_ID, onlyAvailable = true)
            if (result is Resource.Success) {
                _freeChoices.value = result.data.flatMap { p ->
                    p.variants.filter { it.price == Promo.FREE_PRICE }.map { v ->
                        CartItem(p.id, v.id, p.categoryId, p.name, v.label, v.price, p.imageUrl, 1)
                    }
                }
            }
        }
    }
}

/** Keranjang + promo beli 5 Soft Cookies gratis 1. */
class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CartViewModel by viewModels()
    private val cart get() = viewModel.cart
    private lateinit var adapter: CartAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = CartAdapter(
            onQty = { item, qty -> cart.setQty(item.variantId, qty) },
            onRemove = { row -> if (row.isFree) cart.removeFree(row.item.variantId) else cart.remove(row.item.variantId) },
        )
        binding.cartList.layoutManager = LinearLayoutManager(requireContext())
        binding.cartList.adapter = adapter

        binding.browseButton.setOnClickListener {
            requireActivity().findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(
                R.id.bottom_nav,
            ).selectedItemId = R.id.nav_menu
        }
        binding.checkoutButton.setOnClickListener {
            val hasChoices = viewModel.freeChoices.value.orEmpty().isNotEmpty()
            if (!cart.canCheckout(hasChoices)) {
                // BUG-01: dulu hanya muncul peringatan lalu tetap lanjut ke checkout.
                requireContext().toast("Kamu masih punya ${cart.remainingFree} gratis. Pilih dulu di bawah.")
                return@setOnClickListener
            }
            CheckoutActivity.start(requireContext())
        }

        cart.items.observe(viewLifecycleOwner) { render() }
        cart.freeItems.observe(viewLifecycleOwner) { render() }
        viewModel.freeChoices.observe(viewLifecycleOwner) { render() }
    }

    private fun render() {
        val items = cart.items.value.orEmpty()
        val free = cart.freeItems.value.orEmpty()
        val empty = items.isEmpty()
        binding.empty.visibility = if (empty) View.VISIBLE else View.GONE
        binding.content.visibility = if (empty) View.GONE else View.VISIBLE
        binding.summary.visibility = binding.content.visibility

        adapter.submitList(items.map { CartRow(it, false) } + free.map { CartRow(it, true) })
        binding.subtotal.text = cart.subtotal.toRupiah()
        renderPromo()
    }

    private fun renderPromo() {
        val q = cart.promoQty
        val earned = cart.earnedFree
        val used = cart.usedFree
        val more = Promo.EVERY - q % Promo.EVERY
        binding.promoMessage.text = when {
            earned == 0 && q == 0 -> "Promo: beli ${Promo.EVERY} Soft Cookies, gratis 1 Soft Cookies seharga ${Promo.FREE_PRICE.toRupiah()}."
            earned == 0 -> "Tambah $more Soft Cookies lagi untuk dapat 1 Soft Cookies gratis."
            used < earned -> "Kamu dapat $earned gratis! Pilih ${earned - used} Soft Cookies di bawah ini."
            else -> "Gratisan sudah dipilih ($used/$earned)." +
                if (q % Promo.EVERY != 0) " Tambah $more lagi untuk gratis berikutnya." else ""
        }
        val canPick = used < earned
        binding.promoPickLabel.visibility = if (canPick) View.VISIBLE else View.GONE
        binding.promoChoices.visibility = binding.promoPickLabel.visibility
        binding.promoChoices.removeAllViews()
        if (!canPick) return
        viewModel.freeChoices.value.orEmpty().forEach { choice ->
            binding.promoChoices.addView(Chip(requireContext()).apply {
                text = "+ ${choice.name}"
                setOnClickListener {
                    if (cart.addFree(choice)) requireContext().toast("${choice.name} gratis ditambahkan")
                }
            })
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
