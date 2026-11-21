$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$apiKey = $env:API_KEY
$baseUrl = ($env:BASE_URL).TrimEnd("/")
$apiPath = $env:API_PATH
if ([string]::IsNullOrWhiteSpace($apiPath)) {
    $apiPath = "/v1/images/generations"
}
if (-not $apiPath.StartsWith("/")) {
    $apiPath = "/" + $apiPath
}
$model = $env:MODEL
$size = $env:IMAGE_SIZE
$outDir = $env:OUT_DIR
$cropTo169 = $env:CROP_TO_16_9 -eq "1"

if ([string]::IsNullOrWhiteSpace($apiKey)) {
    throw "API_KEY is empty. Please edit generate_poxiao_showcase_image2.bat first."
}

New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$headers = @{
    Authorization = "Bearer $apiKey"
    "Content-Type" = "application/json"
}

function Convert-To16x9Image {
    param([Parameter(Mandatory = $true)] [string] $Path)

    Add-Type -AssemblyName System.Drawing

    $source = [System.Drawing.Image]::FromFile($Path)
    try {
        $targetRatio = 16.0 / 9.0
        $currentRatio = [double]$source.Width / [double]$source.Height

        if ([Math]::Abs($currentRatio - $targetRatio) -lt 0.01) {
            return
        }

        if ($currentRatio -gt $targetRatio) {
            $cropHeight = $source.Height
            $cropWidth = [int]($cropHeight * $targetRatio)
            $x = [int](($source.Width - $cropWidth) / 2)
            $y = 0
        } else {
            $cropWidth = $source.Width
            $cropHeight = [int]($cropWidth / $targetRatio)
            $x = 0
            $y = [int](($source.Height - $cropHeight) / 2)
        }

        $rect = New-Object System.Drawing.Rectangle($x, $y, $cropWidth, $cropHeight)
        $bitmap = New-Object System.Drawing.Bitmap($cropWidth, $cropHeight)
        try {
            $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
            try {
                $graphics.DrawImage($source, 0, 0, $rect, [System.Drawing.GraphicsUnit]::Pixel)
            } finally {
                $graphics.Dispose()
            }

            $temp = [System.IO.Path]::ChangeExtension($Path, ".crop.tmp.png")
            $bitmap.Save($temp, [System.Drawing.Imaging.ImageFormat]::Png)
        } finally {
            $bitmap.Dispose()
        }
    } finally {
        $source.Dispose()
    }

    Move-Item -LiteralPath $temp -Destination $Path -Force
}

$posters = @(
    @{
        n = "01"
        name = "01-总览主视觉-南工破晓校园智能体"
        prompt = @"
请生成一张 16:9 中文答辩主视觉海报，主题是「南工破晓 Poxiao」。这是一个面向大学校园的智能学习与执行 App，当前核心能力包括课表、待办、番茄钟、复习计划、考试作战板、校园服务、学习日报、跨域编排、本地智能体；下一阶段核心能力包括笔记自动存储、自定义分类组别、文件导入、笔记生成题目关卡、闯关学习与量化学习数据。

画面设计：清晨的中国大学校园，朝阳、教学楼、图书馆和学生手机界面叠加成未来感玻璃面板。中心是一部手机展示「南工破晓」App 总览界面，周围漂浮 8 个模块卡片：课表同步、待办执行、考试作战板、校园空间智能、学习日报、指挥中心、笔记知识库、题目闯关。模块之间用发光数据线连接，形成“学习输入 -> 执行行动 -> 成果沉淀 -> 闯关量化”的闭环。

中文主标题必须清晰可读：南工破晓
中文副标题：校园学习与执行智能体
角落小字：从课表到行动，从笔记到闯关，从数据到成果

视觉风格：高端科技答辩展板、电影级光影、玻璃拟态、清爽但有冲击力、青绿色与日出金色点缀、真实手机 UI 质感、适合放进 PPT 和海报。不要英文大段文字，不要二维码，不要水印，不要卡通风。
"@
    },
    @{
        n = "02"
        name = "02-指挥中心-跨域编排"
        prompt = @"
请生成一张 16:9 中文产品展示海报，主题是「南工破晓」的「指挥中心」。

画面内容：一个高级 AI 指挥舱界面，中心是「指挥中心」大屏，展示跨域编排流程：课表信号、待办压力、复习风险、专注缺口、校园空间、导出成果，这些模块通过发光连线汇入中央 Reactor 编排引擎。界面中要有工作流卡片、风险预警卡片、目标追踪卡片、执行中任务卡片。

中文主标题：指挥中心
中文副标题：把复杂目标拆成可执行工作流
辅助文字：统一快照 · 信号黑板 · 行动桥接 · 人工接管

视觉风格：深色专业科技控制台、玻璃面板、细线数据流、蓝绿色主色、少量橙色风险提示，像优秀本科毕设答辩中的核心系统图。必须显得成熟、完整、可信，不要像游戏 UI，不要杂乱。
"@
    },
    @{
        n = "03"
        name = "03-考试作战板-复习专注闭环"
        prompt = @"
请生成一张 16:9 中文功能海报，主题是「南工破晓」的「考试作战板」。

画面内容：学生备考场景与 App 界面融合。手机或平板上显示考试作战板：近期待办考试/作业、倒计时、风险等级、逾期复习、复习计划、查看待办、开始专注。旁边展示用户输入气泡「我今天考高数」，系统给出考试压力提示和行动建议，但不要伪造具体分数。

中文主标题：考试作战板
中文副标题：复习计划 / 待办 / 番茄钟一体闭环
辅助文字：识别考试压力，生成行动路径

视觉风格：紧张但高级，红橙色风险提示与绿色完成状态形成对比，桌面有教材、笔记、计时器，App 界面要清楚、现代、可信。不要卡通人物，不要夸张科幻，不要英文大段文字。
"@
    },
    @{
        n = "04"
        name = "04-校园空间智能-空教室图书馆服务"
        prompt = @"
请生成一张 16:9 中文功能海报，主题是「南工破晓」的「校园空间智能」。

画面内容：中国大学校园俯视地图与 App 浮层结合，展示空教室、图书馆专注、校园服务、地图导航、热力点、高峰时段提醒。UI 中可见按钮：查看空教室、校园服务、开始专注、打开地图。画面有教学楼、图书馆、自习室、路线线条和定位点。

中文主标题：校园空间智能
中文副标题：空教室 · 图书馆专注 · 校园服务
辅助文字：把校园环境变成学习执行资源

视觉风格：明亮、清爽、真实校园地图感，玻璃拟态 UI，青绿主色，路线和热力点清晰。适合答辩展示“校园服务能力已接入”。不要二维码，不要商业广告感，不要大量英文。
"@
    },
    @{
        n = "05"
        name = "05-笔记知识库-题目关卡-闯关量化"
        prompt = @"
请生成一张 16:9 中文核心新功能海报，主题是「南工破晓」的「笔记知识库与题目闯关」。这是下一阶段要加入的重点能力：笔记自动存储、自定义分类组别、导入文件、根据笔记生成题目关卡、闯关学习、沉淀量化学习数据。

画面内容：一个成熟的学习生产力界面，左侧是「笔记知识库」：课程分类、复习分类、错题分类、自定义组别、导入 PDF/Word/图片/文本文件；中间是「笔记解析」流程：关键概念、知识点卡片、重点标注、待掌握内容；右侧是「题目关卡」：选择题、填空题、简答题、闯关进度、正确率、掌握度、连续学习天数。底部用清晰流程箭头展示：笔记 -> 题目关卡 -> 闯关 -> 量化学习数据 -> 复习计划。

中文主标题：笔记知识库与题目闯关
中文副标题：从笔记文件生成可量化的学习关卡
辅助文字：自动存储 · 分类组别 · 文件导入 · 题目生成 · 闯关数据

视觉风格：高级学习工具 UI，白色、浅青、深蓝和少量金色强调，界面清晰、专业、可信，适合答辩老师一眼看懂“新功能价值”。不要卡通风，不要游戏夸张风，不要二维码，不要水印，不要英文大段文字。
"@
    },
    @{
        n = "06"
        name = "06-统一架构-学习数据闭环"
        prompt = @"
请生成一张 16:9 中文技术架构海报，主题是「南工破晓」统一架构与学习数据闭环。

画面内容：清晰的四层架构图，不要代码截图。第一层是用户入口层：首页、课表、待办、考试作战板、校园服务、学习日报、笔记知识库、题目闯关。第二层是智能编排层：统一快照、信号黑板、规划引擎、行动桥接、人工接管。第三层是知识生产层：笔记自动存储、分类组别、文件导入、知识点抽取、题目关卡生成、闯关结果记录。第四层是数据与缓存层：课表缓存、任务状态、专注记录、复习风险、学习日报、量化学习数据。用发光箭头表示“课表/笔记/待办 -> 信号 -> 编排 -> 行动 -> 闯关 -> 数据回看 -> 下一轮复习”的闭环。

中文主标题：统一架构与学习数据闭环
中文副标题：把校园数据、笔记知识和执行行动连成一条主链路
辅助文字：快照 · 信号 · 编排 · 闯关 · 量化 · 回看

视觉风格：深色科技架构图、玻璃节点、发光连线、层次清楚、中文标签清晰、适合答辩老师快速理解项目技术含量。不要过度复杂，不要小字太多，不要英文大段文字。
"@
    }
)

Write-Host "Generating Poxiao posters..."
Write-Host "Output: $outDir"
Write-Host "API URL: $baseUrl$apiPath"

function Get-ErrorResponseText {
    param([Parameter(Mandatory = $true)] $ErrorRecord)

    $response = $ErrorRecord.Exception.Response
    if ($null -eq $response) {
        return $ErrorRecord.Exception.Message
    }

    try {
        $stream = $response.GetResponseStream()
        if ($null -eq $stream) {
            return $ErrorRecord.Exception.Message
        }
        $reader = New-Object System.IO.StreamReader($stream)
        $text = $reader.ReadToEnd()
        if ([string]::IsNullOrWhiteSpace($text)) {
            return $ErrorRecord.Exception.Message
        }
        return $text
    } catch {
        return $ErrorRecord.Exception.Message
    }
}

function Invoke-ImageRequestWithRetry {
    param(
        [Parameter(Mandatory = $true)] [string] $Uri,
        [Parameter(Mandatory = $true)] [hashtable] $Headers,
        [Parameter(Mandatory = $true)] [string] $Body,
        [int] $MaxRetry = 3
    )

    for ($attempt = 1; $attempt -le $MaxRetry; $attempt++) {
        try {
            return Invoke-RestMethod `
                -Method Post `
                -Uri $Uri `
                -Headers $Headers `
                -Body $Body `
                -TimeoutSec 300
        } catch {
            $statusCode = $null
            if ($_.Exception.Response) {
                $statusCode = [int]$_.Exception.Response.StatusCode
            }
            $detail = Get-ErrorResponseText -ErrorRecord $_
            Write-Host ("Request failed. attempt={0}/{1}, http={2}" -f $attempt, $MaxRetry, $statusCode)
            Write-Host $detail

            if ($attempt -eq $MaxRetry) {
                throw
            }

            Start-Sleep -Seconds (10 * $attempt)
        }
    }
}

function Save-ImageFromResponse {
    param(
        [Parameter(Mandatory = $true)] $Response,
        [Parameter(Mandatory = $true)] [string] $File,
        [Parameter(Mandatory = $true)] [string] $DebugFile
    )

    $urls = New-Object System.Collections.Generic.List[string]
    $base64Items = New-Object System.Collections.Generic.List[string]

    if ($Response.data -and $Response.data.Count -gt 0) {
        $item = $Response.data[0]
        if ($item.b64_json) { $base64Items.Add([string]$item.b64_json) }
        if ($item.url) { $urls.Add([string]$item.url) }
    }

    $message = $Response.choices[0].message
    if ($message) {
        if ($message.images -and $message.images.Count -gt 0) {
            foreach ($image in $message.images) {
                if ($image.image_url -and $image.image_url.url) {
                    $urls.Add([string]$image.image_url.url)
                } elseif ($image.url) {
                    $urls.Add([string]$image.url)
                } elseif ($image.b64_json) {
                    $base64Items.Add([string]$image.b64_json)
                }
            }
        }

        $content = [string]$message.content
        if (-not [string]::IsNullOrWhiteSpace($content)) {
            $dataMatch = [regex]::Match($content, 'data:image\/[a-zA-Z0-9.+-]+;base64,([A-Za-z0-9+\/=]+)')
            if ($dataMatch.Success) {
                $base64Items.Add($dataMatch.Groups[1].Value)
            }

            foreach ($match in [regex]::Matches($content, '!\[[^\]]*\]\((https?:\/\/[^)\s]+)\)')) {
                $urls.Add($match.Groups[1].Value)
            }

            foreach ($match in [regex]::Matches($content, '(https?:\/\/\S+\.(?:png|jpg|jpeg|webp)(?:\?\S*)?)')) {
                $urls.Add($match.Groups[1].Value.TrimEnd(')', ']', '"', "'", '。', '，', ','))
            }

            try {
                $json = $content | ConvertFrom-Json
                if ($json.b64_json) { $base64Items.Add([string]$json.b64_json) }
                if ($json.url) { $urls.Add([string]$json.url) }
                if ($json.data -and $json.data.Count -gt 0) {
                    if ($json.data[0].b64_json) { $base64Items.Add([string]$json.data[0].b64_json) }
                    if ($json.data[0].url) { $urls.Add([string]$json.data[0].url) }
                }
            } catch {
                # Chat content is often plain text or markdown.
            }
        }
    }

    if ($base64Items.Count -gt 0) {
        [IO.File]::WriteAllBytes($File, [Convert]::FromBase64String($base64Items[0]))
        return
    }

    if ($urls.Count -gt 0) {
        Invoke-WebRequest -Uri $urls[0] -OutFile $File -TimeoutSec 300
        return
    }

    $Response | ConvertTo-Json -Depth 20 | Set-Content -LiteralPath $DebugFile -Encoding UTF8
    throw "No image data found in response. Debug response saved: $DebugFile"
}

foreach ($poster in $posters) {
    $file = Join-Path $outDir ($poster.name + ".png")
    Write-Host ("Generating: " + $poster.name)

    $request = @{
        model = $model
        prompt = $poster.prompt + "`n`n画面需要按 16:9 横版海报构图，所有主标题和核心 UI 内容必须集中在画面中部安全区域，顶部和底部留出可裁切边距。"
        size = $size
        n = 1
    }

    if ($apiPath -ieq "/v1/chat/completions") {
        $request = @{
            model = $model
            stream = $false
            messages = @(
                @{
                    role = "user"
                    content = $poster.prompt + "`n`n请直接生成一张图片。画面需要按 16:9 横版海报构图，所有主标题和核心 UI 内容必须集中在画面中部安全区域，顶部和底部留出可裁切边距。"
                }
            )
        }
    }

    $body = $request | ConvertTo-Json -Depth 12

    $response = Invoke-ImageRequestWithRetry `
        -Uri "$baseUrl$apiPath" `
        -Headers $headers `
        -Body $body `
        -MaxRetry 3

    $debugFile = Join-Path $outDir ($poster.name + ".response.json")
    Save-ImageFromResponse -Response $response -File $file -DebugFile $debugFile

    if ($cropTo169) {
        Convert-To16x9Image -Path $file
        Write-Host ("Cropped to 16:9: " + $file)
    }

    Write-Host ("Saved: " + $file)
}

Write-Host "All posters generated."
