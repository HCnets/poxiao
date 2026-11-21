package com.poxiao.app.ui.vocab

import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val PREFS_KEY_REVIEW = "vocab_review_states"
private const val PREFS_KEY_CUSTOM = "vocab_custom_words"
private const val PREFS_KEY_META = "vocab_meta"
private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

class VocabStore private constructor(private val prefs: SharedPreferences) {

    private val _reviewStates = MutableStateFlow(loadReviewStates())
    val reviewStates: StateFlow<Map<String, VocabReviewState>> = _reviewStates.asStateFlow()

    private val _customWords = MutableStateFlow(loadCustomWords())
    val customWords: StateFlow<List<VocabWord>> = _customWords.asStateFlow()

    private val _meta = MutableStateFlow(loadMeta())

    /** 合并 reviewStates + meta 的可观察统计流，供首页 Compose collectAsState() 消费 */
    val statsFlow: StateFlow<VocabStats> = _reviewStates.combine(_meta) { states, meta ->
        VocabStats(
            totalWords = allWords().size,
            learnedWords = states.size,
            masteredWords = states.values.count { it.isMastered },
            streakDays = meta.streakDays,
            todayCompleted = meta.todayCompleted,
            todayTarget = 10,
        )
    }.stateIn(
        scope = CoroutineScope(Dispatchers.Main.immediate),
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = stats(),
    )

    // ── 全部词库（内置 + 自定义）──

    fun allWords(): List<VocabWord> = VocabWordBank.builtInWords + _customWords.value

    fun getWordsByLevel(level: VocabLevel): List<VocabWord> =
        allWords().filter { it.level == level }

    fun searchWords(query: String): List<VocabWord> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return allWords()
        return allWords().filter {
            it.word.lowercase().contains(q) || it.meaning.contains(q)
        }
    }

    // ── 每日单词推送 ──

    fun getDailyWords(target: Int = 10): List<VocabWord> {
        val all = allWords()
        val states = _reviewStates.value
        val now = System.currentTimeMillis()

        // 待复习词（nextReviewAt <= now，按时间排序）
        val dueWords = all.filter { word ->
            val state = states[word.id]
            state != null && state.nextReviewAt <= now && !state.isMastered
        }.sortedBy { states[it.id]?.nextReviewAt ?: 0L }

        // 新词（从未复习过）
        val newWords = all.filter { word -> word.id !in states }

        val reviewCount = (target * 0.5).toInt().coerceAtMost(dueWords.size)
        val newCount = target - reviewCount

        val selected = mutableListOf<VocabWord>()
        selected.addAll(dueWords.take(reviewCount))
        selected.addAll(newWords.take(newCount))

        // 如果还不够，用更多待复习词补充
        if (selected.size < target) {
            selected.addAll(dueWords.drop(reviewCount).take(target - selected.size))
        }

        return selected.shuffled()
    }

    // ── SM-2 间隔重复算法 ──

    fun markReview(wordId: String, quality: Int) {
        // quality: 0-5 (0=完全不记得, 5=完美回忆)
        val states = _reviewStates.value.toMutableMap()
        val now = System.currentTimeMillis()
        val today = LocalDate.now().format(DATE_FMT)

        val old = states[wordId] ?: VocabReviewState(wordId = wordId)
        val q = quality.coerceIn(0, 5)

        // SM-2 核心算法
        val newEaseFactor = if (q < 3) {
            // 忘记了，重置
            max(1.3f, old.easeFactor - 0.2f)
        } else {
            // 记住了
            (old.easeFactor + (0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f))).coerceIn(1.3f, 3.0f)
        }

        val newInterval = when {
            q < 3 -> 1 // 忘记了，从头开始
            old.reviewCount == 0 -> 1 // 第一次复习
            old.reviewCount == 1 -> 2 // 第二次
            old.reviewCount == 2 -> 4 // 第三次
            else -> (old.intervalDays * newEaseFactor).roundToInt().coerceAtLeast(1)
        }

        val isMastered = newInterval >= 30

        val newState = old.copy(
            lastReviewAt = now,
            nextReviewAt = now + newInterval.toLong() * 86_400_000L,
            intervalDays = newInterval,
            easeFactor = newEaseFactor,
            reviewCount = old.reviewCount + 1,
            isMastered = isMastered,
        )

        states[wordId] = newState
        _reviewStates.value = states
        saveReviewStates(states)

        // 更新 meta（今日完成数、连续天数）
        updateMetaOnReview(today)
    }

    // ── 测试模式 ──

    fun generateTest(count: Int = 10): List<VocabTestItem> {
        val all = allWords()
        val states = _reviewStates.value
        // 优先选择已学过的词
        val learned = all.filter { it.id in states }
        val pool = if (learned.size >= count) learned.shuffled().take(count) else all.shuffled().take(count)

        return pool.map { word ->
            // 随机选 3 个干扰项
            val distractors = all.filter { it.id != word.id }
                .shuffled()
                .take(3)
                .map { it.meaning }

            val options = (distractors + word.meaning).shuffled()
            val correctIndex = options.indexOf(word.meaning)

            VocabTestItem(word = word, options = options, correctIndex = correctIndex)
        }
    }

    // ── 自定义词管理 ──

    fun addWord(word: String, phonetic: String, meaning: String, example: String): VocabWord {
        val newWord = VocabWord(
            id = "custom_${UUID.randomUUID()}",
            word = word.trim(),
            phonetic = phonetic.trim(),
            meaning = meaning.trim(),
            example = example.trim(),
            level = VocabLevel.CUSTOM,
            isCustom = true,
        )
        val updated = _customWords.value + newWord
        _customWords.value = updated
        saveCustomWords(updated)
        return newWord
    }

    fun deleteWord(wordId: String) {
        val updated = _customWords.value.filter { it.id != wordId }
        _customWords.value = updated
        saveCustomWords(updated)

        // 同时删除复习状态
        val states = _reviewStates.value.toMutableMap()
        states.remove(wordId)
        _reviewStates.value = states
        saveReviewStates(states)
    }

    fun importWords(text: String): Int {
        val lines = text.lines().filter { it.isNotBlank() }
        var count = 0
        val newWords = mutableListOf<VocabWord>()

        for (line in lines) {
            val parts = line.split("|").map { it.trim() }
            val word = when {
                parts.size >= 4 -> VocabWord(
                    id = "custom_${UUID.randomUUID()}",
                    word = parts[0],
                    phonetic = parts[1],
                    meaning = parts[2],
                    example = parts[3],
                    level = VocabLevel.CUSTOM,
                    isCustom = true,
                )
                parts.size >= 2 -> VocabWord(
                    id = "custom_${UUID.randomUUID()}",
                    word = parts[0],
                    phonetic = "",
                    meaning = parts[1],
                    example = "",
                    level = VocabLevel.CUSTOM,
                    isCustom = true,
                )
                else -> continue
            }
            newWords.add(word)
            count++
        }

        if (newWords.isNotEmpty()) {
            val updated = _customWords.value + newWords
            _customWords.value = updated
            saveCustomWords(updated)
        }
        return count
    }

    fun exportCustomWords(): String {
        return _customWords.value.joinToString("\n") { word ->
            "${word.word}|${word.phonetic}|${word.meaning}|${word.example}"
        }
    }

    // ── 统计 ──

    fun stats(): VocabStats {
        val all = allWords()
        val states = _reviewStates.value
        val meta = _meta.value

        val learned = states.size
        val mastered = states.values.count { it.isMastered }

        return VocabStats(
            totalWords = all.size,
            learnedWords = learned,
            masteredWords = mastered,
            streakDays = meta.streakDays,
            todayCompleted = meta.todayCompleted,
            todayTarget = 10,
        )
    }

    // ── 持久化 ──

    private fun loadReviewStates(): Map<String, VocabReviewState> {
        val raw = prefs.getString(PREFS_KEY_REVIEW, null) ?: return emptyMap()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val array = JSONArray(raw)
            buildMap {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val state = VocabReviewState(
                        wordId = obj.getString("wordId"),
                        lastReviewAt = obj.optLong("lastReviewAt", 0L),
                        nextReviewAt = obj.optLong("nextReviewAt", 0L),
                        intervalDays = obj.optInt("intervalDays", 1),
                        easeFactor = obj.optDouble("easeFactor", 2.5).toFloat(),
                        reviewCount = obj.optInt("reviewCount", 0),
                        isMastered = obj.optBoolean("isMastered", false),
                    )
                    put(state.wordId, state)
                }
            }
        }.getOrElse { emptyMap() }
    }

    private fun saveReviewStates(states: Map<String, VocabReviewState>) {
        val array = JSONArray()
        states.values.forEach { state ->
            array.put(JSONObject().apply {
                put("wordId", state.wordId)
                put("lastReviewAt", state.lastReviewAt)
                put("nextReviewAt", state.nextReviewAt)
                put("intervalDays", state.intervalDays)
                put("easeFactor", state.easeFactor.toDouble())
                put("reviewCount", state.reviewCount)
                put("isMastered", state.isMastered)
            })
        }
        prefs.edit().putString(PREFS_KEY_REVIEW, array.toString()).apply()
    }

    private fun loadCustomWords(): List<VocabWord> {
        val raw = prefs.getString(PREFS_KEY_CUSTOM, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(VocabWord(
                        id = obj.getString("id"),
                        word = obj.getString("word"),
                        phonetic = obj.optString("phonetic", ""),
                        meaning = obj.getString("meaning"),
                        example = obj.optString("example", ""),
                        level = runCatching { VocabLevel.valueOf(obj.optString("level", "CUSTOM")) }.getOrDefault(VocabLevel.CUSTOM),
                        isCustom = obj.optBoolean("isCustom", true),
                    ))
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun saveCustomWords(words: List<VocabWord>) {
        val array = JSONArray()
        words.forEach { word ->
            array.put(JSONObject().apply {
                put("id", word.id)
                put("word", word.word)
                put("phonetic", word.phonetic)
                put("meaning", word.meaning)
                put("example", word.example)
                put("level", word.level.name)
                put("isCustom", word.isCustom)
            })
        }
        prefs.edit().putString(PREFS_KEY_CUSTOM, array.toString()).apply()
    }

    // ── Meta（连续天数、今日完成数）──

    private data class VocabMeta(
        val streakDays: Int = 0,
        val todayCompleted: Int = 0,
        val lastActiveDate: String = "",
    )

    private fun loadMeta(): VocabMeta {
        val raw = prefs.getString(PREFS_KEY_META, null) ?: return VocabMeta()
        if (raw.isBlank()) return VocabMeta()
        return runCatching {
            val obj = JSONObject(raw)
            VocabMeta(
                streakDays = obj.optInt("streakDays", 0),
                todayCompleted = obj.optInt("todayCompleted", 0),
                lastActiveDate = obj.optString("lastActiveDate", ""),
            )
        }.getOrElse { VocabMeta() }
    }

    private fun saveMeta(meta: VocabMeta) {
        val obj = JSONObject().apply {
            put("streakDays", meta.streakDays)
            put("todayCompleted", meta.todayCompleted)
            put("lastActiveDate", meta.lastActiveDate)
        }
        prefs.edit().putString(PREFS_KEY_META, obj.toString()).apply()
        _meta.value = meta
    }

    private fun updateMetaOnReview(today: String) {
        val old = _meta.value
        val newStreak = when (old.lastActiveDate) {
            today -> old.streakDays
            LocalDate.now().minusDays(1).format(DATE_FMT) -> old.streakDays + 1
            else -> 1
        }
        val newToday = if (old.lastActiveDate == today) old.todayCompleted + 1 else 1
        saveMeta(VocabMeta(streakDays = newStreak, todayCompleted = newToday, lastActiveDate = today))
    }

    companion object {
        @Volatile
        private var instance: VocabStore? = null

        fun getInstance(prefs: SharedPreferences): VocabStore {
            return instance ?: synchronized(this) {
                instance ?: VocabStore(prefs).also { instance = it }
            }
        }
    }
}
