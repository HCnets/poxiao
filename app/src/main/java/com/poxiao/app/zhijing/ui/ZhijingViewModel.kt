package com.poxiao.app.zhijing.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.poxiao.app.notes.CourseNote
import com.poxiao.app.notes.CourseNoteStore
import com.poxiao.app.zhijing.data.ZhijingRuntime
import com.poxiao.app.zhijing.data.spirit.SpiritGatewayProvider
import com.poxiao.app.zhijing.domain.algo.KnowledgeCardExtractor
import com.poxiao.app.zhijing.domain.model.DailyPlan
import com.poxiao.app.zhijing.domain.model.ExamTarget
import com.poxiao.app.zhijing.domain.model.KnowledgeCard
import com.poxiao.app.zhijing.domain.model.PlanItem
import com.poxiao.app.zhijing.domain.model.PlanItemStatus
import com.poxiao.app.zhijing.domain.model.Question
import com.poxiao.app.zhijing.domain.model.ReviewGrade
import com.poxiao.app.zhijing.domain.service.ZhijingService
import com.poxiao.app.zhijing.integration.startFocusForPlanItem
import com.poxiao.app.zhijing.integration.syncDailyPlanTodos
import com.poxiao.app.zhijing.ui.plan.PlanBoardSession
import com.poxiao.app.zhijing.ui.plan.PlanBoardSnapshot
import com.poxiao.app.zhijing.domain.spirit.SpiritEvent
import com.poxiao.app.zhijing.domain.spirit.SpiritState
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NoteOption(
    val id: String,
    val courseName: String,
    val title: String,
    val content: String,
)

data class ReviewFeedback(
    val correct: Boolean,
    val mastery: Double,
    val text: String,
    val nextDueAt: Long,
    val previousMastery: Double? = null,
)

data class ReviewSession(
    val questions: List<Question>,
    val index: Int = 0,
    val shownAt: Long = System.currentTimeMillis(),
    val answered: Int = 0,
    val correct: Int = 0,
    val feedback: ReviewFeedback? = null,
) {
    val current: Question? get() = questions.getOrNull(index)
    val progress: Float get() = if (questions.isEmpty()) 0f else (index + 1f) / questions.size
}

data class ZhijingUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val targets: List<ExamTarget> = emptyList(),
    val selectedTarget: ExamTarget? = null,
    val today: DailyPlan? = null,
    val path: List<DailyPlan> = emptyList(),
    val evidence: ZhijingService.EvidenceResult? = null,
    val notes: List<NoteOption> = emptyList(),
    val cards: List<KnowledgeCard> = emptyList(),
    val session: ReviewSession? = null,
    val showNotePicker: Boolean = false,
    val showCreateTarget: Boolean = false,
    val spiritState: SpiritState? = null,
)

/**
 * 日课 ViewModel。
 *
 * 只做三件事：加载真实数据、把用户动作转成服务调用、把结果暴露成 UI 状态。
 * 不在这里写业务算法；算法在 domain 层，可单测。
 */
class ZhijingViewModel(application: Application) : AndroidViewModel(application) {

    private val service: ZhijingService = ZhijingRuntime.service(application)
    private val noteStore = CourseNoteStore(application)
    private val spiritGateway = SpiritGatewayProvider.get(application)

    private val _state = MutableStateFlow(ZhijingUiState())
    val state: StateFlow<ZhijingUiState> = _state.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = withContext(Dispatchers.IO) { loadSnapshot() }
            _state.update { it.copy(loading = false) }
            result.onSuccess { snapshot ->
                _state.update {
                    it.copy(
                        targets = snapshot.targets,
                        notes = snapshot.notes,
                        cards = snapshot.cards,
                        selectedTarget = snapshot.selectedTarget,
                        spiritState = snapshot.spirit,
                    )
                }
                snapshot.selectedTarget?.let { target -> loadTargetData(target.id) }
            }.onFailure { e ->
                _state.update { it.copy(error = e.message ?: "加载失败") }
            }
        }
    }

    fun selectTarget(targetId: String) {
        val target = _state.value.targets.firstOrNull { it.id == targetId } ?: return
        _state.update { it.copy(selectedTarget = target) }
        loadTargetData(target.id)
    }

    /** 用户主动重排：重建 7 天路径；完成后重新加载。 */
    fun replan() {
        val targetId = _state.value.selectedTarget?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val outcome = withContext(Dispatchers.IO) {
                runCatching { service.buildPath(targetId).getOrThrow() }
            }
            outcome.onSuccess {
                loadTargetData(targetId)
            }.onFailure { failure ->
                _state.update {
                    it.copy(
                        busy = false,
                        error = failure.message ?: "重排失败",
                    )
                }
            }
        }
    }

    fun createTarget(
        title: String,
        courseName: String,
        examDateText: String,
        dailyMinutes: Int,
    ) {
        val examDate = parseDate(examDateText)
        if (examDate == null) {
            _state.update { it.copy(error = "考试日期格式不对，请用 2026-11-28") }
            return
        }
        if (title.isBlank() || courseName.isBlank()) {
            _state.update { it.copy(error = "课程和考试名称不能为空") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                service.createExamTarget(
                    title = title.trim(),
                    courseName = courseName.trim(),
                    examDate = examDate,
                    dailyMinutes = dailyMinutes.coerceIn(5, 240),
                )
            }
            result.onSuccess { target ->
                _state.update {
                    it.copy(
                        busy = false,
                        showCreateTarget = false,
                        selectedTarget = target,
                        targets = (it.targets + target).distinctBy { t -> t.id },
                        message = "考试目标已创建",
                    )
                }
                loadTargetData(target.id)
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "创建失败") }
            }
        }
    }

    fun generateFromNote(noteId: String) {
        val note = _state.value.notes.firstOrNull { it.id == noteId } ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, showNotePicker = false) }
            val result = withContext(Dispatchers.IO) {
                service.generateFromNote(
                    KnowledgeCardExtractor.NoteInput(
                        noteId = note.id,
                        courseName = note.courseName,
                        noteTitle = note.title,
                        content = note.content,
                    ),
                )
            }
            result.onSuccess { cards ->
                _state.update {
                    it.copy(
                        busy = false,
                        cards = cards,
                        message = "已从《${note.title}》生成 ${cards.size} 张知识卡",
                    )
                }
                _state.value.selectedTarget?.let { target -> loadTargetData(target.id) }
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "生成失败") }
            }
        }
    }

    fun startReview() {
        val target = _state.value.selectedTarget ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                service.questionsForToday(target.id, LocalDate.now(), limit = 20)
            }
            result.onSuccess { questions ->
                if (questions.isEmpty()) {
                    _state.update {
                        it.copy(
                            busy = false,
                            message = "今天没有可答的题。先从笔记生成知识卡，或调整考试日期。",
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            busy = false,
                            session = ReviewSession(questions = questions),
                        )
                    }
                }
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "加载题目失败") }
            }
        }
    }

    /** 把今天最多三件事同步到现有待办；幂等，不覆盖用户已勾选状态。 */
    fun syncTodayTodos() {
        val plan = _state.value.today ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { syncDailyPlanTodos(getApplication(), plan) }
            }
            result.onSuccess { synced ->
                val text = when {
                    synced.selectedItems.isEmpty() -> "今天没有可同步的任务。"
                    synced.createdCount == 0 && synced.updatedCount == 0 -> "待办已是最新。"
                    else -> "已同步 ${synced.selectedItems.size} 项到待办（新增 ${synced.createdCount}，更新 ${synced.updatedCount}）。"
                }
                Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()
                _state.update { it.copy(message = text) }
            }.onFailure { failure ->
                Toast.makeText(getApplication(), "同步待办失败：${failure.message.orEmpty()}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** 为单条计划项启动番茄钟；页面在成功后跳转到专注页。 */
    fun startFocus(item: PlanItem, onLaunched: () -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { startFocusForPlanItem(getApplication(), item, LocalDate.now()).getOrThrow() }
            }
            result.onSuccess { onLaunched() }
                .onFailure { failure ->
                    Toast.makeText(
                        getApplication(),
                        "启动专注失败：${failure.message.orEmpty()}",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
        }
    }

    fun submitAnswer(grade: ReviewGrade, latencyMs: Long) {
        val session = _state.value.session ?: return
        val question = session.current ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                val before = runCatching { service.cardMastery(question.cardId) }.getOrNull()
                service.submitAnswerV2(question.id, grade, latencyMs).map { before to it }
            }
            result.onSuccess { (beforeMastery, submitted) ->
                val spirit = runCatching {
                    spiritGateway.onEvent(
                        SpiritEvent.ReviewCompleted(
                            cardId = question.cardId,
                            grade = grade,
                            correct = submitted.correct,
                            atMillis = System.currentTimeMillis(),
                        ),
                    )
                }.getOrNull()
                _state.update { current ->
                    val s = current.session ?: return@update current
                    current.copy(
                        busy = false,
                        spiritState = spirit?.state ?: current.spiritState,
                        session = s.copy(
                            answered = s.answered + 1,
                            correct = s.correct + if (submitted.correct) 1 else 0,
                            feedback = ReviewFeedback(
                                correct = submitted.correct,
                                mastery = submitted.masteryDisplay,
                                text = submitted.feedback,
                                nextDueAt = submitted.nextDueAt,
                                previousMastery = beforeMastery,
                            ),
                        ),
                    )
                }
                _state.value.selectedTarget?.let { loadEvidence(it.id) }
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "提交失败") }
            }
        }
    }

    fun nextQuestion() {
        _state.update { current ->
            val session = current.session ?: return@update current
            val nextIndex = session.index + 1
            if (nextIndex >= session.questions.size) {
                current.copy(
                    session = null,
                    message = "这一轮完成：${session.answered} 题，正确 ${session.correct} 题。",
                )
            } else {
                current.copy(
                    session = session.copy(
                        index = nextIndex,
                        shownAt = System.currentTimeMillis(),
                        feedback = null,
                    ),
                )
            }
        }
    }

    fun closeReview() {
        _state.update { it.copy(session = null) }
    }

    fun moveToTomorrow(itemId: String) {
        val tomorrow = LocalDate.now().plusDays(1)
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val result = withContext(Dispatchers.IO) { service.movePlanItem(itemId, tomorrow) }
            result.onSuccess {
                _state.update { it.copy(busy = false, message = "已移到明天") }
                _state.value.selectedTarget?.let { target -> loadTargetData(target.id) }
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "移动失败") }
            }
        }
    }

    /** 首次使用：生成一条真实的示例笔记 + 示例考试 + 知识卡，避免空库无从下手。 */
    fun createSampleNote() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val note = CourseNote(
                        id = "zhijing-demo-note",
                        courseName = "数据结构",
                        title = "数据结构期末复习",
                        content = SAMPLE_NOTE,
                        teacher = "",
                        classroom = "",
                        courseLabel = "示例",
                        tags = listOf("示例"),
                        knowledgePoints = emptyList(),
                        attachments = emptyList(),
                        createdAt = now,
                        updatedAt = now,
                    )
                    val existing = noteStore.loadNotes().filter { it.id != note.id }
                    noteStore.saveNotes(existing + note)
                    if (service.listExamTargets().getOrThrow().isEmpty()) {
                        service.createExamTarget(
                            title = "数据结构期末",
                            courseName = "数据结构",
                            examDate = LocalDate.now().plusDays(7),
                            dailyMinutes = 20,
                        ).getOrThrow()
                    }
                    service.generateFromNote(
                        KnowledgeCardExtractor.NoteInput(
                            noteId = note.id,
                            courseName = note.courseName,
                            noteTitle = note.title,
                            content = note.content,
                        ),
                    ).getOrThrow()
                }
            }
            result.onSuccess {
                _state.update { it.copy(busy = false, message = "已生成示例笔记、考试目标与知识卡") }
                refreshAll()
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "生成示例失败") }
            }
        }
    }

    fun showNotePicker(show: Boolean) {
        _state.update { it.copy(showNotePicker = show) }
    }

    fun showCreateTarget(show: Boolean) {
        _state.update { it.copy(showCreateTarget = show) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private suspend fun loadSnapshot(): Result<Snapshot> = runCatching {
        val targets = service.listExamTargets().getOrThrow()
        val notes = noteStore.loadNotes()
            .filter { !it.isDeleted && it.content.isNotBlank() }
            .map { NoteOption(it.id, it.courseName, it.title, it.content) }
        val cards = service.listCards().getOrDefault(emptyList())
        val spirit = spiritGateway.loadState()
        val selected = _state.value.selectedTarget?.let { current ->
            targets.firstOrNull { it.id == current.id }
        } ?: targets.firstOrNull()
        Snapshot(targets, notes, cards, selected, spirit)
    }

    private fun loadTargetData(targetId: String) {
        val target = _state.value.targets.firstOrNull { it.id == targetId }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (target != null) {
                        runCatching {
                            ZhijingRuntime.examWeightSync(getApplication())
                                .syncCourse(target.courseName)
                        }
                    }
                    val path = service.loadPath(targetId).getOrThrow()
                    val today = service.todayPlan(targetId).getOrThrow()
                    val evidence = service.evidence(targetId).getOrThrow()
                    val spirit = spiritGateway.syncTodayPlan(
                        totalItems = today.items.size,
                        doneItems = today.items.count { it.status == PlanItemStatus.DONE },
                    )
                    TargetData(path, today, evidence, spirit)
                }
            }
            result.onSuccess { data ->
                _state.update {
                    it.copy(
                        busy = false,
                        path = data.path.plans,
                        today = data.today,
                        evidence = data.evidence,
                        spiritState = data.spirit,
                    )
                }
                val target = _state.value.targets.firstOrNull { it.id == targetId }
                if (target != null) {
                    PlanBoardSession.update(
                        PlanBoardSnapshot(
                            today = LocalDate.now(),
                            targetId = target.id,
                            targetTitle = target.title,
                            courseName = target.courseName,
                            examDate = target.examDate,
                            dailyMinutes = target.dailyMinutes,
                            plan = data.path.plans,
                            titles = _state.value.cards.associate { it.id to it.title },
                        ),
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(busy = false, error = e.message ?: "加载今日学习失败") }
            }
        }
    }

    private fun loadEvidence(targetId: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val evidence = service.evidence(targetId).getOrThrow()
                    val spirit = spiritGateway.onEvent(
                        SpiritEvent.StreakAdvanced(
                            days = evidence.streakDays,
                            atMillis = System.currentTimeMillis(),
                        ),
                    )
                    evidence to spirit
                }
            }
            result.onSuccess { (evidence, spirit) ->
                _state.update { it.copy(evidence = evidence, spiritState = spirit.state) }
            }
        }
    }

    private data class TargetData(
        val path: ZhijingService.PathResult,
        val today: DailyPlan,
        val evidence: ZhijingService.EvidenceResult,
        val spirit: SpiritState,
    )

    private fun parseDate(text: String): LocalDate? {
        return try {
            LocalDate.parse(text.trim())
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private companion object {
        val SAMPLE_NOTE = """
            # 数据结构期末复习
            线性表是最常用的线性结构，顺序表支持随机访问，链表插入和删除更方便。
            顺序表在第 i 个位置插入元素平均需要移动 n/2 个元素，时间复杂度是 O(n)。
            栈是后进先出的线性表，只能在栈顶进行插入和删除。
            队列是先进先出的线性表，循环队列用取模运算判断队满和队空。
            二叉树的中序遍历顺序是左子树、根节点、右子树，二叉搜索树的中序遍历可以得到有序序列。
            完全二叉树按层序编号时，节点 i 的左孩子是 2i，右孩子是 2i+1。
            图可以用邻接矩阵或邻接表存储，邻接表适合稀疏图。
            散列表处理冲突的常用方法包括开放定址法和链地址法。
            快速排序平均时间复杂度是 O(n log n)，最坏情况是 O(n^2)，并且是不稳定排序。
            归并排序的时间复杂度是 O(n log n)，并且是稳定排序。
        """.trimIndent()
    }

    private data class Snapshot(
        val targets: List<ExamTarget>,
        val notes: List<NoteOption>,
        val cards: List<KnowledgeCard>,
        val selectedTarget: ExamTarget?,
        val spirit: SpiritState,
    )
}
