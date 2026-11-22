# 知径 D7 性能证据与检查清单

> 原则：**不写假数字**。
> 本文件区分三类内容：
> 1. 自动测试能证明的（JVM 宽上限）；
> 2. 必须在真机测量的（冷启动、帧率、内存）；
> 3. 代码审查能发现的静态风险。
>
> 任何“提升 X%”的说法都必须附设备、系统版本、构建类型、采样次数；否则不要写进答辩材料。

## 1. 自动测试证据（JVM）

测试类：`app/src/test/java/com/poxiao/app/zhijing/platform/ZhijingPerformanceBenchmarkTest.kt`

```bat
gradlew.bat :app:testHitszDebugUnitTest --tests "*ZhijingPerformanceBenchmarkTest"
```

覆盖：

| 场景 | 规模 | 断言 |
| --- | --- | --- |
| 考试规划 | 500 张卡、30 天后考试、每日 120 分钟 | 每次运行墙钟 < 30,000 ms（宽上限）；输出 500 条 card plan；今日队列非空 |
| 7 天重排 | 500 个候选、7 天 × 480 分钟、14 个锁定项 | 每次运行墙钟 < 30,000 ms；每个候选要么排入要么 deferred；每日总分钟 ≤ 容量 |

说明：

- 30,000 ms 是**测试防挂死上限**，不是产品性能目标；
- 测试会打印本机实测，例如：
  `[perf] ExamPlanner 500 cards run 1: <实测>ms`
  `[perf] DynamicReplanner 500 candidates x 7 days run 1: <实测>ms`
- JVM 数字不能等同于 Android 真机；ART、Compose、Room、I/O 都会改变结果；
- 测试有 1 次 warmup + 3 次测量，但**不得**把某次结果写成“固定耗时”。

## 2. 真机冷启动测量

### 2.1 命令

```bat
adb shell am force-stop com.poxiao.app
adb shell am start -W -n com.poxiao.app/.MainActivity
```

重复 5 次，记录 `TotalTime` / `WaitTime`。至少覆盖：

- 冷启动（force-stop 后第一次）；
- 温热启动（返回桌面再进）；
- 深色模式 / 375dp 宽 / 1.3x 字体（只影响布局，不应显著影响启动）。

### 2.2 记录表（实测后填写，不要预填）

| 设备 | 系统 | 构建 | 场景 | TotalTime (ms) | WaitTime (ms) | 备注 |
| --- | --- | --- | --- | ---: | ---: | --- |
|  |  | debug/release | 冷启动 #1 |  |  |  |
|  |  | release | 冷启动中位数 |  |  |  |
|  |  | release | 温热中位数 |  |  |  |

### 2.3 静态冷启动检查

| 检查项 | 结论 | 证据/位置 |
| --- | --- | --- |
| 生产代码没有 `allowMainThreadQueries()` | 通过 | 仅在 `androidTest` 使用；`rg "allowMainThreadQueries" app/src/main` 无结果 |
| `ZhijingDatabase.get` 是惰性单例，不在 Application 里强制打开 | 通过 | `ZhijingDatabase.kt` 使用 `@Volatile instance` + `synchronized`；首次 DAO 调用才打开 |
| Room 构建不在主线程做 I/O | **风险** | `PlanBoardViewModel.defaultRepository` 在 ViewModel 初始化器里调用 `ZhijingDatabase.get`；builder 本身不查库，但建议移到 `withContext(Dispatchers.IO)` |
| 真题仓储不在主线程查库 | **风险** | `PaperViewModel` 构造函数调用 `PaperUiRuntime.repository(application)`；构造只建对象，首次查询在协程中，但仍建议惰性化 |
| 日课服务构造不在主线程查库 | 通过（需复核） | `ZhijingViewModel` 构造 `ZhijingRuntime.service(application)`；`ZhijingService` 不主动查库，查询都在 suspend 方法 |
| 启动页不等待知径数据 | 通过 | `MainActivity` / 启动主题不引用知径 DAO；知径在页面进入后加载 |
| 没有 Application 级全表扫描 | 通过 | 未发现启动时调用 `allCards()` / `all()` 的 Application 代码 |
| Baseline Profile | 未接入 | `app/build.gradle.kts` 只有注释；仓库无 `baseline-prof.txt`，不要声称 AOT 收益 |
| Release 开启 R8 | 通过 | `isMinifyEnabled = true`、`isShrinkResources = true` |

## 3. 帧率 / 卡顿测量

### 3.1 命令

```bat
adb shell dumpsys gfxinfo com.poxiao.app reset
:: 手动滑动日课 / 计划板 / 真题库 10 秒
adb shell dumpsys gfxinfo com.poxiao.app framestats
```

或使用 Android Studio Profiler / Perfetto 采集：

```bat
adb shell perfetto -o /data/misc/perfetto-traces/trace.perfetto-trace -t 10s sched freq idle am wm gfx view
adb pull /data/misc/perfetto-traces/trace.perfetto-trace
```

### 3.2 场景清单

| 场景 | 操作 | 观察点 | 结论 |
| --- | --- | --- | --- |
| 日课首屏 | 进入日课，等待加载完成 | 首帧、加载卡切换、LazyColumn 首屏 | 待测 |
| 500 卡计划 | 用 500 卡数据打开计划板，快速上下滑 | 掉帧、长帧、内存 | 待测 |
| 7 天计划切换 | 左右切日期、拖动卡片 | 拖动跟手性、重组次数 | 待测 |
| 真题库列表 | 50 份试卷快速滚动 | 图片/文本测量、重组 | 待测 |
| 模拟卷答题 | 连续点选项、提交 | 选项状态更新、进度条 | 待测 |
| 备份导出 | 500 卡导出到文件 | 是否主线程卡顿、内存峰值 | 待测 |
| 备份恢复 | 恢复 500 卡 | 事务时长、ANR 风险 | 待测 |

### 3.3 静态帧率检查

| 检查项 | 结论 | 证据/位置 |
| --- | --- | --- |
| 长列表使用 LazyColumn/LazyRow | 通过 | 日课、计划板、真题库均使用 Lazy 容器（42 处 Lazy 使用） |
| 列表提供稳定 key | 通过 | 计划板 `key = { it.id }`、日期 `key = { it.date.toEpochDay() }`、试卷 `key = { it.paper.id }` |
| 计划板拖拽只更新单个 item | 待复核 | `PlanDragReducer` 纯函数；UI 侧需确认不是整表重组 |
| 备份导出不在主线程 | **风险** | `exportTo` 内同步 `writeText` + 大 JSON 编码；调用方必须切 IO |
| 备份恢复不在主线程 | **风险** | `restore` 内事务 + 大量 insert；调用方必须切 IO |
| 大 JSON 使用流式 | 未实现 | 当前 `MiniJson` 全量 `String`；500 卡可接受，更大数据需评估 |
| Compose 稳定类型 | 待复核 | 实体是 data class，但列表含 `List` 字段时需用 `Immutable`/`Stable` 或持久化列表；未做基准前不下结论 |
| 图片/原卷预览 | 未在知径 D7 范围 | 不声称优化 |

## 4. 数据库性能

| 检查项 | 结论 | 证据 |
| --- | --- | --- |
| 主键/查询索引齐全 | 通过 | 19 张表共 58 个索引（见 schema 2.json；`MigrationSourceContractTest` 校验） |
| 复习日志按 cardId + reviewedAt 索引 | 通过 | `index_zj_review_logs_cardId_reviewedAt` |
| 计划按 targetId + 日期索引 | 通过 | `index_zj_plan_v2_targetId_planDateEpochDay` |
| 恢复是单事务 | 通过 | `RoomZhijingBackupDataSource.replaceAll` 使用 `db.withTransaction` |
| 恢复插入逐条 vs 批量 | 部分批量 | cards/questions/plan/planV2/paper 表批量；memory/answer/target/mock 逐条（数量通常小） |
| 快照读取在事务内 | 通过 | `snapshot()` 使用 `db.withTransaction` |
| WAL | 默认 | 未显式配置；Room 默认 journal 模式由系统决定，不做承诺 |

## 5. 发布前性能门禁（建议）

不设虚假的毫秒阈值；按以下流程做**记录式验收**：

1. 在至少 1 台低端机、1 台中端机跑冷启动 5 次，记录中位数；
2. 跑 `dumpsys gfxinfo`，记录 janky frames 百分比与 90/95/99 分位；
3. 用 500 卡数据跑计划板滑动与备份导出/恢复，记录是否 ANR；
4. 对比上一版本同一设备、同一构建类型的数据；
5. 如果退化，先定位到具体提交/查询，再决定是否阻塞发布；
6. 所有数字写入上表并附采集命令与构建 hash，禁止只写“流畅”“很快”。

## 6. 已知性能边界

- 备份是整库 JSON，内存中同时存在实体列表 + JSON 字符串；数据量很大时需要流式/分片；
- 没有增量备份，恢复是全量替换；
- 没有 Baseline Profile；
- 没有真机数据；
- `ZhijingBackupService` 不自行切线程，调用方负责 IO。
