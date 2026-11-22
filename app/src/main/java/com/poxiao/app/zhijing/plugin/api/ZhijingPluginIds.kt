package com.poxiao.app.zhijing.plugin.api

/**
 * 默认插件的稳定 id 与依赖图。
 *
 * 依赖方向是"初始化顺序"，不是包依赖：
 * - plan 依赖 memory（卡片/记忆状态）与 class（课表空档）；
 * - integration 汇总 memory / paper / plan / class / spirit；
 * - platform 是应用级维护面，最后启动。
 *
 * 该表是 [com.poxiao.app.zhijing.plugin.host.ZhijingPluginHost] 与图测试的唯一事实源，
 * 避免适配器各写一份依赖导致漂移。
 */
object ZhijingPluginIds {

    const val MEMORY: String = "zhijing.memory"
    const val PAPER: String = "zhijing.paper"
    const val PLAN: String = "zhijing.plan"
    const val CLASS: String = "zhijing.class"
    const val SPIRIT: String = "zhijing.spirit"
    const val INTEGRATION: String = "zhijing.integration"
    const val PLATFORM: String = "zhijing.platform"

    const val defaultVersion: String = "1.0.0"

    /** 推荐注册/展示顺序；真正启动顺序由拓扑排序决定。 */
    val all: List<String> = listOf(
        MEMORY,
        PAPER,
        CLASS,
        SPIRIT,
        PLAN,
        INTEGRATION,
        PLATFORM,
    )

    val dependencies: Map<String, Set<String>> = mapOf(
        MEMORY to emptySet(),
        PAPER to emptySet(),
        CLASS to emptySet(),
        SPIRIT to emptySet(),
        PLAN to setOf(MEMORY, CLASS),
        INTEGRATION to setOf(MEMORY, PAPER, PLAN, CLASS, SPIRIT),
        PLATFORM to setOf(INTEGRATION),
    )
}
