package com.poxiao.app.zhijing.ui.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

private sealed interface CampusPaperTabRoute {
    data object Library : CampusPaperTabRoute
    data class Detail(val paperId: String) : CampusPaperTabRoute
    data class Coverage(val paperId: String) : CampusPaperTabRoute
    data class Mock(val mockPaperId: String) : CampusPaperTabRoute
}

/**
 * 真题作为一级 Tab 时的页面托管。
 *
 * 与旧 OverlayPage.PaperLibrary 的区别：库首页不显示返回箭头，因为底部 dock
 * 已经是“真题”Tab；详情/覆盖/模拟卷仍在 Tab 内用返回回到库首页。
 */
@Composable
fun CampusPaperTabScreen(modifier: Modifier = Modifier) {
    var route by remember { mutableStateOf<CampusPaperTabRoute>(CampusPaperTabRoute.Library) }
    when (val current = route) {
        CampusPaperTabRoute.Library -> CampusPaperLibraryScreen(
            modifier = modifier,
            onBack = {},
            onOpenPaper = { route = CampusPaperTabRoute.Detail(it) },
            onOpenCoverage = { route = CampusPaperTabRoute.Coverage(it) },
            onOpenMock = { route = CampusPaperTabRoute.Mock(it) },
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
    }
}
