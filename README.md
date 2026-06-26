<div align="center">

# 🌌 南工破晓 (Poxiao)

> **“将大学生活里那些零碎、跳跃、失焦的时刻，重新组织成一个连贯的个人界面。”**

<p>
  <img src="https://img.shields.io/badge/Version-1.19.0_Current-0F172A?style=for-the-badge&logo=git&logoColor=black" alt="Version 1.19.0 Current" />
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
- **🪟 液态玻璃 2.0 (Liquid Glass)**：支持 **星辉雾晶 / 冰川透镜 / 流光霓虹** 三种高定风格；引入基于低通滤波校准的 **陀螺仪物理视幕动效**，全局应用动态雾度与内阴影。
- **🌓 Obsidian Neon 双主题**：
  - **Light (iOS-like)**：极简白色基调，辅以 ForestGreen 森林绿点缀，清爽通透。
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
| 20 | **v1.2.7** | **黑曜石霓虹进化 (Obsidian Neon)** | 全量落地计算器双主题美学 (iOS-like / Obsidian)，为交互组件注入物理级 HapticFeedback。提升了操作的物理反馈质感。 |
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
| 当前封板版本 | **v1.19.0** | **自治工作流中心 1.0 (Unified Workflow Center)** | 以 Assistant Action 体系为母体统一升级：新增 `CanonicalAction` / `WorkflowStep` / `WorkflowExecution` / `WorkflowStatus` / `WorkflowIntent` / `WorkflowTemplate` 统一动作语义层；新增工作流解释层，基于现有动作链识别多步工作流（首期 3 类模板：学习准备 / 考试冲刺 / 文档生产）；新增工作流中心页（活跃工作流与历史记录、Continue / Skip / Retry 人工接管）；新增 `WorkflowActionBridge` 桥接层复用现有 `executeAssistantAction`；助手卡新增活跃工作流摘要卡片提升可发现性；工作流创建后自动执行第一步，后续步骤保留人工控制；`order_food` 在工作流中心补齐可见反馈。最终补齐真实 provider 追踪、`reasoningContent` 折叠展示、透明 fallback 错误链与文档正文局部回填，并通过用户实机验收。 |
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
| `develop` | **[Sealed v1.19.0]** | **当前封板线**：`v1.19.0 Current` 已完成自治工作流中心 1.0 收口并通过用户验收，保留工作流中心、真实 provider 追踪与透明降级链路等最新能力，待继续按发布流程同步稳定口径。 |
| `archive-monolithic` | **[Legacy]** | **历史归档**：未拆分单文件版镜像。 |
| `v1.1.0-linkage-stable` | **[Milestone]** | **里程碑锚点**：联动增强阶段的精确记录。 |

---

## 🛠️ 工程与维护

### 📦 维护导航
- **干净开发区**: `C:\Users\HCnets\Desktop\AI-worktree-clean-20260625`
- **现场保留区**: `C:\Users\HCnets\Desktop\AI`
- **版本迭代说明**: [`docs/版本说明.md`](docs/版本说明.md)
- **多校适配规范**: [`docs/技术规范-南工破晓.md`](docs/技术规范-南工破晓.md) (第 17 章)
- **Git 治理规范**: [`docs/Git仓库治理规范-南工破晓.md`](docs/Git仓库治理规范-南工破晓.md)
- **现场归属表**: [`docs/当前改动版本归属表-20260625.md`](docs/当前改动版本归属表-20260625.md)
- **仓库基线说明**: [`docs/仓库基线与现场说明-20260625.md`](docs/仓库基线与现场说明-20260625.md)

### 🚧 路线图
- [x] 完成全域 UI/逻辑 深度拆分解耦。
- [x] 实现学习主线全链路数据联动。
- [x] 接入多智能体协同控制 (Multi-Agent System) 与 UI 动效 2.0 升级。
- [ ] 完善多校区 (Multi-School) 适配的具体业务实现。

<br>
<div align="center">
  <sub>Built with ❤️ by AI & Human pair programming. Let the campus app breathe.</sub>
</div>
