package com.poxiao.app.zhijing.platform.backup

/**
 * 备份业务校验。
 *
 * 校验在写数据库之前完成，覆盖数据库约束在 SQLite 层才会暴露的问题：
 * - 单列主键重复（cards/questions/.../papers）；
 * - 复合主键重复（pap_tag_cards / pap_question_tags）；
 * - 唯一索引冲突（pap_papers.fileHash、pap_questions(paperId, number)、
 *   pap_tags(courseName, name)、pap_mock_answers(attemptId, questionId)）；
 * - 空 id；
 * - 真题库内部悬空外键（Restore 后会触发 FK 失败或产生孤儿数据）。
 *
 * 不校验跨域的软引用（例如 answers.cardId → zj_cards.id）：
 * 这些关系在既有 Room 表结构里本来就没有外键，历史数据可能先删卡后保留日志，
 * 强行拒绝会让合法的旧备份无法恢复。
 */
object ZhijingBackupValidator {

    private const val MAX_REPORTED_ISSUES = 50

    fun validate(snapshot: ZhijingBackupSnapshot) {
        val issues = mutableListOf<String>()

        checkIds(issues, "考试目标", snapshot.targets) { it.id }
        checkIds(issues, "考点", snapshot.examPoints) { it.id }
        checkIds(issues, "知识卡", snapshot.cards) { it.id }
        checkIds(issues, "题目", snapshot.questions) { it.id }
        checkIds(issues, "记忆状态", snapshot.memoryStates) { it.cardId }
        checkIds(issues, "作答记录", snapshot.answers) { it.id }
        checkIds(issues, "计划项", snapshot.planItems) { it.id }
        checkIds(issues, "复习日志", snapshot.reviewLogs) { it.id }
        checkIds(issues, "计划 v2", snapshot.planV2) { it.id }
        checkIds(issues, "真题试卷", snapshot.papers) { it.id }
        checkIds(issues, "真题题目", snapshot.paperQuestions) { it.id }
        checkIds(issues, "考点标签", snapshot.paperTags) { it.id }
        checkIds(issues, "模拟卷", snapshot.mockPapers) { it.id }
        checkIds(issues, "模拟作答", snapshot.mockAttempts) { it.id }
        checkIds(issues, "模拟答案", snapshot.mockAnswers) { it.id }
        checkIds(issues, "导入作业", snapshot.importJobs) { it.id }

        // 单列主键 / 单列唯一键
        checkUnique(issues, "考试目标 id", snapshot.targets) { it.id }
        checkUnique(issues, "考点 id", snapshot.examPoints) { it.id }
        checkUnique(issues, "知识卡 id", snapshot.cards) { it.id }
        checkUnique(issues, "题目 id", snapshot.questions) { it.id }
        checkUnique(issues, "记忆状态 cardId", snapshot.memoryStates) { it.cardId }
        checkUnique(issues, "作答记录 id", snapshot.answers) { it.id }
        checkUnique(issues, "计划项 id", snapshot.planItems) { it.id }
        checkUnique(issues, "复习日志 id", snapshot.reviewLogs) { it.id }
        checkUnique(issues, "计划 v2 id", snapshot.planV2) { it.id }
        checkUnique(issues, "真题试卷 id", snapshot.papers) { it.id }
        checkUnique(issues, "真题题目 id", snapshot.paperQuestions) { it.id }
        checkUnique(issues, "考点标签 id", snapshot.paperTags) { it.id }
        checkUnique(issues, "模拟卷 id", snapshot.mockPapers) { it.id }
        checkUnique(issues, "模拟作答 id", snapshot.mockAttempts) { it.id }
        checkUnique(issues, "模拟答案 id", snapshot.mockAnswers) { it.id }
        checkUnique(issues, "导入作业 id", snapshot.importJobs) { it.id }
        checkUnique(issues, "真题试卷 fileHash", snapshot.papers.mapNotNull { it.fileHash }) { it }
        checkUnique(issues, "考点标签 (courseName, name)", snapshot.paperTags) {
            "${it.courseName}\u0000${it.name}"
        }
        checkUnique(issues, "拖拽审计 (targetId, sourceId, sequence)", snapshot.planOverrides) {
            "${it.targetId}\u0000${it.sourceId}\u0000${it.sequence}"
        }

        // 复合主键 / 复合唯一索引
        checkUnique(issues, "标签-卡片关联 (tagId, cardId)", snapshot.paperTagCards) {
            "${it.tagId}\u0000${it.cardId}"
        }
        checkUnique(issues, "题目-标签关联 (questionId, tagId)", snapshot.paperQuestionTags) {
            "${it.questionId}\u0000${it.tagId}"
        }
        checkUnique(issues, "真题题目 (paperId, number)", snapshot.paperQuestions) {
            "${it.paperId}\u0000${it.number}"
        }
        checkUnique(issues, "模拟答案 (attemptId, questionId)", snapshot.mockAnswers) {
            "${it.attemptId}\u0000${it.questionId}"
        }

        snapshot.paperQuestions.forEach { question ->
            if (question.number < 1) {
                issues += "真题题目 ${question.id} 的 number 必须 >= 1"
            }
        }

        // 真题库外键：Room 建表时声明了 ON DELETE CASCADE，恢复必须保持父子闭合。
        val paperIds = snapshot.papers.mapTo(HashSet()) { it.id }
        snapshot.paperQuestions.forEach { question ->
            if (question.paperId !in paperIds) {
                issues += "真题题目 ${question.id} 指向不存在的试卷 ${question.paperId}"
            }
        }

        val tagIds = snapshot.paperTags.mapTo(HashSet()) { it.id }
        val questionIds = snapshot.paperQuestions.mapTo(HashSet()) { it.id }
        val mockPaperIds = snapshot.mockPapers.mapTo(HashSet()) { it.id }
        val attemptIds = snapshot.mockAttempts.mapTo(HashSet()) { it.id }

        snapshot.paperTagCards.forEach { link ->
            if (link.tagId !in tagIds) {
                issues += "标签-卡片关联 ${link.tagId}/${link.cardId} 指向不存在的标签 ${link.tagId}"
            }
        }
        snapshot.paperQuestionTags.forEach { link ->
            if (link.questionId !in questionIds) {
                issues += "题目-标签关联 ${link.questionId}/${link.tagId} 指向不存在的题目 ${link.questionId}"
            }
            if (link.tagId !in tagIds) {
                issues += "题目-标签关联 ${link.questionId}/${link.tagId} 指向不存在的标签 ${link.tagId}"
            }
        }
        snapshot.mockAttempts.forEach { attempt ->
            if (attempt.mockPaperId !in mockPaperIds) {
                issues += "模拟作答 ${attempt.id} 指向不存在的模拟卷 ${attempt.mockPaperId}"
            }
        }
        snapshot.mockAnswers.forEach { answer ->
            if (answer.attemptId !in attemptIds) {
                issues += "模拟答案 ${answer.id} 指向不存在的模拟作答 ${answer.attemptId}"
            }
            if (answer.questionId !in questionIds) {
                issues += "模拟答案 ${answer.id} 指向不存在的真题题目 ${answer.questionId}"
            }
        }

        if (issues.isNotEmpty()) {
            throw ZhijingBackupException.InvalidPayload(issues.take(MAX_REPORTED_ISSUES))
        }
    }

    private fun <T> checkIds(
        issues: MutableList<String>,
        label: String,
        items: List<T>,
        idOf: (T) -> String,
    ) {
        items.forEachIndexed { index, item ->
            if (idOf(item).isBlank()) {
                issues += "$label 第 ${index + 1} 条记录的 id 为空"
            }
        }
    }

    private fun <T> checkUnique(
        issues: MutableList<String>,
        label: String,
        items: List<T>,
        keyOf: (T) -> String,
    ) {
        val seen = HashSet<String>()
        val duplicates = LinkedHashSet<String>()
        items.forEach { item ->
            val key = keyOf(item)
            if (!seen.add(key)) duplicates += key
        }
        if (duplicates.isNotEmpty()) {
            val shown = duplicates.take(10).joinToString("、") { it.replace('\u0000', '/') }
            val suffix = if (duplicates.size > 10) " 等 ${duplicates.size} 组" else ""
            issues += "$label 重复：$shown$suffix"
        }
    }
}
