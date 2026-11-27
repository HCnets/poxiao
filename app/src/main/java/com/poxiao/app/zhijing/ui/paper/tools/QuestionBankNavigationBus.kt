package com.poxiao.app.zhijing.ui.paper.tools

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 题库工具与真题 Tab 之间的窄导航桥。
 *
 * 工具页是 Overlay（无 dock）；用户点“查看详情/继续作答”时，先把目标写入这里，
 * 再关闭 Overlay；真题 Tab 监听到后切到详情/模拟卷。
 */
internal object QuestionBankNavigationBus {
    var pendingPaperId by mutableStateOf<String?>(null)
        private set
    var pendingMockId by mutableStateOf<String?>(null)
        private set
    var pendingWrongReview by mutableStateOf(false)
        private set

    fun openPaper(paperId: String) {
        pendingPaperId = paperId
        pendingMockId = null
    }

    fun openMock(mockPaperId: String) {
        pendingMockId = mockPaperId
        pendingPaperId = null
    }

    fun openWrongReview() {
        pendingWrongReview = true
        pendingPaperId = null
        pendingMockId = null
    }

    fun consumePaper(): String? = pendingPaperId.also { pendingPaperId = null }

    fun consumeMock(): String? = pendingMockId.also { pendingMockId = null }

    fun consumeWrongReview(): Boolean = pendingWrongReview.also { pendingWrongReview = false }
}
