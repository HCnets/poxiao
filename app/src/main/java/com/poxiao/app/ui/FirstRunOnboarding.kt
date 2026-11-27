package com.poxiao.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val OnboardBlue = Color(0xFF3B7DF8)
private val OnboardBlueSoft = Color(0xFFEAF2FF)
private val OnboardInk = Color(0xFF17233A)
private val OnboardSoft = Color(0xFF6B7890)
private val OnboardBg = Color(0xFFF5F9FF)

/**
 * 首启说明与隐私同意。
 *
 * 不收集任何数据；这里只解释数据边界，并记录用户已经阅读。
 * 只有用户点“同意并开始”后才进入主界面。
 */
@Composable
fun FirstRunOnboarding(
    onAccept: () -> Unit,
    onDecline: () -> Unit = {},
) {
    var showFullPolicy by remember { mutableStateOf(false) }
    BackHandler(enabled = true) {}

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OnboardBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 18.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                    Text(
                        "南工破晓",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnboardInk,
                    )
                    Text(
                        "每天三件事：采 · 练 · 排 · 证",
                        style = MaterialTheme.typography.labelLarge,
                        color = OnboardBlue,
                    )
                    Text(
                        "先照真题，再量时间。把课程笔记和历年真题，排成考前的每日三件事。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnboardSoft,
                    )
                    Spacer(Modifier.height(2.dp))
                    OnboardingRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "每天只做三件事",
                        body = "按考试日期和真题权重倒排，忙碌时自动切成 5 分钟最低版。",
                    )
                    OnboardingRow(
                        icon = Icons.Rounded.Route,
                        title = "计划随时可改",
                        body = "课表空档变化、临时有事，都可以拖动改天，计划不会推倒重来。",
                    )
                    OnboardingRow(
                        icon = Icons.Rounded.Lock,
                        title = "数据默认留在本机",
                        body = "笔记、试卷与复习记录不默认上传；导出、删除都由你决定。",
                    )

                    if (showFullPolicy) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = OnboardBg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PolicyLine("1. 本地优先：知识卡、题库、复习日志保存在设备本地数据库。")
                                PolicyLine("2. 最小化：不读取通讯录、短信、相册；只在你选择文件时读取该文件。")
                                PolicyLine("3. 可撤回：可在设置中导出 JSON 备份，或删除全部本地数据。")
                                PolicyLine("4. 不训练：你的笔记与作答不会用于训练任何模型。")
                            }
                        }
                    }

                    Button(
                        onClick = onAccept,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OnboardBlue,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("同意并开始", fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { showFullPolicy = !showFullPolicy },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = OnboardSoft),
                    ) {
                        Text(
                            if (showFullPolicy) "收起隐私说明" else "查看隐私说明",
                            color = OnboardSoft,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    TextButton(
                        onClick = onDecline,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = OnboardSoft),
                    ) {
                        Text(
                            "暂不使用，退出应用",
                            color = OnboardSoft.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
}

@Composable
private fun OnboardingRow(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = OnboardBlueSoft,
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = OnboardBlue,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = OnboardInk,
            )
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = OnboardSoft,
            )
        }
    }
}

@Composable
private fun PolicyLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = OnboardSoft,
    )
}
