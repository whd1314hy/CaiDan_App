package com.caida.recipes.data.mqtt

import com.caida.recipes.BuildConfig

/**
 * EMQX Cloud 连接配置。
 * 实际值由 app/build.gradle 从 local.properties 注入到 BuildConfig，
 * 避免把账号密码写进源码 / 提交到 GitHub。
 */
object MqttConfig {
    val host: String get() = BuildConfig.MQTT_HOST
    val port: Int get() = BuildConfig.MQTT_PORT
    val username: String get() = BuildConfig.MQTT_USERNAME
    val password: String get() = BuildConfig.MQTT_PASSWORD

    // EMQX Cloud 默认 8883 走 TLS
    val useSsl: Boolean get() = port == 8883

    fun serverUri(): String {
        val scheme = if (useSsl) "ssl" else "tcp"
        return "$scheme://$host:$port"
    }

    /** 同步主题：同组设备订阅同一主题即可互通 */
    fun topic(group: String): String = "recipe/sync/$group"
}
