package com.poxiao.app.campus

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.poxiao.app.data.FeedCard
import com.poxiao.app.security.SecurePrefs
import com.poxiao.app.ui.LiquidGlassSurface
import com.poxiao.app.ui.theme.PoxiaoThemeState
import java.time.LocalDate

/**
 * 空教室展示页面——支持教学楼切换查询。
 *
 * v1.30.0 Apex CI-04：复用 CampusServicesScreen.CampusEmptyClassroomsView 的楼栋筛选模式。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmptyClassroomScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val palette = PoxiaoThemeState.palette
    var buildings by remember { mutableStateOf<List<FeedCard>>(emptyList()) }
    var selectedBuildingId by remember { mutableStateOf("") }
    var slots by remember { mutableStateOf<List<EmptyClassroomSlot>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val authPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
        val studentId = SecurePrefs.getString(authPrefs, "student_id_secure", "student_id")
        val password = SecurePrefs.getString(authPrefs, "password_secure", "password")
        if (studentId.isNotBlank() && password.isNotBlank()) {
            runCatching {
                val gateway = HitaAcademicGateway(studentId, password)
                val buildingList = gateway.fetchTeachingBuildings()
                buildings = buildingList
                selectedBuildingId = buildingList.firstOrNull()?.id.orEmpty()
                if (selectedBuildingId.isNotBlank()) {
                    val feedCards =
                        gateway.fetchEmptyClassrooms(LocalDate.now().toString(), selectedBuildingId)
                    slots = feedCards.toEmptyClassroomSlots()
                }
                loading = false
            }.onFailure {
                loading = false
            }
        } else {
            loading = false
        }
    }

    LaunchedEffect(selectedBuildingId) {
        if (selectedBuildingId.isBlank()) return@LaunchedEffect
        val authPrefs = context.getSharedPreferences("schedule_auth", Context.MODE_PRIVATE)
        val studentId = SecurePrefs.getString(authPrefs, "student_id_secure", "student_id")
        val password = SecurePrefs.getString(authPrefs, "password_secure", "password")
        if (studentId.isNotBlank() && password.isNotBlank()) {
            runCatching {
                val gateway = HitaAcademicGateway(studentId, password)
                val feedCards =
                    gateway.fetchEmptyClassrooms(LocalDate.now().toString(), selectedBuildingId)
                slots = feedCards.toEmptyClassroomSlots()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("空教室查询") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.card,
                    titleContentColor = palette.ink,
                    navigationIconContentColor = palette.ink,
                ),
            )
        },
        containerColor = palette.card,
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            // 教学楼筛选栏
            if (buildings.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(buildings, key = { it.id }) { building ->
                        FilterChip(
                            selected = building.id == selectedBuildingId,
                            onClick = { selectedBuildingId = building.id },
                            label = { Text(building.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primary.copy(alpha = 0.15f),
                            ),
                        )
                    }
                }
            }

            if (loading) {
                Column(modifier = Modifier.fillMaxWidth().padding(32.dp)) {
                    Text(
                        "正在查询空教室...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText
                    )
                }
            } else if (slots.isEmpty()) {
                Column(modifier = Modifier.fillMaxWidth().padding(32.dp)) {
                    Text(
                        "该教学楼暂无空教室信息",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.softText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "请确保已登录教务账号",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.softText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    items(slots) { slot ->
                        LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.MeetingRoom,
                                    contentDescription = null,
                                    tint = palette.primary
                                )
                                Column {
                                    Text(
                                        slot.roomName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.ink
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        slot.buildingName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.softText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        slot.availableDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.ink
                                    )
                                    if (slot.features.isNotBlank()) {
                                        Text(
                                            "设施：${slot.features}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.softText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}