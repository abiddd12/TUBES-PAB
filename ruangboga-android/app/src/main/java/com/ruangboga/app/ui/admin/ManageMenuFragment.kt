package com.ruangboga.app.ui.admin

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.chip.Chip
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.databinding.FragmentManageMenuBinding
import com.ruangboga.app.ui.menu.MenuViewModel
import com.ruangboga.app.ui.menu.ProductAdapter
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.toast

/** Admin: daftar semua menu (termasuk yang habis) dengan pencarian, filter kategori, dan tombol tambah. */
class ManageMenuFragment : Fragment() {

    private var _binding: FragmentManageMenuBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MenuViewModel by viewModels()
    private lateinit var adapter: ProductAdapter

    // Setelah form disimpan/dihapus, daftar dimuat ulang dan pesannya ditampilkan
    private val openForm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(ProductFormActivity.EXTRA_MESSAGE)?.let { requireContext().toast(it) }
            viewModel.refresh()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentManageMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ProductAdapter { product -> openForm.launch(ProductFormActivity.intent(requireContext(), product.id)) }
        binding.productList.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.productList.adapter = adapter

        binding.addButton.setOnClickListener { openForm.launch(ProductFormActivity.intent(requireContext(), null)) }
        binding.searchInput.doAfterTextChanged { viewModel.search(it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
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
            group.addView(Chip(requireContext()).apply {
                text = label
                isCheckable = true
                isChecked = id == viewModel.selectedCategoryId
                setOnClickListener { viewModel.selectCategory(id) }
            })
        }
    }

    private fun render(state: Resource<List<Product>>) {
        val s = binding.state
        binding.swipeRefresh.isRefreshing = false
        s.root.visibility = View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        when (state) {
            Resource.Loading -> s.stateMessage.text = "Memuat menu..."
            is Resource.Error -> {
                adapter.submitList(emptyList())
                s.stateMessage.text = state.message
            }
            is Resource.Success -> {
                adapter.submitList(state.data) { _binding?.productList?.scheduleLayoutAnimation() }
                s.root.visibility = if (state.data.isEmpty()) View.VISIBLE else View.GONE
                s.stateMessage.text = "Belum ada menu. Ketuk \"Tambah menu\" untuk membuat."
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
