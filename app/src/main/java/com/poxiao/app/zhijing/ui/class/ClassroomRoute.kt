package com.poxiao.app.zhijing.ui.classroom

/**
 * 班级共学的路由标识。
 *
 * 接线方式（由导航层负责，本模块不修改现有导航）：
 * 1. 在 AppNavigationModels 的 OverlayPage 中增加 `Classroom("班级共学")`；
 * 2. 在 PoxiaoAppScaffoldRenderer 的 OverlayPage 分支中调用
 *    `ClassroomEntry(onBack = { ... })`。
 *
 * 目录名为 `ui/class`（满足 D4 目录约定），Kotlin 包名使用可读的
 * `com.poxiao.app.zhijing.ui.classroom`，避免 `class` 关键字的转义。
 */
const val CLASSROOM_ROUTE_ID: String = "classroom"
