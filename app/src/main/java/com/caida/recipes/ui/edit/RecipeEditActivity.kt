package com.caida.recipes.ui.edit

import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.caida.recipes.R
import com.caida.recipes.RecipeApp
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.databinding.ActivityEditBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class RecipeEditActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "recipe_id"
    }

    private lateinit var binding: ActivityEditBinding
    private val repo by lazy { (application as RecipeApp).repository }
    private var existing: RecipeEntity? = null
    private var coverPath = ""

    // 系统图片选择器：直接 GetContent，无需运行时存储权限
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        lifecycleScope.launch {
            copyToInternal(uri)?.let {
                coverPath = it
                showCover(it)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = if (intent.hasExtra(EXTRA_ID)) "编辑菜谱" else "新增菜谱"

        binding.btnPickCover.setOnClickListener { pickImage.launch("image/*") }
        binding.btnSave.setOnClickListener { save() }

        intent.getStringExtra(EXTRA_ID)?.let { id ->
            lifecycleScope.launch {
                existing = repo.getById(id)
                existing?.let { populate(it) }
            }
        }
    }

    private fun populate(r: RecipeEntity) {
        binding.etName.setText(r.name)
        binding.etCategory.setText(r.category)
        binding.etDuration.setText(if (r.durationMin > 0) r.durationMin.toString() else "")
        binding.etIngredients.setText(r.ingredients)
        binding.etSteps.setText(r.steps)
        coverPath = r.coverImage
        if (coverPath.isNotEmpty()) showCover(coverPath)
    }

    private fun showCover(path: String) {
        Glide.with(this)
            .load(path)
            .placeholder(R.drawable.ic_placeholder_food)
            .error(R.drawable.ic_placeholder_food)
            .into(binding.ivCover)
    }

    private fun save() {
        val name = binding.etName.text.toString().trim()
        if (name.isEmpty()) {
            binding.etName.error = "请输入菜谱名称"
            return
        }
        val entity = RecipeEntity(
            id = existing?.id ?: "",
            name = name,
            category = binding.etCategory.text.toString().trim().ifEmpty { "未分类" },
            ingredients = binding.etIngredients.text.toString(),
            steps = binding.etSteps.text.toString(),
            coverImage = coverPath,
            durationMin = binding.etDuration.text.toString().toIntOrNull() ?: 0,
            createdAt = existing?.createdAt ?: 0L,
            updatedAt = 0L
        )
        lifecycleScope.launch {
            repo.save(entity)
            finish()
        }
    }

    /** 将选择器返回的 Uri 复制到应用私有目录，避免重启后 Uri 失效 */
    private suspend fun copyToInternal(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val out = File(filesDir, "cover_${System.currentTimeMillis()}.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            out.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
