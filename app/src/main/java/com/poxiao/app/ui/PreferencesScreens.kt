package com.poxiao.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.AssistantPermissionStore
import com.poxiao.app.data.AssistantToolKit
import com.poxiao.app.ui.rendercore.RenderTierOverride
import com.poxiao.app.ui.theme.PoxiaoThemePreset
import com.poxiao.app.ui.theme.PoxiaoThemeState

@Composable
internal fun PreferencesScreen(
    modifier: Modifier = Modifier,
    currentPreset: PoxiaoThemePreset,
    currentDensity: UiDensityPreset,
    currentGlassStrength: GlassStrengthPreset,
    currentGlassStyle: LiquidGlassStylePreset,
    currentRenderTierOverride: RenderTierOverride = RenderTierOverride.Auto,
    customBlur: Float,
    customGlow: Float,
    customAlpha: Float,
    customHueOffset: Float,
    customSaturation: Float,
    gyroIntensity: Float,
    gyroInvertX: Boolean,
    gyroInvertY: Boolean,
    isToxicInterviewMode: Boolean,
    onSelectPreset: (PoxiaoThemePreset) -> Unit,
    onSelectDensity: (UiDensityPreset) -> Unit,
    onSelectGlassStrength: (GlassStrengthPreset) -> Unit,
    onSelectGlassStyle: (LiquidGlassStylePreset) -> Unit,
    onRenderTierOverrideChange: (RenderTierOverride) -> Unit = {},
    onCustomBlurChange: (Float) -> Unit,
    onCustomGlowChange: (Float) -> Unit,
    onCustomAlphaChange: (Float) -> Unit,
    onCustomHueOffsetChange: (Float) -> Unit,
    onCustomSaturationChange: (Float) -> Unit,
    onGyroIntensityChange: (Float) -> Unit,
    onGyroInvertXChange: (Boolean) -> Unit,
    onGyroInvertYChange: (Boolean) -> Unit,
    onToxicInterviewModeChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    Box(modifier = modifier) {
        ScreenColumn {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("界面偏好", style = MaterialTheme.typography.headlineMedium, color = palette.ink)
                            Text(
                                "从自然书卷、Y2K 水润玻璃到夜航霓光，选择更适合自己的使用氛围。还可以微调陀螺仪视差与色彩属性。",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.softText,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                            com.poxiao.app.ui.LiquidGlassSurface(
                                cornerRadius = 16.dp,
                                tint = palette.card.copy(alpha = 0.5f),
                                borderColor = palette.cardBorder,
                                modifier = Modifier.clickable { onBack() },
                            ) {
                                androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
                            }
                        }
                    }
                }
            }
            item {
                GlassCard {
                    Text("主题风格", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    PoxiaoThemePreset.entries.forEachIndexed { index, preset ->
                        ThemePresetCard(
                            preset = preset,
                            selected = preset == currentPreset,
                            onClick = { onSelectPreset(preset) },
                        )
                        if (index != PoxiaoThemePreset.entries.lastIndex) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
            item {
                GlassCard {
                    Text("界面节奏", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "控制列表留白、卡片高度和工具栏密度。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SelectionRow(
                        options = UiDensityPreset.entries.toList(),
                        selected = currentDensity,
                        label = { it.title },
                        onSelect = onSelectDensity,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                GlassCard {
                    Text("液态玻璃风格", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "选择你喜欢的玻璃质感，主要影响折射、高光、阴影和边缘光效。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SelectionRow(
                        options = LiquidGlassStylePreset.entries.toList(),
                        selected = currentGlassStyle,
                        label = { it.title },
                        onSelect = onSelectGlassStyle,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(currentGlassStyle.subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.softText)
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassStylePreview(stylePreset = currentGlassStyle)
                }
            }
            item {
                GlassCard {
                    Text("玻璃强度预设", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "快速切换玻璃的存在感，影响基础透明度与发光范围。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SelectionRow(
                        options = GlassStrengthPreset.entries.toList(),
                        selected = currentGlassStrength,
                        label = { it.title },
                        onSelect = onSelectGlassStrength,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                GlassCard {
                    Text("渲染档位", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "选择渲染性能档位。自动模式会根据省电模式和内存等级自动选择。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SelectionRow(
                        options = RenderTierOverride.entries.toList(),
                        selected = currentRenderTierOverride,
                        label = { it.displayName },
                        onSelect = onRenderTierOverrideChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                GlassCard {
                    Text("微调选项", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "雾度调节 (Blur)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = customBlur,
                        onValueChange = onCustomBlurChange,
                        valueRange = 0.2f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "发光强度 (Glow)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = customGlow,
                        onValueChange = onCustomGlowChange,
                        valueRange = 0.0f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "背景透明度 (Alpha)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = customAlpha,
                        onValueChange = onCustomAlphaChange,
                        valueRange = 0.0f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "色相偏移 (Hue Shift) - 魔法变色",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = customHueOffset,
                        onValueChange = onCustomHueOffsetChange,
                        valueRange = 0.0f..360.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "色彩饱和度 (Saturation)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = customSaturation,
                        onValueChange = onCustomSaturationChange,
                        valueRange = 0.0f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                }
            }
            item {
                GlassCard {
                    Text("陀螺仪与视差 (Gyroscope Parallax)", style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "调整晃动手机时界面产生三维视差偏移的幅度和方向。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "视差强度 (Intensity)",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink,
                    )
                    Slider(
                        value = gyroIntensity,
                        onValueChange = onGyroIntensityChange,
                        valueRange = 0.0f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.secondary.copy(alpha = 0.2f)
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("反转 X 轴 (Invert X)", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                            Text("左右倾斜时方向相反", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                        }
                        Switch(
                            checked = gyroInvertX,
                            onCheckedChange = onGyroInvertXChange,
                            colors = SwitchDefaults.colors(checkedThumbColor = palette.primary, checkedTrackColor = palette.primary.copy(alpha = 0.5f))
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("反转 Y 轴 (Invert Y)", style = MaterialTheme.typography.labelLarge, color = palette.ink)
                            Text("上下倾斜时方向相反", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                        }
                        Switch(
                            checked = gyroInvertY,
                            onCheckedChange = onGyroInvertYChange,
                            colors = SwitchDefaults.colors(checkedThumbColor = palette.primary, checkedTrackColor = palette.primary.copy(alpha = 0.5f))
                        )
                    }
                }
            }

            // ================= 新增：极客实验室 (Toxic Interview) =================
            item {
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = "极客实验室",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }

            item {
                GlassCard {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "秋招面试毒舌模拟器",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isToxicInterviewMode) Color(0xFFD32F2F) else palette.ink
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "开启后全局 UI 变红，伴读管家将化身为极其严厉的面试官进行压力对抗。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.ink.copy(alpha = 0.6f)
                                )
                            }
                            Switch(
                                checked = isToxicInterviewMode,
                                onCheckedChange = { onToxicInterviewModeChange(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFFD32F2F)
                                )
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
internal fun AssistantPermissionScreen(
    repository: com.poxiao.app.schedule.AcademicRepository,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    capabilities: EditionCapabilities = LocalEditionCapabilities.current,
) {
    val context = LocalContext.current
    val store = remember { AssistantPermissionStore(context) }
    val toolkit = remember { AssistantToolKit(context, repository) }
    var permissionState by remember { mutableStateOf(store.load()) }
    val tools = remember(permissionState, capabilities) { toolkit.availableTools(permissionState, capabilities) }
    val palette = PoxiaoThemeState.palette
    Box(modifier = modifier) {
        ScreenColumn {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("智能体权限", style = MaterialTheme.typography.headlineMedium, color = palette.ink)
                            Text(
                                "控制智能体可读取哪些数据，以及可触发哪些本地 mock 工具。",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.softText,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                            com.poxiao.app.ui.LiquidGlassSurface(
                                cornerRadius = 16.dp,
                                tint = palette.card.copy(alpha = 0.5f),
                                borderColor = palette.cardBorder,
                                modifier = Modifier.clickable { onBack() },
                            ) {
                                androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
                            }
                        }
                    }
                }
            }
            item {
                GlassCard {
                    Text("数据读取", style = MaterialTheme.typography.titleLarge, color = PoxiaoThemeState.palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    ToggleLine("允许读取课表与考试周", permissionState.readSchedule) {
                        permissionState = permissionState.copy(readSchedule = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许读取待办与目标", permissionState.readTodo) {
                        permissionState = permissionState.copy(readTodo = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许读取专注记录", permissionState.readFocus) {
                        permissionState = permissionState.copy(readFocus = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许读取成绩缓存", permissionState.readGrades) {
                        permissionState = permissionState.copy(readGrades = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许读取地图点位", permissionState.readMap) {
                        permissionState = permissionState.copy(readMap = it)
                        store.save(permissionState)
                    }
                }
            }
            item {
                GlassCard {
                    Text("动作能力", style = MaterialTheme.typography.titleLarge, color = PoxiaoThemeState.palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    ToggleLine("允许生成待办建议", permissionState.createTodo) {
                        permissionState = permissionState.copy(createTodo = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许生成专注绑定建议", permissionState.bindPomodoro) {
                        permissionState = permissionState.copy(bindPomodoro = it)
                        store.save(permissionState)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleLine("允许生成地图跳转建议", permissionState.openCampusMap) {
                        permissionState = permissionState.copy(openCampusMap = it)
                        store.save(permissionState)
                    }
                }
            }
            item {
                GlassCard {
                    Text("当前工具清单", style = MaterialTheme.typography.titleLarge, color = PoxiaoThemeState.palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    if (tools.isEmpty()) {
                        Text(
                            "当前所有工具都已关闭，智能体只会保留纯文本对话。",
                            style = MaterialTheme.typography.bodyLarge,
                            color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
                        )
                    } else {
                        tools.forEachIndexed { index, tool ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.34f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(tool.title, style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
                                    Text(
                                        tool.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PoxiaoThemeState.palette.ink.copy(alpha = 0.72f),
                                    )
                                }
                            }
                            if (index != tools.lastIndex) {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
