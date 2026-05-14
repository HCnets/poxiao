import os
import re

def is_garbled(text):
    bad_chars = ['∩', '╝', 'ê', 'Φ', 'ò', 'τ', 'í', '╕', '╡', '╚', '╩', '╤', '╞', '┌', '─', '╘', '╠', 'Γ', '╜', '┤', '╒', '┬', '╫', '╙', 'δ', '┐', '╖', 'σ', '│', '╢', '■', '╥', '╗', '╦', '─', '╬', 'σ', '┤', '╖', 'ó', '╞', '≈', 'ï', '½', '╛']
    for char in bad_chars:
        if char in text:
            return True
    if '???' in text:
        return True
    return False

def final_comprehensive_check():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    # 定义各种异常特征
    red_keywords = ['作弊', '小抄', '缩印', '速成表', '直接抄', '直接交', '代写', '实验数据', '数据捏造', '满分源码', '祖传', '摸鱼', '抄作业', '作弊纸', '水课']
    unsupported_exts = {'.apk', '.exe', '.msi', '.dmg', '.iso', '.bat', '.sh', '.zip', '.rar', '.7z', '.tar', '.gz'}
    system_files = {'.ds_store', 'thumbs.db', 'desktop.ini', '._.ds_store'}

    issues_found = {
        'redline': [],
        'unsupported': [],
        'system': [],
        'garbled': [],
        'empty_dirs': []
    }

    print("开始对 C库准备区 进行全方位无死角体检...")

    for root, dirs, files in os.walk(input_dir, topdown=False):
        # 检查空文件夹
        if not dirs and not files:
            issues_found['empty_dirs'].append(root)
            # 顺手删掉空文件夹
            try:
                os.rmdir(root)
            except:
                pass
            continue

        for file in files:
            file_lower = file.lower()
            file_path = os.path.join(root, file)
            
            # 1. 检查红线遗漏
            if any(kw in file_lower for kw in red_keywords):
                issues_found['redline'].append(file_path)
                
            # 2. 检查不支持后缀（包含未解压的压缩包）
            ext = os.path.splitext(file_lower)[1]
            if ext in unsupported_exts:
                issues_found['unsupported'].append(file_path)
                
            # 3. 检查系统垃圾
            if any(file_lower == sys_file or file_lower.endswith(sys_file) for sys_file in system_files):
                issues_found['system'].append(file_path)
                
            # 4. 检查乱码遗漏
            if is_garbled(file):
                issues_found['garbled'].append(file_path)

    # 打印体检报告
    print("\n" + "="*40)
    print("最终体检报告")
    print("="*40)
    
    total_issues = sum(len(v) for v in issues_found.values())
    
    if total_issues == 0:
        print("\n[OK] 完美！未发现任何红线违规、乱码、不支持格式或系统垃圾文件。C库现在绝对干净！")
    else:
        print(f"\n[!] 发现 {total_issues} 个残留问题：")
        
        if issues_found['redline']:
            print(f"\n[红线] 红线违规残留 ({len(issues_found['redline'])} 个):")
            for p in issues_found['redline'][:5]: print(f"  - {p}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['unsupported']:
            print(f"\n[格式] 未解压或不支持格式 ({len(issues_found['unsupported'])} 个):")
            for p in issues_found['unsupported'][:5]: print(f"  - {p}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['system']:
            print(f"\n[系统] 系统隐藏垃圾 ({len(issues_found['system'])} 个):")
            for p in issues_found['system'][:5]: print(f"  - {p}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['garbled']:
            print(f"\n[乱码] 疑似乱码残留 ({len(issues_found['garbled'])} 个):")
            for p in issues_found['garbled'][:5]: print(f"  - {p}".encode('gbk', 'replace').decode('gbk'))
            
        if issues_found['empty_dirs']:
            print(f"\n[空目录] 空文件夹 ({len(issues_found['empty_dirs'])} 个) - 已自动清理。")

if __name__ == '__main__':
    final_comprehensive_check()
