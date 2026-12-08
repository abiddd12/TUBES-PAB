package com.ruangboga.app.ui.menu

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.chip.Chip
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.databinding.FragmentMenuBinding
import com.ruangboga.app.util.Resource
import com.ruangboga.app.ui.product.ProductDetailActivity

/** Daftar menu Ruang Boga dengan pencarian dan filter kategori. */
class MenuFragment : Fragment() {

    private var _binding: FragmentMenuBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MenuViewModel by viewModels()
    private lateinit var adapter: ProductAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val name = RuangBogaApp.instance.session.user?.name?.substringBefore(" ").orEmpty()
        binding.greeting.text = "Halo, $name"

        adapter = ProductAdapter { product -> openProduct(product) }
        binding.productList.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.productList.adapter = adapter

        binding.searchInput.doAfterTextChanged { viewModel.search(it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
        // Tarik-untuk-muat-ulang hanya aktif saat daftar sudah di paling atas
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ -> binding.productList.canScrollVertically(-1) }
        binding.state.retryButton.setOnClickListener { viewModel.refresh() }

        viewModel.categories.observe(viewLifecycleOwner) { showCategories(it) }
        viewModel.products.observe(viewLifecycleOwner) { render(it) }
    }

    private fun showCategories(categories: List<Category>) {
        val group = binding.categoryChips
        group.removeAllViews()
        val all = listOf<Pair<Int?, String>>(null to "Semua") + categories.map { it.id to it.name }
        all.forEach { (id, label) ->
            val chip = Chip(requireContext()).apply {
                text = label
                isCheckable = true
                isChecked = id == viewModel.selectedCategoryId
                setOnClickListener { viewModel.selectCategory(id) }
            }
            group.addView(chip)
        }
    }

    private fun render(state: Resource<List<Product>>) {
        val s = binding.state
        binding.swipeRefresh.isRefreshing = false
        when (state) {
            Resource.Loading -> {
                s.root.visibility = View.VISIBLE
                s.progress.visibility = View.VISIBLE
                s.stateMessage.text = "Memuat menu..."
                s.retryButton.visibility = View.GONE
            }
            is Resource.Error -> {
                adapter.submitList(emptyList())
                s.root.visibility = View.VISIBLE
                s.progress.visibility = View.GONE
                s.stateMessage.text = state.message
                s.retryButton.visibility = View.VISIBLE
            }
            is Resource.Success -> {
                adapter.submitList(state.data) { _binding?.productList?.scheduleLayoutAnimation() }
                val empty = state.data.isEmpty()
                s.root.visibility = if (empty) View.VISIBLE else View.GONE
                s.progress.visibility = View.GONE
                s.stateMessage.text = "Menu tidak ditemukan. Coba kata lain."
                s.retryButton.visibility = View.GONE
            }
        }
    }

    private fun openProduct(product: Product) {
        ProductDetailActivity.start(requireContext(), product.id)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
