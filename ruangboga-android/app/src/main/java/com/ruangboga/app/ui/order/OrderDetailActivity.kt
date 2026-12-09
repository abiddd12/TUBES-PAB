package com.ruangboga.app.ui.order

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.data.model.OrderItem
import com.ruangboga.app.databinding.ActivityOrderDetailBinding
import com.ruangboga.app.databinding.DialogReviewBinding
import com.ruangboga.app.util.Contacts
import com.ruangboga.app.util.OrderStatus
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.compressImage
import com.ruangboga.app.util.formatDate
import com.ruangboga.app.util.toRupiah
import com.ruangboga.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OrderDetailViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.orderRepository
    private val reviewRepository = RuangBogaApp.instance.reviewRepository

    private val _order = MutableLiveData<Resource<Order>>()
    val order: LiveData<Resource<Order>> = _order

    /** Pesan singkat hasil aksi (upload, batal, ubah status) untuk ditampilkan sebagai toast. */
    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    /** true sesaat setelah bukti bayar berhasil diunggah -> tampilkan dialog "Selesaikan pemesanan". */
    private val _proofUploaded = MutableLiveData(false)
    val proofUploaded: LiveData<Boolean> = _proofUploaded

    private val _deleted = MutableLiveData(false)
    val deleted: LiveData<Boolean> = _deleted

    var orderId = 0

    fun load() {
        if (_order.value !is Resource.Success) _order.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.detail(orderId)
            if (result is Resource.Success || _order.value !is Resource.Success) _order.value = result
            else if (result is Resource.Error) _message.value = result.message
        }
    }

    private fun runAction(action: suspend () -> Resource<Order>, success: String, onSuccess: () -> Unit = {}) {
        _busy.value = true
        viewModelScope.launch {
            when (val result = action()) {
                is Resource.Success -> {
                    _order.value = result
                    _message.value = success
                    onSuccess()
                }
                is Resource.Error -> _message.value =
                    result.fieldErrors.values.firstOrNull() ?: result.message
                Resource.Loading -> Unit
            }
            _busy.value = false
        }
    }

    fun uploadProof(context: Context, uri: Uri) = runAction({
        // Memperkecil foto dilakukan di thread latar supaya layar tidak macet
        val jpeg = withContext(Dispatchers.IO) { compressImage(context.applicationContext, uri) }
        repository.uploadProof(orderId, jpeg)
    }, "Bukti bayar terkirim") { _proofUploaded.value = true }

    fun proofDialogShown() {
        _proofUploaded.value = false
    }

    fun cancel() = runAction({ repository.cancel(orderId) }, "Pesanan dibatalkan")

    /** Mengirim rating + ulasan, lalu memuat ulang pesanan supaya tanda "sudah diulas" ikut berubah. */
    fun submitReview(productId: Int, rating: Int, comment: String?) = runAction({
        when (val result = reviewRepository.create(orderId, productId, rating, comment)) {
            is Resource.Success -> repository.detail(orderId)
            is Resource.Error -> result
            Resource.Loading -> Resource.Loading
        }
    }, "Terima kasih, ulasan tersimpan")

    fun updateStatus(status: String) =
        runAction({ repository.updateStatus(orderId, status) }, "Status menjadi ${OrderStatus.label(status)}")

    fun delete() {
        _busy.value = true
        viewModelScope.launch {
            val result = repository.delete(orderId)
            _busy.value = false
            if (result is Resource.Success) _deleted.value = true
            else if (result is Resource.Error) _message.value = result.message
        }
    }

    fun messageShown() {
        _message.value = null
    }
}

/** Detail pesanan: isi, QRIS, unggah bukti bayar, WhatsApp admin, batal; admin bisa ubah status. */
class OrderDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderDetailBinding
    private val viewModel: OrderDetailViewModel by viewModels()
    private val isAdmin get() = RuangBogaApp.instance.session.user?.isAdmin == true

    // Pemilih foto bawaan Android (tidak perlu izin akses penyimpanan)
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadProof(this, uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOrderDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        viewModel.orderId = intent.getIntExtra(EXTRA_ID, 0)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_NEW, false)) {
            toast("Pesanan berhasil dibuat")
        }

        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.state.retryButton.setOnClickListener { viewModel.load() }
        binding.uploadButton.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.cancelButton.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Batalkan pesanan?")
                .setMessage("Pesanan yang dibatalkan tidak bisa dilanjutkan.")
                .setNegativeButton("Tidak", null)
                .setPositiveButton("Batalkan") { _, _ -> viewModel.cancel() }
                .show()
        }
        binding.finishButton.setOnClickListener { finishOrder() }
        setupAdmin()

        viewModel.order.observe(this) { render(it) }
        viewModel.busy.observe(this) { busy ->
            binding.uploadProgress.visibility = if (busy) View.VISIBLE else View.GONE
            binding.uploadButton.isEnabled = !busy
            binding.cancelButton.isEnabled = !busy
            binding.saveStatusButton.isEnabled = !busy
        }
        viewModel.message.observe(this) { msg ->
            if (msg != null) {
                toast(msg)
                viewModel.messageShown()
            }
        }
        viewModel.proofUploaded.observe(this) { uploaded ->
            if (uploaded) {
                viewModel.proofDialogShown()
                MaterialAlertDialogBuilder(this)
                    .setTitle("Bukti bayar terkirim")
                    .setMessage("Admin akan mengecek pembayaranmu dan memproses pesanan. Status pesanan bisa dilihat di tab Pesanan.")
                    .setNegativeButton("Tetap di sini", null)
                    .setPositiveButton("Selesaikan pemesanan") { _, _ -> finishOrder() }
                    .show()
            }
        }
        viewModel.deleted.observe(this) { if (it) { toast("Pesanan dihapus"); finish() } }
        if (viewModel.order.value == null) viewModel.load()
    }

    private fun setupAdmin() {
        binding.adminCard.visibility = if (isAdmin) View.VISIBLE else View.GONE
        if (!isAdmin) return
        val labels = OrderStatus.ALL.map { OrderStatus.label(it) }
        binding.statusInput.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        binding.saveStatusButton.setOnClickListener {
            val index = labels.indexOf(binding.statusInput.text.toString())
            if (index >= 0) viewModel.updateStatus(OrderStatus.ALL[index])
        }
        binding.deleteButton.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Hapus pesanan?")
                .setMessage("Pesanan, isi, dan bukti bayarnya akan dihapus permanen.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus") { _, _ -> viewModel.delete() }
                .show()
        }
    }

    private fun render(state: Resource<Order>) {
        binding.swipeRefresh.isRefreshing = false
        val s = binding.state
        s.root.visibility = if (state is Resource.Success) View.GONE else View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        s.stateMessage.text = (state as? Resource.Error)?.message.orEmpty()
        binding.content.visibility = if (state is Resource.Success) View.VISIBLE else View.GONE
        if (state !is Resource.Success) return
        val o = state.data

        binding.code.text = o.code
        OrderAdapter.setStatusPill(binding.status, o.status)
        binding.date.text = formatDate(o.createdAt)
        if (isAdmin) binding.statusInput.setText(OrderStatus.label(o.status), false)

        // Isi pesanan
        binding.itemsContainer.removeAllViews()
        o.items.orEmpty().forEach { item ->
            val variant = if (item.variantLabel.isNotBlank()) " (${item.variantLabel})" else ""
            val price = if (item.isFree) "Gratis" else item.lineTotal.toRupiah()
            binding.itemsContainer.addView(row("${item.qty}× ${item.productName}$variant", price))
        }
        binding.total.text = o.subtotal.toRupiah()
        binding.info.text = buildString {
            if (isAdmin) append("Pemesan: ${o.customer.name} (${o.customer.phone})\n")
            append(if (o.fulfillment == "delivery") "Diantar ke: ${o.address}" else "Diambil sendiri")
            append("\nPembayaran: ${if (o.paymentMethod == "qris") "QRIS" else "Tunai"}")
            if (!o.note.isNullOrBlank()) append("\nCatatan: ${o.note}")
        }

        // QRIS + bukti bayar (hanya pembayaran QRIS)
        val qris = o.paymentMethod == "qris"
        binding.paymentSection.visibility = if (qris) View.VISIBLE else View.GONE
        if (qris) {
            binding.qrisSteps.text = "1. Buka aplikasi bank atau e-wallet, lalu scan QRIS di bawah.\n" +
                "2. Masukkan nominal ${o.subtotal.toRupiah()}.\n3. Unggah bukti bayar di bawah."
            binding.qrisImage.load(o.qrisImageUrl)
            val proofs = o.paymentProofs.orEmpty()
            binding.proofEmpty.visibility = if (proofs.isEmpty()) View.VISIBLE else View.GONE
            binding.proofsContainer.removeAllViews()
            proofs.forEach { proof ->
                val size = resources.getDimensionPixelSize(android.R.dimen.app_icon_size) * 2
                binding.proofsContainer.addView(ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = 12 }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = "Bukti bayar"
                    load(proof.imageUrl)
                    setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(proof.imageUrl))) }
                })
            }
            val canUpload = !isAdmin && o.status != "dibatalkan" && proofs.size < 3
            binding.uploadButton.visibility = if (canUpload) View.VISIBLE else View.GONE
            binding.uploadButton.text = if (proofs.isEmpty()) "Unggah bukti bayar" else "Unggah bukti lain"
        }

        // Tombol WhatsApp ke Admin 1 / Admin 2 (pelanggan)
        binding.waLabel.visibility = if (isAdmin) View.GONE else View.VISIBLE
        binding.waContainer.removeAllViews()
        if (!isAdmin) {
            Contacts.ADMINS.forEach { (label, number) ->
                binding.waContainer.addView(MaterialButton(this).apply {
                    text = "$label · 0${number.drop(2)}"
                    setIconResource(R.drawable.ic_whatsapp)
                    backgroundTintList = ContextCompat.getColorStateList(context, R.color.ok_ink)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 }
                    setOnClickListener { Contacts.openWhatsApp(this@OrderDetailActivity, number, o) }
                })
            }
        }
        renderReviewSection(o)
        binding.cancelButton.visibility = if (!isAdmin && o.status == "baru") View.VISIBLE else View.GONE
        // "Selesaikan pemesanan": QRIS setelah bukti diunggah, atau langsung untuk bayar tunai
        val paid = o.paymentMethod != "qris" || o.paymentProofs.orEmpty().isNotEmpty()
        binding.finishButton.visibility = if (!isAdmin && o.status != "dibatalkan" && paid) View.VISIBLE else View.GONE
    }

    /**
     * Satu tombol per menu di pesanan (menu yang sama, berbayar atau gratis, digabung).
     * Menu yang sudah diulas ditandai, dan menu yang sudah dihapus admin (product_id null) dilewati.
     */
    private fun renderReviewSection(o: Order) {
        val products = o.items.orEmpty().filter { it.productId != null }.distinctBy { it.productId }
        val show = o.canReview && !isAdmin && products.isNotEmpty()
        binding.reviewSection.visibility = if (show) View.VISIBLE else View.GONE
        binding.reviewContainer.removeAllViews()
        if (!show) return
        val pending = products.count { !it.reviewed }
        binding.reviewHint.text = if (pending > 0) "Bagaimana rasanya? Ulasanmu membantu pelanggan lain."
        else "Semua menu sudah kamu ulas. Terima kasih!"
        products.forEach { item ->
            binding.reviewContainer.addView(MaterialButton(this).apply {
                text = if (item.reviewed) "✓ ${item.productName} sudah diulas" else "★ Ulas ${item.productName}"
                isEnabled = !item.reviewed
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 }
                setOnClickListener { showReviewDialog(item) }
            })
        }
    }

    private fun showReviewDialog(item: OrderItem) {
        val productId = item.productId ?: return
        val form = DialogReviewBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Ulas ${item.productName}")
            .setView(form.root)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Kirim", null) // diatur di bawah supaya dialog tidak tertutup saat isian salah
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val rating = form.ratingBar.rating.toInt()
                form.ratingError.visibility = if (rating in 1..5) View.GONE else View.VISIBLE
                if (rating !in 1..5) return@setOnClickListener
                viewModel.submitReview(productId, rating, form.commentInput.text?.toString()?.trim())
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    /** Menutup alur pemesanan dan kembali ke halaman Menu. */
    private fun finishOrder() {
        val code = (viewModel.order.value as? Resource.Success)?.data?.code
        OrderSuccessActivity.start(this, code)
        finish()
    }

    /** Satu baris "nama menu ...... harga". */
    private fun row(left: String, right: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 12, 0, 12)
        addView(TextView(context).apply {
            text = left
            setTextColor(ContextCompat.getColor(context, R.color.ink))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        addView(TextView(context).apply {
            text = right
            gravity = Gravity.END
            setTextColor(ContextCompat.getColor(context, R.color.ink))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
    }

    companion object {
        private const val EXTRA_ID = "order_id"
        private const val EXTRA_NEW = "just_created"

        /** Intent ke detail pesanan; dipakai juga oleh notifikasi. */
        fun intent(context: Context, orderId: Int): Intent =
            Intent(context, OrderDetailActivity::class.java).putExtra(EXTRA_ID, orderId)

        fun start(context: Context, orderId: Int, justCreated: Boolean = false) {
            context.startActivity(
                Intent(context, OrderDetailActivity::class.java)
                    .putExtra(EXTRA_ID, orderId)
                    .putExtra(EXTRA_NEW, justCreated),
            )
        }
    }
}
