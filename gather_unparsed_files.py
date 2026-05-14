import os
import shutil
import re

def gather_unparsed_files():
    # 待检查的目录（行政与规章类）
    source_dirs = [
        r'c:\Users\HCnets\Desktop\AI\官方年级群里的文件',
        r'c:\Users\HCnets\Desktop\AI\培养方案保研综测'
    ]
    
    # 目标目录（专门给火山平台 OCR 用的原文件）
    output_dir = r'c:\Users\HCnets\Desktop\AI\上传准备区_需平台OCR解析的原文件'
    
    # 我们之前成功写入 Clean.md 的所有二级标题（即被成功解析的文件名）
    parsed_files = set()
    md_files = [
        r'c:\Users\HCnets\Desktop\AI\哈工大深圳_学生手册与规章制度_Clean.md'
    ]
    
    for md_path in md_files:
        if os.path.exists(md_path):
            with open(md_path, 'r', encoding='utf-8') as f:
                content = f.read()
                # 提取出被 ## 标记的成功解析的文件名
                found = re.findall(r'^## (.*?)\n', content, flags=re.MULTILINE)
                parsed_files.update(found)

    # 创建或清理输出目录
    if os.path.exists(output_dir):
        shutil.rmtree(output_dir)
    os.makedirs(output_dir)

    copied_count = 0
    important_keywords = ['手册', '细则', '规章', '办法', '规定', '通知', '指导', '培养方案']

    print("开始全局盘点无法解析的扫描件与复杂格式文件...")

    for s_dir in source_dirs:
        if not os.path.exists(s_dir):
            continue
            
        for root, _, files in os.walk(s_dir):
            for file in files:
                if not file.lower().endswith(('.pdf', '.docx', '.doc')):
                    continue
                    
                # 如果这个文件没有在成功解析的列表里，说明它是纯图片扫描件或读取失败
                if file not in parsed_files:
                    source_path = os.path.join(root, file)
                    
                    # 为了防止重名，加上目录前缀
                    rel_path = os.path.relpath(root, os.path.dirname(s_dir))
                    prefix = rel_path.replace(os.sep, '_')
                    safe_filename = f"{prefix}_{file}"
                    dest_path = os.path.join(output_dir, safe_filename)
                    
                    try:
                        shutil.copy2(source_path, dest_path)
                        copied_count += 1
                        
                        # 如果名字里包含重要关键词，高亮提醒
                        if any(kw in file for kw in important_keywords):
                            size_mb = os.path.getsize(source_path) / (1024 * 1024)
                            print(f"重点文件需平台 OCR: {file} ({size_mb:.2f} MB)")
                            
                    except Exception as e:
                        print(f"复制失败: {file} -> {e}")

    print(f"\n盘点完成！共提取出 {copied_count} 份未解析的扫描件原文件。")
    print(f"存放路径: {output_dir}")

if __name__ == '__main__':
    gather_unparsed_files()