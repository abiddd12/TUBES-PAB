package com.ruangboga.app.ui.admin

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Summary
import com.ruangboga.app.databinding.FragmentDashboardBinding
import com.ruangboga.app.ui.report.ReportActivity
import com.ruangboga.app.util.OrderStatus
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
            binding.ordersToday.text = "${d.today.orders} pesanan"
            binding.revenueMonth.text = "${d.thisMonth.revenue.toRupiah()} · ${d.thisMonth.orders} pesanan"
            showStatusTiles(d.ordersByStatus)
            showTopProducts(d.topProducts.map { it.name to it.qty })
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    /** Lima status pesanan sebagai kotak berwarna (tiga di baris pertama, dua di baris kedua). */
    private fun showStatusTiles(counts: Map<String, Int>) {
        val grid = binding.statusGrid
        grid.removeAllViews()
        OrderStatus.ALL.chunked(3).forEachIndexed { rowIndex, row ->
            val line = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { if (rowIndex > 0) topMargin = dp(10) }
            }
            for (i in 0 until 3) {
                val status = row.getOrNull(i)
                line.addView(if (status == null) View(requireContext()).apply { tileParams(i, this) }
                else statusTile(status, counts[status] ?: 0).also { tileParams(i, it) })
            }
            grid.addView(line)
        }
    }

    private fun tileParams(index: Int, view: View) {
        view.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { if (index > 0) marginStart = dp(10) }
    }

    private fun statusTile(status: String, count: Int) = LinearLayout(requireContext()).apply {
        val (bg, ink) = OrderStatus.colors(status)
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(ContextCompat.getColor(context, bg))
        }
        addView(TextView(context).apply {
            text = count.toString()
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 26f
            setTextColor(ContextCompat.getColor(context, ink))
        })
        addView(TextView(context).apply {
            text = OrderStatus.label(status)
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, ink))
        })
    }

    /** Menu terlaris: nomor urut bulat, nama menu, dan jumlah terjual di kanan. */
    private fun showTopProducts(items: List<Pair<String, Int>>) {
        val container = binding.topContainer
        container.removeAllViews()
        if (items.isEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = "Belum ada penjualan"
                setTextColor(ContextCompat.getColor(context, R.color.ink_soft))
                setPadding(0, dp(12), 0, dp(12))
            })
            return
        }
        items.forEachIndexed { i, (name, qty) ->
            container.addView(LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
                addView(TextView(context).apply {
                    text = (i + 1).toString()
                    gravity = Gravity.CENTER
                    textSize = 13f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(context, if (i == 0) R.color.white else R.color.ink))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(ContextCompat.getColor(context, if (i == 0) R.color.coral else R.color.line))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(12) }
                })
                addView(TextView(context).apply {
                    text = name
                    setTextColor(ContextCompat.getColor(context, R.color.ink))
                    textSize = 15f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(context).apply {
                    text = "$qty terjual"
                    textSize = 13f
                    setTextColor(ContextCompat.getColor(context, R.color.ink_soft))
                })
            })
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
