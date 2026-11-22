# 南工破晓 · 运维与交接手册（D7）

> 适用：Android 构建/测试、知径数据运维、教师端后端演示、答辩现场排障。
> 本文只写可执行命令与真实边界，不包含估算工时或未实测的性能数字。

## 1. 环境与目录

| 项目 | 路径/版本 |
| --- | --- |
| Android 工程 | `D:\poxiao-product` |
| 应用包名 | `com.poxiao.app`（flavor 后缀见下） |
| 最低 SDK / 目标 SDK | 31 / 36 |
| 知径数据库 | `zhijing.db`（`ZhijingDatabase.NAME`） |
| 知径 schema | `app/schemas/com.poxiao.app.zhijing.data.local.ZhijingDatabase/2.json` |
| 教师端 | `D:\poxiao-product\backend`（Python 3.11+ / FastAPI / SQLite） |
| 教师端数据 | `backend/data/poxiao.db`（首次启动自动创建） |

Android flavor：

- `hitsz`：默认比赛版，包名 `com.poxiao.app`；
- `academic`：包名 `com.poxiao.app.academic`；
- `lite`：包名 `com.poxiao.app.lite`。

下文命令默认使用 `hitszDebug`；其他 flavor 替换前缀即可。

## 2. Android 构建与测试

### 2.1 编译

```bat
cd D:\poxiao-product
gradlew.bat :app:assembleHitszDebug
```

如果使用 Git Bash：

```bash
cd /d/poxiao-product
./gradlew :app:assembleHitszDebug
```

### 2.2 JVM 单元测试（D7 备份/迁移静态/性能）

```bat
gradlew.bat :app:testHitszDebugUnitTest --tests "com.poxiao.app.zhijing.platform.*"
```

或跑全部变体：

```bat
gradlew.bat :app:test
```

D7 新增测试类：

- `MiniJsonTest`：严格 JSON 语法、Unicode、Long 精度、损坏输入；
- `ZhijingBackupCodecTest`：v1/v2 round-trip、未来版本、重复 ID、悬空外键；
- `ZhijingBackupServiceTest`：导出/恢复/删除、空库、损坏文件、幂等、主库不受影响；
- `ZhijingPerformanceBenchmarkTest`：500 卡考试规划、500 候选 7 天重排，宽上限 + 打印实测；
- `MigrationSourceContractTest`：`2.json` 与 `MIGRATION_1_2` 的静态一致性。

测试会打印性能实测行，例如：

```
[perf] ExamPlanner 500 cards run 1: <本机实测>ms
[perf] DynamicReplanner 500 candidates x 7 days run 1: <本机实测>ms
```

**这些数字只是当前机器/当前 JVM 的测量值，不是产品指标**。不要在文档或答辩中把它们写成固定性能承诺。

### 2.3 仪器测试（Room 迁移 / 真实恢复）

当前仓库 **没有** androidTest 依赖，D7 禁止修改 `app/build.gradle.kts`。
需要集成方在 `dependencies` 中补充：

```kotlin
androidTestImplementation("androidx.test:core:1.6.1")
androidTestImplementation("androidx.test:runner:1.6.2")
androidTestImplementation("androidx.test.ext:junit:1.2.1")
```

然后：

```bat
gradlew.bat :app:assembleHitszDebugAndroidTest
gradlew.bat :app:connectedHitszDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.poxiao.app.zhijing.platform.migration.ZhijingMigrationInstrumentedTest
gradlew.bat :app:connectedHitszDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.poxiao.app.zhijing.platform.backup.ZhijingBackupRoomInstrumentedTest
```

迁移测试做的事：

1. 按 `app/schemas/.../1.json` 手工建 v1 库，写入 v1 identityHash 和一条卡片/考试目标；
2. 用生产 `MIGRATION_1_2` 打开 Room；
3. 断言 19 张表、全部列、全部索引存在；
4. 断言 v1 行仍在。

> 如果 instrumentation 无法执行，至少保留 `MigrationSourceContractTest` 作为静态护栏；
> 它不能替代真机迁移验证，但能发现 schema 与迁移 SQL 的漂移。

### 2.4 后端测试

```bat
cd D:\poxiao-product\backend
python -m pytest -q
```

测试使用临时 SQLite，不触碰 `backend/data/poxiao.db`。

## 3. 教师端后端运行（D4）

```bat
cd D:\poxiao-product\backend
python -m venv .venv
.venv\Scripts\activate
python -m pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

- 仪表盘：<http://localhost:8000/>
- API 文档：<http://localhost:8000/docs>
- 健康检查：`GET /api/health`
- 演示数据：`python demo_seed.py`；`python demo_seed.py --reset` 会清空演示库，**禁止对真实库执行**。

关键接口：

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | 注册教师/学生 |
| POST | `/api/auth/login` | 公开 | 返回 Bearer 令牌 |
| GET | `/api/me` | 登录 | 当前用户 |
| POST | `/api/classes` | 教师 | 创建班级 + 6 位加入码 |
| POST | `/api/classes/join` | 学生 | 加入班级 |
| GET | `/api/classes` | 登录 | 我的班级 |
| GET | `/api/classes/{id}/roster` | 教师 | 名册（无邮箱） |
| POST | `/api/events/batch` | 学生 | 上报每日汇总，按（班级、学生、日期）幂等 |
| GET | `/api/classes/{id}/weekly-report?week_start=YYYY-MM-DD` | 教师 | 7 天周报 |

隐私规则：

- 只收分钟数、复习卡数、正确数；不收笔记、题目、对话、具体学习时刻；
- 班级少于 5 人时周报只返回聚合值，个人明细置空（`suppressed: true`）；
- 教师只能访问本租户且自己创建的班级；不可见统一 404；
- 令牌只存 SHA-256 指纹，默认 72 小时过期。

## 4. 知径备份运维

### 4.1 导出

当前没有生产 UI 入口；在设置页、调试页或 WorkManager 中调用：

```kotlin
val service = ZhijingBackupRuntime.create(context)
val dir = context.getExternalFilesDir(null)
val file = File(dir, service.defaultFileName())
val result = service.exportTo(file)
```

导出结果：

- `result.file`：最终文件；
- `result.bytes`：UTF-8 字节数；
- `result.summary.counts`：19 张表行数摘要。

文件位置（`getExternalFilesDir(null)`）：

```
/sdcard/Android/data/com.poxiao.app/files/zhijing-backup-YYYYMMDD-HHmmss.json
```

调试包取回（外部专属目录）：

```bat
adb shell ls /sdcard/Android/data/com.poxiao.app/files
adb pull /sdcard/Android/data/com.poxiao.app/files/zhijing-backup-20261122-160000.json backup.json
```

生产包不要依赖 `run-as`；请让应用把文件写到用户可选择的位置。
内部数据库文件（仅调试包）：

```bat
adb exec-out run-as com.poxiao.app cat databases/zhijing.db > zhijing.db
```

### 4.2 校验（不写库）

```kotlin
val summary = service.verifyBackup(jsonText)
```

校验内容：JSON 语法、schema 版本、字段类型、重复主键/唯一键、真题库外键。
校验失败不会改动数据库。

### 4.3 恢复

```kotlin
val report = service.restoreFromFile(file)
```

恢复是**全量替换**：清空 19 张知径表 → 单事务写入。
失败回滚；失败时旧数据保持。恢复前务必先导出当前数据。

### 4.4 删除

```kotlin
val report = service.deleteAll()
```

只清空知径 19 张表；不影响主库笔记、待办、课表。

### 4.5 数据库文件级检查（仅调试）

```bat
adb shell run-as com.poxiao.app ls -l databases
adb exec-out run-as com.poxiao.app cat databases/zhijing.db > zhijing.db
```

检查：

```bat
sqlite3 zhijing.db ".tables"
sqlite3 zhijing.db "PRAGMA user_version;"
sqlite3 zhijing.db "SELECT COUNT(*) FROM zj_cards;"
```

**禁止**在 App 运行时直接替换数据库文件；请使用恢复接口或卸载重装。

## 5. 迁移运维（1→2）

### 5.1 迁移特性

- `MIGRATION_1_2` 只新增 12 张表与索引，不删除/不改写 v1 表；
- v1 的 7 张表列在 schema 2 中保持不变；
- 迁移在 Room 打开数据库时自动执行；
- 没有 `fallbackToDestructiveMigration`，失败会抛异常而不是清库。

### 5.2 发布前检查

1. 确认 `app/schemas/.../2.json` 已更新且与实体一致；
2. 跑 `MigrationSourceContractTest`；
3. 在真机/模拟器上跑 `ZhijingMigrationInstrumentedTest`；
4. 用一份真实 v1 数据库副本（脱敏）做手动升级，检查卡片、题目、计划数量；
5. 升级前让用户导出备份（如果 UI 已接入）。

### 5.3 回滚

- 代码回滚到 v1 版本会因数据库版本更高而失败；正确做法是：
  1. 保持新版本，使用备份恢复；
  2. 或卸载重装（会丢失本地数据，必须先从备份恢复）。
- 不要通过改 `user_version` 强行降级；迁移是单向的。

## 6. 排障

| 现象 | 排查 |
| --- | --- |
| 导出文件为 0 字节 | 检查父目录权限、存储空间、是否在协程中调用 |
| 恢复提示“版本高于当前支持” | 备份来自更新版 App；升级后再恢复 |
| 恢复提示“JSON 损坏” | 文件截断/编码错误；重新导出，不要手工拼接 |
| 恢复提示“id 重复” | 备份被手工合并；使用原始导出文件 |
| 恢复提示“指向不存在的试卷” | 真题库外键悬空；重新导出完整备份 |
| 恢复后笔记不见了 | 知径备份不含笔记；这是预期边界 |
| 计划板拖动无效 | 卡片可能已锁定/已完成；用「更多操作 → 移到…」 |
| 后端周报没有学生明细 | 班级少于 5 人，k 匿名生效 |
| 后端 401 | 令牌过期（默认 72h）或未带 `Authorization: Bearer` |
| 后端 403 | 角色不符或未加入班级 |
| 后端 404 | 班级不存在/跨租户；这是防枚举设计 |

日志：

```bat
adb logcat -d | findstr /i "zhijing poxiao"
```

## 7. 安全与隐私

- 知径备份是**明文 JSON**，包含题目、答案、学习记录；按敏感文件管理；
- 不要把备份提交到 Git、公开网盘或群聊；
- 教师端只接收聚合计数；k≥5 才展示个人明细；
- 生产环境必须 HTTPS；演示密码只用于比赛环境；
- `SecurePrefs` 中的密钥不属于知径备份，换设备需重新配置 AI Provider。

## 8. 已知边界与阻塞

1. **androidTest 依赖缺失**：仪器测试代码已写好，但 `app/build.gradle.kts` 没有
   `androidTestImplementation`；D7 所有权禁止修改该文件。需集成方按 §2.3 补齐后执行。
2. **备份 UI 未接入**：D7 未修改生产 UI/导航；入口需由设置页或调试工具接入。
3. **无加密/无云同步/无自动定时备份**。
4. **无真机性能数据**：只有 JVM 宽上限测试与 `docs/PERFORMANCE_CHECKLIST.md` 静态清单；
   冷启动与帧率必须在目标设备实测后填写。
5. **备份不含原卷物理文件**：`pap_papers.assetPath` 只是路径；换设备后原卷文件需重新导入。
6. **主库迁移不在 D7 范围**：笔记/主库有自己的迁移与备份逻辑，不要混用知径备份。
