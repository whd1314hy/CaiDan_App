package com.caida.recipes.data.mqtt

import android.content.Context
import com.caida.recipes.util.Prefs
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

/**
 * 基于 Paho mqttv3（纯 Java 客户端，MqttAsyncClient）的 MQTT 管理器：
 * - 不依赖 paho.android.service，避免 Android 12+ 的 PendingIntent 崩溃与 support-v4 缺失问题
 * - 连接 EMQX Cloud，自动重连
 * - 订阅同步组主题，接收远端菜谱变更
 * - 发布本地菜谱变更到同步主题
 * - 暴露连接状态供 UI 展示
 */
class MqttManager(
    private val context: Context,
    private val deviceId: String
) {
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var client: MqttAsyncClient? = null
    private var remoteSyncListener: (suspend (SyncMessage) -> Unit)? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val currentTopic: String
        get() = MqttConfig.topic(Prefs.group(context))

    fun setRemoteSyncListener(listener: suspend (SyncMessage) -> Unit) {
        remoteSyncListener = listener
    }

    fun connect() {
        val c = try {
            MqttAsyncClient(MqttConfig.serverUri(), "recipe_$deviceId", MemoryPersistence())
        } catch (e: Exception) {
            _lastError.value = "创建 MQTT 客户端失败: ${e.message}"
            return
        }
        client = c

        c.setCallback(object : MqttCallbackExtended {
            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                _connected.value = true
                _lastError.value = null
                subscribe(currentTopic)
            }

            override fun connectionLost(cause: Throwable?) {
                _connected.value = false
            }

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                message ?: return
                handleIncoming(String(message.payload))
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
        })

        val options = MqttConnectOptions().apply {
            isAutomaticReconnect = true
            isCleanSession = false
            keepAliveInterval = 60
            if (MqttConfig.username.isNotEmpty()) userName = MqttConfig.username
            if (MqttConfig.password.isNotEmpty()) password = MqttConfig.password.toCharArray()
        }

        try {
            c.connect(options, null, object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) = Unit
                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                    _connected.value = false
                    _lastError.value = exception?.message ?: "MQTT 连接失败"
                }
            })
        } catch (e: Exception) {
            _lastError.value = e.message
        }
    }

    fun reconnect() {
        disconnect()
        connect()
    }

    fun disconnect() {
        try {
            client?.disconnect()
        } catch (_: Exception) {
        }
        client = null
        _connected.value = false
    }

    private fun subscribe(topic: String) {
        try {
            client?.subscribe(topic, 1, null, object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) = Unit
                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                    _lastError.value = "订阅失败: ${exception?.message}"
                }
            })
        } catch (e: Exception) {
            _lastError.value = e.message
        }
    }

    /** 切换同步组：退订旧主题并订阅新主题 */
    fun changeGroup(newGroup: String) {
        val old = currentTopic
        Prefs.setGroup(context, newGroup)
        val newTopic = currentTopic
        try {
            client?.unsubscribe(old)
        } catch (_: Exception) {
        }
        if (_connected.value) subscribe(newTopic)
    }

    /** 发布本地变更（离线时静默丢弃，仅本地保存；上线后可手动重连触发后续同步） */
    fun publish(message: SyncMessage) {
        if (!_connected.value) return
        val payload = gson.toJson(message)
        try {
            client?.publish(currentTopic, payload.toByteArray(), 1, false)
        } catch (e: Exception) {
            _lastError.value = "发布失败: ${e.message}"
        }
    }

    private fun handleIncoming(payload: String) {
        val msg = try {
            gson.fromJson(payload, SyncMessage::class.java)
        } catch (e: Exception) {
            _lastError.value = "消息解析失败: ${e.message}"
            return
        }
        // 忽略自身发出的消息，防止回环
        if (msg.deviceId == deviceId) return
        scope.launch { remoteSyncListener?.invoke(msg) }
    }
}
