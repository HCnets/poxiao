package com.poxiao.app.zhijing.platform.backup

/**
 * 备份/恢复失败原因。
 *
 * 恢复流程必须先完成解码与校验，再进入数据库事务；
 * 因此这些异常一旦抛出，调用方可以确信数据库没有被改动。
 */
sealed class ZhijingBackupException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** JSON 语法错误、字段类型错误或根节点不是对象。 */
    class CorruptedJson(
        val detail: String,
        cause: Throwable? = null,
    ) : ZhijingBackupException("备份 JSON 损坏：$detail", cause)

    /** 版本号低于支持范围（例如 schema=0）。 */
    class UnsupportedSchema(
        val found: Int,
        val supported: IntRange,
    ) : ZhijingBackupException("不支持的备份版本：$found，支持 $supported")

    /** 备份由更新版本的 App 生成，当前版本无法安全恢复。 */
    class FutureSchema(
        val found: Int,
        val current: Int,
    ) : ZhijingBackupException("备份版本 $found 高于当前支持的 $current，请先升级 App")

    /**
     * 结构可解析、版本受支持，但业务校验失败：
     * 重复主键、重复唯一键、空 id、悬空外键等。
     */
    class InvalidPayload(
        val issues: List<String>,
    ) : ZhijingBackupException(
        "备份内容校验失败：" + issues.joinToString("；"),
    )
}
