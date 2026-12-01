package com.caida.recipes.ui.main

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.caida.recipes.R
import com.caida.recipes.RecipeApp
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.databinding.ActivityMainBinding
import com.caida.recipes.ui.RecipeViewModelFactory
import com.caida.recipes.ui.detail.RecipeDetailActivity
import com.caida.recipes.ui.edit.RecipeEditActivity
import com.caida.recipes.util.Prefs
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: com.caida.recipes.ui.RecipeViewModel by viewModels {
        RecipeViewModelFactory(application as RecipeApp)
    }
    private lateinit var adapter: RecipeAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        adapter = RecipeAdapter { id -> openDetail(id) }
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        binding.fab.setOnClickListener {
            startActivity(Intent(this, RecipeEditActivity::class.java))
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = viewModel.setQuery(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        })

        // 菜谱列表
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.recipes.collect { list ->
                    adapter.submit(list)
                    binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    renderCategoryChips(list)
                }
            }
        }

        // 连接状态：显示在 toolbar 副标题
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.connected.collect { connected ->
                    supportActionBar?.subtitle = if (connected) "已同步" else "未连接"
                }
            }
        }

        // 类别切换时刷新 Chip 选中态
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.selectedCategory.collect { renderCategoryChips(viewModel.recipes.value) }
            }
        }
    }

    private fun openDetail(id: String) {
        startActivity(
            Intent(this, RecipeDetailActivity::class.java)
                .putExtra(RecipeDetailActivity.EXTRA_ID, id)
        )
    }

    private fun renderCategoryChips(list: List<RecipeEntity>) {
        val selected = viewModel.selectedCategory.value
        val cats = linkedSetOf<String?>()
        cats.add(null)
        list.map { it.category }.distinct().sorted().forEach { cats.add(it) }

        binding.chipGroup.removeAllViews()
        cats.forEach { c ->
            val chip = Chip(this).apply {
                text = c ?: "全部"
                isCheckable = true
                isChecked = c == selected
                setOnClickListener {
                    viewModel.setCategory(if (c == selected) null else c)
                }
            }
            binding.chipGroup.addView(chip)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_reconnect -> { viewModel.reconnect(); true }
        R.id.action_group -> { showGroupDialog(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun showGroupDialog() {
        val et = EditText(this).apply {
            setText(Prefs.group(this@MainActivity))
            hint = "同步组名"
        }
        AlertDialog.Builder(this)
            .setTitle("设置同步组")
            .setMessage("填写相同组名的设备会实时同步菜谱")
            .setView(et)
            .setPositiveButton("确定") { _, _ -> viewModel.changeGroup(et.text.toString()) }
            .setNegativeButton("取消", null)
            .show()
    }
}
