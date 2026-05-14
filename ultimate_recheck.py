import os
import re

def is_garbled(text):
    bad_chars = ['∩', '╝', 'ê', 'Φ', 'ò', 'τ', 'í', '╕', '╡', '╚', '╩', '╤', '╞', '┌', '─', '╘', '╠', 'Γ', '╜', '┤', '╒', '┬', '╫', '╙', 'δ', '┐', '╖', 'σ', '│', '╢', '■', '╥', '╗', '╦', '─', '╬', 'σ', '┤', '╖', 'ó', '╞', '≈', 'ï', '½', '╛']
    if any(char in text for char in bad_chars): return True
    if '???' in text: return True
    return False

def ultimate_recheck():
    prep_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    if not os.path.exists(prep_dir):
        print(f"找不到目录：{prep_dir}")
        return

    whitelist_exts = {'.doc', '.docx', '.html', '.htm', '.txt', '.pdf', '.png', '.jpg', '.jpeg', '.ppt', '.pptx', '.json', '.md', '.csv', '.xls', '.xlsx'}
    red_keywords = ['作弊', '小抄', '缩印', '速成表', '直接抄', '直接交', '代写', '实验数据', '数据捏造', '满分源码', '祖传', '摸鱼', '抄作业', '作弊纸', '水课']
    system_files = {'.ds_store', 'thumbs.db', 'desktop.ini', '._.ds_store'}

    issues_found = {
        'non_whitelist': [],
        'redline': [],
        'garbled': [],
        'system_files': [],
        'potential_pii': [] # 个人隐私(Personal Identifiable Information)
    }

    print("启动终极复查：白名单、红线、乱码、系统垃圾、隐私泄露遗漏检查...\n")

    for root, _, files in os.walk(prep_dir):
        for file in files:
            file_lower = file.lower()
            file_path = os.path.join(root, file)
            ext = os.path.splitext(file_lower)[1]
            name = os.path.splitext(file)[0]
            
            # 1. 白名单检查
            if ext not in whitelist_exts:
                issues_found['non_whitelist'].append(file)
                
            # 2. 红线检查
            if any(kw in file_lower for kw in red_keywords):
                issues_found['redline'].append(file)
                
            # 3. 乱码检查
            if is_garbled(file):
                issues_found['garbled'].append(file)
                
            # 4. 系统垃圾文件检查
            if any(file_lower == sys_file or file_lower.endswith(sys_file) for sys_file in system_files):
                issues_found['system_files'].append(file)
                
            # 5. 隐私泄露检查 (是否还存在未脱敏的 9-12位长数字 或 明确的“学号”字眼)
            if re.search(r'学号[:：]?\s*\d+', name) and '已脱敏' not in name:
                issues_found['potential_pii'].append(file)
            elif re.search(r'(?<!\d)\d{9,12}(?!\d)', name) and '已脱敏' not in name:
                issues_found['potential_pii'].append(file)

    # 输出结果
    total_issues = sum(len(v) for v in issues_found.values())
    
    print("="*40)
    print("终极安全与合规报告")
    print("="*40)
    
    if total_issues == 0:
        print("[OK] 万无一失！所有的规则（格式白名单、违规红线、乱码剔除、隐私脱敏）都已被完美遵守。准备区极其纯净。")
    else:
        print(f"[!] 仍然发现 {total_issues} 个潜在问题，请检查：\n")
        
        if issues_found['non_whitelist']:
            print(f"[格式越界] ({len(issues_found['non_whitelist'])} 个):")
            for f in issues_found['non_whitelist'][:5]: print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['redline']:
            print(f"[红线违规] ({len(issues_found['redline'])} 个):")
            for f in issues_found['redline'][:5]: print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['garbled']:
            print(f"[乱码残留] ({len(issues_found['garbled'])} 个):")
            for f in issues_found['garbled'][:5]: print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['system_files']:
            print(f"[系统垃圾] ({len(issues_found['system_files'])} 个):")
            for f in issues_found['system_files'][:5]: print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['potential_pii']:
            print(f"[疑似隐私泄露] ({len(issues_found['potential_pii'])} 个):")
            for f in issues_found['potential_pii'][:10]: print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))

if __name__ == '__main__':
    ultimate_recheck()
