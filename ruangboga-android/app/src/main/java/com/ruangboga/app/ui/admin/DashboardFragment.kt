package com.ruangboga.app.ui.admin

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
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Summary
import com.ruangboga.app.databinding.FragmentDashboardBinding
import com.ruangboga.app.ui.report.ReportActivity
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.toRupiah
import kotlinx.coroutines.launch

class DashboardViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.adminRepository

    private val _summary = MutableLiveData<Resource<Summary>>()
    val summary: LiveData<Resource<Summary>> = _summary

    init { load() }

    fun load() {
        _summary.value = Resource.Loading
        viewModelScope.launch { _summary.value = repository.summary() }
    }
}

/** Ringkasan pesanan dan pendapatan untuk pemilik Ruang Boga. */
class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val name = RuangBogaApp.instance.session.user?.name.orEmpty()
        binding.greeting.text = "Halo, $name"
        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.reportButton.setOnClickListener { ReportActivity.start(requireContext()) }
        binding.state.retryButton.setOnClickListener { viewModel.load() }
        viewModel.summary.observe(viewLifecycleOwner) { render(it) }
    }

    private fun render(state: Resource<Summary>) {
        val s = binding.state
        binding.swipeRefresh.isRefreshing = false
        s.root.visibility = if (state is Resource.Success) View.GONE else View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        s.stateMessage.text = (state as? Resource.Error)?.message.orEmpty()
        binding.content.visibility = if (state is Resource.Success) View.VISIBLE else View.GONE

        if (state is Resource.Success) {
            val d = state.data
            binding.revenueToday.text = d.today.revenue.toRupiah()
            binding.revenueMonth.text =
                "${d.today.orders} pesanan hari ini · Bulan ini ${d.thisMonth.revenue.toRupiah()} (${d.thisMonth.orders} pesanan)"
            val labels = listOf("baru" to "Baru", "dibayar" to "Dibayar", "diproses" to "Diproses",
                "selesai" to "Selesai", "dibatalkan" to "Dibatalkan")
            binding.statusCounts.text = labels.joinToString("\n") { (key, label) ->
                "$label: ${d.ordersByStatus[key] ?: 0}"
            }
            binding.topProducts.text = if (d.topProducts.isEmpty()) "Belum ada penjualan"
            else d.topProducts.mapIndexed { i, p -> "${i + 1}. ${p.name} (${p.qty})" }.joinToString("\n")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
