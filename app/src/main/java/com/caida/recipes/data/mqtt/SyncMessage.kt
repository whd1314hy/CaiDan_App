package com.caida.recipes.data.mqtt

import com.caida.recipes.data.local.RecipeEntity

/**
 * MQTT 同步消息体（JSON 序列化）。
 * deviceId 用于接收方判断是否为自身发出的消息，避免回环。
 */
data class SyncMessage(
    val deviceId: String,
    val op: String,
    val recipe: RecipeEntity? = null,
    val recipeId: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        const val OP_UPSERT = "UPSERT"
        const val OP_DELETE = "DELETE"
    }
}
