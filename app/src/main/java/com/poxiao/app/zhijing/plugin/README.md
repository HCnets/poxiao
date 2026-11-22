# 知径插件层（zhijing/plugin）

本包是南工破晓知径模块的**解耦层**：新增代码只在这里，不修改既有 Service、Repository、UI、DB、导航与 Gradle。

## 依赖规则

```
UI / ViewModel
      ↓ 只 import
plugin/api  (ZhijingPlugin、7 个门面接口、DTO)
      ↓ 只 import
domain      (domain.model / domain.paper / domain.plan / domain.spirit)

plugin/adapters  → 唯一允许 import 具体实现（ZhijingService、PaperRepository、
                    ZhijingRepository、ExamWeightSyncService、ScheduleBridge、
                    SpiritGateway）的地方；DefaultZhijingPlugins 是默认装配点
plugin/host      → 只依赖 api + DefaultZhijingPlugins，注册默认 Registry
```

硬约束：

- `plugin/api/**` 不 import `android.*`、`androidx.*`、`com.poxiao.app.zhijing.data.*`、`...domain.service.*`、`...zhijing.ui.*`、`...integration.*`。
- 整个 `plugin/**` 不 import Compose 或 `com.poxiao.app.zhijing.ui`。
- 门面只暴露 domain 模型或本包 DTO，不暴露 Room Entity / DAO / Compose 类型。
- 适配器只做类型转换与组合，不复制算法，不改既有类。

`PluginDependencyGraphTest` 会扫描 import 并在 CI 中阻止违规。

## 目录

| 路径 | 作用 |
| --- | --- |
| `api/ZhijingPlugin.kt` | 生命周期：`id`、`version`、`dependencies`、`initialize(context)`、`dispose()` |
| `api/ZhijingPluginRegistry.kt` | 线程安全注册表：register/get/start/stop/restart/startAll/stopAll、拓扑排序、重复/缺失/环检测 |
| `api/MemoryPlugin.kt` | 笔记→知识卡→题目→作答→证据 |
| `api/PaperPlugin.kt` | 真题列表/详情/覆盖/组卷/模拟判分/导入 |
| `api/PlanPlugin.kt` | 考试目标、倒排路径、今日计划、移动/完成 |
| `api/ClassPlugin.kt` | 课表缓存快照、课程列表、占用块 |
| `api/SpiritPlugin.kt` | 晓灵状态、真实事件、今日计划快照、重置 |
| `api/IntegrationPlugin.kt` | 首页摘要、日报 Markdown、待办草稿、专注参数、真题权重同步 |
| `api/PlatformPlugin.kt` | 版本信息、JSON 备份/恢复、清空学习数据、重置晓灵 |
| `adapters/**` | 七个默认适配器，全部实现“门面 + ZhijingPlugin”；`DefaultZhijingPlugins` 负责默认依赖装配 |
| `host/ZhijingPluginHost.kt` | 用 Application 构造 `DefaultZhijingPlugins`，注册默认 Registry，暴露 `memory/paper/plan/class(Plugin)/spirit/integration/platform` |

## 生命周期语义

- 注册时只查重复 id；依赖缺失与循环依赖在 `start`/`startAll`/`startupOrder` 时检测。
- `start(id)` 先按拓扑序初始化传递依赖；`initialize` 抛错则状态置 `FAILED`，可重试。
- `stop(id)` 先停止所有直接/间接依赖它的已启动插件，再停止自身。
- 状态：`REGISTERED → STARTING → STARTED → STOPPING → STOPPED`，失败为 `FAILED`。
- `ZhijingPluginRegistry` 用协程 `Mutex` 串行化生命周期；注册/读取用同步锁保护。

## 装配与懒加载

`ZhijingPluginHost.create(application)` 会注册全部 7 个插件；`DefaultZhijingPlugins` 里的数据库、真题库、晓灵、课表源都在 `ZhijingPluginDependencies` 的 `lazy` 中，首次调用门面方法才真正打开。

```kotlin
val host = ZhijingPluginHost.get(application)
host.start()                       // suspend，按依赖顺序初始化
val today = host.plan.todayPlan(targetId).getOrThrow()
val summary = host.integration.homeSummary(evidence)
```

## 已知缺口（未编辑既有文件）

1. **笔记读取未默认接线**：`CourseNote` / `CourseNoteStore` 定义在 notes 的 Compose 文件中。为避免 plugin 包 import UI，`MemoryPlugin` 接收 `MemoryNoteSource`；Host 默认空实现，调用方可在 `create/get` 时注入。原有 `NoteBridge` 可继续作为 UI 层适配器。
2. **计划看板 V2 无 Room Repository**：现有 `PlanBoardRepository` 只有内存/会话实现。`PlanPlugin` 只包装 `ZhijingService` 的倒排计划；看板 V2 持久化未接管。
3. **示例卷大纲**：`PaperSampleSyllabus` 是 `internal` 的 UI 文件对象。`PaperPlugin.importMarkdown` 已保留 `syllabus` 参数，调用方需自行传入考点列表。
4. **Home/Report 证据类型**：桥接层仍以 `ZhijingService.EvidenceResult` 为输入；`IntegrationPluginAdapter` 在 adapter 内部做 DTO→服务结果转换，UI 不需要 import `ZhijingService`。

## 测试

- `app/src/test/java/com/poxiao/app/zhijing/plugin/ZhijingPluginRegistryTest.kt`：生命周期、重复 id、依赖顺序、并发 start、停止顺序、缺失依赖、环、失败重试。
- `MemoryAndPlanAdapterTest.kt`、`PaperPluginAdapterTest.kt`、`SpiritPluginAdapterTest.kt`、`ClassPluginAdapterTest.kt`、`IntegrationPluginAdapterTest.kt`、`PlatformPluginAdapterTest.kt`：用内存 Fake 验证适配器行为。
- `PluginDependencyGraphTest.kt`：默认依赖图无环 + import 规则静态扫描。

测试只依赖 JUnit4 + `runBlocking`，与现有单测风格一致；未运行 Gradle（按任务约束）。
