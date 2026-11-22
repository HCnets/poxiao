package com.poxiao.app.zhijing.ui.paper

import android.content.Context
import com.poxiao.app.zhijing.data.import.PaperImportService
import com.poxiao.app.zhijing.data.import.PaperImportStore
import com.poxiao.app.zhijing.data.import.PaperSourceReader
import com.poxiao.app.zhijing.data.import.RoomPaperImportStore
import com.poxiao.app.zhijing.data.import.RoomWrongQuestionRepository
import com.poxiao.app.zhijing.data.local.ZhijingDatabase
import com.poxiao.app.zhijing.data.repository.RoomPaperRepository
import com.poxiao.app.zhijing.domain.paper.PaperRepository
import com.poxiao.app.zhijing.domain.paper.WrongQuestionRepository

/**
 * 真题库 UI 运行时装配。
 *
 * 与 [com.poxiao.app.zhijing.data.ZhijingRuntime] 保持同样的惰性单例策略：
 * UI 层只拿到 [PaperRepository] 接口，不直接接触 Room。
 * 集成方无需在 Application 里额外注册，数据库首次访问时自动构建。
 */
object PaperUiRuntime {

    @Volatile
    private var repository: PaperRepository? = null

    fun repository(context: Context): PaperRepository {
        return repository ?: synchronized(this) {
            repository ?: RoomPaperRepository(
                ZhijingDatabase.get(context.applicationContext).paperDao(),
            ).also { repository = it }
        }
    }

    /** 全量导入管线：PDF/DOCX/图片 OCR + 答案恢复 + 自动考点 + 字节幂等。 */
    fun importService(context: Context): PaperImportService =
        PaperImportService(reader = PaperSourceReader.android(context.applicationContext))

    fun importStore(context: Context): PaperImportStore =
        RoomPaperImportStore(
            ZhijingDatabase.get(context.applicationContext).paperDao(),
        )

    /** 错题本复用同一套 pap_* 表，不新增数据库列。 */
    fun wrongQuestionRepository(context: Context): WrongQuestionRepository =
        RoomWrongQuestionRepository(
            ZhijingDatabase.get(context.applicationContext).paperDao(),
        )
}
