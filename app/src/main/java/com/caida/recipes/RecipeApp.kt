package com.caida.recipes

import android.app.Application
import com.caida.recipes.data.local.RecipeDatabase
import com.caida.recipes.data.mqtt.MqttManager
import com.caida.recipes.data.repository.RecipeRepository
import com.caida.recipes.util.Prefs

/**
 * 应用入口：初始化本地数据库、MQTT 管理器与仓库，并建立单例访问。
 */
class RecipeApp : Application() {

    lateinit var repository: RecipeRepository
        private set

    lateinit var mqttManager: MqttManager
        private set

    lateinit var deviceId: String
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 每台设备一个稳定的随机 deviceId，用于 MQTT clientId 与同步去重
        deviceId = Prefs.deviceId(this)

        mqttManager = MqttManager(this, deviceId)
        val db = RecipeDatabase.get(this)
        repository = RecipeRepository(db.recipeDao(), mqttManager, deviceId)

        // 远端同步消息 → 本地落库（不二次发布，避免回环）
        mqttManager.setRemoteSyncListener(repository::onRemoteMessage)

        // 启动即连接 EMQX（失败会自动重连，不影响本地使用；任何异常都不能导致启动崩溃）
        try {
            mqttManager.connect()
        } catch (e: Exception) {
            // 忽略：MQTT 不可用时仍可离线使用本地菜谱
        }
    }

    companion object {
        lateinit var instance: RecipeApp
            private set
    }
}
