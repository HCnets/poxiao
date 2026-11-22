# 知径 D7 无障碍 / 375dp / 深色检查清单

> 性质：**基于源码的静态审计 + 可执行验收步骤**。
> D7 所有权禁止修改生产 UI，因此本文只给出**精确到文件/组件的 Compose 改动建议**，不直接改代码。
> 未在真机 TalkBack 下逐项实测的项目一律标“待真机”，不冒充已验证。

## 1. 验收矩阵

| 维度 | 设置 | 命令 |
| --- | --- | --- |
| 375dp 宽 | 1080×2340、density 2.88（约 375×812dp） | `adb shell wm size 1080x2340`；`adb shell wm density 288` |
| 大字体 | 系统字体 1.3x | `adb shell settings put system font_scale 1.3` |
| 恢复字体 | 1.0x | `adb shell settings put system font_scale 1.0` |
| 深色 | 系统深色模式 + 应用主题「夜航」/「时光流转」 | 设置 → 显示 → 深色主题 |
| TalkBack | 打开 TalkBack，逐屏焦点遍历 | 设置 → 无障碍 → TalkBack |
| 触控目标 | 开发者选项 → 显示布局边界 / 无障碍扫描 | 检查 ≥ 48×48dp |
| 对比度 | 源码颜色计算 + 真机截图取色 | 见 §7 |

建议覆盖设备：

- 375dp 宽的小屏（或模拟器）；
- 1.3x 字体；
- 深色模式；
- TalkBack + 外接键盘（验证焦点顺序与回车操作）。

## 2. 全局通用规则

| 规则 | 要求 | 检查方式 |
| --- | --- | --- |
| 触控目标 | 所有可点击元素 ≥ 48×48dp | 布局边界；`Modifier.size/height` 审查 |
| 图标 | 纯装饰 `contentDescription = null`；有动作的图标必须有描述 | 代码审查 + TalkBack |
| 文本缩放 | 1.3x 不截断关键信息 | 逐屏截图 |
| 颜色 | 不能只用颜色表达“选中/正确/错误” | 检查是否同时有文字/图标/状态描述 |
| 焦点顺序 | 标题 → 内容 → 主操作 → 次操作 | TalkBack 遍历 |
| 动态内容 | 加载/错误/成功要有可读播报 | `liveRegion` / `semantics` |
| 拖拽 | 必须有非拖拽替代路径 | 计划板「更多操作」 |
| 对比度 | 正文 ≥ 4.5:1，大文本 ≥ 3:1 | 见 §7 |

## 3. 逐屏检查表

### 3.1 日课总览 `zhijing/ui/ZhijingScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 返回按钮 48dp + 描述「返回」 | `IconButton` 默认 48；`contentDescription = "返回"`（L246-248） | 通过 |
| 2 | 通知关闭按钮 | `IconButton` + 「关闭」（L287-289） | 通过 |
| 3 | 考试卡「重排 / 新建考试」按钮 | 固定 `height(40.dp)`（L366、L377） | **不通过：<48dp** |
| 4 | 倒计时读屏 | 「12」「天后考试」是两个独立文本（L343-355），TalkBack 会分开读 | **待优化：合并语义** |
| 5 | 今日任务状态图标 | 有「已完成/待完成」描述（L468-473） | 通过 |
| 6 | 今日任务标题 | `maxLines = 2` 但无 `overflow`（L481、L488） | **待优化：1.3x 可能截断** |
| 7 | 快捷入口 `QuickLinkTile` | 整行 `clickable`，无 role；左侧 32dp 装饰图标；`maxLines=1` 无 overflow（L652-690） | **待优化：role + 最小高度 + overflow** |
| 8 | 选择笔记按钮 | `OutlinedButton` 默认 48dp（L726） | 通过 |
| 9 | 未来 7 天横向卡片 | 固定 `width(86.dp)`（L763），横向滚动 | **待优化：1.3x 下用 widthIn** |
| 10 | 新建考试对话框 | 表单放在 `heightIn(max=560.dp)` 的 Box 内，无滚动（L948） | **不通过：小屏/大字体可能被裁剪** |
| 11 | 新建考试输入框 | 都有 `label`（课程/考试名称/日期） | 通过 |
| 12 | 笔记选择列表 | 行 `clickable` + `padding(vertical=10.dp)`，约 40-44dp；无 role（L977-982） | **不通过：触控目标偏小** |

#### 精确改动

**(a) 考试卡按钮 48dp**（L361-382）

```kotlin
// 当前
modifier = Modifier.height(40.dp)
// 建议
modifier = Modifier.heightIn(min = 48.dp),
contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
```

**(b) 倒计时合并播报**（L343-355）

```kotlin
Column(
    horizontalAlignment = Alignment.End,
    modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = if (daysLeft >= 0) {
            "距离考试还有 $daysLeft 天"
        } else {
            "考试日期已过"
        }
    },
) { /* 原有数字与“天后考试” */ }
```

**(c) 快捷入口角色与高度**（L652-658）

```kotlin
Row(
    modifier = modifier
        .clip(shape)
        .background(palette.primary.copy(alpha = 0.07f))
        .border(BorderStroke(1.dp, palette.primary.copy(alpha = 0.20f)), shape)
        .heightIn(min = 48.dp)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 11.dp),
)
```

同时把两个 `maxLines = 1` 改为：

```kotlin
maxLines = 2,
overflow = TextOverflow.Ellipsis,
```

**(d) 未来 7 天卡片**（L762-768）

```kotlin
modifier = Modifier
    .widthIn(min = 86.dp)
    .background(...)
    .padding(10.dp)
```

**(e) 新建考试表单可滚动**（L947-951）

```kotlin
text = {
    Column(
        modifier = Modifier
            .heightIn(max = 560.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        CreateTargetForm(busy = busy, onCreate = onCreate, embedded = true)
    }
}
```

**(f) 笔记选择行**（L977-982）

```kotlin
modifier = Modifier
    .fillMaxWidth()
    .heightIn(min = 48.dp)
    .clickable(role = Role.Button, onClick = { onSelect(note.id) })
    .padding(vertical = 8.dp, horizontal = 4.dp),
```

### 3.2 复习答题 `zhijing/ui/ZhijingReviewScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 退出答题按钮 | `IconButton` + 「退出答题」（L116-118） | 通过 |
| 2 | 进度条读屏 | `LinearProgressIndicator` 4dp 高；无自定义描述（L138-147） | **待优化：加进度描述** |
| 3 | 选项行触控高度 | 上下 padding 12dp + 文字，约 44dp（L357-365） | **不通过：<48dp** |
| 4 | 选项选中状态 | 仅颜色/小圆点表达（L346-390），`clickable` 无 role/stateDescription | **不通过：颜色单独表意** |
| 5 | 正确答案图标 | `contentDescription = "正确答案"`（L399-404） | 通过 |
| 6 | 填空输入框 | 只有 `placeholder`，无 `label`（L409-417） | **待优化：屏幕阅读器缺少字段名** |
| 7 | 评分按钮 | 固定 `height(48.dp)`（L514），1.3x 字体可能挤压 | **待优化：heightIn + maxLines** |
| 8 | 出处对话框 | `heightIn(max=420.dp)`，无滚动（L533） | **不通过：大字体可能裁剪** |
| 9 | “想不起来”按钮 | `TextButton` 默认 48dp | 通过 |

#### 精确改动

**(a) 选项改为可选中语义**（L357-365）

```kotlin
Row(
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .padding(vertical = 4.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(container)
        .border(BorderStroke(1.dp, outline), RoundedCornerShape(14.dp))
        .selectable(
            selected = selected,
            enabled = feedback == null,
            role = Role.RadioButton,
            onClick = { onSelect(option) },
        )
        .semantics {
            stateDescription = if (selected) "已选择" else "未选择"
        }
        .padding(horizontal = 12.dp, vertical = 12.dp),
)
```

`TRUE_FALSE` 也用 `RadioButton`；模拟卷多选见 §3.7，改用 `toggleable` + `Role.Checkbox`。
视觉上建议在选中项右侧增加 `Check` 图标（`contentDescription = null`，因为已有 stateDescription），避免只靠颜色。

**(b) 输入框加标签**（L409-417）

```kotlin
OutlinedTextField(
    value = typedAnswer,
    onValueChange = onTypedAnswerChange,
    label = { Text("作答关键词") },
    placeholder = { Text("写下关键词") },
    singleLine = true,
    /* ... */
)
```

**(c) 评分按钮**

```kotlin
modifier = modifier.heightIn(min = 48.dp),
contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
// Text(label, maxLines = 2, softWrap = true)
```

**(d) 出处对话框可滚动**

```kotlin
Column(
    modifier = Modifier
        .heightIn(max = 420.dp)
        .verticalScroll(rememberScrollState()),
)
```

**(e) 进度条播报**

```kotlin
LinearProgressIndicator(
    progress = { session.progress },
    modifier = Modifier
        .fillMaxWidth()
        .height(4.dp)
        .semantics { contentDescription = "答题进度 ${(session.progress * 100).toInt()}%" },
    /* ... */
)
```

### 3.3 计划板 `zhijing/ui/plan/PlanBoardScreen.kt` / `PlanBoardComponents.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 返回/刷新按钮 | `IconButton` 默认 48，描述齐全（Screen L324-356） | 通过 |
| 2 | 拖拽 | `detectDragGesturesAfterLongPress`（Components L306-323），TalkBack 无法执行 | **条件通过：有菜单替代** |
| 3 | 非拖拽替代 | 卡片「更多操作」→「移到…」（L374-404） | 通过（需真机 TalkBack 验证焦点） |
| 4 | 卡片描述 | 包含标题、时间、原因、锁定/完成、拖拽提示（L280-304） | 通过 |
| 5 | 锁定图标 | `contentDescription = "已锁定"`（L366-371） | 通过 |
| 6 | 调整卡关闭按钮 | `IconButton(modifier = Modifier.size(32.dp))`（L589） | **不通过：<48dp** |
| 7 | 卡片语义 | 只有 `contentDescription`，没有 `stateDescription` 区分锁定/完成 | **待优化** |
| 8 | 日期切换 | 顶部日期列表可点击；需确认 48dp | 待真机 |

#### TalkBack 拖拽替代路径（必须写进验收）

1. 打开 TalkBack；
2. 焦点移到计划卡；
3. 听到“长按可拖动…也可用更多操作中的移到”；
4. 双击进入「更多操作」；
5. 选择「移到…」；
6. 选择目标日期，确认；
7. 检查「本次调整」提示与撤销。

如果第 4 步无法聚焦「更多操作」，说明父级 `semantics` 合并了子节点。改法：

```kotlin
// 不要给整张 Card 加 mergeDescendants = true
// 保持父描述 + 子按钮独立：
Card(
    modifier = modifier
        .semantics {
            contentDescription = description
            stateDescription = when {
                item.isCompleted -> "已完成"
                item.locked -> "已锁定"
                else -> "待完成"
            }
        },
)
```

#### 精确改动

**(a) 调整卡关闭按钮 48dp**（L589）

```kotlin
IconButton(
    onClick = onDismiss,
    modifier = Modifier.size(48.dp),
) {
    Icon(..., contentDescription = "关闭本次调整")
}
```

**(b) 卡片增加状态描述**

见上文 `stateDescription` 片段。

### 3.4 真题库 `zhijing/ui/paper/PaperLibraryScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 试卷卡整卡点击 | `Card.clickable(onClick=onOpenPaper)` + 内部还有两个按钮（L286-350） | **待优化：嵌套点击目标，TalkBack 可能重复聚焦** |
| 2 | 「继续作答」按钮 | `defaultMinSize(minHeight = 40.dp)`（L256-258） | **不通过：<48dp** |
| 3 | 导入示例/选择文件 | 48dp（L371、L387） | 通过 |
| 4 | 返回/关闭 | `IconButton` + 描述（L417、L489） | 通过 |
| 5 | 覆盖率进度条 | `semantics { contentDescription = label }`（L680-681） | 通过 |
| 6 | 试卷标题截断 | `maxLines=2` + Ellipsis（L303-304） | 通过（读屏仍可读全文） |

#### 精确改动

**(a) 移除整卡点击，保留显式按钮**

```kotlin
Card(
    modifier = Modifier.fillMaxWidth(),   // 删除 .clickable(...)
    /* ... */
) {
    /* 标题区可以点击，但要有 role 与 label */
    Text(
        text = paper.title,
        modifier = Modifier
            .weight(1f)
            .clickable(
                role = Role.Button,
                onClickLabel = "查看原卷",
                onClick = onOpenPaper,
            ),
    )
    /* 保留「覆盖分析」「查看原卷」两个 48dp 按钮 */
}
```

若坚持整卡点击，至少改为：

```kotlin
.clickable(
    role = Role.Button,
    onClickLabel = "查看原卷",
    onClick = onOpenPaper,
)
```

并确保内部按钮有独立焦点。

**(b) 继续作答按钮**（L256-258）

```kotlin
modifier = Modifier.defaultMinSize(minHeight = 48.dp)
```

### 3.5 试卷详情 `zhijing/ui/paper/PaperDetailScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 覆盖分析/组模拟卷 | `weight(1f)` + `defaultMinSize(48.dp)`（L290-304） | 通过 |
| 2 | 1.3x 下按钮文字 | 「组一套模拟卷」6 字，半宽可能挤压 | **待优化：maxLines=2/contentPadding** |
| 3 | 解析警告 | `maxLines=3` + Ellipsis（L324-327） | 通过（详情被截断，建议提供展开） |
| 4 | 题目列表 | 需确认是否 Lazy 容器与 48dp 点击 | 待真机 |

#### 精确改动

```kotlin
Button(
    onClick = onStartMock,
    modifier = Modifier
        .weight(1f)
        .defaultMinSize(minHeight = 48.dp),
    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
) {
    Text(
        text = if (mockBuilding) "组卷中" else "组一套模拟卷",
        maxLines = 2,
        softWrap = true,
    )
}
```

### 3.6 导入面板 `zhijing/ui/paper/PaperImportSheet.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 选择文件/导入按钮 | `defaultMinSize(48.dp)`（L110、L119） | 通过 |
| 2 | 文件名/提示文本 | `maxLines=4`；需确认 Ellipsis 与读屏 | 待真机 |
| 3 | 关闭按钮 | 需确认 48dp 与描述 | 待真机 |

### 3.7 模拟卷 `zhijing/ui/paper/MockPaperScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 选项行 | `clickable` + 上下 padding 11dp，约 44dp（L304-311） | **不通过：<48dp** |
| 2 | 多选状态 | 仅颜色表达，无 checkbox role/stateDescription | **不通过** |
| 3 | 进度条 | 4dp 高（L110） | **待优化：加描述** |
| 4 | 填空输入 | 只有 placeholder（L330-338） | **待优化：加 label** |

#### 精确改动

```kotlin
Row(
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(container)
        .border(BorderStroke(1.dp, outline), RoundedCornerShape(14.dp))
        .toggleable(
            value = selected,
            enabled = grade == null,
            role = Role.Checkbox,
            onValueChange = { onToggleOption(optionIndex) },
        )
        .semantics {
            stateDescription = if (selected) "已选择" else "未选择"
        }
        .padding(horizontal = 12.dp, vertical = 11.dp),
)
```

### 3.8 覆盖分析 `zhijing/ui/paper/PaperCoverageScreen.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | 分区标题 | 普通 `Text`，未标记 heading | **待优化：heading()** |
| 2 | 进度条 | 需确认 `semantics { contentDescription = label }` | 待真机 |
| 3 | 空状态 | 有文字提示 | 通过 |

#### 精确改动

```kotlin
Text(
    text = "薄弱考点",
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.semantics { heading() },
)
```

进度条统一：

```kotlin
.modifier.semantics {
    contentDescription = "考点覆盖率 ${formatPaperPercent(coverage)}"
}
```

### 3.9 晓灵 `zhijing/ui/spirit/SpiritBadge.kt` / `SpiritCard.kt`

| # | 检查项 | 现状 | 结论 |
| ---: | --- | --- | --- |
| 1 | Badge 点击 | `Modifier.clickable(onClick)`，无 role/label（L78-90） | **不通过** |
| 2 | 阶段进度 | `contentDescription = "晓灵阶段进度 X%"`（L131-133） | 通过 |
| 3 | Card 指标 | 有 `contentDescription`（L211-212） | 通过 |
| 4 | Card 按钮 | 默认按钮高度 48 | 通过 |

#### 精确改动

```kotlin
Modifier.clickable(
    role = Role.Button,
    onClickLabel = "查看晓灵状态",
    onClick = onClick,
)
```

并在 Badge 根 Row 加 `.heightIn(min = 48.dp)`。

## 4. 375dp 宽度专项

| 位置 | 固定尺寸 | 风险 | 改法 |
| --- | --- | --- | --- |
| 日课未来 7 天卡 | `width(86.dp)` L763 | 1.3x 下日期/分钟换行 | `widthIn(min=86.dp)` + 允许换行 |
| 考试卡按钮行 | `height(40.dp)` L366/377 | <48dp | `heightIn(min=48.dp)` |
| 复习评分三按钮 | `height(48.dp)` L514 | 1.3x 文字可能裁剪 | `heightIn(min=48.dp)` + `maxLines=2` |
| 模拟卷继续作答 | `minHeight=40.dp` L258 | <48dp | 48dp |
| 调整卡关闭 | `size(32.dp)` L589 | <48dp | 48dp |
| 新建考试对话框 | `max=560.dp` L948 | 大字体裁剪 | `verticalScroll` |
| 出处对话框 | `max=420.dp` L533 | 大字体裁剪 | `verticalScroll` |
| 试卷详情双按钮 | `weight(1f)` | 6 字按钮在 375dp/1.3x 挤压 | `maxLines=2` + 减小水平 padding |

375dp 验收步骤：

```bat
adb shell wm size 1080x2340
adb shell wm density 288
adb shell settings put system font_scale 1.3
```

逐屏检查：

1. 首页 → 日课 → 复习 → 计划板 → 真题库 → 试卷详情 → 模拟卷 → 覆盖分析 → 晓灵；
2. 每个屏幕截图；
3. 检查是否有文字被裁切、按钮超出屏幕、横向滚动条误现；
4. 恢复：`adb shell settings put system font_scale 1.0`、`adb shell wm size reset`、`adb shell wm density reset`。

## 5. 深色模式专项

### 5.1 现状

`ui/theme/Theme.kt`：

```kotlin
// L233
darkTheme: Boolean = isSystemInDarkTheme() && preset == PoxiaoThemePreset.Night || isToxicInterviewMode,
```

问题：

- 系统深色 + 默认 Forest/Aero/Ink/Sunset 时，`darkTheme = false`，仍使用浅色 scheme 与浅色卡片；
- 「时光流转」在夜间返回 `NightPalette`，但 `darkTheme` 仍取决于 preset 是否为 `Night`，可能出现“深色底 + 浅色 scheme”错配；
- `darkColorScheme` 的 `surfaceContainer*` 使用硬编码深绿色（L260-264），与 NightPalette 的深海蓝不一致。

### 5.2 精确改动

```kotlin
@Composable
fun PoxiaoTheme(
    preset: PoxiaoThemePreset = PoxiaoThemePreset.Forest,
    customHueOffset: Float = 0f,
    customSaturation: Float = 1f,
    isToxicInterviewMode: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme() || isToxicInterviewMode,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val basePalette = when {
        isToxicInterviewMode -> ToxicPalette
        systemDark || preset == PoxiaoThemePreset.Night -> NightPalette
        else -> paletteFor(preset)
    }
    // ...
    surfaceContainerLowest = palette.backgroundBottom,
    surfaceContainerLow = palette.backgroundTop,
    surfaceContainer = palette.card,
    surfaceContainerHigh = palette.card,
    surfaceContainerHighest = palette.cardGlow,
}
```

若产品要求“每个主题都有自己的深色版”，则新增 `ForestDarkPalette`、`AeroDarkPalette` 等，而不是统一 Night；无论哪种方案，`darkTheme` 必须跟随系统。

### 5.3 深色逐屏检查

- 卡片背景 `palette.card` 与文字 `palette.ink` 对比；
- `softText` 在卡片与页面背景上分别检查；
- 选中/正确/错误底色（alpha 0.10–0.16）在深色下是否仍能区分；
- 图标 tint 是否仍可见（尤其 `palette.softText.copy(alpha=0.35f)` 的描边）；
- 系统栏图标颜色是否与背景匹配；
- 对话框 `containerColor = palette.card` 是否与系统深色一致。

## 6. 对比度（源码颜色计算）

计算方式：WCAG 2.x sRGB 相对亮度；透明色按目标背景做 alpha 合成。
**这是源码静态计算，不是真机截图取色**；发布前仍需真机复核。

| 主题 / 组合 | 前景 | 背景 | 对比度 | 结论 |
| --- | --- | --- | ---: | --- |
| Forest 正文 | `#4A544C` softText | `#FFFFFF` card | 7.88:1 | 通过 |
| Forest 主色文字 | `#3F6B52` primary | `#FFFFFF` | 6.11:1 | 通过 |
| Forest 警告 | `#9A5B34` warning | `#FFFFFF` | 5.36:1 | 通过 |
| Aero 正文 | 60% 黑合成 `#666666` | `#FFFFFF` | 5.74:1 | 通过 |
| Night 正文 | `#F4FBFF` ink | `#1E2D47` card | 13.20:1 | 通过 |
| Night softText | 60% 白合成 `#A5ABB5` | `#1E2D47` | 5.98:1 | 通过 |
| Night 主色 | `#57D6E8` | `#1E2D47` | 8.01:1 | 通过 |
| Night 警告 | `#FFB74D` | `#1E2D47` | 7.97:1 | 通过 |
| Night 次色 | `#9D85FF` | `#1E2D47` | 4.75:1 | 勉强通过（仅正文） |
| Sunset 主色文字 | `#DD6B4D` primary | `#FFFFFF` | 3.34:1 | **不通过（正文）** |
| Sunset 次色文字 | `#F0B257` secondary | `#FFFFFF` | 1.87:1 | **不通过** |

### 6.1 Sunset 修正建议

- 正文/标签不要直接用 `palette.primary` / `palette.secondary`，改用 `palette.ink`；
- 或调整 token：
  - `primary #DD6B4D` → `#B94E33`（白底 5.00:1）；
  - 新增 `secondaryText`：`#7A5A1A`（白底 6.35:1），`secondary #F0B257` 只用于图形/填充；
- 所有 `color = palette.secondary` 的小字号文字逐处替换为 `secondaryText`。

### 6.2 颜色之外的表意

以下位置目前仅靠颜色/透明度：

- 复习选项选中（`selected -> palette.secondary.copy(alpha=0.14f)`）；
- 模拟卷选项选中/正确；
- 解析状态 pill（文字本身有标签，但颜色是主要信号）；
- 计划项锁定（有锁图标，通过）；
- 覆盖率高/低（有百分比文字，通过）。

改法：选中项加 `Check`/`RadioButton` 图标或 `stateDescription`；正确/错误加文字“正确/错误”，不要只靠红绿。

## 7. TalkBack 验收脚本

逐屏执行并记录：

1. 打开 TalkBack；
2. 从屏幕顶部向下滑，逐个焦点；
3. 检查每个焦点：
   - 是否有可读名称（不是“按钮”“图片”）；
   - 是否说明状态（选中/锁定/已完成/进度）；
   - 双击是否执行预期动作；
4. 日课：返回 → 标题 → 倒计时 → 重排 → 新建考试 → 今日任务 → 快捷入口 → 未来 7 天；
5. 复习：退出 → 进度 → 题干 → 选项 → 输入框 → 核对答案 → 评分 → 出处；
6. 计划板：返回 → 刷新 → 日期 → 计划卡 → 更多操作 → 移到… → 锁定 → 调整卡关闭；
7. 真题库：返回 → 导入 → 试卷卡 → 覆盖分析 → 查看原卷 → 继续作答；
8. 模拟卷：选项 → 输入 → 提交 → 参考答案 → 进度；
9. 晓灵：Badge → 阶段进度 → 指标 → 按钮。

记录表：

| 屏幕 | 焦点数 | 无名称焦点 | 状态缺失 | 无法双击 | 结论 |
| --- | ---: | ---: | ---: | ---: | --- |
| 日课 |  |  |  |  |  |
| 复习 |  |  |  |  |  |
| 计划板 |  |  |  |  |  |
| 真题库 |  |  |  |  |  |
| 模拟卷 |  |  |  |  |  |
| 覆盖分析 |  |  |  |  |  |
| 晓灵 |  |  |  |  |  |

## 8. 结论与阻断项

必须先修的阻断项（影响可用性）：

1. `ZhijingScreen` 考试卡 40dp 按钮；
2. `ZhijingReviewScreen` 选项行 <48dp、仅颜色选中；
3. `MockPaperScreen` 选项行 <48dp、仅颜色选中；
4. `PlanBoardComponents` 32dp 关闭按钮；
5. `PaperLibraryScreen` 40dp「继续作答」；
6. 新建考试/出处对话框无滚动，1.3x 字体可能裁剪；
7. 系统深色模式对非 Night 主题不生效；
8. Sunset 主题主色/次色文字对比度不足。

修复后按 §1 矩阵复测，并把真机截图与 TalkBack 记录附在验收材料中。
