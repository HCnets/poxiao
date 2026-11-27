# 南工破晓 · 教师端后端（D4）

本地优先 Android 应用「南工破晓」的比赛演示服务：教师创建班级、学生凭加入码入班、App 上报**每日学习汇总计数**，教师端查看班级周报。服务只做聚合统计，不接收笔记、题目或对话内容。

- 技术栈：Python 3.11+ / FastAPI / uvicorn / SQLite（标准库 `sqlite3`）
- 运行平台：Windows（同样适用于 macOS / Linux）
- 数据文件：`backend/data/poxiao.db`（首次启动自动创建）
- 仪表盘：`http://localhost:8000/`（重定向到 `static/report.html`）
- 接口文档：`http://localhost:8000/docs`

## 目录结构

```
backend/
├── app/
│   ├── main.py       # 应用工厂、CORS/限流/请求体积中间件、静态仪表盘
│   ├── db.py         # SQLite 连接、WAL、按请求注入连接
│   ├── migrations.py # PRAGMA user_version 版本化迁移（只增不删）
│   ├── security.py   # PBKDF2 密码哈希、不透明令牌、班主任/学生依赖
│   ├── schemas.py    # 基础 Pydantic 请求/响应模型（响应即隐私白名单）
│   ├── api.py        # 认证、班级、事件、基础周报路由
│   ├── classroom_api.py    # 共学目标、匿名问答、作业通知、趋势、导出
│   ├── classroom_schemas.py
│   ├── privacy_api.py      # 保留策略、自助导出、删除、审计
│   └── privacy_schemas.py
├── static/report.html# 单页教师仪表盘（原生 JS，无 CDN 依赖）
├── tests/test_api.py # 基础 API 测试
├── tests/test_classroom_api.py # D4 班级/隐私/迁移测试
├── demo_seed.py      # 演示数据生成脚本
├── requirements.txt  # 固定版本依赖
├── pytest.ini
└── data/             # 运行时生成，已 gitignore
```

## 快速开始（Windows）

```bat
cd D:\poxiao-product\backend
python -m venv .venv
.venv\Scripts\activate
python -m pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

浏览器打开 <http://localhost:8000> 即可使用教师仪表盘；API 文档在 `/docs`。

> 也可以不创建虚拟环境，直接用已安装 FastAPI/pytest 的 Python 解释器运行。

## 演示数据

```bat
python demo_seed.py          :: 首次生成；已存在时只打印账号
python demo_seed.py --reset  :: 清空数据库后重建（仅演示环境！）
```

脚本会创建 1 个租户、2 位教师、1 个 42 人班级、最近 30 天学习汇总、1 个共学任务、预警状态与薄弱考点，并打印：

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| `teacher1@poxiao.demo` | `Teacher#2026` | 王老师，班级创建者 |
| `teacher2@poxiao.demo` | `Teacher#2026` | 李老师，无班级，用于验证隔离 |
| `student01@poxiao.demo` … `student42@poxiao.demo` | `Student#2026` | 班级学生；student01（王小明）本周第 3 名 |

班级名称：`2024 级数据结构 1 班`；加入码：`PX2026`（若被占用会自动换一个，以脚本输出为准）。

> `--reset` 会删除全部班级、用户与事件数据，请勿对真实数据库执行。

## API 一览

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | 注册教师/学生；教师自动创建租户，返回令牌 |
| POST | `/api/auth/login` | 公开 | 登录，返回 `{token, token_type, expires_at, user}` |
| GET | `/api/me` | 登录用户 | 当前用户信息 |
| POST | `/api/classes` | 教师 | 创建班级，返回 6 位大写加入码 |
| POST | `/api/classes/join` | 学生 | 凭加入码入班，首次入班绑定租户；重复提交幂等 |
| POST | `/api/classes/{id}/leave` | 学生 | 退班；幂等，删除该班个人事件与匿名内容 |
| GET | `/api/classes` | 登录用户 | 教师看自己创建的班；学生看已加入的班 |
| GET | `/api/classes/{id}/roster` | 教师 | 名册：姓名 + 累计分钟，无邮箱 |
| POST | `/api/events/batch` | 学生 | 批量上报每日汇总，按 (班级,学生,日期) 幂等 |
| GET | `/api/classes/{id}/dashboard` | 教师 | 班级概览：人数、今日活跃、掌握度、预警数、7/30 天趋势、最近提交 |
| GET | `/api/classes/{id}/warnings` | 教师 | 学情预警：高/中/低风险、原因、最近活跃、掌握度、处理状态、30/90 天趋势 |
| POST | `/api/classes/{id}/warnings/{student_id}/action` | 教师 | 更新单个学生预警处理状态（pending/reminded/handled/none） |
| POST | `/api/classes/{id}/warnings/action` | 教师 | 批量更新预警状态（发送提醒） |
| GET | `/api/classes/{id}/ranking?range=week\|all` | 本班 | 班级排行：分钟、完成率、我的名次 |
| GET | `/api/classes/{id}/tasks` | 本班 | 任务列表：参与人数、总体/我的进度、规则、剩余天数 |
| POST | `/api/classes/{id}/tasks` | 教师 | 发布任务（全班/指定学生），自动写入任务成员 |
| POST | `/api/classes/{id}/tasks/{task_id}/join\|leave` | 学生 | 加入/退出共学任务 |
| GET | `/api/classes/{id}/students/{student_id}` | 教师 | 学生详情：周学习、掌握度、错题、完成率、动态、薄弱点、趋势 |
| GET | `/api/classes/{id}/feed` | 本班 | 班级动态：学习事件 + 教师公告/作业 |
| GET | `/api/classes/{id}/weekly-report?week_start=YYYY-MM-DD` | 教师 | 7 天班级周报 |
| POST | `/api/classes/{id}/goals` | 教师 | 发布 7 天共学目标（minutes/tasks） |
| GET | `/api/classes/{id}/co-study` | 班级成员 | 共学目标与聚合进度（无个人明细） |
| POST | `/api/classes/{id}/goals/{gid}/opt-out\|opt-in` | 学生 | 退出/重新参与目标统计 |
| POST | `/api/classes/{id}/goals/{gid}/close` | 教师 | 关闭共学目标 |
| GET | `/api/classes/{id}/qa/questions` | 学生 | 匿名问答列表（教师 403） |
| POST | `/api/classes/{id}/qa/questions` | 学生 | 匿名提问，服务端生成代号 |
| POST | `/api/classes/{id}/qa/questions/{qid}/answers` | 学生 | 匿名回答 |
| POST | `/api/classes/{id}/qa/questions/{qid}/report` | 学生 | 举报问题（幂等） |
| POST | `/api/classes/{id}/qa/answers/{aid}/report` | 学生 | 举报回答（幂等） |
| POST | `/api/classes/{id}/qa/questions/{qid}/delete` | 作者 | 删除自己的问题并清空正文 |
| GET | `/api/classes/{id}/qa/moderation` | 教师 | 举报元数据与计数（无正文/姓名） |
| POST | `/api/classes/{id}/qa/moderation` | 教师 | hide / restore / delete 被举报内容 |
| POST | `/api/classes/{id}/posts` | 教师 | 发布作业或通知 |
| GET | `/api/classes/{id}/posts` | 班级成员 | 查看作业/通知 |
| POST | `/api/classes/{id}/posts/{pid}/delete` | 教师 | 删除作业/通知 |
| GET | `/api/classes/{id}/trends?weeks=N` | 教师 | 最近 N 周聚合趋势 |
| GET | `/api/classes/{id}/referrals` | 教师 | 基于聚合趋势的转介/关注建议 |
| GET | `/api/classes/{id}/weekly-report/export?format=json\|csv` | 教师 | 导出周报（k>=5 才含个人行） |
| GET | `/api/classes/{id}/export` | 教师 | 班级聚合数据导出（无个人行/问答正文） |
| GET | `/api/privacy/policy` | 登录用户 | 保留策略与合规能力 |
| POST | `/api/privacy/retention` | 教师 | 更新保留天数（7-3650） |
| GET | `/api/privacy/export` | 登录用户 | 账号自助数据导出（无邮箱） |
| POST | `/api/privacy/delete-account` | 登录用户 | 密码 + DELETE 确认后删除账号数据 |
| POST | `/api/classes/{id}/delete` | 教师 | DELETE 确认后删除班级全部数据 |
| GET | `/api/audit` | 教师 | 本租户敏感操作审计（无邮箱/正文） |
| GET | `/api/health` | 公开 | 健康检查 |

鉴权头：`Authorization: Bearer px_...`。令牌默认 72 小时过期，可用环境变量
`POXIAO_SESSION_TTL_HOURS` 调整。数据库只保存令牌的 SHA-256 指纹。

### curl 示例

```bash
BASE=http://localhost:8000

# 1) 教师注册（新租户）
curl -s -X POST $BASE/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"new.teacher@example.com","password":"Passw0rd!","display_name":"赵老师","role":"teacher","tenant_name":"演示学校"}'

# 2) 登录演示教师并提取令牌
TOKEN=$(curl -s -X POST $BASE/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"teacher1@poxiao.demo","password":"Teacher#2026"}' \
  | python -c "import sys,json;print(json.load(sys.stdin)['token'])")

# 3) 查看我的班级
curl -s $BASE/api/classes -H "Authorization: Bearer $TOKEN"

# 4) 创建班级
curl -s -X POST $BASE/api/classes \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"高一(1)班"}'

# 5) 学生登录并加入班级（加入码以实际输出为准）
STOKEN=$(curl -s -X POST $BASE/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"student01@poxiao.demo","password":"Student#2026"}' \
  | python -c "import sys,json;print(json.load(sys.stdin)['token'])")
curl -s -X POST $BASE/api/classes/join \
  -H "Authorization: Bearer $STOKEN" -H "Content-Type: application/json" \
  -d '{"join_code":"PX2026"}'

# 6) 学生批量上报每日汇总（重复提交同一天会覆盖，不会累加）
curl -s -X POST $BASE/api/events/batch \
  -H "Authorization: Bearer $STOKEN" -H "Content-Type: application/json" \
  -d '{"events":[{"class_id":1,"event_date":"2026-11-20","minutes":35,"cards_reviewed":40,"correct_count":33}]}'

# 7) 班级名册与周报
curl -s $BASE/api/classes/1/roster -H "Authorization: Bearer $TOKEN"
curl -s "$BASE/api/classes/1/weekly-report?week_start=2026-11-16" \
  -H "Authorization: Bearer $TOKEN"
```

PowerShell 示例：

```powershell
$Login = Invoke-RestMethod -Method Post -Uri http://localhost:8000/api/auth/login `
  -ContentType "application/json" `
  -Body '{"email":"teacher1@poxiao.demo","password":"Teacher#2026"}'
$Headers = @{ Authorization = "Bearer $($Login.token)" }
Invoke-RestMethod http://localhost:8000/api/classes -Headers $Headers
```

## 测试

```bat
cd D:\poxiao-product\backend
python -m pytest -q
```

测试使用临时 SQLite 文件，不触碰 `data/poxiao.db`。覆盖：登录与令牌、角色限制（403）、
租户隔离（404/409）、加入码、事件字段校验与成员校验、幂等 upsert、k 匿名抑制
（4 人隐藏明细 / 6 人展示明细）、邮箱不泄露、静态仪表盘可访问。

D4 新增测试（`tests/test_classroom_api.py`）覆盖：入班/退班幂等与跨租户重绑定、
共学目标聚合与退出统计、任务型目标、匿名问答与教师盲审核、作业/通知、聚合趋势、
转介建议、JSON/CSV 导出、保留策略、审计、账号/班级删除、版本化迁移保留旧数据。

## 数据库迁移

`app/migrations.py` 使用 `PRAGMA user_version` 做版本化迁移，只执行
`CREATE TABLE IF NOT EXISTS` 与受保护的 `ALTER TABLE ADD COLUMN`：

- v1：原有 tenants/users/classes/class_members/study_events/audit_log/sessions；
- v2：class_goals / class_goal_optouts / qa_questions / qa_answers / qa_reports /
  class_posts，以及 `tenants.retention_days`。

已有 v1 数据库（`user_version=0`）首次启动会自动补登版本并升级，不删除任何行；
迁移失败整体回滚。测试会复制旧库结构并断言用户、班级、事件数量不变。

## D4 隐私边界

1. 教师端周报、趋势、转介建议、班级导出和审计都不返回邮箱、笔记或问答正文；
   匿名问答列表仅学生可见，教师审核只看到“目标类型 + ID + 举报原因 + 计数”。
2. 共学目标只返回班级聚合进度（总量、参与人数、退出人数），不返回个人行或排名。
3. 周报/CSV 的 k≥5 抑制规则保持不变；CSV 额外做了 Excel 公式注入转义。
4. 自助导出返回账号自身数据（不含邮箱）；删除账号/班级需密码或 `DELETE` 二次确认，
   并写入审计日志。服务端不保存笔记与聊天内容。


## 数据模型

| 表 | 关键字段 | 说明 |
| --- | --- | --- |
| `tenants` | id, name, retention_days, created_at | 学校/机构空间与保留策略 |
| `users` | tenant_id, role, display_name, email UNIQUE, password_hash | 学生注册时 tenant_id 为空，首次入班绑定 |
| `classes` | tenant_id, teacher_id, name, join_code UNIQUE | 6 位大写加入码 |
| `class_members` | (class_id, student_id) PK | 班级成员关系 |
| `study_events` | class_id, student_id, event_date, minutes, cards_reviewed, correct_count | 仅聚合计数；`UNIQUE(class_id, student_id, event_date)` |
| `class_goals` | class_id, title, goal_type, target_value, period_start/end, status | 7 天共学目标 |
| `class_goal_optouts` | (goal_id, student_id) PK | 学生退出某目标统计 |
| `qa_questions` / `qa_answers` | class_id, author_id, alias, body, status | 匿名代号；正文不进入教师接口 |
| `qa_reports` | class_id, target_type/id, reporter_id, reason, status | 举报元数据 |
| `class_posts` | class_id, teacher_id, kind, title, body, due_date | 作业/通知 |
| `sessions` | token_hash, user_id, expires_at | 令牌指纹，不存明文 |
| `audit_log` | tenant_id, actor_id, action, detail | 敏感动作审计，不写邮箱/正文 |

## 隐私与安全设计

1. **k 匿名（k ≥ 5）**：班级人数少于 5 时，周报只返回班级聚合值，
   `students` 置空并返回 `suppressed: true` 与原因「少于 5 人，按隐私规则不展示个人明细」。
2. **数据最小化**：事件只保存分钟数、复习卡片数、正确数；不保存笔记、题目、对话或学习发生的具体时刻。
   名册与周报均不返回邮箱。
3. **租户隔离**：所有业务数据查询都带 `tenant_id`；教师只能访问自己创建且属于本租户的班级，
   看不到的班级统一 404，避免泄露存在性。跨租户加入码同样按“无效”返回 404。
   角色不符返回 403。
4. **凭据安全**：PBKDF2-HMAC-SHA256（260,000 次迭代、每用户随机盐），令牌为
   `secrets.token_urlsafe` 生成的不透明字符串，数据库仅存 SHA-256 指纹；登录失败统一提示，
   即使对不存在的账号也执行一次哈希以降低计时枚举风险。
5. **最小暴露面**：CORS 仅允许 `localhost` / `127.0.0.1` / `[::1]`；请求体上限 1 MiB；
   `/api/*` 有进程内滑动窗口限流（240 次/分钟/IP，占位实现）；审计日志不写密码、邮箱或学习内容。
6. **上传即校验**：服务端不信任客户端提交的 `student_id`/`tenant_id`，一律从令牌与班级成员表重算；
   未加入的班级会整批拒绝（403）。

## 架构说明

请求进入 FastAPI 后，`get_conn` 依赖为每个请求打开一条 SQLite 连接（WAL + 外键 +
`busy_timeout`），响应结束后关闭。认证依赖解析 Bearer 令牌并关联 `sessions` 与 `users`；
路由层只做参数校验、租户/角色校验和聚合 SQL。响应模型（`schemas.py`）作为白名单，
即使 SQL 多取字段也不会被序列化。仪表盘是纯静态单页，直接调用同源 API，不使用任何 CDN。

## 已知边界与生产注意事项

- SQLite 适合单机演示；生产应迁移 PostgreSQL，并处理连接池、迁移与备份。
- 进程内限流只对单实例有效；生产需 Redis/网关限流、登录失败锁定与告警。
- 当前没有邮箱验证、找回密码、刷新令牌、会话撤销/登出与 SSO；上线前需补齐，并强制 HTTPS。
- k ≥ 5 只抑制个人明细；人数很少时聚合值本身仍可能接近个人数据，必要时叠加差分隐私/阈值上报。
- 演示密码仅用于比赛环境；请勿将 `demo_seed.py` 的账号用于任何真实部署。
- `--reset` 会清空数据库，生产环境禁止使用。
