package com.poxiao.app.zhijing.plugin.api

/** 应用与插件装配信息。 */
data class PlatformInfo(
    val appId: String,
    val versionName: String,
    val versionCode: Long,
    val pluginIds: List<String> = emptyList(),
)

/**
 * 平台维护门面：版本信息、JSON 备份、清空学习数据与重置晓灵。
 *
 * 不暴露 Room / DAO；备份格式由 ZhijingRepository 负责。
 */
interface PlatformPlugin {

    fun info(): PlatformInfo

    /** 导出知径学习数据 JSON。 */
    suspend fun exportJson(): Result<String>

    /** 导入知径学习数据 JSON。 */
    suspend fun importJson(json: String): Result<Unit>

    /** 清空知识卡、题目、记忆状态、计划、作答等学习数据。 */
    suspend fun clearLearningData(): Result<Unit>

    /** 重置晓灵成长账本。 */
    suspend fun resetSpirit(): Result<Unit>
}
