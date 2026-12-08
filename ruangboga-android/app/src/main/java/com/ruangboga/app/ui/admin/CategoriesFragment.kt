package com.ruangboga.app.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.databinding.DialogCategoryBinding
import com.ruangboga.app.databinding.FragmentCategoriesBinding
import com.ruangboga.app.databinding.ItemCategoryBinding
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.toast
import kotlinx.coroutines.launch

class CategoriesViewModel : ViewModel() {
    private val menuRepository = RuangBogaApp.instance.menuRepository
    private val adminRepository = RuangBogaApp.instance.adminRepository

    private val _categories = MutableLiveData<Resource<List<Category>>>()
    val categories: LiveData<Resource<List<Category>>> = _categories

    /** Hasil simpan kategori dari dialog: Success menutup dialog, Error ditampilkan di dialog. */
    private val _saveResult = MutableLiveData<Resource<Category>?>()
    val saveResult: LiveData<Resource<Category>?> = _saveResult

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    init {
        load()
    }

    fun load() {
        if (_categories.value !is Resource.Success) _categories.value = Resource.Loading
        viewModelScope.launch { _categories.value = menuRepository.categories() }
    }

    fun save(id: Int?, name: String, sortOrder: Int?) {
        _saveResult.value = Resource.Loading
        viewModelScope.launch {
            val result = adminRepository.saveCategory(id, name, sortOrder)
            _saveResult.value = result
            if (result is Resource.Success) {
                _message.value = if (id == null) "Kategori \"${result.data.name}\" ditambahkan" else "Kategori disimpan"
                load()
            }
        }
    }

    fun delete(category: Category) {
        viewModelScope.launch {
            when (val result = adminRepository.deleteCategory(category.id)) {
                is Resource.Success -> {
                    _message.value = "Kategori \"${category.name}\" dihapus"
                    load()
                }
                // Misalnya kategori masih berisi menu (server menolak dengan kode 409)
                is Resource.Error -> _message.value = result.message
                Resource.Loading -> Unit
            }
        }
    }

    fun saveResultHandled() {
        _saveResult.value = null
    }

    fun messageShown() {
        _message.value = null
    }
}

/** Admin: daftar kategori dengan tambah, ubah, dan hapus. */
class CategoriesFragment : Fragment() {

    private var _binding: FragmentCategoriesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CategoriesViewModel by viewModels()
    private lateinit var adapter: CategoryAdapter

    // Dialog yang sedang terbuka, supaya error dari server bisa ditampilkan di dalamnya
    private var dialog: AlertDialog? = null
    private var dialogBinding: DialogCategoryBinding? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCategoriesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = CategoryAdapter(onEdit = { showDialog(it) }, onDelete = { confirmDelete(it) })
        binding.categoryList.layoutManager = LinearLayoutManager(requireContext())
        binding.categoryList.adapter = adapter

        binding.addButton.setOnClickListener { showDialog(null) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ -> binding.categoryList.canScrollVertically(-1) }
        binding.state.retryButton.setOnClickListener { viewModel.load() }

        viewModel.categories.observe(viewLifecycleOwner) { render(it) }
        viewModel.saveResult.observe(viewLifecycleOwner) { handleSave(it) }
        viewModel.message.observe(viewLifecycleOwner) { msg ->
            if (msg != null) {
                requireContext().toast(msg)
                viewModel.messageShown()
            }
        }
    }

    private fun render(state: Resource<List<Category>>) {
        val s = binding.state
        binding.swipeRefresh.isRefreshing = false
        s.root.visibility = View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        when (state) {
            Resource.Loading -> s.stateMessage.text = "Memuat kategori..."
            is Resource.Error -> s.stateMessage.text = state.message
            is Resource.Success -> {
                adapter.submitList(state.data) { _binding?.categoryList?.scheduleLayoutAnimation() }
                s.root.visibility = if (state.data.isEmpty()) View.VISIBLE else View.GONE
                s.stateMessage.text = "Belum ada kategori. Ketuk \"Tambah kategori\"."
            }
        }
    }

    private fun showDialog(category: Category?) {
        val form = DialogCategoryBinding.inflate(layoutInflater)
        category?.let {
            form.nameInput.setText(it.name)
            form.orderInput.setText(it.sortOrder.toString())
        }
        val d = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (category == null) "Tambah kategori" else "Ubah kategori")
            .setView(form.root)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null) // diatur di bawah supaya dialog tidak langsung tertutup
            .create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                form.nameLayout.error = null
                form.orderLayout.error = null
                val name = form.nameInput.text.toString().trim()
                val orderText = form.orderInput.text.toString().trim()
                val order = orderText.toIntOrNull()
                var valid = true
                if (name.length < 2) {
                    form.nameLayout.error = "Nama kategori minimal 2 karakter"
                    valid = false
                }
                if (orderText.isNotEmpty() && (order == null || order !in 0..999)) {
                    form.orderLayout.error = "Isi angka 0 sampai 999"
                    valid = false
                }
                if (valid) viewModel.save(category?.id, name, order)
            }
        }
        d.setOnDismissListener {
            dialog = null
            dialogBinding = null
        }
        dialog = d
        dialogBinding = form
        d.show()
    }

    private fun handleSave(result: Resource<Category>?) {
        val d = dialog ?: return
        val form = dialogBinding ?: return
        val saveButton = d.getButton(AlertDialog.BUTTON_POSITIVE)
        saveButton?.isEnabled = result !is Resource.Loading
        when (result) {
            is Resource.Success -> {
                d.dismiss()
                viewModel.saveResultHandled()
            }
            is Resource.Error -> {
                result.fieldErrors["name"]?.let { form.nameLayout.error = it }
                result.fieldErrors["sort_order"]?.let { form.orderLayout.error = it }
                if (result.fieldErrors.isEmpty()) requireContext().toast(result.message)
                viewModel.saveResultHandled()
            }
            else -> Unit
        }
    }

    private fun confirmDelete(category: Category) {
        val message = if (category.productCount > 0) {
            "Kategori ini masih berisi ${category.productCount} menu. Pindahkan atau hapus menunya dulu di tab Menu."
        } else {
            "Kategori \"${category.name}\" akan dihapus."
        }
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus kategori?")
            .setMessage(message)
            .setNegativeButton(if (category.productCount > 0) "Mengerti" else "Batal", null)
        if (category.productCount == 0) builder.setPositiveButton("Hapus") { _, _ -> viewModel.delete(category) }
        builder.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        dialog?.dismiss()
        _binding = null
    }
}

class CategoryAdapter(
    private val onEdit: (Category) -> Unit,
    private val onDelete: (Category) -> Unit,
) : ListAdapter<Category, CategoryAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false),
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val c = getItem(position)
        with(holder.binding) {
            name.text = c.name
            meta.text = "${c.productCount} menu · urutan ${c.sortOrder}"
            editButton.setOnClickListener { onEdit(c) }
            deleteButton.setOnClickListener { onDelete(c) }
            root.setOnClickListener { onEdit(c) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Category>() {
        override fun areItemsTheSame(a: Category, b: Category) = a.id == b.id
        override fun areContentsTheSame(a: Category, b: Category) = a == b
    }
}
