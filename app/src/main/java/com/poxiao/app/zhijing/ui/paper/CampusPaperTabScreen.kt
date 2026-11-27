package com.poxiao.app.zhijing.ui.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.poxiao.app.zhijing.ui.paper.tools.QuestionBankNavigationBus

private sealed interface CampusPaperTabRoute {
    data object Library : CampusPaperTabRoute
    data class Detail(val paperId: String) : CampusPaperTabRoute
    data class Coverage(val paperId: String) : CampusPaperTabRoute
    data class Mock(val mockPaperId: String) : CampusPaperTabRoute
    data object WrongReview : CampusPaperTabRoute
}

/**
 * 题库作为一级 Tab 时的页面托管。
 *
 * - 库首页不显示返回箭头，因为底部 dock 已经是“题库”Tab；
 * - 详情/覆盖/模拟卷仍在 Tab 内返回库首页；
 * - 题库工具是独立 Overlay（无 dock），通过 [QuestionBankNavigationBus] 回跳到详情/模拟卷。
 */
@Composable
fun CampusPaperTabScreen(
    modifier: Modifier = Modifier,
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenReport: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var route by remember { mutableStateOf<CampusPaperTabRoute>(CampusPaperTabRoute.Library) }
    val pendingPaperId = QuestionBankNavigationBus.pendingPaperId
    val pendingMockId = QuestionBankNavigationBus.pendingMockId
    val pendingWrongReview = QuestionBankNavigationBus.pendingWrongReview

    LaunchedEffect(pendingPaperId, pendingMockId, pendingWrongReview) {
        when {
            pendingWrongReview -> {
                route = CampusPaperTabRoute.WrongReview
                QuestionBankNavigationBus.consumeWrongReview()
            }
            pendingPaperId != null -> {
                route = CampusPaperTabRoute.Detail(pendingPaperId)
                QuestionBankNavigationBus.consumePaper()
            }
            pendingMockId != null -> {
                route = CampusPaperTabRoute.Mock(pendingMockId)
                QuestionBankNavigationBus.consumeMock()
            }
        }
    }

    when (val current = route) {
        CampusPaperTabRoute.Library -> CampusPaperLibraryScreen(
            modifier = modifier,
            onBack = {},
            onOpenPaper = { route = CampusPaperTabRoute.Detail(it) },
            onOpenCoverage = { route = CampusPaperTabRoute.Coverage(it) },
            onOpenMock = { route = CampusPaperTabRoute.Mock(it) },
            onOpenFavorites = onOpenFavorites,
            onOpenHistory = onOpenHistory,
            onOpenReport = onOpenReport,
            onOpenSettings = onOpenSettings,
            onOpenWrongReview = { route = CampusPaperTabRoute.WrongReview },
            showBack = false,
        )
        is CampusPaperTabRoute.Detail -> CampusPaperDetailScreen(
            paperId = current.paperId,
            modifier = modifier,
            onBack = { route = CampusPaperTabRoute.Library },
            onOpenCoverage = { route = CampusPaperTabRoute.Coverage(it) },
        )
        is CampusPaperTabRoute.Coverage -> CampusPaperCoverageScreen(
            paperId = current.paperId,
            modifier = modifier,
            onBack = { route = CampusPaperTabRoute.Library },
        )
        is CampusPaperTabRoute.Mock -> CampusMockPaperScreen(
            mockPaperId = current.mockPaperId,
            modifier = modifier,
            onBack = { route = CampusPaperTabRoute.Library },
        )
        CampusPaperTabRoute.WrongReview -> com.poxiao.app.zhijing.ui.paper.wrong.CampusWrongReviewScreen(
            modifier = modifier,
            onBack = { route = CampusPaperTabRoute.Library },
            onOpenPaper = { route = CampusPaperTabRoute.Detail(it) },
            onOpenMock = { route = CampusPaperTabRoute.Mock(it) },
        )
    }
}
