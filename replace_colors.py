import os
import re
import glob

def replace_in_file(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()

    # Skip Color.kt and Theme.kt
    if "Color.kt" in filepath or "Theme.kt" in filepath or "SharedUiComponents.kt" in filepath:
        return

    original_content = content
    
    # We only want to replace if we are sure we have PoxiaoThemeState imported, 
    # or we can just use MaterialTheme.colorScheme instead if it's easier?
    # Actually PoxiaoThemeState.palette is better.

    # We need to make sure import com.poxiao.app.ui.theme.PoxiaoThemeState exists
    if "PineInk" in content or "ForestGreen" in content or "ForestDeep" in content or "MossGreen" in content or "TeaGreen" in content or "Ginkgo" in content or "WarmMist" in content:
        if "import com.poxiao.app.ui.theme.PoxiaoThemeState" not in content:
            # insert import
            content = content.replace("import com.poxiao.app.ui.theme.PineInk", "import com.poxiao.app.ui.theme.PineInk\nimport com.poxiao.app.ui.theme.PoxiaoThemeState")
            content = content.replace("import com.poxiao.app.ui.theme.ForestGreen", "import com.poxiao.app.ui.theme.ForestGreen\nimport com.poxiao.app.ui.theme.PoxiaoThemeState")
            content = content.replace("import com.poxiao.app.ui.theme.ForestDeep", "import com.poxiao.app.ui.theme.ForestDeep\nimport com.poxiao.app.ui.theme.PoxiaoThemeState")
    
    content = re.sub(r'\bPineInk\b', 'PoxiaoThemeState.palette.ink', content)
    content = re.sub(r'\bForestDeep\b', 'PoxiaoThemeState.palette.ink', content)
    content = re.sub(r'\bForestGreen\b', 'PoxiaoThemeState.palette.primary', content)
    content = re.sub(r'\bMossGreen\b', 'PoxiaoThemeState.palette.secondary', content)
    content = re.sub(r'\bTeaGreen\b', 'PoxiaoThemeState.palette.ambientGlow', content)
    content = re.sub(r'\bGinkgo\b', 'PoxiaoThemeState.palette.islandEnd', content)
    content = re.sub(r'\bWarmMist\b', 'PoxiaoThemeState.palette.backgroundTop', content)

    if content != original_content:
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        print(f"Updated {filepath}")

for root, _, files in os.walk('c:\\Users\\HCnets\\Desktop\\AI\\app\\src\\main\\java\\com\\poxiao\\app'):
    for file in files:
        if file.endswith('.kt'):
            replace_in_file(os.path.join(root, file))
