import os
import re

# 恢复非 Composable 函数中被误改的主题颜色
def revert_colors(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()

    original_content = content
    
    # 针对特定的非 Composable helper 文件和类
    if "ScientificCalculator.kt" in filepath or "LearningDashboardScreen.kt" in filepath or "ExportCenterScreen.kt" in filepath or "HomeDerivedStateHelpers.kt" in filepath or "MoreScreenBuilders.kt" in filepath or "TodoTaskCard.kt" in filepath:
        
        # 匹配非 Composable 函数内的颜色，用简单的启发式方法或者直接回退这些特定的文件
        # 因为我们之前是用 replace_colors.py 强制替换的，现在我们针对这些报错的文件，把它们内部的 PoxiaoThemeState 替换回原来的静态颜色。
        # 尤其是数据构建方法 (如 buildExportBundle, buildMoreAccountSummary, buildHomeDashboardSnapshot)
        
        # 回退映射表
        content = content.replace('PoxiaoThemeState.palette.ink', 'com.poxiao.app.ui.theme.PineInk')
        content = content.replace('PoxiaoThemeState.palette.primary', 'com.poxiao.app.ui.theme.ForestGreen')
        content = content.replace('PoxiaoThemeState.palette.secondary', 'com.poxiao.app.ui.theme.MossGreen')
        content = content.replace('PoxiaoThemeState.palette.ambientGlow', 'com.poxiao.app.ui.theme.TeaGreen')
        content = content.replace('PoxiaoThemeState.palette.islandEnd', 'com.poxiao.app.ui.theme.Ginkgo')
        content = content.replace('PoxiaoThemeState.palette.backgroundTop', 'com.poxiao.app.ui.theme.WarmMist')
        
    if content != original_content:
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        print(f"Reverted colors in {filepath}")

files_to_fix = [
    "app/src/main/java/com/poxiao/app/calculator/ScientificCalculator.kt",
    "app/src/main/java/com/poxiao/app/insights/LearningDashboardScreen.kt",
    "app/src/main/java/com/poxiao/app/reports/ExportCenterScreen.kt",
    "app/src/main/java/com/poxiao/app/ui/HomeDerivedStateHelpers.kt",
    "app/src/main/java/com/poxiao/app/ui/MoreScreenBuilders.kt",
    "app/src/main/java/com/poxiao/app/ui/TodoTaskCard.kt"
]

for file in files_to_fix:
    full_path = os.path.join('c:\\Users\\HCnets\\Desktop\\AI', file.replace('/', '\\'))
    if os.path.exists(full_path):
        revert_colors(full_path)
