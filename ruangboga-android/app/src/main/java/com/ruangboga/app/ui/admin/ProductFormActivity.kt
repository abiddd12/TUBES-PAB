package com.ruangboga.app.ui.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Category
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.data.repository.ProductForm
import com.ruangboga.app.data.repository.VariantInput
import com.ruangboga.app.databinding.ActivityProductFormBinding
import com.ruangboga.app.databinding.ItemVariantInputBinding
import com.ruangboga.app.ui.product.ProductDetailActivity
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.compressImage
import com.ruangboga.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Data yang dibutuhkan form: daftar kategori dan (kalau mengubah) menu yang sedang diubah. */
data class FormData(val categories: List<Category>, val product: Product?)

class ProductFormViewModel : ViewModel() {
    private val menuRepository = RuangBogaApp.instance.menuRepository
    private val adminRepository = RuangBogaApp.instance.adminRepository

    var productId: Int? = null
    var pickedPhoto: Uri? = null
    var filled = false // form sudah diisi data awal (supaya tidak ditimpa saat layar diputar)

    private val _data = MutableLiveData<Resource<FormData>>()
    val data: LiveData<Resource<FormData>> = _data

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    /** Error dari server: pesan umum + error per kolom. */
    private val _error = MutableLiveData<Resource.Error?>()
    val error: LiveData<Resource.Error?> = _error

    /** Berisi pesan sukses ketika menu tersimpan/terhapus; layar lalu ditutup. */
    private val _done = MutableLiveData<String?>()
    val done: LiveData<String?> = _done

    fun load() {
        _data.value = Resource.Loading
        viewModelScope.launch {
            val categories = menuRepository.categories()
            if (categories is Resource.Error) {
                _data.value = categories
                return@launch
            }
            val list = (categories as? Resource.Success)?.data ?: return@launch
            val id = productId
            _data.value = if (id == null) Resource.Success(FormData(list, null))
            else when (val p = menuRepository.product(id)) {
                is Resource.Success -> Resource.Success(FormData(list, p.data))
                is Resource.Error -> p
                Resource.Loading -> Resource.Loading
            }
        }
    }

    fun save(context: Context, form: ProductForm) {
        _busy.value = true
        viewModelScope.launch {
            val photo = pickedPhoto
            val jpeg = try {
                photo?.let { withContext(Dispatchers.IO) { compressImage(context.applicationContext, it) } }
            } catch (e: Exception) {
                _error.value = Resource.Error("Foto tidak bisa dibaca. Pilih foto lain.", mapOf("image" to "Foto tidak bisa dibaca"))
                _busy.value = false
                return@launch
            }
            when (val result = adminRepository.saveProduct(productId, form, jpeg)) {
                is Resource.Success ->
                    _done.value = if (productId == null) "Menu \"${result.data.name}\" ditambahkan" else "Menu disimpan"
                is Resource.Error -> _error.value = result
                Resource.Loading -> Unit
            }
            _busy.value = false
        }
    }

    fun delete() {
        val id = productId ?: return
        _busy.value = true
        viewModelScope.launch {
            when (val result = adminRepository.deleteProduct(id)) {
                is Resource.Success -> _done.value = "Menu dihapus"
                is Resource.Error -> _error.value = result
                Resource.Loading -> Unit
            }
            _busy.value = false
        }
    }

    fun errorShown() {
        _error.value = null
    }
}

/** Admin: tambah menu baru atau ubah/hapus menu yang ada, termasuk unggah foto. */
class ProductFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductFormBinding
    private val viewModel: ProductFormViewModel by viewModels()
    private val variantRows = mutableListOf<ItemVariantInputBinding>()
    private var categories: List<Category> = emptyList()

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.pickedPhoto = uri
            binding.photo.load(uri)
            binding.photoError.visibility = View.GONE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProductFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        val id = intent.getIntExtra(EXTRA_ID, 0)
        viewModel.productId = id.takeIf { it > 0 }
        val editing = viewModel.productId != null
        binding.toolbar.title = if (editing) "Ubah menu" else "Tambah menu"
        binding.deleteButton.visibility = if (editing) View.VISIBLE else View.GONE
        binding.reviewsButton.visibility = if (editing) View.VISIBLE else View.GONE
        binding.reviewsButton.setOnClickListener { viewModel.productId?.let { ProductDetailActivity.start(this, it) } }

        binding.pickPhotoButton.setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.addVariantButton.setOnClickListener { addVariantRow("", null) }
        binding.saveButton.setOnClickListener { submit() }
        binding.deleteButton.setOnClickListener { confirmDelete() }
        binding.state.retryButton.setOnClickListener { viewModel.load() }

        viewModel.data.observe(this) { render(it) }
        viewModel.busy.observe(this) { busy ->
            binding.saveProgress.visibility = if (busy) View.VISIBLE else View.GONE
            binding.saveButton.isEnabled = !busy
            binding.deleteButton.isEnabled = !busy
            binding.pickPhotoButton.isEnabled = !busy
        }
        viewModel.error.observe(this) { error ->
            if (error != null) {
                showServerErrors(error)
                viewModel.errorShown()
            }
        }
        viewModel.done.observe(this) { message ->
            if (message != null) {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_MESSAGE, message))
                finish()
            }
        }
        if (viewModel.data.value == null) viewModel.load()
    }

    private fun render(state: Resource<FormData>) {
        val s = binding.state
        s.root.visibility = if (state is Resource.Success) View.GONE else View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        s.stateMessage.text = if (state is Resource.Error) state.message else "Memuat data..."
        binding.content.visibility = if (state is Resource.Success) View.VISIBLE else View.GONE
        if (state !is Resource.Success) return

        categories = state.data.categories
        binding.categoryInput.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categories.map { it.name }),
        )
        if (viewModel.filled) return
        viewModel.filled = true

        val p = state.data.product
        if (p == null) {
            addVariantRow("", null)
            return
        }
        binding.nameInput.setText(p.name)
        binding.descriptionInput.setText(p.description.orEmpty())
        binding.categoryInput.setText(p.categoryName, false)
        binding.availableSwitch.isChecked = p.isAvailable
        binding.photo.load(p.imageUrl)
        if (p.variants.isEmpty()) addVariantRow("", null)
        p.variants.forEach { addVariantRow(it.label, it.price) }
    }

    private fun addVariantRow(label: String, price: Int?) {
        if (variantRows.size >= MAX_VARIANTS) {
            toast("Maksimal $MAX_VARIANTS varian")
            return
        }
        val row = ItemVariantInputBinding.inflate(layoutInflater, binding.variantsContainer, false)
        row.labelInput.setText(label)
        row.priceInput.setText(price?.toString().orEmpty())
        row.removeButton.setOnClickListener {
            if (variantRows.size == 1) {
                toast("Menu wajib punya minimal 1 harga")
            } else {
                variantRows.remove(row)
                binding.variantsContainer.removeView(row.root)
            }
        }
        variantRows += row
        binding.variantsContainer.addView(row.root)
    }

    /** Memeriksa isi form di aplikasi dulu, baru dikirim ke server. */
    private fun submit() {
        clearErrors()
        var valid = true
        val name = binding.nameInput.text.toString().trim()
        if (name.length < 2) {
            binding.nameLayout.error = "Nama menu minimal 2 karakter"
            valid = false
        }
        val category = categories.firstOrNull { it.name == binding.categoryInput.text.toString() }
        if (category == null) {
            binding.categoryLayout.error = "Pilih kategori"
            valid = false
        }
        if (viewModel.productId == null && viewModel.pickedPhoto == null) {
            showPhotoError("Foto menu wajib dipilih")
            valid = false
        }

        val variants = mutableListOf<VariantInput>()
        variantRows.forEach { row ->
            val label = row.labelInput.text.toString().trim()
            val price = row.priceInput.text.toString().toIntOrNull()
            if (price == null || price !in MIN_PRICE..MAX_PRICE) {
                row.priceLayout.error = "Rp500 – Rp10.000.000"
                valid = false
            }
            if (variantRows.size > 1 && label.isEmpty()) {
                row.labelLayout.error = "Wajib diisi"
                valid = false
            }
            variants += VariantInput(label, price ?: 0)
        }
        if (!valid) {
            toast("Periksa kembali isian yang ditandai")
            return
        }

        viewModel.save(
            this,
            ProductForm(
                name = name,
                description = binding.descriptionInput.text.toString().trim(),
                categoryId = category!!.id,
                isAvailable = binding.availableSwitch.isChecked,
                variants = variants,
            ),
        )
    }

    private fun showServerErrors(error: Resource.Error) {
        val fields = error.fieldErrors
        fields["name"]?.let { binding.nameLayout.error = it }
        fields["category_id"]?.let { binding.categoryLayout.error = it }
        fields["description"]?.let { binding.descriptionLayout.error = it }
        fields["image"]?.let { showPhotoError(it) }
        fields["variants"]?.let {
            binding.variantsError.text = it
            binding.variantsError.visibility = View.VISIBLE
        }
        toast(fields.values.firstOrNull() ?: error.message)
    }

    private fun showPhotoError(message: String) {
        binding.photoError.text = message
        binding.photoError.visibility = View.VISIBLE
    }

    private fun clearErrors() {
        binding.nameLayout.error = null
        binding.categoryLayout.error = null
        binding.descriptionLayout.error = null
        binding.photoError.visibility = View.GONE
        binding.variantsError.visibility = View.GONE
        variantRows.forEach {
            it.labelLayout.error = null
            it.priceLayout.error = null
        }
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Hapus menu?")
            .setMessage("Menu dan fotonya akan dihapus. Pesanan lama tetap menyimpan nama dan harganya.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ -> viewModel.delete() }
            .show()
    }

    companion object {
        const val EXTRA_MESSAGE = "message"
        private const val EXTRA_ID = "product_id"
        private const val MAX_VARIANTS = 20
        private const val MIN_PRICE = 500
        private const val MAX_PRICE = 10_000_000

        /** productId = null untuk menambah menu baru. */
        fun intent(context: Context, productId: Int?): Intent =
            Intent(context, ProductFormActivity::class.java).putExtra(EXTRA_ID, productId ?: 0)
    }
}
