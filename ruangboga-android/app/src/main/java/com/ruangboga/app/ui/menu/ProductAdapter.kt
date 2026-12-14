package com.ruangboga.app.ui.menu

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.ruangboga.app.data.model.Product
import com.ruangboga.app.databinding.ItemProductBinding
import com.ruangboga.app.util.formatRating
import com.ruangboga.app.util.priceRange

/** Menampilkan daftar menu dalam bentuk kartu (2 kolom). */
class ProductAdapter(
    private val onClick: (Product) -> Unit,
) : ListAdapter<Product, ProductAdapter.Holder>(Diff) {

    class Holder(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false),
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val product = getItem(position)
        with(holder.binding) {
            name.text = product.name
            // Kalau sudah ada ulasan, rating ditampilkan di samping kategori: "Soft Cookies · ★ 4,8"
            category.text = if (product.ratingAvg != null && product.ratingCount > 0) {
                "${product.categoryName} · ★ ${formatRating(product.ratingAvg)}"
            } else {
                product.categoryName
            }
            price.text = priceRange(product.priceMin, product.priceMax)
            image.load(product.imageUrl) {
                crossfade(true)
            }
            badgeOff.visibility = if (product.isAvailable) View.GONE else View.VISIBLE
            root.alpha = if (product.isAvailable) 1f else 0.6f
            root.setOnClickListener { onClick(product) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(a: Product, b: Product) = a.id == b.id
        override fun areContentsTheSame(a: Product, b: Product) = a == b
    }
}
