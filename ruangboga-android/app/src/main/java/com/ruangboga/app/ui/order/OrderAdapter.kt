package com.ruangboga.app.ui.order

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ruangboga.app.data.model.Order
import com.ruangboga.app.databinding.ItemOrderBinding
import com.ruangboga.app.util.OrderStatus
import com.ruangboga.app.util.formatDate
import com.ruangboga.app.util.toRupiah

/** Kartu pesanan di daftar. showCustomer = true untuk admin (menampilkan nama pemesan). */
class OrderAdapter(
    private val showCustomer: Boolean,
    private val onClick: (Order) -> Unit,
) : ListAdapter<Order, OrderAdapter.Holder>(Diff) {

    class Holder(val binding: ItemOrderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val order = getItem(position)
        with(holder.binding) {
            code.text = order.code
            setStatusPill(status, order.status)
            val who = if (showCustomer) "${order.customer.name} · " else ""
            val items = order.itemCount?.let { "$it menu · " }.orEmpty()
            val proof = if (order.paymentMethod == "qris" && (order.proofCount ?: 0) == 0) " · Belum ada bukti" else ""
            meta.text = "$who$items${formatDate(order.createdAt)}$proof"
            total.text = order.subtotal.toRupiah()
            root.setOnClickListener { onClick(order) }
            root.contentDescription = "${order.code}, ${OrderStatus.label(order.status)}"
        }
    }

    private object Diff : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(a: Order, b: Order) = a.id == b.id
        override fun areContentsTheSame(a: Order, b: Order) = a == b
    }

    companion object {
        /** Mewarnai label status (dipakai juga di detail pesanan). */
        fun setStatusPill(view: android.widget.TextView, status: String) {
            val (bg, fg) = OrderStatus.colors(status)
            view.text = OrderStatus.label(status)
            view.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(view.context, bg))
            view.setTextColor(ContextCompat.getColor(view.context, fg))
        }
    }
}
