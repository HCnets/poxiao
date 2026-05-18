import os
import re

def fix_file(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()
        
    original = content
    
    # Remove bad imports
    content = re.sub(r'^import com\.poxiao\.app\.ui\.theme\.PoxiaoThemeState\.palette\..*$\n', '', content, flags=re.MULTILINE)
    
    # Remove duplicate exact imports
    lines = content.split('\n')
    new_lines = []
    seen_imports = set()
    for line in lines:
        if line.startswith('import '):
            if line in seen_imports:
                continue
            seen_imports.add(line)
        new_lines.append(line)
    
    content = '\n'.join(new_lines)
    
    # Ensure PoxiaoThemeState is imported if we use it
    if 'PoxiaoThemeState' in content and 'import com.poxiao.app.ui.theme.PoxiaoThemeState' not in content:
        # insert after package
        content = re.sub(r'^(package .*)$', r'\1\n\nimport com.poxiao.app.ui.theme.PoxiaoThemeState', content, count=1, flags=re.MULTILINE)
        
    if content != original:
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        print(f"Cleaned {filepath}")

for root, _, files in os.walk('c:\\Users\\HCnets\\Desktop\\AI\\app\\src\\main\\java\\com\\poxiao\\app'):
    for file in files:
        if file.endswith('.kt'):
            fix_file(os.path.join(root, file))
