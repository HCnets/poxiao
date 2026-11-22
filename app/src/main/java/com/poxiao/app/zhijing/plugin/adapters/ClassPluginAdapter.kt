package com.poxiao.app.zhijing.plugin.adapters

import android.content.Context
import com.poxiao.app.zhijing.integration.ScheduleBridge
import com.poxiao.app.zhijing.integration.ScheduleBridgeResult
import com.poxiao.app.zhijing.plugin.api.ClassCourse
import com.poxiao.app.zhijing.plugin.api.ClassPlugin
import com.poxiao.app.zhijing.plugin.api.ClassSchedule
import com.poxiao.app.zhijing.plugin.api.ClassScheduleSource
import com.poxiao.app.zhijing.plugin.api.ZhijingPlugin
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginContext
import com.poxiao.app.zhijing.plugin.api.ZhijingPluginIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [ClassPlugin] 的默认适配器。
 *
 * 只负责把 [ClassScheduleSource] 的结果转成课程列表；具体取数由
 * [BridgedClassScheduleSource] 复用现有 [ScheduleBridge] 的只读缓存逻辑。
 */
class ClassPluginAdapter(
    private val source: ClassScheduleSource,
) : ClassPlugin, ZhijingPlugin {

    override val id: String = ZhijingPluginIds.CLASS
    override val version: String = ZhijingPluginIds.defaultVersion
    override val dependencies: Set<String> = ZhijingPluginIds.dependencies.getValue(id)

    override suspend fun initialize(context: ZhijingPluginContext) = Unit

    override fun dispose() = Unit

    override suspend fun schedule(totalWeeksHint: Int?): ClassSchedule =
        runCatching { source.load(totalWeeksHint) }
            .getOrElse { error ->
                ClassSchedule(
                    fallbackReason = error.message?.takeIf { it.isNotBlank() }
                        ?: "课表加载失败，请手动录入课程。",
                )
            }

    override suspend fun courses(totalWeeksHint: Int?): List<ClassCourse> =
        schedule(totalWeeksHint).slots
            .groupBy { it.courseName }
            .map { (name, slots) ->
                ClassCourse(
                    name = name,
                    classroom = slots.firstNotNullOfOrNull {
                        it.classroom.trim().takeIf { value -> value.isNotEmpty() }
                    }.orEmpty(),
                    teacher = slots.firstNotNullOfOrNull {
                        it.teacher.trim().takeIf { value -> value.isNotEmpty() }
                    }.orEmpty(),
                )
            }
            .sortedBy { it.name }
}

/**
 * 基于现有 [ScheduleBridge] 的课表源。
 *
 * 只读 SharedPreferences 缓存，不发起网络请求。缺少缓存或缺少日期时
 * 直接返回带 fallbackReason 的快照，不抛异常。
 */
class BridgedClassScheduleSource(
    context: Context,
) : ClassScheduleSource {

    private val appContext = context.applicationContext

    override suspend fun load(totalWeeksHint: Int?): ClassSchedule = withContext(Dispatchers.IO) {
        ScheduleBridge.loadCached(appContext, totalWeeksHint).toClassSchedule()
    }
}

private fun ScheduleBridgeResult.toClassSchedule(): ClassSchedule = when (this) {
    is ScheduleBridgeResult.Loaded -> ClassSchedule(
        slots = slots,
        busyBlocks = busyBlocks,
        calendar = calendar,
        periodTable = periodTable,
        dates = dates,
        fallbackReason = null,
    )

    is ScheduleBridgeResult.ManualFallbackNeeded -> ClassSchedule(
        slots = slots,
        busyBlocks = busyBlocks,
        fallbackReason = reason,
    )
}
