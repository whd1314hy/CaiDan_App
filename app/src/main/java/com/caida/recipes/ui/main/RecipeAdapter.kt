package com.caida.recipes.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.caida.recipes.R
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.databinding.ItemRecipeBinding

class RecipeAdapter(
    private val onClick: (String) -> Unit
) : ListAdapter<RecipeEntity, RecipeAdapter.VH>(DIFF) {

    inner class VH(val b: ItemRecipeBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val r = getItem(position)
        with(holder.b) {
            tvName.text = r.name
            tvCategory.text = r.category
            tvDuration.text = if (r.durationMin > 0) "${r.durationMin} 分钟" else ""
            Glide.with(root.context)
                .load(r.coverImage.ifEmpty { null })
                .placeholder(R.drawable.ic_placeholder_food)
                .error(R.drawable.ic_placeholder_food)
                .into(ivCover)
            root.setOnClickListener { onClick(r.id) }
        }
    }

    fun submit(list: List<RecipeEntity>) = submitList(list)

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<RecipeEntity>() {
            override fun areItemsTheSame(a: RecipeEntity, b: RecipeEntity) = a.id == b.id
            override fun areContentsTheSame(a: RecipeEntity, b: RecipeEntity) = a == b
        }
    }
}
