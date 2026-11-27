package com.poxiao.app.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
internal fun BoxScope.PoxiaoAppScaffoldControls(
    scaffoldState: PoxiaoAppScaffoldState,
) {
    val controlActions = buildPoxiaoScaffoldControlActions(scaffoldState)

    with(scaffoldState) {
        // 课表/待办是整页校园视图，参考图没有侧栏悬浮按钮；页面内已有自己的导航。
        if (section != PrimarySection.Home &&
            section != PrimarySection.Plan &&
            section != PrimarySection.Todo &&
            section != PrimarySection.QuestionBank &&
            section != PrimarySection.Pomodoro
        ) {
            SideNavToggleButton(
                expanded = sideNavExpanded,
                onClick = controlActions.onToggleSideNav,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(5f)
                    .padding(
                        start = 16.dp,
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                    ),
            )
        }

        SideNavigationDrawer(
            expanded = sideNavExpanded,
            currentSection = section,
            currentOverlay = overlayPage,
            onDismiss = controlActions.onDismissDrawer,
            onSelectSection = controlActions.onSelectSection,
            onOpenOverlay = controlActions.onOpenOverlay,
            sectionOrder = sectionOrder,
            capabilities = capabilities,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(4f),
        )

        val dockSections = sectionOrder.filter { it != PrimarySection.Pomodoro }
        val dockCurrent = if (section == PrimarySection.Pomodoro) PrimarySection.Todo else section
        BottomDock(
            current = dockCurrent,
            onSelect = controlActions.onSelectBottomSection,
            items = dockSections,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 10.dp,
                ),
        )
    }
}
