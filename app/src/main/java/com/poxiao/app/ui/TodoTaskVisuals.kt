package com.poxiao.app.ui

import androidx.compose.ui.graphics.Color

internal data class TodoColorTag(
    val key: String,
    val label: String,
    val color: Color,
    val soft: Color,
)

internal val TodoColorTags = listOf(
    TodoColorTag("blue", "蓝", Color(0xFF3B7DF8), Color(0xFFEAF2FF)),
    TodoColorTag("green", "绿", Color(0xFF4FAE74), Color(0xFFE8F7EE)),
    TodoColorTag("orange", "橙", Color(0xFFF08A4B), Color(0xFFFFF0E2)),
    TodoColorTag("purple", "紫", Color(0xFF8B6FD6), Color(0xFFF0EBFF)),
    TodoColorTag("red", "红", Color(0xFFE05A5A), Color(0xFFFDE8E8)),
    TodoColorTag("slate", "灰", Color(0xFF6B7890), Color(0xFFF0F3F8)),
)

internal fun todoColorTag(key: String?): TodoColorTag =
    TodoColorTags.firstOrNull { it.key == key } ?: TodoColorTags.first()
