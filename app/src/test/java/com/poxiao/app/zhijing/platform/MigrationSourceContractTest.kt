package com.poxiao.app.zhijing.platform

import com.poxiao.app.zhijing.platform.json.JsonValue
import com.poxiao.app.zhijing.platform.json.MiniJson
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 迁移的 JVM 静态契约测试（无需 Android / Gradle connected 设备）。
 *
 * 它不能替代 `androidTest` 里真正打开 Room 的迁移测试，
 * 但可以在每次 `testDebugUnitTest` 时立刻发现：
 * - 导出的 2.json 新增了表/列/索引，但 `MIGRATION_1_2` 漏写；
 * - v1 表在 v2 被悄悄改列；
 * - 数据库版本号没有跟着 schema 更新。
 */
class MigrationSourceContractTest {

    private val databaseDir = "schemas/com.poxiao.app.zhijing.data.local.ZhijingDatabase"

    @Test
    fun `schema versions and exported files are consistent`() {
        val v1 = readSchema(1)
        val v2 = readSchema(2)
        assertEquals(1, v1.version)
        assertEquals(2, v2.version)
        assertEquals(7, v1.entities.size)
        assertEquals(19, v2.entities.size)
        assertEquals(v2.entities.size, v2.entities.map { it.tableName }.distinct().size)
    }

    @Test
    fun `migration source creates every v2 table column and index`() {
        val v1 = readSchema(1)
        val v2 = readSchema(2)
        val source = readFile("src/main/java/com/poxiao/app/zhijing/data/local/ZhijingDatabase.kt").readText()

        assertTrue(source.contains("version = 2"))
        assertTrue(source.contains("MIGRATION_1_2"))
        assertTrue(source.contains("arrayOf(MIGRATION_1_2)"))

        val v1Tables = v1.entities.map { it.tableName }.toSet()
        for (entity in v2.entities.filterNot { it.tableName in v1Tables }) {
            val createSql = createTableBlock(source, entity.tableName)
            assertTrue(
                "MIGRATION_1_2 缺少建表：${entity.tableName}",
                createSql.isNotBlank(),
            )
            for (column in entity.columns) {
                assertTrue(
                    "MIGRATION_1_2 中 ${entity.tableName} 缺少列：$column",
                    createSql.contains("`$column`"),
                )
            }
            for (index in entity.indices) {
                assertTrue(
                    "MIGRATION_1_2 中 ${entity.tableName} 缺少索引：$index",
                    source.contains(index),
                )
            }
        }
    }

    /** 只截取某张表的 CREATE TABLE 语句，避免“列名在别的表里出现”导致假通过。 */
    private fun createTableBlock(source: String, table: String): String {
        val marker = "CREATE TABLE IF NOT EXISTS `$table`"
        val start = source.indexOf(marker)
        if (start < 0) return ""
        val candidates = listOf(
            source.indexOf("CREATE TABLE IF NOT EXISTS `", start + marker.length),
            source.indexOf("CREATE INDEX IF NOT EXISTS `", start + marker.length),
            source.indexOf("}\n        }\n            }", start + marker.length),
        ).filter { it > start }
        val end = candidates.minOrNull() ?: source.length
        return source.substring(start, end)
    }

    @Test
    fun `v1 tables keep identical columns in v2 schema`() {
        val v1 = readSchema(1)
        val v2 = readSchema(2)
        for (old in v1.entities) {
            val current = v2.entities.firstOrNull { it.tableName == old.tableName }
            assertTrue("v2 丢失 v1 表：${old.tableName}", current != null)
            assertEquals(
                "${old.tableName} 的列在 v1→v2 发生漂移",
                old.columns,
                current!!.columns,
            )
        }
    }

    @Test
    fun `all nineteen tables are declared in the database annotation`() {
        val v2 = readSchema(2)
        val source = readFile("src/main/java/com/poxiao/app/zhijing/data/local/ZhijingDatabase.kt").readText()
        val entitySources = listOf(
            "src/main/java/com/poxiao/app/zhijing/data/local/entity/ZhijingEntities.kt",
            "src/main/java/com/poxiao/app/zhijing/data/local/entity/PlanEntities.kt",
            "src/main/java/com/poxiao/app/zhijing/data/local/entity/PaperEntities.kt",
            "src/main/java/com/poxiao/app/zhijing/data/local/entity/ReviewLogEntity.kt",
        )
        val tableToClass = LinkedHashMap<String, String>()
        val entityPattern = Regex(
            "@Entity\\([\\s\\S]*?tableName\\s*=\\s*\"([^\"]+)\"[\\s\\S]*?data class\\s+(\\w+)",
        )
        for (path in entitySources) {
            val text = readFile(path).readText()
            entityPattern.findAll(text).forEach { match ->
                tableToClass[match.groupValues[1]] = match.groupValues[2]
            }
        }
        assertEquals(19, tableToClass.size)
        for (entity in v2.entities) {
            val className = tableToClass[entity.tableName]
            assertTrue("实体文件缺少表 ${entity.tableName}", className != null)
            assertTrue(
                "ZhijingDatabase.entities 缺少 ${className}::class",
                source.contains("${className}::class"),
            )
        }
    }

    // ---------------------------------------------------------------------
    // 读取辅助
    // ---------------------------------------------------------------------

    private data class SchemaEntity(
        val tableName: String,
        val columns: List<String>,
        val indices: List<String>,
    )

    private data class Schema(
        val version: Int,
        val entities: List<SchemaEntity>,
    )

    private fun readSchema(version: Int): Schema {
        val file = readFile("$databaseDir/$version.json")
        val root = MiniJson.parse(file.readText(Charsets.UTF_8)) as JsonValue.Obj
        val database = root.obj("database")
        val versionValue = (database["version"] as JsonValue.Num).toLongOrNull()
            ?: error("schema version 不是整数")
        val entities = (database["entities"] as JsonValue.Arr).items.map { item ->
            val entity = item as JsonValue.Obj
            val tableName = (entity["tableName"] as JsonValue.Str).value
            val columns = (entity["fields"] as JsonValue.Arr).items.map { field ->
                ((field as JsonValue.Obj)["columnName"] as JsonValue.Str).value
            }
            val indices = (entity["indices"] as? JsonValue.Arr)?.items.orEmpty().map { index ->
                ((index as JsonValue.Obj)["name"] as JsonValue.Str).value
            }
            SchemaEntity(tableName, columns, indices)
        }
        return Schema(versionValue.toInt(), entities)
    }

    private fun JsonValue.Obj.obj(key: String): JsonValue.Obj =
        this[key] as? JsonValue.Obj ?: error("schema 缺少对象字段 $key")

    private fun readFile(relative: String): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        repeat(8) {
            val base = dir ?: return@repeat
            val direct = File(base, relative)
            if (direct.isFile) return direct
            val moduleRelative = File(base, "app/$relative")
            if (moduleRelative.isFile) return moduleRelative
            dir = base.parentFile
        }
        error("找不到文件：$relative（user.dir=${System.getProperty("user.dir")}）")
    }
}
