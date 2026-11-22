package com.poxiao.app.zhijing.data.spirit

import android.content.Context
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritEventReducer
import com.poxiao.app.zhijing.domain.spirit.SpiritGateway
import com.poxiao.app.zhijing.domain.spirit.SpiritGenomePlanner
import com.poxiao.app.zhijing.domain.spirit.SpiritProgress
import com.poxiao.app.zhijing.domain.spirit.SpiritReduction
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import com.poxiao.app.zhijing.domain.spirit.SpiritStateBuilder
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * 灵宠账本的本地持久化实现。
 *
 * 只用 SharedPreferences + JSON：数据量小、无迁移压力；
 * 经验只由 [SpiritEventReducer] 写入，读取时只做反序列化。
 */
class PrefsSpiritGateway(context: Context) : SpiritGateway {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val reducer = SpiritEventReducer()
    private val stateBuilder = SpiritStateBuilder()

    override val identitySeed: String =
        prefs.getString(KEY_SEED, null)
            ?: UUID.randomUUID().toString().also { seed ->
                prefs.edit().putString(KEY_SEED, seed).apply()
            }

    override suspend fun loadProgress(): SpiritProgress = readProgress()

    override suspend fun loadState(): SpiritState =
        stateBuilder.build(readProgress(), identitySeed)

    override suspend fun onEvent(event: SpiritEvent): SpiritReduction {
        val reduction = reducer.reduce(readProgress(), event, identitySeed)
        writeProgress(reduction.progress)
        return reduction
    }

    override suspend fun onEvents(events: List<SpiritEvent>): SpiritReduction {
        val reduction = reducer.reduceAll(readProgress(), events, identitySeed)
        writeProgress(reduction.progress)
        return reduction
    }

    override suspend fun syncTodayPlan(totalItems: Int, doneItems: Int): SpiritState {
        val progress = readProgress().withTodayPlan(totalItems, doneItems)
        writeProgress(progress)
        return stateBuilder.build(progress, identitySeed)
    }

    override suspend fun reset() {
        prefs.edit().clear().apply()
    }

    private fun readProgress(): SpiritProgress {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return SpiritProgress()
        return runCatching {
            val json = JSONObject(raw)
            SpiritProgress(
                experience = json.optInt("experience", 0),
                reviewsCompleted = json.optInt("reviewsCompleted", 0),
                correctReviews = json.optInt("correctReviews", 0),
                incorrectReviews = json.optInt("incorrectReviews", 0),
                currentStreakDays = json.optInt("currentStreakDays", 0),
                bestStreakDays = json.optInt("bestStreakDays", 0),
                awardedStreakDays = json.optInt("awardedStreakDays", 0),
                examPlansCompleted = json.optInt("examPlansCompleted", 0),
                planItemsCompleted = json.optInt("planItemsCompleted", 0),
                completedExamTargetIds = json.optJSONArray("completedExamTargetIds")
                    ?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) } }
                    .orEmpty(),
                todayPlanTotal = json.optInt("todayPlanTotal", 0),
                todayPlanDone = json.optInt("todayPlanDone", 0),
                lastEventAt = if (json.has("lastEventAt") && !json.isNull("lastEventAt")) {
                    json.optLong("lastEventAt")
                } else {
                    null
                },
            )
        }.getOrDefault(SpiritProgress())
    }

    private fun writeProgress(progress: SpiritProgress) {
        val json = JSONObject().apply {
            put("experience", progress.experience)
            put("reviewsCompleted", progress.reviewsCompleted)
            put("correctReviews", progress.correctReviews)
            put("incorrectReviews", progress.incorrectReviews)
            put("currentStreakDays", progress.currentStreakDays)
            put("bestStreakDays", progress.bestStreakDays)
            put("awardedStreakDays", progress.awardedStreakDays)
            put("examPlansCompleted", progress.examPlansCompleted)
            put("planItemsCompleted", progress.planItemsCompleted)
            put("completedExamTargetIds", JSONArray(progress.completedExamTargetIds))
            put("todayPlanTotal", progress.todayPlanTotal)
            put("todayPlanDone", progress.todayPlanDone)
            put("lastEventAt", progress.lastEventAt)
        }
        prefs.edit().putString(KEY_PROGRESS, json.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "zhijing_spirit"
        private const val KEY_SEED = "identity_seed"
        private const val KEY_PROGRESS = "progress_v1"
    }
}

object SpiritGatewayProvider {
    @Volatile
    private var gateway: SpiritGateway? = null

    fun get(context: Context): SpiritGateway =
        gateway ?: synchronized(this) {
            gateway ?: PrefsSpiritGateway(context.applicationContext).also { gateway = it }
        }

    fun reset() {
        synchronized(this) { gateway = null }
    }
}
