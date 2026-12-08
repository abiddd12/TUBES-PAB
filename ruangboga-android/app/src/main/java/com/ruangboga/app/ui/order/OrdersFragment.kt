package com.ruangboga.app.ui.order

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
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.databinding.FragmentOrdersBinding
import com.ruangboga.app.util.OrderStatus
import com.ruangboga.app.util.Resource
import kotlinx.coroutines.launch

class OrdersViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.orderRepository

    private val _orders = MutableLiveData<Resource<List<Order>>>()
    val orders: LiveData<Resource<List<Order>>> = _orders

    var status: String? = null
        private set

    fun load() {
        _orders.value = Resource.Loading
        viewModelScope.launch { _orders.value = repository.list(status) }
    }

    fun filter(newStatus: String?) {
        status = newStatus
        load()
    }
}

/**
 * Daftar pesanan. Pelanggan melihat pesanannya sendiri; admin (tahap 3) melihat semua pesanan.
 * Server yang menentukan isinya berdasarkan token.
 */
class OrdersFragment : Fragment() {

    private var _binding: FragmentOrdersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OrdersViewModel by viewModels()
    private lateinit var adapter: OrderAdapter

    private val isAdmin get() = RuangBogaApp.instance.session.user?.isAdmin == true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOrdersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.title.text = if (isAdmin) "Pesanan masuk" else "Pesanan saya"
        adapter = OrderAdapter(showCustomer = isAdmin) { OrderDetailActivity.start(requireContext(), it.id) }
        binding.orderList.layoutManager = LinearLayoutManager(requireContext())
        binding.orderList.adapter = adapter
        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ -> binding.orderList.canScrollVertically(-1) }
        binding.state.retryButton.setOnClickListener { viewModel.load() }

        val options = listOf<String?>(null) + OrderStatus.ALL
        options.forEach { status ->
            binding.statusChips.addView(Chip(requireContext()).apply {
                text = status?.let { OrderStatus.label(it) } ?: "Semua"
                isCheckable = true
                isChecked = status == viewModel.status
                setOnClickListener { viewModel.filter(status) }
            })
        }
        viewModel.orders.observe(viewLifecycleOwner) { render(it) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.load() // muat ulang setiap kembali ke layar ini (misalnya setelah upload bukti)
    }

    private fun render(state: Resource<List<Order>>) {
        val s = binding.state
        binding.swipeRefresh.isRefreshing = false
        when (state) {
            Resource.Loading -> {
                s.root.visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
                s.progress.visibility = View.VISIBLE
                s.stateMessage.text = ""
                s.retryButton.visibility = View.GONE
            }
            is Resource.Error -> {
                s.root.visibility = View.VISIBLE
                s.progress.visibility = View.GONE
                s.stateMessage.text = state.message
                s.retryButton.visibility = View.VISIBLE
            }
            is Resource.Success -> {
                adapter.submitList(state.data) { _binding?.orderList?.scheduleLayoutAnimation() }
                s.root.visibility = if (state.data.isEmpty()) View.VISIBLE else View.GONE
                s.progress.visibility = View.GONE
                s.stateMessage.text = "Belum ada pesanan."
                s.retryButton.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
