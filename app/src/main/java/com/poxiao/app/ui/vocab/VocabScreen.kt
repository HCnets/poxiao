package com.poxiao.app.ui.vocab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poxiao.app.ui.GlassCard
import com.poxiao.app.ui.ScreenColumn
import com.poxiao.app.ui.gamification.GamificationStore
import com.poxiao.app.ui.interactions.rememberHapticManager
import com.poxiao.app.ui.reactor.ChangePropagator
import com.poxiao.app.ui.reactor.SnapshotChangeDomain
import com.poxiao.app.ui.reactor.SnapshotChangeEvent
import com.poxiao.app.ui.theme.PoxiaoThemeState

private enum class VocabTab(val label: String) {
    STUDY("背词"), TEST("测试"), MANAGE("词库")
}

@Composable
internal fun VocabScreen(
    modifier: Modifier = Modifier,
    vocabStore: VocabStore,
    onBack: () -> Unit,
) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    val context = LocalContext.current
    val gamificationStore = remember { GamificationStore.getInstance(context.getSharedPreferences("gamification_state", android.content.Context.MODE_PRIVATE)) }
    var selectedTab by remember { mutableStateOf(VocabTab.STUDY) }

    // 词汇复习事件发布：闭包了 context 的同步回调，传播发生在真实写入完成后、同一用户动作链中
    val onWordReviewed: (String, Int) -> Unit = remember(context) {
        { _: String, quality: Int ->
            ChangePropagator.propagate(
                context,
                SnapshotChangeEvent(SnapshotChangeDomain.Vocab, System.currentTimeMillis(), "词汇复习：${if (quality < 3) "不认识" else "认识"}")
            )
        }
    }

    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 顶部栏 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                        start = 8.dp,
                        end = 8.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    haptic.playLightClick()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.ink)
                }
                Text(
                    "每日单词",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
            }

            // ── Tab 切换 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VocabTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Surface(
                        onClick = {
                            haptic.playLightClick()
                            selectedTab = tab
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.primary.copy(alpha = 0.15f) else palette.ink.copy(alpha = 0.04f),
                    ) {
                        Text(
                            tab.label,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.primary else palette.softText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            // ── Tab 内容 ──
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(250)) { dir * it / 4 } + fadeIn(tween(250)))
                        .togetherWith(slideOutHorizontally(tween(250)) { -dir * it / 4 } + fadeOut(tween(200)))
                },
                label = "vocab-tab",
            ) { tab ->
                when (tab) {
                    VocabTab.STUDY -> StudyTab(
                        vocabStore = vocabStore,
                        gamificationStore = gamificationStore,
                        onWordReviewed = onWordReviewed,
                    )
                    VocabTab.TEST -> TestTab(vocabStore = vocabStore, gamificationStore = gamificationStore)
                    VocabTab.MANAGE -> ManageTab(vocabStore = vocabStore)
                }
            }
        }
    }
}

// ─────────────────────── Tab 1: 背词 ───────────────────────

@Composable
private fun StudyTab(
    vocabStore: VocabStore,
    gamificationStore: GamificationStore,
    onWordReviewed: (String, Int) -> Unit = { _, _ -> },
) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    val reviewStates by vocabStore.reviewStates.collectAsState()
    val stats = remember(reviewStates) { vocabStore.stats() }

    var dailyWords by remember { mutableStateOf(vocabStore.getDailyWords()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var completedCount by remember { mutableIntStateOf(0) }

    val currentWord = dailyWords.getOrNull(currentIndex)

    ScreenColumn {
        item {
            GlassCard {
                // 统计
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("已学 ${stats.learnedWords} 词", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                    Text("连续 ${stats.streakDays} 天", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                }
                Spacer(modifier = Modifier.height(8.dp))
                val progress = if (dailyWords.isEmpty()) 0f else completedCount.toFloat() / dailyWords.size
                val animatedProgress by animateFloatAsState(targetValue = progress, animationSpec = tween(400), label = "p")
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = palette.primary,
                    trackColor = palette.primary.copy(alpha = 0.12f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("今日 $completedCount / ${dailyWords.size}", style = MaterialTheme.typography.labelSmall, color = palette.softText)
            }
        }

        item {
            if (currentWord != null && completedCount < dailyWords.size) {
                GlassCard {
                    StudyFlashcard(
                        word = currentWord,
                        isFlipped = isFlipped,
                        onFlip = { isFlipped = !isFlipped },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = {
                                haptic.playHeavyClick()
                                vocabStore.markReview(currentWord.id, 1)
                                onWordReviewed(currentWord.id, 1)
                                gamificationStore.addXp(2)
                                isFlipped = false
                                completedCount++
                                if (currentIndex < dailyWords.size - 1) currentIndex++
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.ink.copy(alpha = 0.06f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "不认识", tint = palette.ink.copy(alpha = 0.6f))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("不认识", color = palette.ink.copy(alpha = 0.7f), fontWeight = FontWeight.Medium)
                            }
                        }
                        Surface(
                            onClick = {
                                haptic.playHeavyClick()
                                vocabStore.markReview(currentWord.id, 4)
                                onWordReviewed(currentWord.id, 4)
                                gamificationStore.addXp(2)
                                isFlipped = false
                                completedCount++
                                if (currentIndex < dailyWords.size - 1) currentIndex++
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.primary.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "认识", tint = palette.primary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("认识", color = palette.primary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            } else {
                GlassCard {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (dailyWords.isEmpty()) "词库为空" else "今日任务完成!",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.ink,
                            )
                            if (dailyWords.isNotEmpty()) {
                                Text("+${completedCount * 2} XP", color = palette.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyFlashcard(word: VocabWord, isFlipped: Boolean, onFlip: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    val rotationY by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "flip",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.ink.copy(alpha = 0.04f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onFlip() }
            .graphicsLayer { this.rotationY = rotationY; cameraDistance = 12f * density },
    ) {
        Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            if (rotationY <= 90f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(word.word, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = palette.ink)
                    if (word.phonetic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(word.phonetic, style = MaterialTheme.typography.bodyLarge, color = palette.softText)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("点击翻转查看释义", style = MaterialTheme.typography.labelSmall, color = palette.softText.copy(alpha = 0.5f))
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer { this.rotationY = 180f },
                ) {
                    Text(word.meaning, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = palette.ink, textAlign = TextAlign.Center)
                    if (word.example.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(word.example, style = MaterialTheme.typography.bodyMedium, color = palette.softText, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

// ─────────────────────── Tab 2: 测试 ───────────────────────

@Composable
private fun TestTab(vocabStore: VocabStore, gamificationStore: GamificationStore) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()

    var testItems by remember { mutableStateOf(vocabStore.generateTest()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var correctCount by remember { mutableIntStateOf(0) }
    var isFinished by remember { mutableStateOf(false) }

    ScreenColumn {
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("英译中测试", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.ink)
                    Text("${currentIndex + 1} / ${testItems.size}", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                }
                Spacer(modifier = Modifier.height(8.dp))
                val progress = if (testItems.isEmpty()) 0f else currentIndex.toFloat() / testItems.size
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = palette.primary,
                    trackColor = palette.primary.copy(alpha = 0.12f),
                )
            }
        }

        item {
            if (!isFinished && testItems.isNotEmpty()) {
                val item = testItems[currentIndex]
                GlassCard {
                    Text(
                        item.word.word,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.ink,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                    if (item.word.phonetic.isNotBlank()) {
                        Text(
                            item.word.phonetic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.softText,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))

                    item.options.forEachIndexed { index, option ->
                        val isCorrect = index == item.correctIndex
                        val isSelected = index == selectedOption
                        val bgColor = when {
                            selectedOption == null -> palette.ink.copy(alpha = 0.04f)
                            isSelected && isCorrect -> palette.primary.copy(alpha = 0.15f)
                            isSelected && !isCorrect -> palette.ink.copy(alpha = 0.15f)
                            isCorrect -> palette.primary.copy(alpha = 0.08f)
                            else -> palette.ink.copy(alpha = 0.02f)
                        }
                        val textColor = when {
                            selectedOption == null -> palette.ink
                            isSelected && isCorrect -> palette.primary
                            isSelected && !isCorrect -> palette.ink.copy(alpha = 0.5f)
                            isCorrect -> palette.primary
                            else -> palette.ink.copy(alpha = 0.4f)
                        }

                        Surface(
                            onClick = {
                                if (selectedOption == null) {
                                    haptic.playHeavyClick()
                                    selectedOption = index
                                    if (isCorrect) {
                                        correctCount++
                                        gamificationStore.addXp(3)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${'A' + index}. ",
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                )
                                Text(option, color = textColor)
                            }
                        }
                    }

                    // 显示例句 & 下一题按钮
                    AnimatedVisibility(visible = selectedOption != null) {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            if (item.word.example.isNotBlank()) {
                                Text(
                                    "例句: ${item.word.example}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.softText,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Surface(
                                onClick = {
                                    haptic.playLightClick()
                                    if (currentIndex < testItems.size - 1) {
                                        currentIndex++
                                        selectedOption = null
                                    } else {
                                        isFinished = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.primary,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (currentIndex < testItems.size - 1) "下一题" else "查看结果",
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    textAlign = TextAlign.Center,
                                    color = palette.card,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            } else if (isFinished) {
                GlassCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("测试完成!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.ink)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "$correctCount / ${testItems.size}",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary,
                        )
                        Text(
                            "正确率 ${(correctCount * 100 / testItems.size.coerceAtLeast(1))}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.softText,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("+${correctCount * 3} XP", color = palette.primary, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            onClick = {
                                haptic.playLightClick()
                                testItems = vocabStore.generateTest()
                                currentIndex = 0
                                selectedOption = null
                                correctCount = 0
                                isFinished = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.primary.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "再来一轮",
                                modifier = Modifier.padding(vertical = 12.dp),
                                textAlign = TextAlign.Center,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────── Tab 3: 词库管理 ───────────────────────

@Composable
private fun ManageTab(vocabStore: VocabStore) {
    val palette = PoxiaoThemeState.palette
    val haptic = rememberHapticManager()
    val clipboard = LocalClipboardManager.current

    val allWords = remember { vocabStore.allWords() }
    val customWords by vocabStore.customWords.collectAsState()
    var selectedLevel by remember { mutableStateOf<VocabLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val filteredWords = remember(allWords, customWords, selectedLevel, searchQuery) {
        val base = if (selectedLevel != null) {
            (allWords + customWords).filter { it.level == selectedLevel }
        } else {
            allWords + customWords
        }
        if (searchQuery.isBlank()) base.distinctBy { it.id }
        else base.filter {
            it.word.contains(searchQuery, ignoreCase = true) || it.meaning.contains(searchQuery)
        }.distinctBy { it.id }
    }

    ScreenColumn {
        // 筛选 Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip("全部", selectedLevel == null) { selectedLevel = null }
                VocabLevel.entries.forEach { level ->
                    FilterChip(level.label, selectedLevel == level) { selectedLevel = level }
                }
            }
        }

        // 搜索框
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索单词...", color = palette.softText) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = palette.softText) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
        }

        // 操作按钮
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { haptic.playLightClick(); showAddDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = palette.primary.copy(alpha = 0.12f),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加单词", tint = palette.primary, modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("添加", color = palette.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    onClick = { haptic.playLightClick(); showImportDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = palette.ink.copy(alpha = 0.06f),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "批量导入", tint = palette.ink.copy(alpha = 0.6f), modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("批量导入", color = palette.ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (customWords.isNotEmpty()) {
                    Surface(
                        onClick = {
                            haptic.playLightClick()
                            clipboard.setText(AnnotatedString(vocabStore.exportCustomWords()))
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = palette.ink.copy(alpha = 0.06f),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "导出自定义词", tint = palette.ink.copy(alpha = 0.6f), modifier = Modifier.height(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导出", color = palette.ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // 统计
        item {
            Text(
                "共 ${filteredWords.size} 词",
                style = MaterialTheme.typography.bodySmall,
                color = palette.softText,
            )
        }

        // 单词列表
        items(filteredWords, key = { it.id }) { word ->
            VocabWordRow(
                word = word,
                onDelete = if (word.isCustom) {
                    { haptic.playLightClick(); vocabStore.deleteWord(word.id) }
                } else null,
            )
        }
    }

    // 添加单词弹窗
    if (showAddDialog) {
        AddWordDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { w, p, m, e ->
                vocabStore.addWord(w, p, m, e)
                showAddDialog = false
            },
        )
    }

    // 批量导入弹窗
    if (showImportDialog) {
        ImportWordsDialog(
            onDismiss = { showImportDialog = false },
            onImport = { text ->
                vocabStore.importWords(text)
                showImportDialog = false
            },
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = PoxiaoThemeState.palette
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.primary.copy(alpha = 0.15f) else palette.ink.copy(alpha = 0.04f),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.primary else palette.softText,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun VocabWordRow(word: VocabWord, onDelete: (() -> Unit)?) {
    val palette = PoxiaoThemeState.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.ink.copy(alpha = 0.03f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(word.word, fontWeight = FontWeight.Bold, color = palette.ink)
                    if (word.phonetic.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(word.phonetic, style = MaterialTheme.typography.bodySmall, color = palette.softText)
                    }
                }
                Text(word.meaning, style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.7f))
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = when (word.level) {
                    VocabLevel.CET4 -> palette.primary.copy(alpha = 0.1f)
                    VocabLevel.CET6 -> palette.ink.copy(alpha = 0.08f)
                    VocabLevel.KAOYAN -> palette.ambientGlow.copy(alpha = 0.1f)
                    VocabLevel.CUSTOM -> palette.ink.copy(alpha = 0.06f)
                },
            ) {
                Text(
                    word.level.label,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (word.level) {
                        VocabLevel.CET4 -> palette.primary
                        VocabLevel.CET6 -> palette.ink.copy(alpha = 0.6f)
                        VocabLevel.KAOYAN -> palette.ambientGlow
                        VocabLevel.CUSTOM -> palette.softText
                    },
                )
            }
            if (onDelete != null) {
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Close, contentDescription = "删除", tint = palette.ink.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun AddWordDialog(onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit) {
    val palette = PoxiaoThemeState.palette
    var word by remember { mutableStateOf("") }
    var phonetic by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加单词", color = palette.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("单词 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phonetic, onValueChange = { phonetic = it }, label = { Text("音标") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = meaning, onValueChange = { meaning = it }, label = { Text("释义 *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = example, onValueChange = { example = it }, label = { Text("例句") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (word.isNotBlank() && meaning.isNotBlank()) onAdd(word, phonetic, meaning, example) }) {
                Text("添加", color = palette.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = palette.softText) }
        },
    )
}

@Composable
private fun ImportWordsDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val palette = PoxiaoThemeState.palette
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量导入", color = palette.ink) },
        text = {
            Column {
                Text("每行一个单词，格式：", style = MaterialTheme.typography.bodySmall, color = palette.softText)
                Text("word|meaning 或 word|phonetic|meaning|example", style = MaterialTheme.typography.labelSmall, color = palette.softText)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    placeholder = { Text("abandon|放弃\napple|苹果", color = palette.softText) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onImport(text) }) {
                Text("导入", color = palette.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = palette.softText) }
        },
    )
}
