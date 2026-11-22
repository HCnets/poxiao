package com.poxiao.app.zhijing.data.import

import com.poxiao.app.zhijing.data.local.dao.PaperDao
import com.poxiao.app.zhijing.data.local.entity.ImportJobEntity
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.domain.paper.ImportJob
import com.poxiao.app.zhijing.domain.paper.KnowledgeTag
import com.poxiao.app.zhijing.domain.paper.PAPER_PARSER_VERSION
import com.poxiao.app.zhijing.domain.paper.Paper
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.ParseStatus

/**
 * 导入落库端口。
 *
 * 把"解析"和"持久化"解耦：
 * - 生产：`RoomPaperImportStore(PaperDao)`，带标签名去重与文件哈希幂等；
 * - 只持有 [PaperRepository] 的调用方：`RepositoryPaperImportStore`；
 * - 测试：内存 fake。
 */
interface PaperImportStore {

    /** 按文本哈希查重（同一份内容的不同文件字节视为同一卷）。 */
    suspend fun paperByTextHash(textHash: String): Paper?

    /** 按原文件 SHA-256 查最近一次作业（字节级幂等）。 */
    suspend fun jobByFileHash(fileHash: String): ImportJob?

    /** 原子性由实现决定；默认实现由仓储串行写入。 */
    suspend fun saveImport(result: ImportResult)

    /** 记录失败作业；默认 no-op。 */
    suspend fun recordJob(job: ImportJob) {}
}

sealed interface PaperImportOutcome {
    data class Imported(val result: ImportResult) : PaperImportOutcome

    data class Duplicate(
        val existingPaperId: String?,
        val existingJob: ImportJob?,
    ) : PaperImportOutcome

    data class Failed(
        val error: ImportError,
        val job: ImportJob,
    ) : PaperImportOutcome
}

/**
 * 完整导入服务：来源读取 → 哈希幂等 → 解析管线 → 落库。
 *
 * 幂等顺序：
 * 1. 原文件字节 SHA-256 命中最近一次成功作业 → Duplicate；
 * 2. 归一化文本 SHA-256 命中已有试卷 → Duplicate（防止同一内容不同编码的重复卷）；
 * 3. 失败作业不阻止重试（用户修好文件后可再次导入）。
 */
class PaperImportService(
    private val reader: PaperSourceReader = PaperSourceReader(),
    private val importer: PaperImporter = PaperImporter(),
) {

    suspend fun import(
        source: ImportSource,
        request: ImportRequest,
        store: PaperImportStore,
        now: Long = System.currentTimeMillis(),
    ): PaperImportOutcome {
        val fileName = request.fileName.ifBlank { source.fileName }
        val read = reader.read(source)
        if (read is PaperSourceReadResult.Failure) {
            val job = failedJob(fileName, source, read.error, now)
            runCatching { store.recordJob(job) }
            return PaperImportOutcome.Failed(read.error, job)
        }
        val document = (read as PaperSourceReadResult.Success).document

        // 字节级幂等
        store.jobByFileHash(document.sha256)
            ?.takeIf { it.status == ParseStatus.PARSED || it.status == ParseStatus.PARTIAL }
            ?.let { existing ->
                return PaperImportOutcome.Duplicate(existing.paperId, existing)
            }

        // 内容级幂等（同一文本不同文件）
        val textHash = Sha256.hex(PaperMarkup.normalizeText(document.text))
        store.paperByTextHash(textHash)?.let { paper ->
            return PaperImportOutcome.Duplicate(paper.id, null)
        }

        val result = importer.importSource(
            document = document,
            request = request.copy(
                fileName = fileName,
                now = now,
                sourceFileHash = document.sha256,
                autoTag = true,
            ),
        )
        store.saveImport(result)
        return PaperImportOutcome.Imported(result)
    }

    private fun failedJob(
        fileName: String,
        source: ImportSource,
        error: ImportError,
        now: Long,
    ): ImportJob = ImportJob(
        id = "job_failed_${(error.sha256.ifBlank { source.sha256() }).take(12)}_$now",
        fileName = fileName.ifBlank { "unknown" },
        sourcePath = source.assetPath,
        fileHash = error.sha256,
        parserVersion = PAPER_PARSER_VERSION,
        status = ParseStatus.FAILED,
        paperId = null,
        questionCount = 0,
        message = "${error.code.name.lowercase()}: ${error.message}",
        createdAt = now,
        finishedAt = now,
    )
}

/**
 * 基于 [PaperRepository] 的存储适配器。
 *
 * [tagLookup] 用于避免 `pap_tags(courseName,name)` 唯一索引冲突；不提供时按新标签写入。
 */
class RepositoryPaperImportStore(
    private val repository: PaperRepository,
    private val jobLookup: suspend (String) -> ImportJob? = { null },
    private val tagLookup: suspend (String, String) -> KnowledgeTag? = { _, _ -> null },
) : PaperImportStore {

    override suspend fun paperByTextHash(textHash: String): Paper? =
        repository.paperByHash(textHash)

    override suspend fun jobByFileHash(fileHash: String): ImportJob? = jobLookup(fileHash)

    override suspend fun saveImport(result: ImportResult) {
        val remap = LinkedHashMap<String, String>()
        val toUpsert = mutableListOf<KnowledgeTag>()
        for (tag in result.tags) {
            val existing = tagLookup(tag.courseName, tag.name)
            if (existing != null) {
                remap[tag.id] = existing.id
            } else {
                remap[tag.id] = tag.id
                toUpsert += tag
            }
        }
        if (toUpsert.isNotEmpty()) repository.upsertTags(toUpsert)
        val links = result.questionTags.mapNotNull { link ->
            remap[link.tagId]?.let { tagId -> link.copy(tagId = tagId) }
        }
        repository.saveImport(
            paper = result.paper,
            questions = result.questions,
            questionTags = links,
            job = result.importJob,
        )
    }

    override suspend fun recordJob(job: ImportJob) = repository.recordImportJob(job)
}

/**
 * Room 存储适配器。
 *
 * - 保存顺序：新标签 → 试卷 → 题目 → 题目标注 → 导入作业；
 * - 已存在的同名标签复用其 id，避免 `(courseName, name)` 唯一索引冲突；
 * - 幂等查询走 [PaperDao.paperByHash] 与 [PaperDao.importJobByHash]。
 */
class RoomPaperImportStore(
    private val dao: PaperDao,
) : PaperImportStore {

    private val repository = RoomPaperRepository(dao)

    override suspend fun paperByTextHash(textHash: String): Paper? =
        repository.paperByHash(textHash)

    override suspend fun jobByFileHash(fileHash: String): ImportJob? =
        dao.importJobByHash(fileHash)?.toImportJob()

    override suspend fun saveImport(result: ImportResult) {
        val remap = LinkedHashMap<String, String>()
        val toUpsert = mutableListOf<KnowledgeTag>()
        for (tag in result.tags) {
            val existing = dao.tagByName(tag.courseName, tag.name)
            if (existing != null) {
                remap[tag.id] = existing.id
            } else {
                remap[tag.id] = tag.id
                toUpsert += tag
            }
        }
        if (toUpsert.isNotEmpty()) repository.upsertTags(toUpsert)
        val links = result.questionTags.mapNotNull { link ->
            remap[link.tagId]?.let { tagId -> link.copy(tagId = tagId) }
        }
        repository.saveImport(
            paper = result.paper,
            questions = result.questions,
            questionTags = links,
            job = result.importJob,
        )
    }

    override suspend fun recordJob(job: ImportJob) = repository.recordImportJob(job)
}

private fun ImportJobEntity.toImportJob(): ImportJob = ImportJob(
    id = id,
    fileName = fileName,
    sourcePath = sourcePath,
    fileHash = fileHash,
    parserVersion = parserVersion,
    status = runCatching { ParseStatus.valueOf(status) }.getOrDefault(ParseStatus.FAILED),
    paperId = paperId,
    questionCount = questionCount,
    message = message,
    createdAt = createdAt,
    finishedAt = finishedAt,
)
