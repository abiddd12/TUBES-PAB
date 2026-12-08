package com.ruangboga.app.ui.cart

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.ruangboga.app.data.local.CartItem
import com.ruangboga.app.databinding.ItemCartBinding
import com.ruangboga.app.util.toRupiah

/** Satu baris keranjang; isFree = menu gratis dari promo. */
data class CartRow(val item: CartItem, val isFree: Boolean)

class CartAdapter(
    private val onQty: (CartItem, Int) -> Unit,
    private val onRemove: (CartRow) -> Unit,
) : ListAdapter<CartRow, CartAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCartBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val item = row.item
        with(holder.binding) {
            image.load(item.imageUrl)
            name.text = item.name
            variant.text = item.variantLabel.ifBlank { if (row.isFree) "Promo beli 5 gratis 1" else "" }
            variant.visibility = if (variant.text.isEmpty()) View.GONE else View.VISIBLE
            price.text = if (row.isFree) "Gratis" else (item.price * item.qty).toRupiah()
            stepper.root.visibility = if (row.isFree) View.GONE else View.VISIBLE
            freeBadge.visibility = if (row.isFree) View.VISIBLE else View.GONE
            freeBadge.text = "${item.qty}× Gratis"
            stepper.qty.text = item.qty.toString()
            stepper.minus.setOnClickListener { onQty(item, item.qty - 1) }
            stepper.plus.setOnClickListener { onQty(item, item.qty + 1) }
            removeButton.setOnClickListener { onRemove(row) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<CartRow>() {
        override fun areItemsTheSame(a: CartRow, b: CartRow) =
            a.isFree == b.isFree && a.item.variantId == b.item.variantId
        override fun areContentsTheSame(a: CartRow, b: CartRow) = a == b
    }
}
