<div align="center">

# 🌌 南工破晓 (Poxiao)

> **“将大学生活里那些零碎、跳跃、失焦的时刻，重新组织成一个连贯的个人界面。”**

<p>
  <img src="https://img.shields.io/badge/Version-2.0.0-0F172A?style=for-the-badge&logo=git&logoColor=black" alt="Version 2.0.0" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin_2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Language Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="UI Jetpack Compose" />
</p>

[📖 项目简介](#-项目简介) • [⚡ 核心能力](#-核心能力矩阵) • [🎨 设计美学](#-设计美学) • [🚀 架构演进](#-架构演进与时间线) • [🛠️ 维护指南](#-工程与维护)

</div>

---

## 📖 项目简介

`南工破晓` 是一个面向校园学习与个人效率场景的 Android 原生应用。
它采用 **Kotlin + Jetpack Compose** 构建，并持续以 **Agent (智能体) 驱动** 的方式进行工程重构与演进。

### v2.0.0 当前版本

- 5 个底部入口，32 个路由页面，覆盖日课、真题库、动态规划、班级共学、教师端、灵宠、设置与备份。
- 日课四环：采、练、排、证；今天先做最该做的三件事，分别来自到期复习、新卡练习、刷题或考前模拟。
- 班级与教师后端：FastAPI + SQLite，JWT 会话，班级任务、学情预警、排行、学生详情、匿名问答和班级周报。
- 晓灵：事件归因、8 阶段成长、心情与提醒；首页接入真实学习事件。
- 多校教务兼容层：统一协议、适配器注册表、本科教务适配器、手动导入回退，页面只依赖通用模型。
- 测试：335 项 Android 单测，27 项后端测试；Release 包由 `./gradlew assembleHitszRelease` 构建。
- 当前版本号：`2.0.0`，versionCode `50`。

**v1.30.0 (Apex / Full Capability Completion & System Loop Enhancement — 全量功能完成与系统闭环增强)** 现已正式起版，并严格承接 `v1.29.0 Lens` 已封板的渲染底座。本轮不采用“先做一批、剩余拖入 `1.31/1.32`”的拆批策略，而是要求在 `v1.30.0` 内一次性完成执行闭环、考试作战、校园空间智能、学术产出、智能体跨域编排与最终统一收口。优化、热源压制和 debug 全部放在本版末阶段处理，但不允许以“后续版本再补”为理由留下占位页面、伪入口、半成品链路或未闭环功能。`v1.30.0` 的项目书、DS 验收清单与用户测试清单已作为本版正式交付物同步建立。

**v1.29.0 (Lens / High-Performance Render Core & True Liquid Glass Material System — 高性能渲染内核与真 Liquid Glass 材质系统)** 已在 `develop` 分支完成项目书要求的阶段 A/B/C/D/E 全量落地，并已完成用户编译终验与本地 Git 封板。阶段 A 完成现状考古与热源审计；阶段 B 完成性能止血；阶段 C 落地 Render Core 最小核心；阶段 D 落地真 Liquid Glass 材质系统；阶段 E 完成设备分档、BackdropSamplingPipeline 收口与版本文档同步。Shared / Local / None 路径现已全部成立：Shared 使用全局 backdrop host；Local 使用 scene recipe + `drawWithCache` 的软件局部采样、分层缓存与可降级复用；None 关闭 backdrop。RenderTier 自动判定+手动覆盖已接通；8 维材质 token 全部接线；命名体系统一为项目自有命名；Local 路径不再触碰高风险原生 local host，规避此前 `RenderThread SIGSEGV` 崩溃链。

### v1.30.0 阶段纸面留痕链

`v1.30.0 Apex` 的阶段留痕按“项目书 -> 阶段 A -> 阶段 B -> FINAL 收口链”归档，且只追加、不删除历史说明。

- 项目书：`docs/v1.30.0-项目书-Apex-全量功能完成与系统闭环增强-20260701.md`
- 阶段 A：`docs/v1.30.0-阶段A-功能总图与接口冻结-20260701.md`
- 阶段 A-02：`docs/v1.30.0-阶段A-02-全量实现任务拆解与施工编排-20260701.md`
- 阶段 B-01：`docs/v1.30.0-阶段B-01-ExecutionLoop执行闭环实现报告-20260701.md`
- 阶段 B-02：`docs/v1.30.0-阶段B-02-StudyBattle学习与考试作战实现报告-20260701.md`
- 阶段 B-03：`docs/v1.30.0-阶段B-03-CampusIntelligence校园空间智能实现报告-20260701.md`
- 阶段 B-04：`docs/v1.30.0-阶段B-04-AcademicOutput学术产出实现报告-20260701.md`
- 阶段 B-05：`docs/v1.30.0-阶段B-05-AgentOrchestration跨域编排实现报告-20260701.md`
- FINAL-01：`docs/v1.30.0-FINAL-01-统一联调放行记录-20260701.md`
- FINAL-02：`docs/v1.30.0-FINAL-02-统一优化任务书-20260701.md`
- FINAL-03：`docs/v1.30.0-FINAL-03-统一Debug放行记录-20260701.md`
- FINAL-04：`docs/v1.30.0-FINAL-04-DS全量验收任务书-20260701.md`
- FINAL-05：`docs/v1.30.0-FINAL-05-用户终验任务书-20260701.md`
- FINAL-06：`docs/v1.30.0-FINAL-06-文档收口清单-20260701.md`
- FINAL-07：`docs/v1.30.0-FINAL-07-本地Git封板任务书-20260701.md`

当前状态口径如下：

- 已放行：`FINAL-01`、`FINAL-03`
- 进行中：`FINAL-02`
- 待执行：`FINAL-04`、`FINAL-05`、`FINAL-06`、`FINAL-07`

### v1.30.0 FINAL-05 终验补记

本轮 `FINAL-05` 用户终验已确认，`v1.30.0` 在教务链路和学习统计链路上还存在一组必须纸面留痕的现行问题与架构结论：

- 教务链路不能再用单一 `loggedIn` 布尔代表全部状态，必须显式区分账号绑定态、会话态、缓存态、浏览态与事实态
- 课表能力必须遵循“缓存优先展示、静默校验会话、仅在真正需要在线数据时重连同步”的原则，禁止每次打开课表页都全量重拉教务
- 缓存可浏览不等于会话可用；无会话时不得伪装成“已连接”，也不得让刷新、切学期、切周、切日期进入假切换、错跳或静默无响应
- 浏览态与事实态必须彻底分离：`selectedDate` / `selectedWeek` 仅服务于课表浏览，凡标题或语义带“今日 / 当前 / 本周 / 学习数据 / 学习统计”的模块，必须基于 `LocalDate.now()`、当前自然周与真实快照计算
- 空周必须诚实显示为空周，禁止任何真实链路回退到 `AcademicSchedulePreview.schedule.courses` 之类的示例课程数据

当前已在终验中暴露并进入正式修复链的问题包括：

- 空教室入口最初仅支持首楼栋，楼栋切换能力不足
- 校园建议中“去图书馆专注”存在重复创建同名待办的问题
- 课表页在缓存态/断连态下曾出现错跳“更多”、跳登录、无响应与假切换并存的问题
- 真实空周曾被示例课表污染，根因是周课表网关对空课程使用了预览课程回退
- “学习数据”的周次口径仍会被页面浏览选择态污染，而不是真实当前自然周

以上问题不属于可无限后置的纯 UI 优化项，而属于 `v1.30.0` 当前必须收口的状态一致性、真实行为和数据语义问题。

**v1.28.0 (Ripple / Cross-Domain Change Awareness Prerequisites & Lightweight Refresh Signaling — 跨域变化感知前置与轻量刷新信号，阶段 A/B/C/D 已完成并封板)** 已在 `develop` 分支完成 `v1.27.0 Mesh` 阶段 C 阻塞项的完整承接。阶段 A 完成跨域变化感知边界审计；阶段 B 通过 `active` 参数建立页面级最小刷新前置；阶段 C 补齐 4 类稳定消费者（首页：snapshotSummary / welcomeSummary / assistantSummaries，课表页：reviewBlocks），均在"导航回页面时"稳定成立；阶段 D 完成路线固化与 v1.29.0+ 前置条件表。`ChangePropagator` 保持 `@Volatile` 核心形态，`AppEventBus` 未被扩写为跨页刷新总线，未新增第二套订阅系统。严格局限：消费者只在导航回页面时成立，不覆盖页面前台驻留时的跨域自动刷新。

**v1.27.0 (Mesh / Incremental Subscription Expansion & Control Shell Stratification — 增量订阅扩展与控制壳分层收敛，阶段 A/B 已完成，阶段 C 阻塞并转入 v1.28.0 前置)** 已在 `develop` 分支完成剩余高价值域边界审计、`Vocab` / `Schedule` 首批最小真实事件化接入与增量读取补齐。本轮严格承接 `v1.26.0 Flux` 已封板的增量传播主链、首批 4 域真实事件化、黑板式信号中枢与 correctness-first 全量回退原则，不重复 `v1.23.0 Nova` 的考古清理，不重复 `v1.24.0 Signal` 的正式信号主链接管，也不重做 `v1.25.0 Relay` 和 `v1.26.0 Flux` 已成立的中间层与传播链。经两轮实现、撤回和二次审计后，阶段 C 已确认在当前架构边界内无法找到至少 2 个不越界的稳定新增消费者，因此当前正式结论不是“全阶段完成”，而是“阶段 C 阻塞，阻塞项转入 `v1.28.0 Ripple` 前置处理”，继续确保 `v1.19.0 - v1.26.0` 除实现层重构外不发生职责干涉、边界回退或口径矛盾。

**v1.26.0 (Flux / Incremental Snapshot Propagation & Deep Control Shell Evolution — 增量快照传播与深层控制壳演进，已通过用户终验并封板)** 已在 `develop` 分支完成项目书定义的 `A-D` 四阶段交付、DeepSeek 复验收口、文档归档与用户编译验证。本轮严格承接 `v1.25.0 Relay` 已封板的黑板式信号中枢、第一层控制壳与 `Flux` 前置条件结论，不重复 `v1.23.0 Nova` 的考古清理，不重复 `v1.24.0 Signal` 的正式信号主链接管，也不重做 `v1.25.0 Relay` 已完成的黑板式信号中间层铺设。当前版本已完成三项核心结果：第一，统一快照体系已从“全量刷新优先”推进为“域级增量传播优先、必要时全量回退”的真实运行链，`UnifiedSnapshotLoader` 已形成首批 4 域的增量读取与异常/越界全量回退机制；第二，`SnapshotDelta`、`ChangePropagator` 与首批 `Todo` / `Focus` / `Review` / `Workflow` 域变化事件化已进入现行主链，真实写入点与事件传播链全部接通；第三，深层控制壳已开始轻量感知变化传播结果，但未新增第二套中枢、第二套快照系统或第二套编排器，继续确保 `v1.19.0 - v1.25.0` 除实现层重构外不发生职责干涉、边界回退或口径矛盾。用户已完成本轮编译验证并确认通过，`v1.26.0 Flux` 现进入正式封板状态。

**v1.25.0 (Relay / Blackboard Signal Hub & Control Shell Bootstrap — 黑板式信号中枢与控制壳初步落地，已通过用户终验并封板)** 已在 `develop` 分支完成项目书定义的 `A-D` 四阶段交付、文档收口与用户终验确认。本轮严格承接 `v1.24.0 Signal` 已封板的正式信号主链、TTL 缓存、迁移评估与后续路线固化结果，不重复 `v1.23.0 Nova` 的考古清理，也不回退 `v1.19.0 Current` 的工作流执行主链、`v1.21.x Fuse` 的唯一中枢与统一快照、`v1.22.0 Reactor` 的动态编排闭环以及 `v1.24.0 Signal` 的信号化主链结论。当前版本已完成三项核心结果：第一，`TodoBacklogSignal`、`ReviewPressureSignal`、`WorkflowBlockSignal`、`FocusGapSignal` 与 `CourseExamDensitySignal` 已完成第一轮标准化并形成统一黑板式信号中枢；第二，`Reactor`、简报与预警已通过第一层控制壳完成受控聚合/抑制接入，且不重写现有编排器；第三，`assistantExecutionAt` 已完成正式退役执行，`v1.26.0 Flux` 的增量传播前置条件与最小代码锚点已在文档层和代码层同步固化，继续确保 `v1.19.0 - v1.24.0` 除实现层重构外不发生职责干涉、边界回退或口径矛盾。

**v1.24.0 (Signal / Reactor Signalization & Snapshot Caching — Reactor 信号化改造与快照缓存，已通过用户终验并封板)** 已在 `develop` 分支完成本轮项目书定义的 `A-D` 四阶段交付，并完成正式收口。本轮不再重复 `v1.23.0 Nova` 已完成的考古、止血与清理，而是在其稳定基线上，把 `SignalSnapshot`、`DomainSignalMapper`、`SnapshotProvider` 与 `ReactorPlanningEngine.generatePlanFromSignals()` 从预埋最小原型推进成真正进入现行主链的正式工程能力，同时为 `UnifiedSnapshotLoader` 落地 500ms TTL 缓存、`forceRefresh` 强制刷新与单槽位 `CacheEntry` 线程安全发布语义。除主链改造外，`v1.24.0` 已补齐迁移评估与边界补齐结论，确认 `assistantExecutionAt` 为待退役字段、非核心调用方暂不强行接入 `SnapshotProvider`、`DomainSignalMapper` 阈值继续保持硬编码；并在文档层正式固化 `v1.25.0 Relay` 与 `v1.26.0 Flux` 的路线、风险与版本边界。`v1.24.0` 继续继承 `v1.19.0 Current` 的工作流执行主链、`v1.20.0 Nexus` 的主动层模型、`v1.21.x Fuse` 的唯一中枢与统一快照、`v1.22.0 Reactor` 的动态作战编排，以及 `v1.23.0 Nova` 的清理后稳定基线；除实现层重构外，不允许与 `v1.19.0 - v1.23.0` 发生职责干涉、边界回退或平行新造系统。

**v1.23.0 (Nova / System Archaeology, Performance Hemostasis and Kernel Reinvention — 系统现状考古、性能止血与创新内核预研，已完成项目书全量收口并封板)** 已在 `develop` 分支完成从现状考古到下代版本准备的全阶段收口。本轮不再把 `v1.23.0` 当作单纯的“下一轮大功能占位”，而是围绕 `v1.22.0 Reactor` 封板后暴露出的三类上游问题做了一次完整工程治理：第一，已通过全量能力普查、页面职责矩阵与功能状态分类，重新盘清当前真实功能、入口、隐性状态来源与不可达残留；第二，已完成性能热源测绘、第一轮止血与最小 profiling 基建，显式收敛高频派生属性重算、首页快照过宽触发链和 Reactor 内部重复计算；第三，已完成遗留物理清理、架构边界重建、信号契约预埋与下代版本路线图，明确 `v1.24.0 Signal` 将以 `Reactor` 正式信号化改造与快照缓存为首要主题。`v1.23.0` 继续继承唯一中枢、统一快照、工作流主链与真实执行回写账本，不回潮平行中枢、平行计划链或假重构；用户实机确认主要页面基本正常、发热略有改善，剩余滑动卡顿与流畅度问题作为后续性能债转入下一版本继续处理。

**v1.22.0 (Reactor / Personal Execution OS — 个人执行操作系统 1.0，已通过用户终验并封板)** 已在 `develop` 分支完成正式收口。本轮不是在 `v1.21.x Fuse` 之后平行再造一套“新作战中心”，而是把既有唯一跨域中枢 `WorkflowCenterScreen`、`v1.20.0 Nexus` 的主动层、`v1.19.0 Current` 的工作流层、`ReviewPlannerScreen` 中与复习冲刺/智能重排相关的执行编排能力，以及 `Todo` / `Pomodoro` 的真实执行回写链，统一收拢为同一套“动态作战编排内核”。最终已完成日内作战序列生成、异常后的动态重排、任务爆炸时的保底救火模式、考试周/冲刺周的战役编排，以及计划结果对待办/专注/复习/工作流的真实闭环写回；同时明确清理了平行作战卡、平行冲刺排序、第二套行动建议链与旧 bridge 残留。项目书、讨论记录、Mimo 实现提示词与 DeepSeek 验收提示词已形成完整归档基线。

**v1.21.1 (Fuse / Workflow Entry Polish — 统一中枢后的首页入口与信息表达精修，已通过用户终验并封板)** 已在 `develop` 分支完成本轮体验精修收口。本轮不再重做 `v1.21.0 Fuse` 已封板的结构主线，而是在唯一跨域中枢、统一快照、统一摘要和统一导航契约已经成立的前提下，继续处理首页和入口层的产品完成度问题。最终完成了四项核心收口：首页静态引导卡文案从“提示牌式表达”收敛为自然承接入口、`今日概览` 在不越权的前提下提升信息密度、首页整体风格与信息节奏继续统一、`More` 页中的领域页/工具页层级表达进一步整理，并真实消除了此前 `More` 中错误的“第二中枢”错觉。本轮继续严格遵守既有技术规范：不新增平行中枢，不新增平行摘要链，不让首页重新承担跨域行动编排，不借体验优化恢复 `v1.21.0` 已删除的旧逻辑。项目书、讨论记录、Mimo 实现提示词与 DeepSeek 验收提示词均已形成归档基线；用户终验确认本轮目标成立，`v1.21.1 Fuse` 进入正式封板状态。非阻断体验项已转入后续 `v1.21.x Fuse` 优化池，包括：首页两张过渡引导卡可继续弱化或直接删除、今日作战卡居中与拉宽显示优化、以及首页过渡态提示进一步收敛。

**v1.21.0 (Fuse / Information Architecture Convergence — 信息架构收敛与统一快照重构，已通过用户终验并封板)** 已在 `develop` 分支完成本轮架构收敛。本轮不再继续横向堆叠新功能，而是针对 `v1.20.0 Nexus` 审计暴露出的“多中枢并存、重复摘要引擎并行、overlay 与主分区导航分叉、导出与分析各自重算口径”等架构债进行了系统性收敛。`Fuse` 已将 `WorkflowCenterScreen` 固化为唯一跨域指挥中心，将首页收敛为轻量快照入口，让 `ReviewPlannerScreen`、`LearningDashboardScreen`、`ExportCenterScreen` 回归各自领域职责，并落地统一的 `UnifiedDomainSnapshot` / `UnifiedSummaryEngine` / 统一导航契约，真实清理重复组件、重复决策链和重复统计口径，不保留“旧逻辑还在跑”的残留路径。本轮继续严格遵守既有技术规范：不破坏 HiAgent `action:* + JSON` 协议，不新增平行中心页，不让 provider 差异穿透 UI，不把重构伪装成顺手美化或无关性能专项。项目书、讨论记录、Mimo 重构任务书和 DeepSeek 验收提示词均已形成归档基线；本轮用户终验通过后，`v1.21.0 Fuse` 进入正式封板状态。非阻断体验项已转入 `v1.21.1 Fuse` 后续优化池，包括：首页静态引导卡文案进一步收敛、`More` 层级继续统一、`今日概览` 视觉风格统一与信息密度增强。

**v1.20.0 (Nexus / Proactive Agent Command Center — 主动式 Agent 指挥中心 1.0，重构前置基线)** 已在 `develop` 分支完成主动式 Agent 指挥中心首轮成立与全量审计。本轮严格承接 `v1.19.0 Current` 的自治工作流中心基线，不平行新造第二套 Agent 系统，而是在既有 `WorkflowExecution`、`WorkflowActionBridge`、`WorkflowCenterScreen`、多智能体路由与动作执行闭环之上继续上抬一层“主动触发与计划编排层”。首期已形成五条主线基线：`Daily Briefing Agent`（今日作战卡）、`Risk Sentinel Agent`（风险预警）、`Goal Tracker Agent`（长期目标拆解与跟踪）、`Weekly Review Agent`（周报与复盘）以及 `Structured Action Plan`（结构化行动卡直连待办/专注/文档/工作流）。随后的架构审计确认：`Nexus` 已让主动指挥中心成立，但旧时代遗留的首页总览、复习计划中枢、学习数据分析页与导出中心摘要逻辑尚未同步退场，因此 `v1.20.0` 现作为 `v1.21.0 Fuse` 的重构输入基线保留。

**v1.19.0 (Current / Unified Workflow Center — 自治工作流中心 1.0，已通过用户验收并封板)** 已在 `develop` 分支完成收口。本轮将分散的 Assistant Action 升级为统一的自治工作流能力，以现有动作体系为母体，不破坏 HiAgent 既有 `action:* + JSON` 协议，不新建平行系统。首轮落地统一动作语义层（`CanonicalAction`、`WorkflowStep`、`WorkflowExecution`、`WorkflowStatus`、`WorkflowIntent`、`WorkflowTemplate`）、工作流解释层（基于现有动作链识别多步工作流，首期支持学习准备型、考试冲刺型、文档生产型三类模板）、工作流中心 UI 基线（活跃工作流与历史记录展示、Continue / Skip / Retry 人工接管入口）以及 `CanonicalAction` → 现有执行器的桥接闭环（`WorkflowActionBridge` 复用 `executeAssistantAction`，不另造第二套执行体系）。随后完成了工作流可发现性与首步体验优化：助手卡新增活跃工作流摘要卡片，工作流创建后自动执行第一步（后续步骤保留人工 Continue），`order_food` 在工作流中心补齐可见反馈。最终收口补齐了多智能体真实 provider 追踪、`reasoningContent` 与正文隔离、HiAgent/DeepSeek/Spark 降级链路透明化、工作流文档正文局部回填与 `actualProvider` 全生命周期透传。用户实测确认：思考过程可折叠查看，火山链路在服务异常时可自动降级到 DeepSeek，工作流文档生成首轮正常，多模态在 DeepSeek 不支持时按预期降级。已知非阻断限制是导出到 Word 时 LaTeX 数学公式暂不能原生保真显示。

**v1.18.3 (Bedrock / Core Slimming & Contract Hardening — 行为保持型瘦身重构，收口中)** 当前在 `develop` 分支收口。本轮聚焦核心边界收敛与职责拆分：将 `HomeScreen` 从超级装配文件拆分为薄壳协调器，下沉状态装配、动作分发、事件监听、模块渲染至独立层；将 `sceneEngine` 初始化与启动外提；收敛 `AppEventBus` 使用边界，收拢事件发布与刷新判断；聚合 Home Store 实例入口，下沉典型写路径；拆分 `MultiAgentRouter` 职责，将 provider 选择、prompt 注入、fallback 策略边界收敛至独立 policy 类。此外，本轮还完成了三项高频交互优化：助手持久化降频（草稿保存与结构保存拆分、消息重复解析减负、统一写锁收口竞争风险）；首页刷新粒度治理（从单总开关收敛为 Todo/Focus 语义域分流，排除 `DocumentGenerated`/`MemorySaved`/`SceneTriggered` 的无意义 dashboard 刷新）；Rescue/Vocab 高频交互修补（Rescue 最近查询即时回流、Vocab stats 实时更新、dailyWords 会话稳定快照）。该版本为行为保持型重构，不新增功能，不改变用户可见行为。

**v1.18.2 (Agent Fallback & Context Linkage — 开发候选版)** 已在 `develop` 收口。本轮聚焦多智能体稳定性与首页联动基线：补入 `PreferencesManager` 统一管理 SharedPreferences 入口；在 `MainActivity` 启动时预热偏好存储；为 `MultiAgentRouter` 增加火山 Agent 失败时的自动降级逻辑，优先切到 DeepSeek，再兜底 Spark，并按需注入 `CampusKnowledgeFallback` 的校园知识摘要；新增 `AppEventBus`、`SceneScriptEngine` 与 `HomeContextEngine`，让 AI Action 可以驱动首页数据刷新、晨间场景触发与情境化问候。

**v1.18.1 (UI Polish & IME Fix — 全局 UI/UX 修复与键盘适配)** 现已发布。本次更新对全应用进行了系统性 UI/UX 审查与修复。在 `PoxiaoPalette` 中新增 `warning` 语义色（浅色主题棕色 `#9A5B34`、深色主题亮橙 `#FFB74D`），替换课表冲突、登录过期、难度星级等 6 处硬编码颜色为 palette 适配色。修复首页快捷入口、课表日期单元格等 4 处 `Color.White.copy(alpha=...)` 在暗色主题下不可见的问题。修复课表魔法棒按钮 24dp、词库操作按钮 32dp、更多导航行 40dp 等触摸目标低于 Android 推荐 48dp 最小值的问题。为 VocabScreen（6 处）和 HomeVocabModuleCard（4 处）的交互图标补充 `contentDescription` 无障碍描述。将课表单元格 `requiredHeight(108.dp)` 改为 `heightIn(min=108.dp)` 防止大字体模式裁切。将课表魔法棒 emoji 替换为 `AutoAwesome` Material 图标。修复首页智能体输入框被输入法遮挡的问题：为 `ScreenColumn` 的 LazyColumn 底部 padding 添加 `WindowInsets.ime` 感知。清理 VocabScreen（3 个）和 MoreScreenBuilders（1 个）未使用的 import。

**v1.18.0 (Vocab Challenge — 四六级/考研单词挑战)** 现已发布。本次更新实现了白皮书新构想 B，新增"每日单词"功能模块。在"更多"页面新增"每日单词"入口，点击进入全屏词库管理页面（支持背词/测试/词库管理三个 Tab）。内置 200 个高频词（CET4 80 + CET6 60 + 考研 60），支持 SM-2 间隔重复算法、闪卡翻转背词、英译中选择题测试、自定义词添加/批量导入/导出、按级别筛选与搜索。集成 Gamification 系统（背词 +2 XP，测试答对 +3 XP）。首页新增"每日单词"模块卡片，支持内嵌闪卡翻转与今日进度展示。

**v1.17.0 (Research Assistant — 学术文献翻译摘要)** 现已发布。本次更新实现了白皮书 Task [17]，新增 `RESEARCH_ASSISTANT_SYSTEM_PROMPT`，当用户粘贴英文论文摘要或提到"论文"、"文献"等关键词时，AI 自动输出结构化中文文献分析报告（研究目的/方法论/关键发现/局限性/课程关联），用 emoji 标记各部分便于快速扫读。纯 Prompt 工程，零 UI 改动。

**v1.16.0 (Rescue Guide — 挂科急救 48h 生存指南)** 现已发布。本次更新实现了白皮书 Task [5]，新增"挂科急救"首页模块卡片，内置 20 门哈工深高频挂科课程种子数据（覆盖理学院、计算机学院、电信学院、机械学院、经管学院），支持课程搜索和速成建议展示。新增 `RESCUE_GUIDE_SYSTEM_PROMPT`，当用户提到"挂科"、"急救"等关键词时，AI 自动生成精确到小时的 48 小时极限复习计划并联动番茄钟。预埋知识库 D 接口，后续灌入历年真题即可无缝联动。

**v1.15.0 (Native Document Generation — PPT/Word 一键生成)** 现已发布。本次更新实现了白皮书 Task [16]，使用 Apache POI 在 Android 端原生生成 .docx / .pptx 文件，替代了之前的 Markdown 导出方案。支持 Markdown 标题、列表、粗体/斜体、引用等格式解析，生成的文档带有破晓绿色调主题和微软雅黑字体排版。优化了 System Prompt 使 AI 在触发文档生成时自动输出完整的 Markdown 正文。用户点击 ActionPill 后系统直接生成 Office 文件并通过系统查看器打开。

**v1.14.0 (Hidden Achievements — 校园隐藏成就)** 现已发布。本次更新实现了白皮书 Task [24]，新增 12 个行为/隐藏成就（"初入江湖"、"修仙真人"、"美食探险家"等），基于 SharedPreferences 持久化解锁状态。在任务完成、番茄钟专注、等级提升、首页美食推荐等 6 个事件入口注入成就检查点，解锁时弹出弹簧缩放 + 辉光脉冲庆祝动画。在待办工作台新增可展开"成就墙"面板，已解锁成就高亮显示，隐藏成就未解锁时显示"???"。

**v1.13.1 (Academic Jargon De-obfuscator — 学术反黑话)** 现已发布。本次更新实现了白皮书 Task [18]，在 `MultiAgentRouter` 中注入 `JARGON_DEOBFUSCATOR_SYSTEM_PROMPT`，当用户粘贴超过 50 字的官方通知/公告并包含"翻译"、"人话"、"反黑话"等关键词时，AI 自动将"赋能、抓手、对齐颗粒度"等官话翻译成简洁可执行的白话文，提取时间/地点/行动项并用 emoji 标记。纯 Prompt 工程，零 UI 改动。

**v1.13.0 (Food Blind Box — 食堂吃啥)** 现已发布。本次更新实现了白皮书 Task [7]，新增"今天吃啥"首页模块卡片，内置 35 个哈工深食堂菜品数据（覆盖荔园一/四食堂、综合楼食堂），基于时间段（早/午/晚/夜宵）智能筛选并随机推荐，支持去重（最近 5 次不重复）。同时注册了 `action:order_food` 到 ActionPill 系统，AI 可触发外卖拼单弹窗。新增 `FoodStore` 推荐引擎与 `OrderFoodDialog` 二维码弹窗组件。

**v1.12.0 (Gamification Engine — 哈工深修仙传)** 现已发布。本次更新为 Todo 待办系统叠加了修仙主题的 XP / 等级激励引擎。新增 `GamificationStore` 持久化模块（SharedPreferences + JSON），实现 10 级修仙境界体系（练气期 → 大罗金仙）；在任务完成 (`toggleTodoTaskAction`) 和专注回写 (`recordTodoFocusProgress`) 两个入口注入 XP 奖励逻辑，支持按四象限差异化 XP 分配与连续完成天数 bonus；在 `TodoOverviewCard` 新增 GamificationBar 进度条组件，实时显示当前境界、XP 进度与连续天数；新增 `LevelUpCelebrationOverlay` 升级庆祝动画（弹簧缩放 + 辉光脉冲 + 粒子轨道 + 触觉反馈）。全部为纯增量功能，不修改现有 Todo 数据模型与业务逻辑。

**v1.11.9 (Scroll Performance Optimization)** 现已发布。本次更新针对全应用滑动卡顿进行了系统性性能优化。将 10 个文件中 25+ 处函数内 Regex 编译提升为顶层常量（含 `MultiAgentRouter` 三路由正则），为 6 个页面 11 处缺失 key 的 `LazyList` 补全稳定标识符，使用 `remember` 缓存 `ExportCenterScreen.buildItems` 等重计算并修正 `derivedStateOf` 用法，为 `SmoothSuperellipseShape` 添加 Path 尺寸缓存（消除 96 步三角函数重复计算），将 `RadarChart` 的 `Paint` 对象从每帧分配移至 `remember`，缓存 4 处 `Brush.verticalGradient` Modifier 链，将 `rememberHapticManager` 从 items 循环内提升至外部，并将 `CourseNotesScreen` 和 `HomeAssistantModuleCard` 中 22 处 `RoundedCornerShape` 提升为文件级常量。全部改动均为内部性能优化，不改变任何 UI 外观和业务功能。

**v1.11.8 (Agent Fixes & Local Engine)** 现已发布。本次更新修复了由于前期重构导致的大面积 Kotlin 编译报错（如 `onSend` 参数缺失、`TodoFilter` 包引入错误等）。此外，作为 Task [28] 的后端引擎延伸，在工作区根目录全新开发了 `generate_doc_engine.py` 自动化文档生成脚本，彻底实现了从 App 端侧 Action 触发到本地物理 Office 文档生成的全链路基建。

**v1.11.7 (Multimodal Vision Engine)** 现已发布。本次更新全面落实了极客构想中的 Task [4] 与 Task [16]。完成了端侧图片选择器与多模态负载的 UI 基建，并在底层网络客户端 (`VolcengineAgentClient` 和 `SparkAgentClient`) 实现了带有图片信息的 Payload 构建。同时，深度打通了“大模型生成 -> Python Office 排版”的极限交付闭环，并更新了 `ActionPill` 在文档生成动作触发时的波纹物理动画反馈，标志着本系统开始具备真实世界的视觉感知与生产力输出。

**v1.11.6 (Toxic Interview Simulator)** 现已发布。本次更新新增实验性压迫感对抗功能。在“界面偏好”中加入 `isToxicInterviewMode` 全局开关。开启后，App 内将注入极其严厉的 System Prompt 覆盖，强制伴读管家化身为大厂技术面试官，进行无情的漏洞审视与压力测试。同时全局 UI 联动发出红色警告提示，极大丰富了多智能体角色的情感张力。

**v1.11.5 (Document Auto-Generation)** 现已发布。本次更新新增跨端一键生成 `.docx` 与 `.pptx` 能力。基于 Python-docx/pptx 编写了独立的后端排版引擎，支持 Markdown 语法至原生 Office 格式的无缝转换。App 端新增 `action:generate_document` 指令解析与专属 `ActionPill` UI，彻底打通了“大模型撰写 -> Python 排版 -> 端侧分享”的极限交付生产力链路。

**v1.11.4 (End-to-Cloud Action Sync)** 现已发布。本次更新制定并发布了云端 HiAgent 终极版 System Prompt，在端侧完成了全域联动闭环：增加了 `action:remember` 记忆沙盒写入、`action:map_navigation` 物理空间导航、以及 `[emotion]` 情感状态拦截器。同时使用 `remember` 物理缓存重构了极其耗费 CPU 的正则扫描器，彻底消除了聊天列表上下滑动时的正则重组卡顿。

**v1.11.3 (Knowledge Base Refactoring)** 现已发布。本次更新彻底重构了云端知识库架构，设计了“12维垂直物理分离”规范，并为解决云端并发与Token溢出限制，开发了专用的 Python 脚本，将 12 维颗粒度文件自动注入 Markdown 锚点与 TOC 目录，合并为 3 大核心基座文件（政策、大纲、经验），实现了零语义串烧的精准召回与端云性能平衡。

**v1.10.2 (Agent Network Core & Swipe Stutter Fix)** 现已发布。本次更新完成了底层渲染生命周期的终极优化：彻底解决了全面屏手势（如上划返回桌面）时由 GPU 渲染过载导致的系统级过渡动画卡顿（抽搐）问题，通过注入 `LocalWindowInfo.current.isWindowFocused` 实现了毫秒级 GPU 降级。此外，端侧智能体中枢网络 (`MultiAgentRouter`) 与火山引擎 (HiAgent) 的网络层已成功闭环，实现了抗 TCP 断连 (EOFException) 的防御性 SSE 流式解析，并在端侧支持 `ActionPill` 的原生渲染转换。

**v1.10.1 (Knowledge Base Compliance & Isolation)** 现已发布。本次更新完成了 C库（自救群民间资料）的深度合规清洗与多级分类隔离，彻底剥离了可能触碰红线的严重违规与敏感文件，并重新生成了脱敏且干净的三维知识库压缩包。所有安全合规资料已准备就绪，确保火山 Agent 平台数据输入的纯净性。

**v1.10.0 (Multi-Agent Router & Context-Aware AI)** 现已发布。本次更新标志着项目从“静态效率工具”全面进化为“全域主动式伴读管家”。我们抛弃了单一模型的限制，自主构建了**多智能体路由中枢 (Multi-Agent Router)**。系统能够根据用户的意图（闲聊/日程 vs. 高数/代码推理），动态将请求路由至“星火”或“DeepSeek V4 Pro”模型。此外，AI 现已具备**本地数据感知 (Context-Awareness)** 能力，可基于当前时间、真实课表、待办进度提供千人千面的问候，并通过**多模态仪表盘 (Multimodal Dashboard)** 自动拦截 AI 输出的 Markdown 并将其原生地渲染为雷达图，彻底实现本地数据联邦与 AI 隐私计算的完美结合。

**v1.9.8 (Spatial Physics & Emotion Engine)** 现已发布。引入了更极致的空间物理引擎交互，全面铺装了 `bouncyClick` 弹簧物理触感与液态空状态 (`LiquidEmptyState`)，并在更多模块下发了基于陀螺仪的视差微交互。

**v1.3.0 (Ultimate Calculator)** 现已发布。本次更新对标国际顶级 App 的终极交互形态，科学计算器引入全局撤销/重做堆栈 (Undo/Redo Stack) 以防长公式误删；全面引入键盘侧滑输入 (Swipe-on-Keys) 系统，彻底移除了占用空间的二级高级面板，将高级函数（如 sin, cos, ln, 根号, 幂次等）集成至主键盘的滑动交互中，实现操作零层级跃迁。

**v1.2.9 (Workspace Header Layout Fix)** 现已发布。本次更新针对科学计算器的顶部信息卡片（Workspace Header）进行了空间优化，将其内部的标题与副标题由纵向排列改为横向紧凑排列，大幅缩减了卡片的垂直高度。此修复有效解决了进入各专业计算模块时，顶部卡片过大导致遮挡下方操作面板和输入区的问题，同时恢复了经典的模块命名体系，进一步提升了专业工具的空间利用率和交互视野。

**v1.2.8 (Pro Toolchain & Gesture Evolution)** 现已发布，标志着全能工具链进入 Pro 时代。全面重构了方程、复数、向量等专业模块，引入极坐标支持与 Durand-Kerner 算法；同时为历史记录注入了侧滑删除等手势交互，实现了对齐国际一流 App 的交互深度。

---

## ⚡ 核心能力矩阵

| 领域 | 核心模块 | 状态与说明 |
| :--- | :--- | :--- |
| 📚 **学习主线** | 课表 / 考试周 / 复习计划 | **联动增强**：复习任务智能嵌入课表，支持冲突一键调优 (🪄)。 |
| 🎯 **执行主线** | 待办 / 专注 / 数据看板 | **闭环写回**：番茄钟专注达成后自动同步复习进度与掌握度成长。 |
| 🤖 **智能助手** | 简报推送 / 魔法调优 | **多智能体 (MAS)**：基于并行专家协程与 DeepSeek 反思协议，实现实时动态推理与服务。 |
| ⚙️ **产品线矩阵** | hitsz / academic / lite | **多版本适配**：支持产品线能力裁剪（哈深/通用教务/轻量版）。 |
| 🧮 **科学工具** | 极致计算器 | **全域进化**：支持 13+ 专业模块，采用 Golden Flow 布局与双主题极致美学。 |

---

## 🎨 设计美学

项目建立了一套完整的 UI/UX 规范，确保在任何场景下都能传达出宁静与专注的质感：

- **🌲 森林感中式配色**：采用更具生命力与宁静感的森系深色调（如 `PineInk`, `ForestDeep`, `Ginkgo`）。
- **🪟 液态玻璃 2.0 (Liquid Glass)**：支持 **星辉雾晶 / 冰川透镜 / 深邃星瞳** 三种高定风格；引入基于低通滤波校准的 **陀螺仪物理视幕动效**，全局应用动态雾度与内阴影。
- **🌓 Obsidian Neon 双主题**：
  - **Light (清透)**：极简白色基调，辅以 ForestGreen 森林绿点缀，清爽通透。
  - **Dark (Hacker/Obsidian)**：深邃黑色背景，辅以 0xFF66FFB2 荧光绿霓虹勾勒，科技感十足。
- **📳 全局触觉反馈 (HapticFeedback)**：在计算器按键、列表切换、功能跳转中实装系统级震动反馈，提供真实的物理实体操作感。

---

## 🏷️ 次版本代号体系

项目对每条 `1.Y.x` 次版本线绑定一个固定英文代号，要求简短、可读，并尽量采用自然界、科学界或工程界意象命名。`Z` 位修订版本默认继承所属 `Y` 位代号，因此文档、README、Tag 注释和版本说明必须保持同一口径，只允许追加，不允许删改历史说明。

| 次版本线 | 英文代号 | 语义锚点 |
| :--- | :--- | :--- |
| `v1.0.x` | `Dawn` | 首次成形与工程破晓 |
| `v1.1.x` | `Bridge` | 全域联动与多产品线桥接 |
| `v1.2.x` | `Prism` | 多智能体与 Liquid Glass 折射升级 |
| `v1.3.x` | `Vector` | 数学输入、求解与方向控制 |
| `v1.4.x` | `Lattice` | 数据网格化与结构化输入 |
| `v1.5.x` | `Pulse` | 灵动屏、光效与触觉脉冲 |
| `v1.6.x` | `Catalyst` | CAS 与单位系统催化成形 |
| `v1.7.x` | `Orbit` | 路由与交互细部收束 |
| `v1.8.x` | `Quartz` | 渲染硬化、手势修补与稳定化 |
| `v1.9.x` | `Obsidian` | UI 去噪、黑曜石质感与系统化 |
| `v1.10.x` | `Beacon` | 多智能体路由与网络灯塔 |
| `v1.11.x` | `Matrix` | 智能体能力网扩展与本地引擎矩阵 |
| `v1.12.x` | `Ascent` | 修仙成长与激励爬升 |
| `v1.13.x` | `Echo` | 校园生活服务与信息回响 |
| `v1.14.x` | `Halo` | 隐藏成就与庆祝光环 |
| `v1.15.x` | `Foundry` | 原生文档生成与生产力锻造 |
| `v1.16.x` | `Lifeline` | 挂科急救与生存导向支持 |
| `v1.17.x` | `Atlas` | 学术文献理解与知识承载 |
| `v1.18.x` | `Bedrock` | 内核瘦身、契约硬化与边界收敛 |
| `v1.19.x` | `Current` | 工作流中心、状态推进与执行流 |
| `v1.20.x` | `Nexus` | 主动触发、目标编排与 Agent 指挥中枢 |
| `v1.21.x` | `Fuse` | 信息架构收敛、统一快照与导航融合 |
| `v1.22.x` | `Reactor` | 动态作战编排、执行重排与个人执行操作系统 |
| `v1.23.x` | `Nova` | 系统现状考古、性能止血与创新内核预研 |
| `v1.24.x` | `Signal` | Reactor 信号化改造与快照缓存 |
| `v1.25.x` | `Relay` | 黑板式信号中枢与控制壳初步落地 |
| `v1.26.x` | `Flux` | 增量快照传播与深层控制壳演进 |
| `v1.27.x` | `Mesh` | 增量订阅扩展与控制壳分层收敛 |
| `v1.28.x` | `Ripple` | 跨域变化感知前置与轻量刷新信号 |
| `v1.29.x` | `Lens` | 高性能渲染内核与真 Liquid Glass 材质系统 |
| `v1.30.x` | `Apex` | 全量功能完成与系统闭环登顶 |

---

## 🧭 项目书继承与废止矩阵

为避免历史项目书被误读为“当前仍然生效的全部实现指令”，`v1.19.0` 至 `v1.30.0` 的验收、阻塞与回档统一按下表理解。原则是：历史项目书长期保留，作为阶段基线与回溯依据；但凡后续版本已明确收编、替代、转前置或退职责的条款，必须以更新版本口径为准，不允许回潮。

| 版本 | 继承关系 | 当前判定口径 |
| :--- | :--- | :--- |
| `v1.19.0 Current` | 建立统一动作语义、工作流执行主链与 `WorkflowCenterScreen` 基线，被 `v1.20.0+` 持续继承 | **持续有效**：`WorkflowExecution`、`WorkflowActionBridge`、`Continue / Skip / Retry` 等仍是现行执行底座 |
| `v1.20.0 Nexus` | 在 `Current` 之上新增主动层（简报、风险、目标、周报、行动卡），后续由 `Fuse` / `Reactor` 收编 | **部分被后版吸收**：主动层目标与模型有效，但多中枢并存、平行摘要链只作为历史问题背景，不再是现行实现指令 |
| `v1.21.0 Fuse` | 对 `Current + Nexus` 做唯一中枢、统一快照、统一摘要、统一导航收敛，`v1.21.1` 与 `v1.22.0` 继续继承其主结构 | **主体持续有效**：唯一中枢、统一快照、领域单责仍是现行硬边界 |
| `v1.21.1 Fuse` | 在 `v1.21.0` 封板结构上做入口与信息表达精修，被 `v1.22.0` 直接承接 | **持续有效**：属于体验收口层，不改变主结构口径 |
| `v1.22.0 Reactor` | 收编 `Current` 工作流主链、`Nexus` 主动层与复习冲刺/执行回写链，升级为动态作战编排内核 | **已实现并封板**：作为下一版本继续继承的现行工程基线 |
| `v1.23.0 Nova` | 在 `v1.22.0` 封板现场上完成“现状考古 + 性能止血 + 创新内核预研 + 下代版本准备”全链收口，为 `v1.24.0+` 新功能增长建立可信底座 | **已实现并封板**：作为 `v1.24.0` 立项前的最新稳定工程基线 |
| `v1.24.0 Signal` | 在 `v1.23.0` 稳定基线之上完成 `Reactor` 正式信号化改造、快照缓存、迁移评估与下代路线固化，并把 `v1.25.0 Relay` / `v1.26.0 Flux` 的路线前置写入项目书 | **已通过用户终验并封板**：当前作为 `v1.25.0 Relay` 与 `v1.26.0 Flux` 的稳定信号主链基线 |
| `v1.30.0 Apex` | 以 `v1.29.0 Lens` 已封板的渲染底座为承载层，在同一版本内完成执行闭环、考试作战、校园空间智能、学术产出、智能体编排与最终统一收口 | **当前起版**：不允许拆批次，不允许把主功能拖入 `v1.31/v1.32`，DS 验收与用户测试清单已同步建立 |
| `v1.29.0 Lens` | 在 `v1.28.0 Ripple` 已完成的页面级变化感知前置基础上，正式处理高热渲染链、页面挂载失控与塑料感 Liquid Glass 的架构级问题 | **已完成用户终验与本地 Git 封板**：RenderBudgetGovernor、SurfaceGraph、MountPolicy 2.0、Motion Source Splitter、BackdropSamplingPipeline、Material Token System 已全部接通；Shared/Local/None 路径成立，Local 采用软件局部采样与缓存复用；RenderTier 自动+手动已接通；8 维 token 全部接线；命名体系统一 |
| `v1.28.0 Ripple` | 在 `v1.27.0 Mesh` 阶段 C 阻塞事实基础上，正式处理“跨域变化如何合法触发页面刷新”的前置架构问题 | **阶段 A/B/C/D 已完成**：阶段 A 边界审计；阶段 B `active` 前置；阶段 C 4 类消费者成立（导航回页面时）；阶段 D 路线固化与 v1.29.0+ 前置表。消费者只在导航回页面时成立，前台驻留时未覆盖 |
| `v1.27.0 Mesh` | 在 `v1.26.0` 增量传播主链基础上推进剩余高价值域事件化、合法订阅扩展与控制壳分层收敛 | **阶段 A/B 已完成，阶段 C 阻塞**：`Vocab` / `Schedule` 审计、首批最小真实事件化与增量读取已落地；合法订阅扩展因缺少跨域稳定刷新锚点转入 `v1.28.0 Ripple` 前置，不按全阶段完成口径封板 |
| `v1.26.0 Flux` | 在 `v1.25.0` 黑板式信号中枢与第一层控制壳基础上推进增量快照传播、域级变化事件化与深层控制壳演进 | **已通过用户终验并封板**：`SnapshotDelta`、`ChangePropagator`、首批 `Todo` / `Focus` / `Review` / `Workflow` 域变化事件化、增量优先/全量回退链与深层控制壳轻量感知已完成收口，不允许干涉 `v1.19.0 - v1.25.0` 已封板结论 |
| `v1.25.0 Relay` | 在 `v1.24.0` 信号主链基础上推进各域信号标准化、黑板式信号中枢与控制壳初步落地，并为 `v1.26.0 Flux` 准备增量传播前置条件 | **已通过用户终验并封板**：阶段 `A-D` 已补齐并完成用户终验，当前作为 `v1.26.0 Flux` 的直接承接基线，不允许干涉 `v1.19.0 - v1.24.0` 已封板结论 |

### 口径特别说明

- `v1.21.0` 中关于 `ReviewPlannerScreen` 的“考试冲刺”“复习与待办、专注的桥接”等描述，表示当时版本阶段的职责边界。
- 自 `v1.22.0 Reactor` 起，这些跨域作战编排职责正式上收至 `WorkflowCenterScreen` 与 `ReactorPlanningEngine` 主链。
- 因此，`ReviewPlannerScreen` 在当前现行口径下只保留复习域数据准备、候选项筛选、排序因子展示与执行反馈，不再作为跨域总编排入口。
- 审计 `1.19-1.22` 是否“全量完成”时，必须区分“历史版本在当时是否完成”与“该条款今天是否仍属现行要求”，不能把已被后版替代的历史职责当成当前缺口。
- 自 `v1.25.0 Relay` 起，只允许在域信号标准化、黑板式信号中枢、控制壳聚合与受控抑制层等实现细节上重构，不允许干涉 `v1.19.0 Current` 的执行主链、`v1.21.x Fuse` 的唯一中枢与统一快照、`v1.22.0 Reactor` 的动态编排闭环、`v1.23.0 Nova` 的清理与边界重建结论，以及 `v1.24.0 Signal` 已封板的信号主链与 TTL 缓存结论。

---

## 🚀 架构演进与时间线

<details>
<summary><b>⏳ 点击展开完整迭代纪年表</b></summary><br>

| 阶段 | 代号 | 工程推进与成果 |
| :---: | :--- | :--- |
| `01-07` | **奠基** | 完成从单体大文件到模块化结构的初步拆分，建立 Git 归档与规范基线。 |
| `08` | **全域深拆** | **原子级解耦**：完成 Scaffold, Todo, Schedule, More 等核心模块的 Thin Shell 改造。 |
| `09` | **联动增强** | **逻辑闭环** | 实现复习-待办-课表-番茄钟四端联动，支持掌握度智能写回。 |
| `10` | **多产品线** | **架构演进** | 引入 hitsz / academic / lite 产品线方案，支持能力感知的动态裁剪。 |
| 11 | **多智能体** | **内核升级** | 落地基于 `async` 的并行专家网络与 DeepSeek 反思协议，实现主动式助理。 |
| 12 | **极致 UI** | **视觉升维** | 落地 Liquid Glass 2.0，重塑卡片排版留白，增加 SharedElement 共享元素路由过渡与全局 Haptics 触觉物理反馈。 |
| 13 | **v1.2.0** | **多智能体与液态玻璃 2.0 (MAS & Liquid Glass 2.0)** | 落地基于协程并行的专家智能体系统 (Multi-Agent System)，UI 引入物理视差陀螺仪动效与风格无级自定义。实现主动式学务助手与高定物理动效。 |
| 14 | **v1.2.1** | **骨架屏与修复 (Skeleton & Fixes)** | 全面引入骨架屏 (SkeletonPlaceholder) 过渡状态，修复多处编译时重声明与模型冲突。优化了应用启动时的空间连贯性。 |
| 15 | **v1.2.2** | **陀螺仪调优 (Gyroscope Refinement)** | 为陀螺仪视差引入 Leaky Integrator 自居中算法，解决初始姿态偏移与抖动问题。提升了 UI 在动态握持下的防抖平滑度。 |
| 16 | **v1.2.3** | **全局组件大一统 (Global Unity)** | 将二级页面老旧 Surface 替换为 LiquidGlass，引入顶层 Z 轴悬浮岛 (Floating Header) 布局。消灭应用内部风格割裂感。 |
| 17 | **v1.2.4** | **人机工程学重构 (Ergonomics Overhaul)** | 对重度输入模块进行视线焦点与按键网格重组，支持不等宽键盘与实时公式推演反馈。提升了计算过程中的交互顺滑度。 |
| 18 | **v1.2.5** | **便当盒布局 (Bento Box Layout)** | 彻底重构首页模块加载引擎，全面引入 Bento Box (便当盒) 交错网格布局。大幅提升首页仪表盘科技感与空间利用率。 |
| 19 | **v1.2.6** | **黄金流交互革命 (Golden Flow)** | 彻底重构科学计算器，采用固定底部键盘布局，引入 `FocusTarget` 全局焦点路由系统。解决了长列表滚动交互的痛点。 |
| 20 | **v1.2.7** | **黑曜石霓虹进化 (Obsidian Neon)** | 全量落地计算器双主题美学 (清透 / 黑曜石)，为交互组件注入物理级 HapticFeedback。提升了操作的物理反馈质感。 |
| 21 | **v1.2.8** | **专业工具链与手势 (Pro Toolchain)** | 重构方程、复数、向量等专业模块，支持极坐标运算；为历史记录引入侧滑删除 (Swipe-to-Dismiss) 高阶交互。 |
| 22 | **v1.2.9** | **工作区头部修复 (Header Layout Fix)** | 优化顶部信息卡片排版，将标题由纵向改为横向紧凑排列，解决了进入模块时卡片遮挡操作面板的空间冲突问题。 |
| 23 | **v1.3.0** | **终极计算器 (Ultimate Calculator)** | 引入 Swipe-on-Keys 全域侧滑交互、Undo/Redo 堆栈、Base-N 实时预览与智能括号补全。实现了操作零层级跃迁。 |
| 24 | **v1.3.1** | **自然数学引擎 (Natural Math Engine)** | 实现自然数学渲染 (WYSIWYG)，支持分式、根号递归排版。开发物理光标 (Logical Cursor) 逻辑跳转系统。 |
| 25 | **v1.3.2** | **感知增强 (Intelligence Awareness)** | 引入实时函数图像预览 (Graphing Sparkline)，利用物理引擎实装光标刻度感触觉。增强了公式输入的直观物理感知。 |
| 26 | **v1.3.3** | **单位感知计算 (Unit-Aware Computation)** | 科学计算器支持物理单位感知计算，实现 `UnitDimension` 量纲代数系统。支持单位自动推导与兼容性校验。 |
| 27 | **v1.3.5** | **架构稳定性加固 (Stability Refinement)** | 实施递归深度监控 (上限 100 层) 与表达式长度限制。注入全局 `runCatching` 异常拦截器，杜绝 StackOverflow。 |
| 28 | **v1.3.6** | **渲染管线修复 (Pipeline Fix)** | 修正 Compose 渲染管线中的非法 Composable 调用。下沉 UI 防御逻辑至解析层，实现“静默降级”渲染机制。 |
| 29 | **v1.3.7** | **历史记录稳定性 (History Stabilization)** | 引入 `HistoryRecord` 唯一标识符系统 (UID)。解决 `LazyColumn` 在 `reverseLayout` 下使用非稳定 Key 导致的滑动闪退。 |
| 30 | **v1.3.8** | **可视化网格输入 (Natural Grid Input)** | 重构矩阵与向量模块为可视化网格布局，支持物理单元格导航与嵌套渲染。实现类似 Excel 的无缝单元格跳转交互。 |
| 31 | **v1.3.9** | **方程可视化革命 (Equation WYSIWYG)** | 彻底重构方程模块为所见即所得 (WYSIWYG) 布局，支持系数网格的物理焦点导航。 |
| 32 | **v1.4.1** | **统计数据网格化 (Statistics Data Grid)** | 重构统计模块为专业数据网格布局，支持 X/Y 序列的可视化编辑与物理焦点导航。 |
| 33 | **v1.5.0** | **灵动屏与视觉升级 (Dynamic Display & UX)** | 为科学计算器引入“灵动屏”视觉体系，增强 Liquid Glass 2.0 呼吸光效与卡片微动效；全面优化各专业模块的 UI 层次感。 |
| 34 | **v1.9.0** | **UI品质大重构 (De-noise & Systematize)** | 字体SansSerif化、LiquidGlass参数收敛至克制、全局卡片切换为纯色Surface、语义色体系精简为中性灰阶，彻底消除"花哨廉价"感。 |
| 35 | **v1.9.6** | **全局硬编码清零 (Final Whiteout)** | 彻底清除四文件的 `Color.White` 硬编码为 `palette.card` 语义色；边框同步减半强化克制感；全局 UI 层除 LiquidGlass 外已无裸白色，语义色体系 100% 覆盖，实现完美暗色模式与自适应。 |
| 36 | **v1.9.7** | **UI/UX 维度再进化 (Dimension Upgrade)** | 全面升级二级功能目录 `MoreScreen.kt`。引入 `LiquidGlassTextField` 与 `CollapsingToolbar` 折叠视差过渡，并为版本号 Tag 赋予呼吸光晕动画，质感向 Apple/Craft 商业级水准靠拢。 |
| 37 | **v1.10.0** | **多智能体与端侧 LUI (Multi-Agent & LUI)** | 构建端侧 Multi-Agent Router 中枢，接管 Spark/DeepSeek/HiAgent 流量分发；原生渲染大模型输出的 ActionPill（待办/番茄钟）。 |
| 38 | **v1.10.1** | **合规知识库清洗 (Compliance Isolation)** | 构建脱敏与红线清洗管道，彻底剥离 C 库中的学术不端及违规灰产数据，输出纯净版知识库压缩包供火山 Agent 使用。 |
| 39 | **v1.10.2** | **全面屏性能黑洞阻断 (Swipe Stutter Fix)** | 针对 Android 12+ 全面屏手势引发的系统级过渡掉帧，在 UI 底层注入 Window Focus 监听，实现退后台瞬间的 GPU 滤镜物理降级。 |
| 37 | **v1.9.8** | **空间与情感物理引擎 (Spatial Physics Engine)** | 彻底抛弃旧版死板交互，全面铺装高阶 `bouncyClick` 弹簧物理反馈与 `SharedTransitionLayout`；引入带有自适应主题流转颜色的液态空状态组件 `LiquidEmptyState`，进一步强化交互沉浸感。 |
| 40 | **v1.11.0** | **底层性能优化与全局网络引擎 (Global Network Engine)** | 彻底重构大模型网络层，引入 `GlobalOkHttpClient` 实现单例连接池共享。在不修改任何现有 UI 布局的前提下，大幅缩减了火山、DeepSeek 等大模型流式响应的握手延迟，消除多智能体并发带来的 OOM 隐患，为未来 25 大扩展功能提供坚如磐石的底层性能支撑。 |
| 当前版本 | **v1.30.0** | **全量功能完成与系统闭环增强 (Apex / Full Capability Completion & System Loop Enhancement)** | 当前正式起版：要求在同一版本内完成执行闭环、考试作战、校园空间智能、学术产出、智能体跨域编排、DS 验收与用户测试收口，不允许拆分到 `v1.31/v1.32`；最终统一执行优化与 debug 封板。 |
| 当前封板版本 | **v1.29.0** | **高性能渲染内核与真 Liquid Glass 材质系统 (Lens / High-Performance Render Core & True Liquid Glass Material System)** | 已完成用户编译终验与本地 Git 封板：阶段 A/B/C/D/E 完成，Shared/Local/None 路径成立，Local 采用软件局部采样 + 分层缓存 + 可降级复用；RenderTier 自动+手动已接通；8 维 token 全部接线；命名体系统一。 |
| 阶段阻塞版本 | **v1.27.0** | **增量订阅扩展与控制壳分层收敛 (Mesh / Incremental Subscription Expansion & Control Shell Stratification)** | 已完成阶段 A/B：`Vocab` / `Schedule` 审计、首批最小真实事件化与增量读取已落地；阶段 C 经二次审计确认当前版本无法找到至少 2 个不越界的稳定新增消费者，因此阻塞项正式转入 `v1.28.0 Ripple` 前置处理。 |
| 上一封板版本 | **v1.26.0** | **增量快照传播与深层控制壳演进 (Flux / Incremental Snapshot Propagation & Deep Control Shell Evolution)** | 已完成项目书 `A-D` 四阶段收口、DeepSeek 复验与用户编译终验：`SnapshotDelta`、`ChangePropagator`、首批 `Todo` / `Focus` / `Review` / `Workflow` 域真实事件化、`UnifiedSnapshotLoader` 增量优先/全量回退链，以及深层控制壳对变化摘要的轻量感知均已落地；继续确保 `v1.19.0 - v1.25.0` 除实现层重构外不发生职责干涉、边界回退或口径矛盾。 |
| 上一封板版本 | **v1.25.0** | **黑板式信号中枢与控制壳初步落地 (Relay / Blackboard Signal Hub & Control Shell Bootstrap)** | 已完成项目书 `A-D` 四阶段收口并通过用户终验：5 类主信号标准化、黑板式信号中枢、第一层控制壳、简报/预警接入、`assistantExecutionAt` 正式退役执行与 `Flux` 前置条件补齐均已完成；当前作为 `v1.26.0 Flux` 的直接承接基线。 |
| 历史封板版本 | **v1.23.0** | **系统现状考古、性能止血与创新内核预研 (Nova / System Archaeology, Performance Hemostasis and Kernel Reinvention)** | 已完成功能普查、性能止血、遗留清理、架构重建、最小信号原型和下代版本准备六阶段收口；唯一中枢、统一快照、工作流主链与真实执行回写继续作为不可回退基线，并直接承接到 `v1.24.0 Signal`。 |
| 历史封板版本 | **v1.22.0** | **个人执行操作系统 1.0 (Reactor / Personal Execution OS)** | 已完成唯一中枢上的动态作战编排内核收拢：`Nexus` 主动层、`Current` 工作流层、复习冲刺/智能重排链与待办/专注回写链统一并入 `WorkflowCenterScreen` 主链；旧平行作战卡、旧冲刺链、旧建议链与旧 bridge 残留完成清理。 |
| 历史封板版本 | **v1.21.1** | **统一中枢后的首页入口与信息表达精修 (Fuse / Workflow Entry Polish)** | 在 `v1.21.0 Fuse` 封板现场基础上完成首页入口表达与 `More` 层级精修：首页引导卡从提示牌式文案收敛为自然承接表达，`今日概览` 增加课次/工作流/背词等真实上下文但不越权，`More` 删除错误的“指挥中心”分组并回归领域页/工具页双层表达；统一快照、统一摘要与唯一中枢原则保持不变。非阻断体验项已归档到后续 `v1.21.x Fuse` 优化池。 |
| 历史封板版本 | **v1.21.0** | **信息架构收敛与统一快照重构 (Fuse / Information Architecture Convergence)** | 完成唯一跨域中枢收敛：`WorkflowCenterScreen` 正式成为唯一跨域指挥中心，首页退回轻量快照，`ReviewPlanner`/`LearningDashboard`/`ExportCenter` 回归领域单责；统一 `UnifiedDomainSnapshot`、统一摘要引擎与统一 overlay/section 导航契约正式接管主链；旧摘要、旧入口、旧重复统计口径已完成清理。非阻断体验项已归档到 `v1.21.1 Fuse`，用于继续优化首页引导文案、`More` 层级与今日概览表现。 |
| 重构前置基线 | **v1.20.0** | **主动式 Agent 指挥中心 1.0 (Nexus / Proactive Agent Command Center)** | 已完成主动式 Agent 指挥中心首轮成立与架构审计：今日作战卡、风险预警、目标追踪、周报与结构化行动卡已在 `WorkflowCenterScreen` 收敛出第一版中枢形态；同时确认首页、复习计划、学习数据、导出中心仍存在职责重叠与摘要逻辑分叉，因此作为 `v1.21.0 Fuse` 的直接重构输入线保留。 |
| 历史封板版本 | **v1.19.0** | **自治工作流中心 1.0 (Unified Workflow Center)** | 以 Assistant Action 体系为母体统一升级：新增 `CanonicalAction` / `WorkflowStep` / `WorkflowExecution` / `WorkflowStatus` / `WorkflowIntent` / `WorkflowTemplate` 统一动作语义层；新增工作流解释层，基于现有动作链识别多步工作流（首期 3 类模板：学习准备 / 考试冲刺 / 文档生产）；新增工作流中心页（活跃工作流与历史记录、Continue / Skip / Retry 人工接管）；新增 `WorkflowActionBridge` 桥接层复用现有 `executeAssistantAction`；助手卡新增活跃工作流摘要卡片提升可发现性；工作流创建后自动执行第一步，后续步骤保留人工控制；`order_food` 在工作流中心补齐可见反馈。最终补齐真实 provider 追踪、`reasoningContent` 折叠展示、透明 fallback 错误链与文档正文局部回填，并通过用户实机验收。 |
| 历史版本 | **v1.18.3** | **Core Slimming & Contract Hardening** | 行为保持型瘦身重构：HomeScreen 薄壳化、sceneEngine 外提、AppEventBus 边界收敛、Home Store 实例入口聚合、典型写路径下沉、MultiAgentRouter 职责拆分（provider 选择 / prompt 注入 / fallback 策略边界收敛）。助手持久化降频（草稿/结构保存拆分、消息解析减负、统一写锁）。首页刷新粒度治理（Todo/Focus 语义域分流、FocusRecordSaved 写入点对齐、排除无意义 dashboard 刷新）。Rescue 最近查询即时回流、Vocab stats 实时更新与 dailyWords 会话稳定。 |
| 历史版本 | **v1.18.2** | **Agent Fallback & Context Linkage** | 新增 `PreferencesManager`、`AppEventBus`、`SceneScriptEngine`、`HomeContextEngine`；`MainActivity` 启动时预热偏好存储；`MultiAgentRouter` 支持火山失败后自动降级到 DeepSeek / Spark，并注入校园知识兜底；首页欢迎区接入情境问候与 AI Action 刷新链路。 |
| 当前稳定版 | **v1.18.1** | **全局 UI/UX 修复与键盘适配 (UI Polish & IME Fix)** | 新增 `PoxiaoPalette.warning` 语义色，替换 6 处硬编码颜色为 palette 适配；修复 4 处暗色主题下 `Color.White` 不可见问题；修复 4 处触摸目标低于 48dp 的无障碍问题；补充 10 处交互图标 `contentDescription`；`requiredHeight` 改 `heightIn` 防裁切；emoji 替换为 Material 图标；修复首页智能体输入框被输入法遮挡（`WindowInsets.ime` 感知）；清理 4 个未使用 import。 |
| 历史版本 | **v1.18.0** | **四六级/考研单词挑战 (Vocab Challenge)** | 实现白皮书新构想 B：新增"每日单词"功能模块，内置 200 高频词，支持 SM-2 间隔重复算法、闪卡背词、英译中测试、自定义词管理、Gamification 集成。 |
| 历史版本 | **v1.17.0** | **学术文献翻译摘要 (Research Assistant)** | 实现白皮书 Task [17]：新增 RESEARCH_ASSISTANT_SYSTEM_PROMPT，用户粘贴英文论文摘要时 AI 自动输出结构化中文文献分析（研究目的/方法/发现/局限/课程关联）。纯 Prompt 工程。 |
| 历史版本 | **v1.16.0** | **挂科急救 48h 生存指南 (Rescue Guide)** | 实现白皮书 Task [5]：新增"挂科急救"首页模块，内置 20 门哈工深高频挂科课程种子数据；新增 RESCUE_SYSTEM_PROMPT，AI 自动生成 48h 极限复习计划并联动番茄钟；预埋知识库 D 接口。 |
| 历史版本 | **v1.15.0** | **PPT/Word 一键生成 (Native Document Generation)** | 实现白皮书 Task [16]：使用 Apache POI 在 Android 端原生生成 .docx/.pptx 文件，替代 Markdown 导出；支持 Markdown 格式解析（标题/列表/粗体/斜体/引用），破晓绿色调主题排版；优化 System Prompt 使 AI 自动输出完整文档正文。 |
| 历史版本 | **v1.14.0** | **校园隐藏成就 (Hidden Achievements)** | 实现白皮书 Task [24]：新增 12 个行为/隐藏成就，基于 SharedPreferences 持久化；在任务完成、番茄钟专注、等级提升、美食推荐等 6 个事件入口注入检查点；新增可展开"成就墙"面板与解锁庆祝动画。 |
| 历史版本 | **v1.13.1** | **学术反黑话 · 废话剥离机 (Jargon De-obfuscator)** | 实现白皮书 Task [18]：在 `MultiAgentRouter` 注入反黑话 System Prompt，当用户粘贴长段官方通知并触发关键词时，AI 自动将官话翻译为可执行白话文，提取行动项与截止时间。纯 Prompt 工程，零 UI 改动。 |
| 历史版本 | **v1.13.0** | **食堂吃啥 & 外卖拼单盲盒 (Food Blind Box)** | 实现白皮书 Task [7]：新增"今天吃啥"首页模块卡片，内置 35 个哈工深菜品数据，基于时段智能筛选随机推荐 + 去重；注册 `action:order_food` 到 ActionPill 系统，新增外卖拼单二维码弹窗。 |
| 历史版本 | **v1.12.0** | **修仙引擎：待办激励系统 (Gamification Engine)** | 为 Todo 系统叠加修仙主题 XP / 等级引擎：新增 `GamificationStore` 持久化模块（10 级境界：练气→大罗金仙），在任务完成与专注回写入口注入 XP 奖励逻辑（按四象限差异化分配 + 连续天数 bonus），新增 GamificationBar 进度条与 LevelUpCelebrationOverlay 升级庆祝动画（弹簧缩放 + 辉光脉冲 + 粒子轨道 + 触觉反馈）。纯增量功能，不修改现有数据模型。 |
| 历史版本 | **v1.11.9** | **全链路滑动性能优化 (Scroll Performance Optimization)** | 针对全应用滑动卡顿进行系统性优化：将 25+ 处 Regex 编译提升为顶层常量；为 11 处 LazyList 补全 key；用 `remember` 缓存重计算并修正 `derivedStateOf`；为 `SmoothSuperellipseShape` 添加 Path 缓存；将 `RadarChart` Paint 移至 `remember`；缓存 Brush/Modifier 链；提升 `RoundedCornerShape` 为常量。全部为内部优化，UI 与功能零变化。 |
| 历史版本 | **v1.11.8** | **编译修复与本地文档引擎 (Agent Fixes & Local Engine)** | 修复前期重构导致的大面积 Kotlin 编译报错；在工作区根目录开发 `generate_doc_engine.py` 自动化文档生成脚本，实现从 App 端侧 Action 到本地 Office 文档的全链路基建。 |
| 历史版本 | **v1.11.7** | **极客实验室：多模态视觉解题与极限生产力 (Multimodal Vision Engine)** | 全面落实 Task [4] (多模态视觉) 与 Task [16] (生产力文档生成)。在端侧完成了图片选择器与图像数据 Payload 挂载基建，并在 `ActionPill` 中补全了文档生成的触觉动画与底层 Python Office (docx/pptx) 排版引擎连通链路。 |
| 历史版本 | **v1.11.6** | **极客实验室：毒舌面试官模式 (Toxic Interview Simulator)** | 新增实验性压迫感对抗功能。在“界面偏好”中加入 `isToxicInterviewMode` 全局开关。开启后，App 内将注入极其严厉的 System Prompt 覆盖，强制伴读管家化身为大厂技术面试官，进行无情的漏洞审视与压力测试。同时全局 UI 联动发出红色警告提示，极大丰富了多智能体角色的情感张力。 |
| 历史版本 | **v1.11.5** | **生产力引擎：一键文档生成 (Document Auto-Generation)** | 新增跨端一键生成 `.docx` 与 `.pptx` 能力。基于 Python-docx/pptx 编写了独立的后端排版引擎，支持 Markdown 语法至原生 Office 格式的无缝转换。App 端新增 `action:generate_document` 指令解析与专属 `ActionPill` UI，打通了“大模型撰写 -> Python 排版 -> 端侧分享”的极限交付链路。 |
| 历史版本 | **v1.11.4** | **端云双杀全域联动引擎 (End-to-Cloud Action Sync)** | 制定并发布云端 HiAgent 终极版 System Prompt。在端侧完成闭环：增加 `action:remember` 记忆沙盒写入、`action:map_navigation` 物理空间导航、以及 `[emotion]` 情感状态拦截器。同时使用 `remember` 物理缓存重构了极其耗费 CPU 的正则扫描器，彻底消除了聊天列表上下滑动时的正则重组卡顿。 |
| 历史版本 | **v1.11.3** | **知识库合规提纯与解析隔离引擎 (Knowledge Base Refactoring)** | 彻底重构云端知识库架构，设计了“12维垂直物理分离”规范。为解决云端并发与Token溢出限制，开发了 `merge_knowledge_base.py` 脚本，将 12 维颗粒度文件自动注入 Markdown 锚点与 TOC 目录，合并为 3 大核心基座文件（政策、大纲、经验），实现零语义串烧的精准召回。 |
| 历史版本 | **v1.11.2** | **意图路由重构与强指令接管 (Fuzzy Routing & God Mode)** | 废弃死板的关键词列表，重构 `MultiAgentRouter.classify` 为基于同音错别字的模糊正则引擎（Fuzzy Regex），解决语音识别或手误导致的路由失效。新增显式强路由（God Mode Override），允许用户在输入框通过 `@火山`、`/v`、`@ds` 等指令强制唤醒指定智能体，完全掌控多智能体分发权。 |
| 历史版本 | **v1.11.1** | **多智能体模型感知胶囊 (Multi-Agent Liquid Pill)** | 在对话框引入基于 `MultiAgentRouter.classify` 实时拦截的预测状态胶囊，动态变换 DeepSeek/HiAgent 专属配色与 Logo。修复大模型 `chart` 和 `action` 输出解析的严格防幻觉正则约束。实现千人千面的 UserID 教务身份链路闭环。 |
| `历史版本` | **v1.8.3** | **UI重叠与陀螺仪性能修复 (UI & Gyroscope Fixes)** | 移除实验性 `SharedTransitionLayout` 以修复计算器与更多界面的重叠问题；将 LiquidGlass 陀螺仪动效由 `animateTo` 切换为 `snapTo`，消除计算延迟与卡顿，恢复极速响应；恢复稳定纯净的视觉参数。 |
| `历史版本` | **v1.8.2** | **手势冲突修复与体验闭环 (Gesture & UX Finalization)** | 彻底解决拖拽手势与 LazyColumn 滚动的冲突问题，构建基于 `awaitPointerEventScope` 的状态机；清理白皮书相关的破坏性 UI 实验。 |
| `历史版本` | **v1.8.1** | **深度数学渲染与矩阵演算 (Deep Math & Matrix CAS)** | 修复 `NaturalMathRenderer` 对 `y` 变量等单一字符的识别漏洞，彻底重构 `MatrixModulePro` 引入完整的 Cramer 法则行列式、伴随矩阵求逆以及点乘乘法，替换所有占位符，实现真实的计算能力 。 |
| `历史版本` | **v1.8.0.2** | **导包冲突修复 (Import Conflict Patch)** | 修复了 ScientificCalculator.kt 中由于多次导入 `FontWeight` 和 `withStyle` 导致的编译冲突。 |
| `历史版本` | **v1.8.0.1** | **语法高亮修复补丁 (Syntax Fix Patch)** | 修复了 `NaturalMathRenderer` 中 `buildAnnotatedString` 的引用缺失与 `MathNode.Function` 导致的 `non-exhaustive when` 错误。 |
| `历史版本` | **v1.8.0** | **表达式语法高亮系统 (Expression Syntax Highlighting)** | 引入语义着色引擎，为表达式文本注入 CAS 关键字 (红色)、物理单位 (绿色)、数学函数 (紫色)、变量 (琥珀色)、运算符 (青绿色) 的层次化配色；实现类似代码编辑器的专业可读性。 |
| `历史版本` | **v1.7.0.1** | **路由类型修复补丁 (Route Type Patch)** | 修复了 modeColor 动态配色系统中的 routeState.app 类型推断错误，将 CalculatorRoute.App 的属性访问改为安全的类型判断表达式。 |
| `历史版本` | **v1.6.1.1** | **手势引擎作用域修复 (Gesture Scope Patch)** | 修复了 `awaitPointerEventScope` 内非法调用挂起函数的 RestrictedSuspension 错误；优化了长按与滑动共存的手势识别算法。 |
| `历史版本` | **v1.6.1** | **液态单位选择器 (Liquid Unit Picker)** | 在 `.` 键引入长按唤起单位条功能，支持 15+ 种专业物理单位 (m, kg, N, J 等) 的快捷输入；优化量纲计算链路，彻底消灭功能空壳。 |
| `历史版本` | **v1.5.1.1** | **编译稳定性补丁 (Compilation Stability Patch)** | 修复了 ScientificCalculator.kt 中的作用域引用错误 (statsRawX/Y)、CalcButton 参数识别异常以及 Int 比较时的操作符修饰符误报问题。 |
| `历史版本` | **v1.5.0** | **灵动屏与视觉升级 (Dynamic Display & UX)** | 为科学计算器引入“灵动屏”视觉体系，增强 Liquid Glass 2.0 呼吸光效与卡片微动效；全面优化各专业模块的 UI 层次感。 |

</details>

---

## 🌿 分支与版本说明

| 分支 / 标签 | 状态 | 适用场景 |
| :--- | :--- | :--- |
| `main` | **[Stable v1.18.1]** | **当前生产线**：包含四六级/考研单词挑战、全局 UI/UX 修复与键盘适配、学术文献翻译、挂科急救、PPT/Word 生成、隐藏成就、学术反黑话、食堂盲盒、修仙激励引擎、多智能体路由等全部最新能力的稳定版。 |
| `develop` | **[v1.30.0 开发收口中 / v1.29.0 已本地封板]** | **当前开发线**：`v1.30.0 Apex` 已完成项目书、阶段 A、阶段 B 与 `FINAL-01` / `FINAL-03` 正式留痕，当前处于 `FINAL-02` 统一优化并已建立 `FINAL-04 ~ FINAL-07` 任务链；`v1.29.0 Lens` 已完成用户编译终验与本地 Git 封板。 |
| `archive-monolithic` | **[Legacy]** | **历史归档**：未拆分单文件版镜像。 |
| `v1.1.0-linkage-stable` | **[Milestone]** | **里程碑锚点**：联动增强阶段的精确记录。 |

---

## 🛠️ 工程与维护

### 📦 维护导航
- **干净开发区**: `C:\Users\HCnets\Desktop\AI-worktree-clean-20260625`
- **现场保留区**: `C:\Users\HCnets\Desktop\AI`
- **版本迭代说明**: [`docs/版本说明.md`](docs/版本说明.md)
- **多校适配规范**: [`docs/技术规范-南工破晓.md`](docs/技术规范-南工破晓.md) (第 17 章)
- **v1.30.0 阶段留痕链**: `docs/v1.30.0-项目书-Apex-全量功能完成与系统闭环增强-20260701.md` 至 `docs/v1.30.0-FINAL-07-本地Git封板任务书-20260701.md`
- **Git 治理规范**: [`docs/Git仓库治理规范-南工破晓.md`](docs/Git仓库治理规范-南工破晓.md)
- **现场归属表**: [`docs/当前改动版本归属表-20260625.md`](docs/当前改动版本归属表-20260625.md)
- **仓库基线说明**: [`docs/仓库基线与现场说明-20260625.md`](docs/仓库基线与现场说明-20260625.md)

### 🚧 路线图
- [x] 完成全域 UI/逻辑 深度拆分解耦。
- [x] 实现学习主线全链路数据联动。
- [x] 接入多智能体协同控制 (Multi-Agent System) 与 UI 动效 2.0 升级。
- [ ] 完善多校区 (Multi-School) 适配的具体业务实现。

### 📌 后续版本候选池
- `易用性补强`：把现有执行系统做得更容易理解、更容易上手，降低使用门槛。
- `录入入口补齐`：补齐复习页、课表页等自定义项目录入入口，提升真实数据进入主链的效率。
- `执行能力升级`：继续强化工作流中心、动态重排、行动编排与闭环执行能力。

---

## 知径 D7：备份、恢复与交接文档

知径（日课）模块新增了独立的商业化底座 `com.poxiao.app.zhijing.platform`：

- 版本化 JSON 备份/恢复/导出/删除，覆盖 `zhijing.db` 的 19 张表；
- 恢复前做版本、重复 ID、唯一键、真题库外键校验，事务内全量替换；
- 只操作 `zhijing.db`，不触碰主库笔记、待办、课表与教师端数据库。

文档入口：

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)：分层、包结构、备份链路与边界
- [`docs/DATA_DICTIONARY.md`](docs/DATA_DICTIONARY.md)：19 张表逐列说明与备份 JSON 映射
- [`docs/USER_GUIDE.md`](docs/USER_GUIDE.md)：导出/恢复/删除、迁移到新设备、常见错误
- [`docs/OPERATIONS.md`](docs/OPERATIONS.md)：构建测试、教师端启动、备份运维、迁移排障
- [`docs/ACCESSIBILITY_375_DARK_CHECKLIST.md`](docs/ACCESSIBILITY_375_DARK_CHECKLIST.md)：逐屏无障碍/375dp/深色审计与精确 Compose 改动
- [`docs/PERFORMANCE_CHECKLIST.md`](docs/PERFORMANCE_CHECKLIST.md)：JVM 宽上限证据与真机冷启动/帧率清单

测试：

```bat
gradlew.bat :app:testHitszDebugUnitTest --tests "com.poxiao.app.zhijing.platform.*"
```


<br>
<div align="center">
  <sub>Built with ❤️ by AI & Human pair programming. Let the campus app breathe.</sub>
</div>
