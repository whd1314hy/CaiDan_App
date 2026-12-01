package com.caida.recipes.util

import android.content.Context
import java.util.UUID

/**
 * 轻量偏好存储：设备唯一 ID 与 MQTT 同步组名。
 */
object Prefs {
    private const val NAME = "recipe_prefs"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_GROUP = "sync_group"

    fun deviceId(context: Context): String {
        val sp = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        var id = sp.getString(KEY_DEVICE_ID, null)
        if (id.isNullOrEmpty()) {
            id = UUID.randomUUID().toString()
            sp.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    fun group(context: Context): String =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            .getString(KEY_GROUP, "default") ?: "default"

    fun setGroup(context: Context, group: String) {
        val safe = group.trim().ifEmpty { "default" }
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_GROUP, safe).apply()
    }
}
