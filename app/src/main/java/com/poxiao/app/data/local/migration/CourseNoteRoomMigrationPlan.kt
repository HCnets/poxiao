package com.poxiao.app.data.local.migration

/**
 * CourseNoteStore → Room 迁移计划。
 *
 * v1.31.0 Forge 批次 B1（当前）：
 * - CourseNoteRoomMigrator 已实现：一次性迁移 SP notes_v1 → Room
 * - CourseNoteStore 已改造：
 *   - loadNotes()：首次调用时自动迁移 → Room 读取 → SP 降级
 *   - saveNotes()：双写（SP + Room）
 * - 迁移标识：SharedPreferences("course_notes") / room_migrated_v1
 * - tags / knowledgePoints 已通过 NoteEntity.tagsJson / knowledgePointsJson 内联 JSON 字符串保留（B1-FIX-01）
 * - 后续 B2 可拆为独立标签表 / NoteKnowledgePointEntity
 * - 附件元数据已迁移，文件不移动
 *
 * ── 迁移范围 ──
 * 将当前 SharedPreferences("course_notes") / notes_v1 中的笔记数据
 * 迁移到 Room 数据库 poxiao_forge.db 的 notes / note_attachments 表。
 *
 * ── 迁移步骤 ──
 *
 * 阶段 1 — 双写（Room + SP 同时写入）✅ B1 已完成
 * - CourseNoteStore.saveNotes() 同时写入 SP + Room
 * - CourseNoteStore.loadNotes() 优先从 Room 读取
 * - migrateAllFromSP() → CourseNoteRoomMigrator.runOnce()
 * - 迁移标识：room_migrated_v1
 * - 不删除 SP，确保降级可用
 *
 * 阶段 2 — Room 主存储（B2 目标）
 * - NoteEntity.tagsJson / knowledgePointsJson 拆为独立标签表 / NoteKnowledgePointEntity
 * - 置顶/收藏/归档 UI 入口
 * - Room 读取出错时降级到 SP，后台重建 Room
 *
 * 阶段 3 — 清理（B3 目标）
 * - 移除 CourseNoteStore 的 SP 读写
 * - CourseNoteStore 简化为 ForgeNoteRepository 的一层缓存封装
 * - 可删除 SharedPreferences("course_notes")（建议在 SP 确认无读取后延迟一个版本）
 *
 * ── 字段映射（SP → Room）──
 * id               → NoteEntity.id（✅）
 * courseName       → NoteEntity.courseName（✅）
 * title            → NoteEntity.title（✅）
 * content          → NoteEntity.content（✅）
 * teacher          → NoteEntity.teacher（✅）
 * classroom        → NoteEntity.classroom（✅）
 * courseLabel      → NoteEntity.courseLabel（✅）
 * tags             → NoteEntity.tagsJson（JSON 数组内联，✅ B1-FIX-01）
 * knowledgePoints  → NoteEntity.knowledgePointsJson（JSON 数组内联，✅ B1-FIX-01）
 * attachments      → NoteAttachmentEntity（✅）
 * createdAt        → NoteEntity.createdAt（✅）
 * updatedAt        → NoteEntity.updatedAt（✅）
 *
 * ── 附件迁移 ──
 * 现有路径：filesDir/course_note_assets/{noteId}/{fileId}/{fileName}
 * Room 保存 relativePath：course_note_assets/{noteId}/{fileId}/{fileName}
 * 路径格式不变，已有附件可直接访问。
 * 附件文件不拷贝，只迁移元数据（✅ B1 已实现）
 *
 * ── 失败处理 ──
 * - 迁移中途崩溃：启动时检查迁移标识，未完成则重新执行
 * - 迁移前备份到 SP key "notes_v1_backup"（保留一个版本）
 * - 附件文件不拷贝，只迁移元数据
 */
object CourseNoteRoomMigrationPlan {
    const val MIGRATION_DONE_KEY = "sp_to_room_done"
    const val BACKUP_KEY = "notes_v1_backup"

    /**
     * 描述迁移概述。
     */
    fun describePlan(): String = """
        CourseNoteStore → Room 迁移计划
        阶段1：双写（保留 SP + Room 同时写入）✅ B1 已完成
        阶段2：Room 主存储（tags/knowledgePoints/置顶/收藏/归档）⏳ B2
        阶段3：清理 SP ⏳ B3
        当前状态 B1：迁移兼容层已就绪，SP 数据完整保留。
    """.trimIndent()
}
