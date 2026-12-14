package com.ruangboga.app.ui.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.util.Pair
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.ruangboga.app.R
import com.ruangboga.app.RuangBogaApp
import com.ruangboga.app.data.model.ReportExport
import com.ruangboga.app.data.model.SalesReport
import com.ruangboga.app.databinding.ActivityReportBinding
import com.ruangboga.app.util.ReportPeriod
import com.ruangboga.app.util.Resource
import com.ruangboga.app.util.applySystemBarsPadding
import com.ruangboga.app.util.toRupiah
import com.ruangboga.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReportViewModel : ViewModel() {
    private val repository = RuangBogaApp.instance.adminRepository

    /** Periode dalam milidetik UTC tengah malam (default: awal bulan ini s.d. hari ini). */
    var startUtc: Long = ReportPeriod.monthStart(ReportPeriod.todayUtc())
        private set
    var endUtc: Long = ReportPeriod.todayUtc()
        private set

    private val _report = MutableLiveData<Resource<SalesReport>>()
    val report: LiveData<Resource<SalesReport>> = _report

    /** Hasil ekspor yang siap disimpan; diisi sekali lalu dikosongkan setelah dipakai. */
    private val _export = MutableLiveData<ReportExport?>()
    val export: LiveData<ReportExport?> = _export

    private val _exporting = MutableLiveData(false)
    val exporting: LiveData<Boolean> = _exporting

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    init { load() }

    fun setPeriod(start: Long, end: Long) {
        startUtc = start
        endUtc = end
        load()
    }

    fun load() {
        _report.value = Resource.Loading
        viewModelScope.launch {
            _report.value = repository.report(ReportPeriod.toApiDate(startUtc), ReportPeriod.toApiDate(endUtc))
        }
    }

    fun requestExport() {
        _exporting.value = true
        viewModelScope.launch {
            when (val r = repository.exportReport(ReportPeriod.toApiDate(startUtc), ReportPeriod.toApiDate(endUtc))) {
                is Resource.Success -> _export.value = r.data
                is Resource.Error -> _message.value = r.fieldErrors.values.firstOrNull() ?: r.message
                Resource.Loading -> Unit
            }
            _exporting.value = false
        }
    }

    /** Menulis isi CSV ke file yang dipilih admin (lewat dialog Simpan bawaan Android). */
    fun save(context: Context, uri: Uri, data: ReportExport) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(data.csv.toByteArray(Charsets.UTF_8)) }
                        ?: error("File tidak bisa dibuka")
                }.isSuccess
            }
            _message.value = if (saved) "${data.rows} pesanan tersimpan di ${data.filename}" else "Gagal menyimpan file"
        }
    }

    fun exportConsumed() {
        _export.value = null
    }

    fun messageShown() {
        _message.value = null
    }
}

/** Laporan penjualan admin: pilih periode, ringkasan, penjualan per hari, menu terlaris, ekspor CSV. */
class ReportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReportBinding
    private val viewModel: ReportViewModel by viewModels()
    private var pendingExport: ReportExport? = null

    // Dialog "Simpan sebagai" bawaan Android: tidak perlu izin penyimpanan
    private val createFile = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val data = pendingExport
        pendingExport = null
        if (uri != null && data != null) viewModel.save(applicationContext, uri, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityReportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.periodButton.setOnClickListener { pickPeriod() }
        binding.state.retryButton.setOnClickListener { viewModel.load() }
        binding.swipeRefresh.setOnRefreshListener { viewModel.load() }
        binding.exportButton.setOnClickListener { viewModel.requestExport() }

        viewModel.report.observe(this) { render(it) }
        viewModel.exporting.observe(this) { busy ->
            binding.exportButton.isEnabled = !busy
            binding.exportButton.text = if (busy) "Menyiapkan file…" else "Ekspor CSV"
        }
        viewModel.export.observe(this) { data ->
            if (data != null) {
                viewModel.exportConsumed()
                pendingExport = data
                createFile.launch(data.filename)
            }
        }
        viewModel.message.observe(this) { msg ->
            if (msg != null) {
                toast(msg)
                viewModel.messageShown()
            }
        }
    }

    private fun pickPeriod() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Pilih periode laporan")
            .setSelection(Pair(viewModel.startUtc, viewModel.endUtc))
            // Tanggal setelah hari ini tidak bisa dipilih
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(DateValidatorPointBackward.now()).build())
            .build()
        picker.addOnPositiveButtonClickListener { range ->
            val start = range.first ?: return@addOnPositiveButtonClickListener
            val end = range.second ?: start
            if (ReportPeriod.dayCount(start, end) > 366) toast("Rentang laporan maksimal 366 hari")
            else viewModel.setPeriod(start, end)
        }
        picker.show(supportFragmentManager, "periode")
    }

    private fun render(state: Resource<SalesReport>) {
        binding.swipeRefresh.isRefreshing = false
        binding.periodButton.text = "${ReportPeriod.toLabel(ReportPeriod.toApiDate(viewModel.startUtc))} – " +
            ReportPeriod.toLabel(ReportPeriod.toApiDate(viewModel.endUtc))
        val s = binding.state
        s.root.visibility = if (state is Resource.Success) View.GONE else View.VISIBLE
        s.progress.visibility = if (state is Resource.Loading) View.VISIBLE else View.GONE
        s.retryButton.visibility = if (state is Resource.Error) View.VISIBLE else View.GONE
        s.stateMessage.text = (state as? Resource.Error)?.let { it.fieldErrors.values.firstOrNull() ?: it.message }.orEmpty()
        binding.content.visibility = if (state is Resource.Success) View.VISIBLE else View.GONE
        if (state !is Resource.Success) return
        val r = state.data

        binding.revenue.text = r.revenue.toRupiah()
        binding.orders.text = "${r.orders} pesanan · rata-rata ${r.averageOrder.toRupiah()} per pesanan"
        val qris = r.byPayment["qris"]
        val cash = r.byPayment["cash"]
        binding.payment.text = "QRIS: ${qris?.revenue?.toRupiah() ?: "Rp0"} (${qris?.orders ?: 0})\n" +
            "Tunai: ${cash?.revenue?.toRupiah() ?: "Rp0"} (${cash?.orders ?: 0})"

        // Per hari: hanya hari yang ada penjualan, supaya daftar tidak terlalu panjang
        binding.dailyContainer.removeAllViews()
        val days = r.daily.filter { it.orders > 0 }
        binding.dailyEmpty.visibility = if (days.isEmpty()) View.VISIBLE else View.GONE
        days.forEach { d ->
            binding.dailyContainer.addView(row(ReportPeriod.toLabel(d.date), "${d.orders} pesanan", d.revenue.toRupiah()))
        }

        binding.topContainer.removeAllViews()
        binding.topEmpty.visibility = if (r.topProducts.isEmpty()) View.VISIBLE else View.GONE
        r.topProducts.forEachIndexed { i, p ->
            binding.topContainer.addView(row("${i + 1}. ${p.name}", "${p.qty} terjual", p.revenue.toRupiah()))
        }
        binding.exportButton.visibility = if (r.orders > 0) View.VISIBLE else View.GONE
    }

    /** Satu baris: judul + keterangan kecil di kiri, nilai tebal di kanan. */
    private fun row(title: String, caption: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 14, 0, 14)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = title
                setTextColor(ContextCompat.getColor(context, R.color.ink))
            })
            addView(TextView(context).apply {
                text = caption
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.ink_soft))
            })
        })
        addView(TextView(context).apply {
            text = value
            setTextColor(ContextCompat.getColor(context, R.color.ink))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, ReportActivity::class.java))
        }
    }
}
