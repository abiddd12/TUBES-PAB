package com.ruangboga.app.ui.product

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.load
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.local.CartItem
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.data.model.Review
import com.ruangboga.app.data.model.ReviewList
import com.ruangboga.app.databinding.ActivityProductDetailBinding
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.formatDate
import com.ruangboga.app.util.ratingStars
import com.ruangboga.app.util.ratingSummary
import com.ruangboga.app.util.toRupiah
import com.ruangboga.app.util.bounce
import com.ruangboga.app.util.toast
import kotlinx.coroutines.launch

class ProductDetailViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.menuRepository
    private val reviewRepository = RuangBogaApp.instance.reviewRepository
    private val cart = RuangBogaApp.instance.cart

    private val _product = MutableLiveData<Resource<Product>>()
    val product: LiveData<Resource<Product>> = _product

    private val _qty = MutableLiveData(1)
    val qty: LiveData<Int> = _qty

    private val _reviews = MutableLiveData<Resource<ReviewList>>()
    val reviews: LiveData<Resource<ReviewList>> = _reviews

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    var selectedVariantId: Int? = null
    private var productId = 0

    fun load(id: Int) {
        productId = id
        loadReviews()
        _product.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.product(id)
            if (result is Resource.Success && selectedVariantId == null) {
                selectedVariantId = result.data.variants.firstOrNull()?.id
            }
            _product.value = result
        }
    }

    fun loadReviews() {
        _reviews.value = Resource.Loading
        viewModelScope.launch { _reviews.value = reviewRepository.list(productId) }
    }

    /** Pelanggan menghapus ulasannya sendiri, lalu daftar ulasan dimuat ulang. */
    fun deleteReview(review: Review) {
        viewModelScope.launch {
            when (val result = reviewRepository.delete(review.id)) {
                is Resource.Success -> {
                    _message.value = "Ulasan dihapus"
                    loadReviews()
                }
                is Resource.Error -> _message.value = result.message
                Resource.Loading -> Unit
            }
        }
    }

    fun messageShown() {
        _message.value = null
    }

    fun changeQty(delta: Int) {
        _qty.value = ((_qty.value ?: 1) + delta).coerceIn(1, 99)
    }

    /** Memasukkan menu dengan varian & jumlah terpilih ke keranjang. */
    fun addToCart(): Boolean {
        val p = (_product.value as? Resource.Success)?.data ?: return false
        val v = p.variants.find { it.id == selectedVariantId } ?: return false
        cart.add(CartItem(p.id, v.id, p.categoryId, p.name, v.label, v.price, p.imageUrl, _qty.value ?: 1))
        return true
    }
}

/** Detail satu menu: foto, deskripsi, pilihan varian, jumlah, lalu tambah ke keranjang. */
class ProductDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private val viewModel: ProductDetailViewModel by viewModels()
    private val isAdmin get() = RuangBogaApp.instance.session.user?.isAdmin == true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        val id = intent.getIntExtra(EXTRA_ID, 0)
        binding.state.retryButton.setOnClickListener { viewModel.load(id) }
        binding.stepper.minus.setOnClickListener { viewModel.changeQty(-1) }
        binding.stepper.plus.setOnClickListener { viewModel.changeQty(1) }
        binding.addButton.setOnClickListener {
            if (viewModel.addToCart()) {
                // Tombol berubah jadi "Masuk keranjang" sambil memantul, lalu layar ditutup
                binding.addButton.isClickable = false
                binding.addButton.text = "✓ Masuk keranjang"
                binding.addButton.bounce()
                binding.addButton.postDelayed({ if (!isFinishing) finish() }, 650)
            }
        }

        viewModel.product.observe(this) { render(it) }
        viewModel.reviews.observe(this) { renderReviews(it) }
        viewModel.message.observe(this) { msg ->
            if (msg != null) {
                toast(msg)
                viewModel.messageShown()
            }
        }
        viewModel.qty.observe(this) {
            binding.stepper.qty.text = it.toString()
            updateButton()
        }
        if (savedInstanceState == null || viewModel.product.value == null) viewModel.load(id)
    }

    private fun render(state: Resource<Product>) {
        val s = binding.state
        s.root.visibility = if (state is Resource.Success) View.GONE else View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        s.stateMessage.text = (state as? Resource.Error)?.message.orEmpty()
        binding.content.visibility = if (state is Resource.Success) View.VISIBLE else View.GONE
        // Admin hanya melihat dan memoderasi ulasan, jadi tidak ada tombol tambah ke keranjang
        binding.bottomBar.visibility = if (isAdmin) View.GONE else binding.content.visibility
        if (state !is Resource.Success) return

        val p = state.data
        binding.image.load(p.imageUrl) { crossfade(true) }
        binding.category.text = p.categoryName
        binding.name.text = p.name
        binding.description.text = p.description.orEmpty()
        binding.unavailable.visibility = if (p.isAvailable) View.GONE else View.VISIBLE

        // Varian ditampilkan sebagai chip; menu tanpa varian (label kosong) tidak perlu dipilih
        val hasVariants = p.variants.size > 1 || p.variants.any { it.label.isNotBlank() }
        binding.variantTitle.visibility = if (hasVariants) View.VISIBLE else View.GONE
        binding.variantChips.visibility = binding.variantTitle.visibility
        binding.variantChips.removeAllViews()
        p.variants.forEach { v ->
            binding.variantChips.addView(Chip(this).apply {
                text = "${v.label.ifBlank { "Reguler" }} · ${v.price.toRupiah()}"
                isCheckable = true
                isChecked = v.id == viewModel.selectedVariantId
                setOnClickListener {
                    viewModel.selectedVariantId = v.id
                    updateButton()
                }
            })
        }
        updateButton()
    }

    /** Ringkasan rating dan daftar ulasan; ulasan milik sendiri bisa dihapus, admin bisa menghapus semuanya. */
    private fun renderReviews(state: Resource<ReviewList>) {
        binding.reviewProgress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        binding.reviewsContainer.removeAllViews()
        when (state) {
            is Resource.Error -> binding.reviewSummary.text = "Ulasan gagal dimuat"
            is Resource.Success -> {
                val data = state.data
                binding.reviewSummary.text = ratingSummary(data.ratingAvg, data.ratingCount)
                val myId = RuangBogaApp.instance.session.user?.id
                data.reviews.forEach { binding.reviewsContainer.addView(reviewRow(it, it.userId == myId || isAdmin)) }
            }
            Resource.Loading -> binding.reviewSummary.text = ""
        }
    }

    private fun reviewRow(review: Review, canDelete: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 24, 0, 24)
        addView(TextView(context).apply {
            text = "${review.userName}  ${ratingStars(review.rating)}"
            setTextColor(ContextCompat.getColor(context, R.color.ink))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        addView(TextView(context).apply {
            text = formatDate(review.createdAt)
            setTextColor(ContextCompat.getColor(context, R.color.ink_soft))
            textSize = 12f
        })
        if (!review.comment.isNullOrBlank()) {
            addView(TextView(context).apply {
                text = review.comment
                setTextColor(ContextCompat.getColor(context, R.color.ink_soft))
                setPadding(0, 8, 0, 0)
            })
        }
        if (canDelete) {
            addView(TextView(context).apply {
                text = if (review.userId == RuangBogaApp.instance.session.user?.id) "Hapus ulasan saya" else "Hapus ulasan"
                setTextColor(ContextCompat.getColor(context, R.color.coral_deep))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                minHeight = (48 * resources.displayMetrics.density).toInt() // target sentuh minimal 48 dp
                gravity = android.view.Gravity.CENTER_VERTICAL
                setOnClickListener {
                    MaterialAlertDialogBuilder(this@ProductDetailActivity)
                        .setTitle("Hapus ulasan?")
                        .setMessage(if (isAdmin) "Ulasan dari ${review.userName} akan dihapus." else "Ulasanmu untuk menu ini akan dihapus.")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Hapus") { _, _ -> viewModel.deleteReview(review) }
                        .show()
                }
            })
        }
    }

    private fun updateButton() {
        val p = (viewModel.product.value as? Resource.Success)?.data ?: return
        val price = p.variants.find { it.id == viewModel.selectedVariantId }?.price ?: 0
        val qty = viewModel.qty.value ?: 1
        binding.addButton.isEnabled = p.isAvailable
        binding.addButton.text = if (p.isAvailable) "Tambah · ${(price * qty).toRupiah()}" else "Habis"
    }

    companion object {
        private const val EXTRA_ID = "product_id"

        fun start(context: Context, productId: Int) {
            context.startActivity(Intent(context, ProductDetailActivity::class.java).putExtra(EXTRA_ID, productId))
        }
    }
}
