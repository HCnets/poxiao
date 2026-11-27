# 南工破晓 Git 仓库治理规范

> 适用仓库：`https://github.com/HCnets/poxiao`
> 
> 适用目录：`C:\Users\HCnets\Desktop\AI`
> 
> 文档目标：解决当前版本混乱、工作区脏污、文档与标签不同步、开发状态不可追溯的问题。

---

## 1. 当前问题判定

根据当前仓库只读检查，现状已经不适合继续在 `main` 上直接开发：

- 当前仅存在正式分支 `main`，没有稳定的 `develop`、`feature/*`、`release/*`、`hotfix/*` 分流。
- `HEAD` 与 `origin/main` 当前都指向同一提交，但本地工作区存在大量未提交改动。
- 当前工作区约有 `99` 个已跟踪改动文件。
- 当前工作区约有 `649` 个未跟踪文件。
- Git 标签目前只到 `v1.18.1`，但仓库文档中已经出现 `v1.18.2`、`v1.18.3` 级别的零散痕迹。
- `v1.18.0` 与 `v1.18.1` 被打在同一个提交上，导致版本锚点失真。
- 现有规范写在技术文档中，但实际执行没有形成闭环。

结论：

1. 当前仓库的主要矛盾不是“代码不能开发”，而是“开发结果无法准确归档与回溯”。
2. 当前最优先任务不是继续堆功能，而是先恢复版本治理能力。

---

## 2. 治理目标

本仓库后续必须同时满足以下四个目标：

1. 任意时刻都能回答“当前稳定版是哪一个版本”。
2. 任意时刻都能回答“当前正在开发哪一个版本”。
3. 任意一个版本都能通过 Git 标签和 GitHub 提交精确回溯。
4. 任意一次发版都必须同步代码、文档、README、标签和 GitHub。

---

## 3. 分支模型

从现在开始，本仓库统一采用以下分支模型。

### 3.1 长期分支

| 分支 | 作用 | 规则 |
| --- | --- | --- |
| `main` | 线上稳定分支 | 只允许合并已验证版本，不直接日常开发 |
| `develop` | 集成开发分支 | 日常功能合并入口，准备下一个版本 |
| `archive/*` | 历史归档分支 | 只保留旧结构或重大阶段快照，不继续堆功能 |

### 3.2 临时分支

| 分支 | 作用 | 命名格式 |
| --- | --- | --- |
| 功能分支 | 新功能开发 | `feature/<module>-<short-name>` |
| 修复分支 | 缺陷修复 | `fix/<module>-<short-name>` |
| 发布分支 | 发布前收口 | `release/vX.Y.Z` |
| 热修复分支 | 从稳定版紧急修复 | `hotfix/vX.Y.Z` |
| 救援分支 | 保存当前混乱现场 | `rescue/<date>-workspace-snapshot` |

### 3.3 严禁行为

- 禁止直接在 `main` 上长期开发。
- 禁止在脏工作区下直接打 tag。
- 禁止在未完成版本文档同步前推送版本提交。
- 禁止把多个版本内容混在一个提交里。
- 禁止不同版本号指向同一个正式发布提交。

---

## 4. 版本规则

版本号继续使用语义化版本：

- `X`：架构级变化或不兼容调整
- `Y`：新增独立功能模块或能力级扩展
- `Z`：修复、优化、文档补齐、回归收口

### 4.1 强制要求

每一个正式版本必须满足：

1. `app/build.gradle.kts` 中 `versionCode` 递增。
2. `app/build.gradle.kts` 中 `versionName` 与 tag 完全一致。
3. `README.md` 追加该版本说明，不删除旧记录。
4. `docs/版本说明.md` 追加版本记录，不删除旧记录。
5. `docs/技术规范-南工破晓.md` 追加版本历史，不删除旧记录。
6. GitHub 上存在同名 tag：`vX.Y.Z`。
7. tag 必须指向唯一发布提交。

### 4.2 版本判定规则

统一采用以下口径：

- `当前稳定版`：`main` 分支最新 tag 指向的版本
- `当前开发版`：`develop` 分支正在推进、尚未发布的版本
- `候选发布版`：`release/vX.Y.Z` 分支收口中的版本
- `历史归档版`：已打 tag 且不再修改的历史版本

---

## 5. 标签规则

### 5.1 标签格式

正式发布统一使用：

```text
vX.Y.Z
```

禁止使用以下混杂格式作为正式版本标签：

- `v1.9.6-Final-Whiteout`
- `stable-v1.18.1`
- `release-1.18.1`

这类描述性信息应放进 tag 注释，不应放进 tag 名字。

### 5.2 推荐写法

```bash
git tag -a v1.18.2 -m "v1.18.2: 火山 Agent 降级保险机制与回归收口"
git push origin v1.18.2
```

### 5.3 标签约束

- 每个正式版本只能有一个正式 tag。
- 一个正式 tag 只能对应一个正式提交。
- 一个正式提交不能同时挂两个正式版本 tag。

---

## 6. 提交规范

统一采用 Conventional Commits：

```text
<type>(<scope>): <summary>
```

### 6.1 type 约束

| type | 用途 |
| --- | --- |
| `feat` | 新功能 |
| `fix` | Bug 修复 |
| `perf` | 性能优化 |
| `refactor` | 重构 |
| `docs` | 文档更新 |
| `test` | 测试补充 |
| `chore` | 构建、版本号、脚本、仓库整理 |

### 6.2 scope 建议

`agent`、`router`、`academic`、`schedule`、`todo`、`pomodoro`、`vocab`、`gamification`、`campus`、`map`、`docs`、`build`

### 6.3 提交要求

- 一次提交只做一类相近事情。
- 不允许“功能 + 版本文档 + 杂项修复 + 格式化”全部混在一个提交。
- 发布提交必须能用一句话准确描述。

### 6.4 示例

```text
feat(vocab): add vocab components and spaced repetition review flow
fix(agent): add volcengine fallback to deepseek when request fails
docs(release): append v1.18.2 changelog and release notes
chore(build): bump version to 1.18.2
```

---

## 7. 每日开发流程

统一开发流程如下。

### 7.1 开发前

1. 确认当前工作区是干净的：

```bash
git status
```

2. 从 `develop` 拉出功能分支：

```bash
git switch develop
git pull origin develop
git switch -c feature/agent-fallback
```

### 7.2 开发中

- 小步提交，不要憋一个超大提交。
- 每完成一个清晰子任务就提交一次。
- 如果临时切任务，必须先提交或 stash，不允许长期脏挂。

### 7.3 开发完成

1. 本地自查
2. 用户编译验证
3. 文档同步
4. 合并到 `develop`

---

## 8. 发布流程

正式发布必须严格走下面 8 步，不允许跳步。

### 8.1 切发布分支

```bash
git switch develop
git pull origin develop
git switch -c release/v1.18.2
```

### 8.2 锁定版本号

同步更新：

- `app/build.gradle.kts`
- `README.md`
- `docs/版本说明.md`
- `docs/技术规范-南工破晓.md`

### 8.3 回归验证

- 用户亲自编译验证
- 按回归文档执行
- 记录通过结论

### 8.4 生成发布提交

```bash
git add app/build.gradle.kts README.md docs/版本说明.md docs/技术规范-南工破晓.md
git commit -m "chore(release): prepare v1.18.2"
```

### 8.5 合并到 main

```bash
git switch main
git pull origin main
git merge --no-ff release/v1.18.2
```

### 8.6 打 tag

```bash
git tag -a v1.18.2 -m "v1.18.2: 火山 Agent 降级保险机制与回归收口"
```

### 8.7 推送 GitHub

```bash
git push origin main
git push origin v1.18.2
git push origin develop
```

### 8.8 归档 release 分支

可删除本地和远端 release 分支，但 tag 必须保留：

```bash
git branch -d release/v1.18.2
git push origin --delete release/v1.18.2
```

---

## 9. 当前仓库立刻要执行的整理方案

这一节是针对 `C:\Users\HCnets\Desktop\AI` 当前现状的专用治理步骤。

### 阶段 A：冻结现场

目标：先保住现在这团混乱，不让状态继续漂移。

建议步骤：

1. 立刻停止继续在当前 `main` 工作区追加改动。
2. 先创建一个救援分支保存现状：

```bash
git switch -c rescue/2026-06-25-workspace-snapshot
```

3. 不要急着整理文件内容，先只做“原样留档”。

说明：

- 这个救援分支不是发布分支。
- 它只是为了保存“当前到底改到了哪里”。

### 阶段 B：切出稳定线

目标：重新定义“当前可信稳定版”。

建议步骤：

1. 回到 `main`
2. 以 `v1.18.1` 作为当前正式稳定锚点
3. 检查 `main` 是否应该只保留 `v1.18.1` 正式内容

如果发现当前 `main` 本地工作区已经混入太多未发布改动，则不要直接在当前目录硬清理，而是：

1. 新建一个干净目录重新克隆 GitHub
2. 在干净仓库中确认 `main` = `v1.18.1`
3. 后续所有整理动作优先在干净仓库完成

### 阶段 C：建立 develop

目标：以后不再把“开发现场”和“正式版本”混在一起。

```bash
git switch main
git pull origin main
git switch -c develop
git push -u origin develop
```

### 阶段 D：拆分当前脏改动

目标：把“现在到底做了什么”拆成几组可读变更。

建议按模块拆：

1. `agent/router` 一组
2. `home/ui` 一组
3. `schedule/academic` 一组
4. `todo/review/pomodoro` 一组
5. `vocab/gamification` 一组
6. `docs/submission/knowledge-base` 一组

不要一次全提交。要一组一组确认。

### 阶段 E：判定版本归属

拆分后，对每一组改动做三选一判断：

1. 属于 `v1.18.2`
2. 属于 `v1.18.3`
3. 只是实验废稿，不进入正式版本

只有判定完归属，才能继续发版。

---

## 10. 文档同步矩阵

从现在开始，版本与文档同步采用固定矩阵。

| 动作 | 必须同步的文件 |
| --- | --- |
| 新增正式版本 | `app/build.gradle.kts` |
| 新增正式版本 | `README.md` |
| 新增正式版本 | `docs/版本说明.md` |
| 新增正式版本 | `docs/技术规范-南工破晓.md` |
| 新增 Git 规范更新 | 本文档 |
| 发布答辩材料更新 | `docs/答辩PPT稿_南工破晓.md`、相关演示文档 |

规则：

- README 只追加，不删除历史版本说明。
- 技术规范只追加，不删除历史版本说明。
- 版本说明只追加，不删除历史版本说明。
- 任何版本号更新必须四处一致。

---

## 11. .gitignore 整理要求

当前 `.gitignore` 已有基础规则，但仍不足以支撑当前仓库体量。

后续建议增加以下治理原则：

1. 原始知识库大文件必须单独管理，不混进主开发提交。
2. `submission/` 若作为交付物快照，应明确规则：
   - 要么纳入版本控制，作为正式交付目录
   - 要么移出主仓库，改为 release 附件
3. 本地实验脚本、临时导出文件、图片素材、平台缓存必须进一步隔离。
4. 非源码的超大目录应优先考虑单独仓库或 release 附件归档。

---

## 12. 发布前检查清单

正式发布前必须逐项确认：

- `git status` 干净
- 版本号唯一且已递增
- `versionName` 与 tag 一致
- README 已追加版本说明
- `docs/版本说明.md` 已追加
- `docs/技术规范-南工破晓.md` 已追加
- 用户已完成编译验证
- 本次版本对应功能范围明确
- tag 尚未创建重复版本
- GitHub 推送完成

---

## 13. 绝对禁止清单

- 禁止在未清理工作区时发版
- 禁止在 `main` 上直接长期写代码
- 禁止一个提交混多个版本内容
- 禁止一个版本对应多个提交口径
- 禁止两个版本共用一个正式 tag 提交
- 禁止只改代码不改文档
- 禁止只改文档不打 tag
- 禁止本地有版本号、GitHub 没 tag
- 禁止用“最新版”“稳定版”代替具体版本号

---

## 14. 推荐执行顺序

若从今天开始正式治理，推荐顺序如下：

1. 冻结当前工作区，不再继续往 `main` 堆改动
2. 建立 `rescue/2026-06-25-workspace-snapshot`
3. 单独重新克隆一个干净仓库，确认 `main = v1.18.1`
4. 从干净仓库创建 `develop`
5. 回头逐批对比救援分支的改动，拆分为 feature/fix
6. 判定哪些改动属于 `v1.18.2`
7. 做第一轮收口并发布 `v1.18.2`
8. 之后严格按 `develop -> release -> main -> tag` 流程推进

---

## 15. 最终原则

以后仓库里的每一个状态都必须能回答下面三个问题：

1. 这是稳定版，还是开发版？
2. 这是哪个版本号？
3. 这个版本在 GitHub 上的 tag 和文档是否一一对应？

如果任意一个问题答不上来，就不允许继续发版。
