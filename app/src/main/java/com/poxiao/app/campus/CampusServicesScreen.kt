package com.poxiao.app.campus

import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dataset
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.FeedCard
import com.poxiao.app.data.PreviewCampusMapGateway
import com.poxiao.app.data.PreviewMarketplaceGateway
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.schedule.HitaTerm
import com.poxiao.app.ui.LiquidGlassSurface
import com.poxiao.app.ui.interactions.bouncyClick
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.components.charts.AssistantMessageContent
import com.poxiao.app.ui.components.charts.AssistantMessageParser
import com.poxiao.app.ui.components.charts.ParsedAction
import com.poxiao.app.data.agent.DeepSeekAgentClient
import com.poxiao.app.data.agent.MultiAgentRouter
import com.poxiao.app.data.agent.Message
import com.poxiao.app.ui.theme.PoxiaoThemeState
import com.poxiao.app.ui.interactions.SkeletonPlaceholder
import java.time.LocalDate
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private enum class CampusFilter(val title: String) {
    All("\u5168\u90e8"),
    Study("\u5b66\u4e60"),
    Travel("\u51fa\u884c"),
    Life("\u751f\u6d3b"),
    Trade("\u4ea4\u6613"),
    Account("\u8d26\u6237"),
    Info("\u8d44\u8baf"),
}

private enum class GradeStatusFilter(val title: String) {
    All("\u5168\u90e8"),
    Excellent("\u4f18\u79c0"),
    Passed("\u901a\u8fc7"),
    Warning("\u9884\u8b66"),
    Pending("\u5f85\u51fa\u5206"),
}

private enum class GradeSortMode(val title: String) {
    Default("\u9ed8\u8ba4"),
    ScoreDesc("\u6309\u5206\u6570"),
    CreditDesc("\u6309\u5b66\u5206"),
    NameAsc("\u6309\u8bfe\u540d"),
}

private data class CampusService(
    val id: String,
    val title: String,
    val body: String,
    val tag: String,
    val status: String,
    val icon: ImageVector,
    val featured: Boolean = false,
)

@Composable
fun CampusServicesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenMap: () -> Unit,
) {
    var currentView by remember { mutableStateOf("dashboard") }

    androidx.compose.animation.AnimatedContent(
        targetState = currentView,
        label = "campus_view_transition"
    ) { view ->
        when (view) {
            "dashboard" -> CampusDashboardView(modifier, onBack, onOpenMap) { currentView = it }
            "grades" -> CampusGradesView(modifier) { currentView = "dashboard" }
            "classrooms" -> CampusEmptyClassroomsView(modifier) { currentView = "dashboard" }
        }
    }
}

@Composable
private fun CampusDashboardView(
    modifier: Modifier,
    onBack: () -> Unit,
    onOpenMap: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val authPrefs = remember { context.getSharedPreferences("schedule_auth", 0) }
    val savedStudentId = remember { SecurePrefs.getString(authPrefs, "student_id_secure", "student_id") }
    val savedPassword = remember { SecurePrefs.getString(authPrefs, "password_secure", "password") }
    
    val academicGateway = remember(savedStudentId, savedPassword) {
        if (savedStudentId.isNotBlank() && savedPassword.isNotBlank()) HitaAcademicGateway(savedStudentId, savedPassword) else null
    }

    var terms by remember { mutableStateOf<List<HitaTerm>>(emptyList()) }
    var selectedTerm by remember { mutableStateOf<HitaTerm?>(null) }
    var gradeDetails by remember { mutableStateOf<List<FeedCard>>(emptyList()) }
    
    var aiQuery by remember { mutableStateOf("") }
    var isAiAnalyzing by remember { mutableStateOf(false) }
    var aiResponse by remember { mutableStateOf("") }
    var aiReasoning by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    
    val agentRouter = remember(savedStudentId) { 
        com.poxiao.app.data.agent.MultiAgentRouter(
            sparkClient = com.poxiao.app.data.agent.SparkAgentClient(), 
            deepSeekClient = com.poxiao.app.data.agent.DeepSeekAgentClient(),
            volcengineClient = com.poxiao.app.data.agent.VolcengineAgentClient(
                studentId = savedStudentId.ifBlank { "poxiao_user_123" }
            )
        ) 
    }

    LaunchedEffect(academicGateway) {
        if (academicGateway == null) return@LaunchedEffect
        runCatching {
            val termList = academicGateway.fetchTerms()
            terms = termList
            selectedTerm = termList.firstOrNull { it.isCurrent } ?: termList.firstOrNull()
        }
    }
    
    LaunchedEffect(academicGateway, selectedTerm) {
        val gateway = academicGateway ?: return@LaunchedEffect
        val term = selectedTerm ?: return@LaunchedEffect
        runCatching { gradeDetails = gateway.fetchGradesForTerm(term) }
    }

    val palette = PoxiaoThemeState.palette
    val bgBrush = remember(palette.backgroundTop, palette.backgroundBottom) {
        Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(bgBrush),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 26.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("校园服务", style = MaterialTheme.typography.headlineMedium, color = PoxiaoThemeState.palette.ink)
                    Text("高效、极简的校园管家", style = MaterialTheme.typography.bodyMedium, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.6f))
                }
                LiquidGlassSurface(
                    cornerRadius = 16.dp,
                    tint = PoxiaoThemeState.palette.card.copy(alpha = 0.5f),
                    borderColor = PoxiaoThemeState.palette.cardBorder,
                    modifier = Modifier.bouncyClick(hapticManager = rememberHapticManager()) { onBack() },
                ) {
                    Icon(Icons.Outlined.MeetingRoom, contentDescription = "返回", tint = PoxiaoThemeState.palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
                }
            }
        }

        // AI 助手 Bento Card
        item {
            LiquidGlassSurface(
                cornerRadius = 24.dp,
                tint = PoxiaoThemeState.palette.primary.copy(alpha = 0.08f),
                borderColor = PoxiaoThemeState.palette.primary.copy(alpha = 0.2f),
                glowColor = PoxiaoThemeState.palette.primary.copy(alpha = 0.1f),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Dataset, contentDescription = "AI", tint = PoxiaoThemeState.palette.primary, modifier = Modifier.size(22.dp))
                        Text("DeepSeek 校园助理", style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.primary)
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.4f), RoundedCornerShape(16.dp)).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = aiQuery,
                            onValueChange = { aiQuery = it },
                            placeholder = { Text("一句话查成绩、找空教室...", style = MaterialTheme.typography.bodyMedium) },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                            )
                        )
                        LiquidGlassSurface(
                            cornerRadius = 12.dp,
                            tint = PoxiaoThemeState.palette.primary,
                            borderColor = Color.Transparent,
                            modifier = Modifier.padding(end = 4.dp).bouncyClick(hapticManager = rememberHapticManager()) {
                                if (aiQuery.isNotBlank() && !isAiAnalyzing) {
                                    isAiAnalyzing = true
                                    aiResponse = ""
                                    aiReasoning = ""
                                    val queryCopy = aiQuery
                                    aiQuery = ""
                                    
                                    val contextStr = buildString {
                                        append("【当前用户的教务真实数据】\n成绩：\n")
                                        gradeDetails.take(15).forEach { append("- ${it.title}: ${it.source} ${it.description}\n") }
                                    }
                                    
                                    scope.launch {
                                        agentRouter.route(
                                            messages = listOf(Message("user", "$contextStr\n\n用户问题：$queryCopy")),
                                            coreMemories = emptyList(),
                                            onChunk = { chunk -> aiResponse += chunk },
                                            onReasoningChunk = { chunk -> aiReasoning += chunk }
                                        )
                                        isAiAnalyzing = false
                                    }
                                }
                            }
                        ) {
                            Text(if (isAiAnalyzing) "..." else "发送", modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                    
                    if (aiResponse.isNotBlank() || aiReasoning.isNotBlank()) {
                        AssistantMessageContent(
                            content = aiResponse,
                            reasoningContent = aiReasoning.ifBlank { null },
                            textColor = PoxiaoThemeState.palette.ink,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // Bento Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // 教务成绩
                BentoCard(
                    title = "教务成绩",
                    subtitle = if (academicGateway == null) "未登录" else if (gradeDetails.isNotEmpty()) "已出 ${gradeDetails.size} 科" else "查询中",
                    icon = Icons.Outlined.Dataset,
                    modifier = Modifier.weight(1f).height(140.dp),
                    onClick = { onNavigate("grades") }
                )
                // 空教室
                BentoCard(
                    title = "空教室",
                    subtitle = "快速自习",
                    icon = Icons.Outlined.MeetingRoom,
                    modifier = Modifier.weight(1f).height(140.dp),
                    onClick = { onNavigate("classrooms") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // 校园地图
                BentoCard(
                    title = "校园地图",
                    subtitle = "楼栋与导航",
                    icon = Icons.Outlined.Explore,
                    modifier = Modifier.weight(1f).height(120.dp),
                    onClick = onOpenMap
                )
                // 图书馆
                BentoCard(
                    title = "图书馆",
                    subtitle = "即将上线",
                    icon = Icons.Outlined.Map,
                    modifier = Modifier.weight(1f).height(120.dp),
                    onClick = { }
                )
            }
        }
    }
}

@Composable
private fun BentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = rememberHapticManager()
    LiquidGlassSurface(
        cornerRadius = 24.dp,
        tint = PoxiaoThemeState.palette.card.copy(alpha = 0.6f),
        borderColor = PoxiaoThemeState.palette.cardBorder.copy(alpha = 0.4f),
        modifier = modifier.bouncyClick(hapticManager = haptic, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(icon, contentDescription = title, tint = PoxiaoThemeState.palette.primary, modifier = Modifier.size(28.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PoxiaoThemeState.palette.ink)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PoxiaoThemeState.palette.ink.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun CampusGradesView(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val authPrefs = remember { context.getSharedPreferences("schedule_auth", 0) }
    val savedStudentId = remember { SecurePrefs.getString(authPrefs, "student_id_secure", "student_id") }
    val savedPassword = remember { SecurePrefs.getString(authPrefs, "password_secure", "password") }
    
    val academicGateway = remember(savedStudentId, savedPassword) {
        if (savedStudentId.isNotBlank() && savedPassword.isNotBlank()) HitaAcademicGateway(savedStudentId, savedPassword) else null
    }

    var terms by remember { mutableStateOf<List<HitaTerm>>(emptyList()) }
    var selectedTerm by remember { mutableStateOf<HitaTerm?>(null) }
    var gradeDetails by remember { mutableStateOf<List<FeedCard>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(academicGateway) {
        if (academicGateway == null) return@LaunchedEffect
        runCatching {
            terms = academicGateway.fetchTerms()
            selectedTerm = terms.firstOrNull { it.isCurrent } ?: terms.firstOrNull()
        }
    }
    
    LaunchedEffect(academicGateway, selectedTerm) {
        val gateway = academicGateway ?: return@LaunchedEffect
        val term = selectedTerm ?: return@LaunchedEffect
        isLoading = true
        runCatching { gradeDetails = gateway.fetchGradesForTerm(term) }
        isLoading = false
    }

    val palette = PoxiaoThemeState.palette
    val bgBrush = remember(palette.backgroundTop, palette.backgroundBottom) {
        Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(bgBrush),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 26.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SubPageHeader("教务成绩", onBack)
        }
        
        if (terms.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(terms, key = { it.name }) { term -> 
                        FilterPill(term.name, term == selectedTerm) { selectedTerm = term } 
                    }
                }
            }
        }

        if (isLoading) {
            item { Text("加载中...", modifier = Modifier.padding(20.dp), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.5f)) }
        } else if (gradeDetails.isEmpty()) {
            item { Text("暂无成绩记录", modifier = Modifier.padding(20.dp), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.5f)) }
        } else {
            items(gradeDetails, key = { it.id }) { card ->
                DetailCard(card)
            }
        }
    }
}

@Composable
private fun CampusEmptyClassroomsView(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val authPrefs = remember { context.getSharedPreferences("schedule_auth", 0) }
    val savedStudentId = remember { SecurePrefs.getString(authPrefs, "student_id_secure", "student_id") }
    val savedPassword = remember { SecurePrefs.getString(authPrefs, "password_secure", "password") }
    
    val academicGateway = remember(savedStudentId, savedPassword) {
        if (savedStudentId.isNotBlank() && savedPassword.isNotBlank()) HitaAcademicGateway(savedStudentId, savedPassword) else null
    }

    var buildings by remember { mutableStateOf<List<FeedCard>>(emptyList()) }
    var selectedBuildingId by remember { mutableStateOf("") }
    var classroomDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var emptyClassrooms by remember { mutableStateOf<List<FeedCard>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(academicGateway) {
        if (academicGateway == null) return@LaunchedEffect
        runCatching {
            buildings = academicGateway.fetchTeachingBuildings()
            selectedBuildingId = buildings.firstOrNull()?.id.orEmpty()
        }
    }
    
    LaunchedEffect(academicGateway, classroomDate, selectedBuildingId) {
        val gateway = academicGateway ?: return@LaunchedEffect
        if (selectedBuildingId.isBlank()) return@LaunchedEffect
        isLoading = true
        runCatching { emptyClassrooms = gateway.fetchEmptyClassrooms(classroomDate, selectedBuildingId) }
        isLoading = false
    }

    val palette = PoxiaoThemeState.palette
    val bgBrush = remember(palette.backgroundTop, palette.backgroundBottom) {
        Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(bgBrush),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 26.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SubPageHeader("空教室", onBack)
        }
        
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterPill("今天", classroomDate == LocalDate.now().toString()) { classroomDate = LocalDate.now().toString() }
                FilterPill("明天", classroomDate == LocalDate.now().plusDays(1).toString()) { classroomDate = LocalDate.now().plusDays(1).toString() }
            }
        }
        
        if (buildings.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(buildings, key = { it.id }) { building -> 
                        FilterPill(building.title, building.id == selectedBuildingId) { selectedBuildingId = building.id } 
                    }
                }
            }
        }

        if (isLoading) {
            item { Text("搜索中...", modifier = Modifier.padding(20.dp), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.5f)) }
        } else if (emptyClassrooms.isEmpty()) {
            item { Text("没有找到空教室", modifier = Modifier.padding(20.dp), color = PoxiaoThemeState.palette.ink.copy(alpha = 0.5f)) }
        } else {
            items(emptyClassrooms, key = { it.id }) { card ->
                DetailCard(card)
            }
        }
    }
}

@Composable
private fun SubPageHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassSurface(
            cornerRadius = 16.dp,
            tint = PoxiaoThemeState.palette.card.copy(alpha = 0.5f),
            borderColor = PoxiaoThemeState.palette.cardBorder,
            modifier = Modifier.bouncyClick(hapticManager = rememberHapticManager()) { onBack() },
        ) {
            Icon(Icons.Outlined.Explore, contentDescription = "返回", tint = PoxiaoThemeState.palette.ink, modifier = Modifier.padding(12.dp).size(20.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = PoxiaoThemeState.palette.ink)
    }
}

@Composable 
private fun FilterPill(title: String, selected: Boolean, onClick: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    LiquidGlassSurface(
        cornerRadius = 16.dp,
        tint = if (selected) palette.primary.copy(alpha = 0.15f) else palette.card.copy(alpha = 0.4f),
        borderColor = if (selected) palette.primary.copy(alpha = 0.25f) else palette.cardBorder.copy(alpha = 0.2f),
        glowColor = if (selected) palette.primary.copy(alpha = 0.1f) else Color.Transparent,
        modifier = Modifier.bouncyClick(hapticManager = haptic, onClick = onClick),
    ) {
        Text(title, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = if (selected) palette.primary else palette.ink.copy(alpha = 0.72f))
    }
}

@Composable 
private fun DetailCard(card: FeedCard) {
    val palette = PoxiaoThemeState.palette
    LiquidGlassSurface(
        cornerRadius = 22.dp, 
        tint = palette.card.copy(alpha = 0.6f), 
        borderColor = palette.cardBorder.copy(alpha = 0.2f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(card.title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
            Text(card.source, style = MaterialTheme.typography.bodySmall, color = palette.primary)
            if (card.description.isNotBlank()) {
                Text(card.description, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
            }
        }
    }
}
