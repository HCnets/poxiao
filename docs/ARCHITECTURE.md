# 南工破晓 · 知径 D7 架构说明

> 适用范围：`D:\poxiao-product` 当前工作区。
> 本文描述**已有代码**的分层与边界，不承诺尚未落地的 UI 入口或云端能力。
> 最后核对：2026-11-22。

## 1. 仓库总览

```
poxiao-product/
├─ app/                       Android 应用（Kotlin + Jetpack Compose）
│  └─ src/
│     ├─ main/java/com/poxiao/app/
│     │  ├─ ui/               全局外壳、首页、更多页、主题、通用组件
│     │  ├─ data/             主库 AppDatabase、网络、Agent、笔记仓储
│     │  ├─ notes/            课程笔记与笔记闯关
│     │  ├─ schedule/         教务课表契约与网关
│     │  ├─ review/  todo/  pomodoro/  reports/  ...
│     │  └─ zhijing/          知径学习引擎（本文重点）
│     ├─ test/                 JVM 单元测试
│     └─ androidTest/          仪器测试（Room / 备份）
├─ backend/                   教师端 FastAPI + SQLite（D4）
├─ docs/                      项目文档与 D7 交接文档
└─ app/schemas/               Room 导出的 schema（1.json / 2.json）
```

Android 侧存在**两个独立数据库**：

| 数据库 | 类 | 文件 | 内容 |
| --- | --- | --- | --- |
| 主库 | `com.poxiao.app.data.local.AppDatabase` | `poxiao.db`（由 Room 按默认命名） | 笔记、分组、附件、笔记闯关等主应用数据 |
| 知径库 | `com.poxiao.app.zhijing.data.local.ZhijingDatabase` | `zhijing.db` | 知识卡、题目、记忆、计划、真题库等 19 张表 |

两者**没有跨库外键**。知径只保存 `noteId` 字符串作为软关联；删除笔记不会级联删除知径数据，反之亦然。
这是 D7 备份安全的根基：`ZhijingBackupService` 在编译期只能拿到 `ZhijingDatabase`，没有任何
`AppDatabase` 引用。

## 2. 知径包结构

```
com.poxiao.app.zhijing
├─ domain/                     纯 Kotlin，不依赖 Android
│  ├─ model/                   KnowledgeCard / Question / MemoryState / ExamTarget ...
│  ├─ algo/                    FSRS-6、ExamPlanner、ExamCountdownPlanner、DynamicReplanner ...
│  ├─ plan/                    PlanItemV2、MinuteRange、课表空档与偏好
│  ├─ paper/                   真题库领域模型与仓储接口
│  ├─ repo/                    ZhijingRepository（领域端口）
│  ├─ service/                 ZhijingService、ExamWeightSyncService
│  └─ spirit/                  晓灵状态机
├─ data/                       Android / Room 实现
│  ├─ local/                   ZhijingDatabase、19 个实体、DAO、MIGRATION_1_2
│  ├─ repository/              RoomZhijingRepository、RoomPaperRepository
│  ├─ import/                  Markdown 真题导入流水线
│  ├─ spirit/                  PrefsSpiritGateway
│  └─ ZhijingRuntime.kt        ZhijingService 的生产装配点
├─ ui/                         Compose 页面（日课、复习、计划板、真题、灵宠）
├─ integration/                与笔记/首页/报表/课表/待办的桥
└─ platform/                   D7 商业化底座（本次新增）
   ├─ json/MiniJson.kt         无依赖严格 JSON 编解码
   └─ backup/
      ├─ ZhijingBackupModels.kt
      ├─ ZhijingBackupErrors.kt
      ├─ ZhijingBackupValidator.kt
      ├─ ZhijingBackupJson.kt
      ├─ ZhijingBackupDataSource.kt
      ├─ ZhijingBackupService.kt
      └─ RoomZhijingBackupDataSource.kt
```

### 依赖方向

```
Compose UI ──> ViewModel ──> ZhijingService ──> ZhijingRepository ──> Room DAO
     │                              │
     │                              └──> ReviewLogStore
     │
     └──> ZhijingBackupRuntime ──> ZhijingBackupService
                                        │
                                        └──> ZhijingBackupDataSource
                                                └──> RoomZhijingBackupDataSource ──> ZhijingDatabase
```

约束：

1. `domain/**` 不导入 `android.*` / `androidx.room.*` / Compose；
2. `platform/backup` 的编解码、校验、服务只依赖实体 data class 与 `MiniJson`，可在纯 JVM 测试；
3. 只有 `RoomZhijingBackupDataSource` 与 `ZhijingBackupRuntime` 接触 Room / `Context`；
4. `platform` 不反向依赖 `ui`，未修改任何生产 UI、导航、Manifest 或构建脚本。

## 3. D7 备份链路

### 3.1 导出

```
ZhijingBackupService.exportJson()
  → ZhijingBackupDataSource.snapshot()
      → RoomZhijingBackupDataSource.snapshot()   // db.withTransaction 读 19 张表
  → ZhijingBackupJson.encode(snapshot, exportedAt, appVersion)
  → UTF-8 JSON 文本
```

- 快照直接使用 Room 实体，逐字段保真；
- `PlanOverride` 不导出数据库自增 `rowId`，只导出业务键
  `targetId + sourceId + sequence`；
- `counts` 是摘要，恢复时**不信任、不参与校验**。

### 3.2 导入/恢复

```
restore(json)
  → MiniJson.parse
  → 版本校验（schema ≤ CURRENT_SCHEMA）
  → 字段解码（类型错误 → CorruptedJson）
  → ZhijingBackupValidator.validate（重复 id/唯一键、悬空外键）
  → ZhijingBackupDataSource.replaceAll(snapshot)
      → db.withTransaction { 清空 19 表 → 按父子顺序写入 }
```

- 先校验、后事务：任何 `ZhijingBackupException` 抛出时数据库未被修改；
- **全量替换**语义，不做按行合并；重复导入同一份备份是幂等的；
- SQLite 约束失败时 Room 回滚整个事务。

### 3.3 删除

```
deleteAll()
  → snapshot() 取删除前计数
  → clearAll() 事务内按子表 → 父表顺序清空 19 张表
```

删除只作用于 `zhijing.db`。主库笔记、任务、课表不在任何 DAO 调用路径上。

### 3.4 装配

`ZhijingBackupRuntime.create(context)` 是唯一生产装配入口：

```kotlin
val service = ZhijingBackupRuntime.create(context)
val file = File(context.getExternalFilesDir(null), service.defaultFileName())
service.exportTo(file)          // suspend，需在 IO/协程中调用
```

不缓存单例，避免与 `ZhijingRuntime.reset()` 的测试生命周期互相干扰。

## 4. 备份版本

| schema | 内容 | 兼容策略 |
| --- | --- | --- |
| 1 | v1 的 7 张核心表：cards/questions/memory/answers/targets/points/plan | 可读，缺失的 v2 表按空表处理 |
| 2 | 在 v1 上增加 reviewLogs、planV2、planOverrides、真题库 12 张表 | 当前版本，严格校验 |
| > 2 | 未来版本 | 拒绝恢复，提示升级 App |

- 顶层必须包含 `schema`；
- schema ≥ 2 必须包含 `format = "zhijing-backup"`；
- 未知字段忽略，便于未来只增字段；
- 版本号 `ZhijingBackupJson.CURRENT_SCHEMA` 与文档、测试保持一致。

## 5. 事务与线程

- 所有 Room 访问都是 `suspend`；生产实现使用 `RoomDatabase.withTransaction`；
- `ZhijingBackupService` 本身不切线程，调用方必须在 IO/协程中调用
  （Compose 侧可用 `rememberCoroutineScope` + `Dispatchers.IO`，但 D7 未改 UI）；
- 读取快照也在事务内，避免跨表读到半更新状态；
- 插入顺序：父母先、子女后；清空顺序相反。

## 6. 与主库的边界

明确**不属于**知径备份的内容：

- 主库 `AppDatabase` 的课程笔记、分组、附件、笔记闯关；
- 首页模块偏好、待办、番茄钟记录、课表缓存；
- 登录凭据（`SecurePrefs`）与 AI Provider 密钥；
- 教师端 `backend/data/poxiao.db`。

因此：

- 恢复知径备份不会覆盖或删除用户笔记；
- 删除知径数据不会让笔记变成“孤儿”导致主库损坏；笔记仍保留 `noteId` 主键；
- 若要完整迁移设备，需要分别处理主库（现有应用自有逻辑）与知径库（本服务）。

## 7. 教师端后端（D4）

`backend/` 是独立的 FastAPI + SQLite 服务：

- 只接收每日学习汇总计数（分钟、复习卡数、正确数）；
- 不接收笔记、题目、对话或具体学习时刻；
- 班级少于 5 人时周报只返回聚合值（k 匿名）；
- 与 Android 知径库没有直接连接，也不参与本地备份。

详见 `docs/OPERATIONS.md` 与 `backend/README.md`。

## 8. 已知边界

1. **UI 入口未接入**：D7 所有权禁止修改生产 UI/导航；目前只能通过
   `ZhijingBackupRuntime.create(...)` 在设置页、WorkManager 或调试入口调用。
2. **androidTest 依赖未加入**：仓库 `app/build.gradle.kts` 没有
   `androidTestImplementation`，D7 不允许修改该文件；仪器测试已写好但需要集成方补依赖。
3. **备份文件未加密**：JSON 明文包含学习内容与题目文本；不要发到不可信位置。
4. **没有云同步/自动定时备份**：只有本地文件导入导出。
5. **没有真机性能数字**：D7 只提供 JVM 宽上限测试与静态清单，不把测试机结果伪装成产品指标。
6. **没有破坏式迁移**：`MIGRATION_1_2` 只新增表与索引；未来迁移必须继续遵守“只增不删”。
