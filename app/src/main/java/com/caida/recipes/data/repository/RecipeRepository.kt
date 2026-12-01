package com.caida.recipes.data.repository

import com.caida.recipes.data.local.RecipeDao
import com.caida.recipes.data.local.RecipeEntity
import com.caida.recipes.data.mqtt.MqttManager
import com.caida.recipes.data.mqtt.SyncMessage
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * 菜谱仓库：离线优先。
 * 本地 Room 是唯一数据源；每次本地写入后通过 MQTT 广播给同组设备。
 * 远端消息只落库、不二次发布，避免回环。
 */
class RecipeRepository(
    private val dao: RecipeDao,
    private val mqtt: MqttManager,
    private val deviceId: String
) {
    fun observeAll(): Flow<List<RecipeEntity>> = dao.observeAll()
    fun observeByCategory(category: String): Flow<List<RecipeEntity>> = dao.observeByCategory(category)
    fun search(q: String): Flow<List<RecipeEntity>> = dao.search(q)
    suspend fun getById(id: String): RecipeEntity? = dao.getById(id)

    suspend fun save(recipe: RecipeEntity) {
        val now = System.currentTimeMillis()
        val isNew = recipe.createdAt == 0L || recipe.id.isEmpty()
        val toSave = recipe.copy(
            id = recipe.id.ifEmpty { UUID.randomUUID().toString() },
            createdAt = if (isNew) now else recipe.createdAt,
            updatedAt = now
        )
        dao.upsert(toSave)
        mqtt.publish(SyncMessage(deviceId, SyncMessage.OP_UPSERT, recipe = toSave))
    }

    suspend fun delete(id: String) {
        dao.deleteById(id)
        mqtt.publish(SyncMessage(deviceId, SyncMessage.OP_DELETE, recipeId = id))
    }

    /** 处理远端同步消息：仅落库，不发布 */
    suspend fun onRemoteMessage(msg: SyncMessage) {
        when (msg.op) {
            SyncMessage.OP_UPSERT -> msg.recipe?.let { dao.upsert(it) }
            SyncMessage.OP_DELETE -> msg.recipeId?.let { dao.deleteById(it) }
        }
    }
}
