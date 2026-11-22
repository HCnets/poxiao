package com.poxiao.app.zhijing.platform.backup

/**
 * 备份数据源端口。
 *
 * 生产实现是 [RoomZhijingBackupDataSource]：只持有 `ZhijingDatabase`，
 * 通过现有 Room DAO 读写（与 `ZhijingRepository` 使用同一个库）；
 * 从不引用主库 `AppDatabase`，因此备份、恢复、删除在编译期就不可能碰到
 * 笔记/任务/课表等主应用数据。
 *
 * 测试实现放在 `app/src/test/.../platform`，用纯内存列表模拟事务。
 *
 * 事务契约：
 * - [replaceAll] 必须在单个数据库事务内完成“清空 + 写入”；
 * - [clearAll] 必须在单个事务内完成全部 19 张表的清空；
 * - 抛出异常时，实现必须保证数据库保持调用前状态。
 */
interface ZhijingBackupDataSource {

    /** 读取 19 张表的完整快照；空库返回全空 [ZhijingBackupSnapshot]。 */
    suspend fun snapshot(): ZhijingBackupSnapshot

    /** 原子替换全部知径数据。调用方保证 [snapshot] 已通过校验。 */
    suspend fun replaceAll(snapshot: ZhijingBackupSnapshot)

    /** 原子清空全部知径数据。 */
    suspend fun clearAll()
}
