# 南工破晓 · 知径数据字典（zhijing.db）

> 数据库：`zhijing.db`，Room 版本 **2**，共 **19 张表**。
> 导出的 schema：`app/schemas/com.poxiao.app.zhijing.data.local.ZhijingDatabase/2.json`。
> 本文由 schema 2.json 与实体源码核对生成；字段顺序与 schema 一致。

## 1. 通用约定

| 约定 | 说明 |
| --- | --- |
| 枚举 | 一律以 `TEXT` 存枚举名，读取时容错回退默认值 |
| 日期 | `*EpochDay` 为 `LocalDate.toEpochDay()`（Long） |
| 时间 | `createdAt` / `dueAt` / `reviewedAt` 等为 epoch millis（Long） |
| 布尔 | SQLite 以 `INTEGER` 0/1 存储，Room 映射为 `Boolean` |
| JSON 列 | `tagsJson` / `optionsJson` / `*Json` 存字符串，不是 SQLite JSON 类型 |
| 主库边界 | 本库不含笔记正文；`noteId`、`cardId` 等是软引用，不建跨库外键 |
| 备份 | 19 张表全部进入 `ZhijingBackupService` 的 JSON 备份；`rowId` 不导出 |

## 2. 表清单

| # | 表 | 用途 |
| ---: | --- | --- |
| 1 | `zj_cards` | 知识卡：从笔记抽取的最小复习单元。 |
| 2 | `zj_questions` | 题目：可判分、可在原文定位；未通过校验的题不进入学习队列。 |
| 3 | `zj_memory` | FSRS 风格记忆状态（DSR 三参数），一卡一行。 |
| 4 | `zj_exam_targets` | 考试目标：用户输入考试日期后倒排计划。 |
| 5 | `zj_exam_points` | 真题考点映射：只存考点信息，不存题面/答案。 |
| 6 | `zj_answers` | 作答记录：用于掌握度与证据链。 |
| 7 | `zj_plan` | 旧版计划项（v1），与 plan v2 并存。 |
| 8 | `zj_review_logs` | 只追加复习日志：记忆引擎的事实源，可重放出状态。 |
| 9 | `zj_plan_v2` | 计划 v2：真实时间片、锁定、来源、稳定 id。 |
| 10 | `zj_plan_overrides` | 拖拽/移动审计：支持“撤销最近一次”。 |
| 11 | `pap_papers` | 真题试卷元数据。 |
| 12 | `pap_questions` | 真题题目；随试卷 CASCADE 删除。 |
| 13 | `pap_tags` | 考纲考点标签；同课程下名称唯一。 |
| 14 | `pap_tag_cards` | 考点标签 ↔ 知识卡关联。 |
| 15 | `pap_question_tags` | 真题题目 ↔ 考点标签标注。 |
| 16 | `pap_mock_papers` | 模拟卷组卷结果。 |
| 17 | `pap_mock_attempts` | 一次模拟作答。 |
| 18 | `pap_mock_answers` | 模拟作答的逐题答案。 |
| 19 | `pap_import_jobs` | Markdown/PDF 导入作业审计。 |

## 3. 表结构

### 3.1 `zj_cards`

知识卡：从笔记抽取的最小复习单元。

- **主键**：`id`
- **索引**：`index_zj_cards_noteId`, `index_zj_cards_courseName`, `index_zj_cards_createdAt`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 稳定卡片 id（UUID/业务生成），跨表引用与备份主键 |
| `noteId` | TEXT | 否 | 主库笔记 id 的软引用；不建跨库外键 |
| `courseName` | TEXT | 否 | 课程名，用于排程与展示 |
| `chapter` | TEXT | 是 | 章节，可为空 |
| `title` | TEXT | 否 | 卡片标题 |
| `summary` | TEXT | 否 | 一句话摘要 |
| `sourceExcerpt` | TEXT | 否 | 原文摘录，必须能在笔记中定位 |
| `sourceStart` | INTEGER | 否 | 原文起始字符偏移 |
| `sourceEnd` | INTEGER | 否 | 原文结束字符偏移（>= start） |
| `importance` | INTEGER | 否 | 重要度 1=了解 2=理解 3=掌握 |
| `difficulty` | INTEGER | 否 | 难度 1=易 … 5=难 |
| `tagsJson` | TEXT | 否 | 标签 JSON 数组字符串 |
| `createdAt` | INTEGER | 否 | 创建时间（epoch millis） |

### 3.2 `zj_questions`

题目：可判分、可在原文定位；未通过校验的题不进入学习队列。

- **主键**：`id`
- **索引**：`index_zj_questions_cardId`, `index_zj_questions_type`, `index_zj_questions_verified`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 题目 id |
| `cardId` | TEXT | 否 | 所属知识卡 id |
| `type` | TEXT | 否 | CLOZE / SINGLE_CHOICE / TRUE_FALSE |
| `stem` | TEXT | 否 | 题干 |
| `answer` | TEXT | 否 | 可判分答案 |
| `optionsJson` | TEXT | 否 | 选项 JSON 数组字符串 |
| `explanation` | TEXT | 否 | 解析 |
| `sourceExcerpt` | TEXT | 否 | 题目对应的原文出处 |
| `difficulty` | INTEGER | 否 | 题目难度 1..5 |
| `verified` | INTEGER | 否 | 是否通过校验；0/1 |
| `generator` | TEXT | 否 | 生成器标识，如 rule-v1 |
| `createdAt` | INTEGER | 否 | 创建时间（epoch millis） |

### 3.3 `zj_memory`

FSRS 风格记忆状态（DSR 三参数），一卡一行。

- **主键**：`cardId`
- **索引**：`index_zj_memory_dueAt`, `index_zj_memory_mastery`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `cardId` | TEXT | 否 | 知识卡 id（主键，一卡一状态） |
| `stability` | REAL | 否 | 记忆稳定度（天） |
| `difficulty` | REAL | 否 | FSRS 难度 1..10 |
| `dueAt` | INTEGER | 否 | 下次到期时间（epoch millis） |
| `lastReviewAt` | INTEGER | 是 | 上次复习时间，可为空 |
| `reps` | INTEGER | 否 | 累计复习次数 |
| `lapses` | INTEGER | 否 | 遗忘/失败次数 |
| `mastery` | REAL | 否 | 掌握度 0..1 |
| `updatedAt` | INTEGER | 否 | 状态更新时间 |

### 3.4 `zj_exam_targets`

考试目标：用户输入考试日期后倒排计划。

- **主键**：`id`
- **索引**：`index_zj_exam_targets_examDateEpochDay`, `index_zj_exam_targets_courseName`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 考试目标 id |
| `title` | TEXT | 否 | 考试名称，如“数据结构期末” |
| `courseName` | TEXT | 否 | 课程名 |
| `examDateEpochDay` | INTEGER | 否 | 考试日期（epoch day） |
| `dailyMinutes` | INTEGER | 否 | 每日预算分钟，5..240 |
| `sourceEventId` | TEXT | 是 | 来自课表/日程的事件 id，可为空 |
| `createdAt` | INTEGER | 否 | 创建时间 |

### 3.5 `zj_exam_points`

真题考点映射：只存考点信息，不存题面/答案。

- **主键**：`id`
- **索引**：`index_zj_exam_points_examTargetId`, `index_zj_exam_points_cardId`, `index_zj_exam_points_year`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 考点映射 id |
| `examTargetId` | TEXT | 否 | 所属考试目标 id（软引用） |
| `year` | INTEGER | 否 | 真题年份，1980..2100 |
| `courseName` | TEXT | 否 | 课程名 |
| `cardId` | TEXT | 是 | 映射到的知识卡 id，可为空 |
| `weight` | REAL | 否 | 考纲权重，>0；1.0 普通、1.5 高频、2.0 必考 |
| `sourceType` | TEXT | 否 | PUBLIC / AUTHORIZED / SELF_BUILT |
| `sourceRef` | TEXT | 否 | 来源说明；不存题面与答案 |

### 3.6 `zj_answers`

作答记录：用于掌握度与证据链。

- **主键**：`id`
- **索引**：`index_zj_answers_cardId`, `index_zj_answers_questionId`, `index_zj_answers_answeredAt`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 作答记录 id |
| `questionId` | TEXT | 否 | 题目 id |
| `cardId` | TEXT | 否 | 知识卡 id |
| `grade` | INTEGER | 否 | 评分 1=AGAIN 2=HARD 3=GOOD 4=EASY |
| `correct` | INTEGER | 否 | 是否判对；0/1 |
| `latencyMs` | INTEGER | 否 | 作答耗时（毫秒） |
| `answeredAt` | INTEGER | 否 | 作答时间（epoch millis） |

### 3.7 `zj_plan`

旧版计划项（v1），与 plan v2 并存。

- **主键**：`id`
- **索引**：`index_zj_plan_planDateEpochDay`, `index_zj_plan_cardId`, `index_zj_plan_status`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 旧版计划项 id |
| `planDateEpochDay` | INTEGER | 否 | 计划日期（epoch day） |
| `cardId` | TEXT | 否 | 知识卡 id |
| `questionId` | TEXT | 是 | 题目 id，可为空 |
| `kind` | TEXT | 否 | REVIEW / PRACTICE / EXAM_SIM |
| `minutes` | INTEGER | 否 | 预计分钟，1..120 |
| `priority` | REAL | 否 | 排序优先级 |
| `reason` | TEXT | 否 | 给用户看的原因文案 |
| `status` | TEXT | 否 | PENDING / DONE / SKIPPED |

### 3.8 `zj_review_logs`

只追加复习日志：记忆引擎的事实源，可重放出状态。

- **主键**：`id`
- **索引**：`index_zj_review_logs_cardId`, `index_zj_review_logs_reviewedAt`, `index_zj_review_logs_cardId_reviewedAt`, `index_zj_review_logs_schedulerVersion`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 复习日志 id（只追加，不允许改单条） |
| `cardId` | TEXT | 否 | 知识卡 id；卡删除后日志仍保留 |
| `rating` | INTEGER | 否 | 评分 1..4 |
| `stateBefore` | TEXT | 否 | 复习前阶段：new/learning/review/relearning |
| `stabilityBefore` | REAL | 否 | 复习前稳定度 |
| `difficultyBefore` | REAL | 否 | 复习前难度 |
| `elapsedDays` | REAL | 否 | 距上次复习的实际天数 |
| `scheduledDays` | INTEGER | 否 | 本次安排间隔（天） |
| `stateAfter` | TEXT | 否 | 复习后阶段 |
| `stabilityAfter` | REAL | 否 | 复习后稳定度 |
| `difficultyAfter` | REAL | 否 | 复习后难度 |
| `schedulerVersion` | TEXT | 否 | 调度器版本，如 fsrs6-v1 |
| `reviewedAt` | INTEGER | 否 | 复习时间（epoch millis） |
| `latencyMs` | INTEGER | 否 | 作答耗时（毫秒） |
| `sameDay` | INTEGER | 否 | 是否 24 小时内重复复习；0/1 |

### 3.9 `zj_plan_v2`

计划 v2：真实时间片、锁定、来源、稳定 id。

- **主键**：`id`
- **索引**：`index_zj_plan_v2_targetId_planDateEpochDay`, `index_zj_plan_v2_planDateEpochDay`, `index_zj_plan_v2_sourceId`, `index_zj_plan_v2_locked`, `index_zj_plan_v2_status`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 稳定 id：plan-{targetId}-{sourceId} |
| `targetId` | TEXT | 否 | 考试目标 id |
| `sourceId` | TEXT | 否 | 来源卡/题 id |
| `planDateEpochDay` | INTEGER | 否 | 计划日期（epoch day） |
| `startMinute` | INTEGER | 否 | 当天开始分钟，0..1439 |
| `endMinute` | INTEGER | 否 | 当天结束分钟，半开区间，start+1..1440 |
| `locked` | INTEGER | 否 | 是否锁定；0/1 |
| `sourceType` | TEXT | 否 | AUTO / MANUAL |
| `originDateEpochDay` | INTEGER | 否 | 首次被安排的日期，用于撤销/统计 |
| `sortKey` | INTEGER | 否 | 同日排序键 |
| `courseName` | TEXT | 否 | 课程名 |
| `kind` | TEXT | 否 | REVIEW / PRACTICE / EXAM_SIM |
| `status` | TEXT | 否 | PENDING / DONE / SKIPPED |
| `reason` | TEXT | 否 | 安排原因 |
| `priority` | REAL | 否 | 优先级 |

### 3.10 `zj_plan_overrides`

拖拽/移动审计：支持“撤销最近一次”。

- **主键**：`rowId`（自增）
- **索引**：`index_zj_plan_overrides_targetId_sourceId`, `index_zj_plan_overrides_undoneAt`, `index_zj_plan_overrides_sequence`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `rowId` | INTEGER | 否 | 自增行号，仅用于 DAO 撤销/清理 |
| `targetId` | TEXT | 否 | 考试目标 id |
| `sourceId` | TEXT | 否 | 来源卡/题 id |
| `fromDateEpochDay` | INTEGER | 否 | 移动前日期 |
| `toDateEpochDay` | INTEGER | 否 | 移动后日期 |
| `fromStartMinute` | INTEGER | 否 | 移动前开始分钟 |
| `toStartMinute` | INTEGER | 否 | 移动后开始分钟 |
| `sequence` | INTEGER | 否 | 单调递增序号，用于撤销最近一次 |
| `undoneAt` | INTEGER | 是 | 撤销时间；为空表示仍生效 |

### 3.11 `pap_papers`

真题试卷元数据。

- **主键**：`id`
- **索引**：`index_pap_papers_fileHash`, `index_pap_papers_courseName`, `index_pap_papers_year`, `index_pap_papers_parseStatus`, `index_pap_papers_createdAt`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 试卷 id |
| `title` | TEXT | 否 | 试卷标题 |
| `courseName` | TEXT | 否 | 课程名 |
| `year` | INTEGER | 是 | 年份，可为空 |
| `examType` | TEXT | 否 | FINAL / MIDTERM / QUIZ 等 |
| `sourceType` | TEXT | 否 | PUBLIC / AUTHORIZED / SELF_BUILT |
| `license` | TEXT | 否 | 授权/许可说明 |
| `sourceUrl` | TEXT | 否 | 来源地址 |
| `fileHash` | TEXT | 是 | 文件内容哈希，非空时唯一；重复导入幂等 |
| `parseStatus` | TEXT | 否 | PENDING / PARSED / PARTIAL / FAILED / UNSUPPORTED |
| `parseError` | TEXT | 是 | 解析错误/警告，可为空 |
| `parserVersion` | TEXT | 否 | 解析器版本 |
| `assetPath` | TEXT | 否 | 本地资产路径 |
| `createdAt` | INTEGER | 否 | 创建时间 |
| `updatedAt` | INTEGER | 否 | 更新时间 |

### 3.12 `pap_questions`

真题题目；随试卷 CASCADE 删除。

- **主键**：`id`
- **索引**：`index_pap_questions_paperId_number`, `index_pap_questions_type`, `index_pap_questions_reviewStatus`, `index_pap_questions_duplicateOf`, `index_pap_questions_cardId`
- **外键**：`paperId` → `pap_papers.id`，ON DELETE CASCADE

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 题目 id |
| `paperId` | TEXT | 否 | 所属试卷 id；外键 CASCADE |
| `number` | INTEGER | 否 | 卷内全局序号，>=1；与 paperId 唯一 |
| `originalNumber` | INTEGER | 否 | 原卷题号 |
| `type` | TEXT | 否 | SINGLE_CHOICE / MULTIPLE_CHOICE / TRUE_FALSE / FILL_BLANK / SHORT_ANSWER ... |
| `stem` | TEXT | 否 | 题干 |
| `optionsJson` | TEXT | 否 | 选项 JSON 数组 |
| `answer` | TEXT | 否 | 标准答案 |
| `acceptedAnswersJson` | TEXT | 否 | 可接受答案 JSON 数组 |
| `blankCount` | INTEGER | 否 | 填空题空数 |
| `explanation` | TEXT | 否 | 解析 |
| `score` | REAL | 否 | 分值 |
| `section` | TEXT | 否 | 题型段落，如“选择题” |
| `reviewStatus` | TEXT | 否 | PENDING / APPROVED / REJECTED |
| `gradingMode` | TEXT | 否 | EXACT / MANUAL / NORMALIZED 等 |
| `parseWarningsJson` | TEXT | 否 | 解析警告 JSON 数组 |
| `cardId` | TEXT | 是 | 关联知识卡 id，可为空 |
| `page` | INTEGER | 是 | 原卷页码，可为空 |
| `bboxJson` | TEXT | 是 | 原卷坐标框 JSON，可为空 |
| `verified` | INTEGER | 否 | 是否人工/规则校验；0/1 |
| `duplicateOf` | TEXT | 是 | 重复题目指向的题目 id，可为空 |
| `difficulty` | INTEGER | 否 | 难度 1..5 |
| `createdAt` | INTEGER | 否 | 创建时间 |

### 3.13 `pap_tags`

考纲考点标签；同课程下名称唯一。

- **主键**：`id`
- **索引**：`index_pap_tags_courseName_name`, `index_pap_tags_courseName`, `index_pap_tags_chapter`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 考点标签 id |
| `courseName` | TEXT | 否 | 课程名 |
| `chapter` | TEXT | 否 | 章节 |
| `name` | TEXT | 否 | 考点名；与课程组合唯一 |
| `aliasesJson` | TEXT | 否 | 别名 JSON 数组 |
| `weight` | REAL | 否 | 考点权重 |
| `syllabusRef` | TEXT | 否 | 考纲条目引用 |
| `createdAt` | INTEGER | 否 | 创建时间 |

### 3.14 `pap_tag_cards`

考点标签 ↔ 知识卡关联。

- **主键**：`tagId`, `cardId`
- **索引**：`index_pap_tag_cards_tagId`, `index_pap_tag_cards_cardId`
- **外键**：`tagId` → `pap_tags.id`，ON DELETE CASCADE

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `tagId` | TEXT | 否 | 考点标签 id；外键 CASCADE |
| `cardId` | TEXT | 否 | 知识卡 id（软引用） |
| `weight` | REAL | 否 | 关联权重 |
| `mastery` | REAL | 是 | 该考点掌握度，可为空 |

### 3.15 `pap_question_tags`

真题题目 ↔ 考点标签标注。

- **主键**：`questionId`, `tagId`
- **索引**：`index_pap_question_tags_questionId`, `index_pap_question_tags_tagId`
- **外键**：`questionId` → `pap_questions.id`，ON DELETE CASCADE；`tagId` → `pap_tags.id`，ON DELETE CASCADE

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `questionId` | TEXT | 否 | 真题题目 id；外键 CASCADE |
| `tagId` | TEXT | 否 | 考点标签 id；外键 CASCADE |
| `confidence` | REAL | 否 | 标注置信度 0..1 |
| `source` | TEXT | 否 | MANUAL / RULE / MODEL 等 |

### 3.16 `pap_mock_papers`

模拟卷组卷结果。

- **主键**：`id`
- **索引**：`index_pap_mock_papers_courseName`, `index_pap_mock_papers_createdAt`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 模拟卷 id |
| `title` | TEXT | 否 | 模拟卷标题 |
| `courseName` | TEXT | 否 | 课程名 |
| `questionIdsJson` | TEXT | 否 | 组卷题目 id JSON 数组 |
| `totalScore` | REAL | 否 | 总分 |
| `durationMinutes` | INTEGER | 否 | 建议时长（分钟） |
| `seed` | INTEGER | 否 | 组卷随机种子 |
| `createdAt` | INTEGER | 否 | 创建时间 |

### 3.17 `pap_mock_attempts`

一次模拟作答。

- **主键**：`id`
- **索引**：`index_pap_mock_attempts_mockPaperId`, `index_pap_mock_attempts_startedAt`
- **外键**：`mockPaperId` → `pap_mock_papers.id`，ON DELETE CASCADE

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 模拟作答 id |
| `mockPaperId` | TEXT | 否 | 模拟卷 id；外键 CASCADE |
| `startedAt` | INTEGER | 否 | 开始时间 |
| `submittedAt` | INTEGER | 是 | 提交时间，可为空 |
| `objectiveScore` | REAL | 否 | 客观题得分 |
| `totalScore` | REAL | 否 | 总分 |
| `manualPending` | INTEGER | 否 | 待人工批改数 |

### 3.18 `pap_mock_answers`

模拟作答的逐题答案。

- **主键**：`id`
- **索引**：`index_pap_mock_answers_attemptId_questionId`, `index_pap_mock_answers_questionId`
- **外键**：`attemptId` → `pap_mock_attempts.id`，ON DELETE CASCADE；`questionId` → `pap_questions.id`，ON DELETE CASCADE

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 模拟答案 id |
| `attemptId` | TEXT | 否 | 模拟作答 id；外键 CASCADE |
| `questionId` | TEXT | 否 | 真题题目 id；外键 CASCADE |
| `userAnswer` | TEXT | 否 | 用户答案 |
| `awardedScore` | REAL | 否 | 得分 |
| `correct` | INTEGER | 是 | 是否正确；可为空（待人工） |
| `gradingMode` | TEXT | 否 | 判分模式 |
| `answeredAt` | INTEGER | 否 | 作答时间 |

### 3.19 `pap_import_jobs`

Markdown/PDF 导入作业审计。

- **主键**：`id`
- **索引**：`index_pap_import_jobs_fileHash`, `index_pap_import_jobs_paperId`, `index_pap_import_jobs_status`, `index_pap_import_jobs_createdAt`
- **外键**：无

| 列 | 类型 | 允许 NULL | 说明 |
| --- | --- | :---: | --- |
| `id` | TEXT | 否 | 导入作业 id |
| `fileName` | TEXT | 否 | 文件名 |
| `sourcePath` | TEXT | 否 | 源路径 |
| `fileHash` | TEXT | 否 | 文件哈希 |
| `parserVersion` | TEXT | 否 | 解析器版本 |
| `status` | TEXT | 否 | PENDING / RUNNING / SUCCEEDED / FAILED / SKIPPED |
| `paperId` | TEXT | 是 | 生成的试卷 id，可为空 |
| `questionCount` | INTEGER | 否 | 题目数 |
| `message` | TEXT | 否 | 结果消息 |
| `createdAt` | INTEGER | 否 | 创建时间 |
| `finishedAt` | INTEGER | 是 | 完成时间，可为空 |

## 4. 备份 JSON 字段映射

`ZhijingBackupService` 生成的 JSON（schema 2）顶层字段：

| JSON 字段 | 对应表 | 说明 |
| --- | --- | --- |
| `format` | — | 固定 `zhijing-backup`；schema 1 旧备份没有该字段 |
| `schema` | — | 1 或 2；大于 2 拒绝恢复 |
| `appVersion` | — | 写入方版本元信息，不参与恢复 |
| `exportedAt` | — | 导出时间 epoch millis |
| `counts` | — | 各表行数摘要；恢复时忽略 |
| `targets` | zj_exam_targets |  |
| `points` | zj_exam_points | 兼容 v1 字段名 |
| `cards` | zj_cards |  |
| `questions` | zj_questions |  |
| `memory` | zj_memory | 兼容 v1 字段名 |
| `answers` | zj_answers |  |
| `plan` | zj_plan | 旧版计划 |
| `reviewLogs` | zj_review_logs | v2 新增 |
| `planV2` | zj_plan_v2 | v2 新增 |
| `planOverrides` | zj_plan_overrides | v2 新增；不含自增 rowId |
| `papers` | pap_papers | v2 新增 |
| `paperQuestions` | pap_questions | v2 新增 |
| `paperTags` | pap_tags | v2 新增 |
| `paperTagCards` | pap_tag_cards | v2 新增 |
| `paperQuestionTags` | pap_question_tags | v2 新增 |
| `mockPapers` | pap_mock_papers | v2 新增 |
| `mockAttempts` | pap_mock_attempts | v2 新增 |
| `mockAnswers` | pap_mock_answers | v2 新增 |
| `importJobs` | pap_import_jobs | v2 新增 |

## 5. 恢复校验规则

恢复前 `ZhijingBackupValidator` 会拒绝：

1. 单列主键重复：cards / questions / targets / points / answers / plan / reviewLogs / planV2 / papers / paperQuestions / paperTags / mockPapers / mockAttempts / mockAnswers / importJobs；
2. 复合键重复：`pap_tag_cards(tagId, cardId)`、`pap_question_tags(questionId, tagId)`、`pap_questions(paperId, number)`、`pap_mock_answers(attemptId, questionId)`；
3. 唯一索引冲突：`pap_papers.fileHash`（非空时）、`pap_tags(courseName, name)`、拖拽审计 `(targetId, sourceId, sequence)`；
4. 空 id；
5. 真题库悬空外键：题目→试卷、标签关联→标签/题目、模拟答案→模拟作答/题目。

恢复是**全量替换**：先清空 19 张表，再按父子顺序写入。任一步失败由 Room 事务整体回滚。

## 6. 不属于本库的数据

- 主库 `AppDatabase`：课程笔记、分组、附件、笔记闯关、首页偏好等；
- 主库 `noteId` 对应的笔记正文与附件文件；
- `SecurePrefs` 中的凭据与 AI Provider 密钥；
- 教师端 `backend/data/poxiao.db`（租户、班级、每日汇总、会话、审计）。
