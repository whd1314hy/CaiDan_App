package com.caida.recipes.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 菜谱本地实体（Room / SQLite）。
 * ingredients 与 steps 按行存储（换行分隔），便于编辑与展示。
 */
@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val ingredients: String,
    val steps: String,
    val coverImage: String = "",
    val durationMin: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)
