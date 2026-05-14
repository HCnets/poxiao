package com.poxiao.app.data.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 全局单例的 OkHttpClient。
 *
 * 核心优化：在所有大模型 Agent (DeepSeek, Spark, Volcengine) 之间
 * 共享底层的 TCP 连接池 (ConnectionPool) 和分发器 (Dispatcher) 线程池。
 * 这将大幅降低多次并发请求时的握手延迟，并显著减少 OOM (内存溢出) 风险。
 */
object GlobalOkHttpClient {

    /**
     * 基础大模型客户端，拥有较大的超时时间以适应大模型的 SSE 流式响应。
     */
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /**
     * 为星火等特殊短链接或 WebSocket 需求提供衍生客户端，共享连接池。
     */
    val sparkClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }
}
