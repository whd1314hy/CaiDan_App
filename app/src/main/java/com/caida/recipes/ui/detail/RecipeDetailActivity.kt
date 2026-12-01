package com.caida.recipes.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.caida.recipes.R
import com.caida.recipes.RecipeApp
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.databinding.ActivityDetailBinding
import com.caida.recipes.ui.edit.RecipeEditActivity
import kotlinx.coroutines.launch

class RecipeDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "recipe_id"
    }

    private lateinit var binding: ActivityDetailBinding
    private var recipe: RecipeEntity? = null
    private val repo by lazy { (application as RecipeApp).repository }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val id = intent.getStringExtra(EXTRA_ID)
        if (id.isNullOrEmpty()) {
            finish()
            return
        }
        lifecycleScope.launch {
            recipe = repo.getById(id)
            recipe?.let { render(it) } ?: finish()
        }
    }

    private fun render(r: RecipeEntity) {
        supportActionBar?.title = r.name
        binding.tvName.text = r.name
        binding.tvCategory.text = r.category
        binding.tvDuration.text = if (r.durationMin > 0) "${r.durationMin} 分钟" else ""
        binding.tvIngredients.text = r.ingredients
        binding.tvSteps.text = r.steps
        Glide.with(this)
            .load(r.coverImage.ifEmpty { null })
            .placeholder(R.drawable.ic_placeholder_food)
            .error(R.drawable.ic_placeholder_food)
            .into(binding.ivCover)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> { finish(); true }
        R.id.action_edit -> {
            recipe?.let {
                startActivity(
                    Intent(this, RecipeEditActivity::class.java)
                        .putExtra(RecipeEditActivity.EXTRA_ID, it.id)
                )
            }
            true
        }
        R.id.action_delete -> { confirmDelete(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun confirmDelete() {
        val r = recipe ?: return
        AlertDialog.Builder(this)
            .setTitle("删除菜谱")
            .setMessage("确定删除「${r.name}」吗？此操作会同步到同组设备。")
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    repo.delete(r.id)
                    finish()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
