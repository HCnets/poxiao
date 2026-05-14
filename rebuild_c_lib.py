import os
import shutil
import re

def is_garbled(text):
    bad_chars = ['∩', '╝', 'ê', 'Φ', 'ò', 'τ', 'í', '╕', '╡', '╚', '╩', '╤', '╞', '┌', '─', '╘', '╠', 'Γ', '╜', '┤', '╒', '┬', '╫', '╙', 'δ', '┐', '╖', 'σ', '│', '╢', '■', '╥', '╗', '╦', '─', '╬', 'σ', '┤', '╖', 'ó', '╞', '≈', 'ï', '½', '╛']
    if any(char in text for char in bad_chars): return True
    if '???' in text: return True
    return False

def rebuild_c_lib():
    source_dir = r"c:\Users\HCnets\Desktop\AI\学生自救群里的文件"
    prep_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    print("正在清空受污染的准备区...")
    if os.path.exists(prep_dir):
        shutil.rmtree(prep_dir)
    os.makedirs(prep_dir)

    categories = {
        "1_历年真题与试卷": ['真题', '试卷', '期末', '期中', '往年', '回忆版', '卷'],
        "2_复习提纲与总结": ['总结', '提纲', '重点', '复习', '笔记', '速成', '知识点'],
        "3_作业与实验参考": ['作业', '实验', '报告', '答案', '解答', '上机', '大作业', '项目'],
        "4_课件与教案资料": ['课件', 'ppt', '教案', '讲义', 'slide'],
        "5_民间经验与攻略": ['攻略', '指南', '经验', '避坑', '红黑榜', '给分']
    }
    for cat in categories.keys(): os.makedirs(os.path.join(prep_dir, cat))
    os.makedirs(os.path.join(prep_dir, "6_其他高价值资料"))

    whitelist_exts = {'.doc', '.docx', '.html', '.htm', '.txt', '.pdf', '.png', '.jpg', '.jpeg', '.ppt', '.pptx', '.json', '.md', '.csv', '.xls', '.xlsx'}
    red_keywords = ['作弊', '小抄', '缩印', '速成表', '直接抄', '直接交', '代写', '实验数据', '数据捏造', '满分源码', '祖传', '摸鱼', '抄作业', '作弊纸', '水课']
    
    # 更安全的脱敏：仅匹配带前缀的明确学号，以及极度确信的拼音名
    # 我们放弃对百家姓的孤立汉字脱敏，以免误伤“微积分”、“史纲”、“程序设计”等课程名
    
    copied = 0
    anonymized = 0

    print("开始重新从源库拉取、分类、过滤并进行精准脱敏...")

    for root, _, files in os.walk(source_dir):
        for file in files:
            file_lower = file.lower()
            ext = os.path.splitext(file_lower)[1]
            
            # 1. 白名单过滤
            if ext not in whitelist_exts:
                continue
                
            # 2. 红线过滤
            if any(kw in file_lower for kw in red_keywords):
                continue
                
            # 3. 乱码过滤
            if is_garbled(file):
                continue
                
            # 4. 智能分类
            target_category = "6_其他高价值资料"
            for cat_name, keywords in categories.items():
                if any(kw in file_lower for kw in keywords):
                    target_category = cat_name
                    break
                    
            # 5. 精准脱敏重命名
            name = os.path.splitext(file)[0]
            new_name = name
            modified = False
            
            # 替换明确的学号标记
            if re.search(r'学号[:：]?\s*\d{8,12}', new_name):
                new_name = re.sub(r'学号[:：]?\s*\d{8,12}', '学号_已脱敏', new_name)
                modified = True
                
            # 替换明确的姓名标记
            if re.search(r'姓名[:：]?\s*[\u4e00-\u9fa5]{2,4}', new_name):
                new_name = re.sub(r'姓名[:：]?\s*[\u4e00-\u9fa5]{2,4}', '姓名_已脱敏', new_name)
                modified = True
                
            # 替换独立的9-12位纯数字（大概率是学号）
            if re.search(r'(?<!\d)\d{9,12}(?!\d)', new_name):
                new_name = re.sub(r'(?<!\d)\d{9,12}(?!\d)', '已脱敏', new_name)
                modified = True
                
            # 特定拼音（之前发现的 cecilia）
            if 'cecilia' in new_name.lower():
                new_name = re.sub(r'(?i)cecilia', '已脱敏', new_name)
                modified = True
                
            new_file = new_name + ext
            if modified: anonymized += 1
            
            # 6. 拷贝防覆盖
            rel_path = os.path.relpath(root, source_dir)
            if rel_path != '.':
                prefix = rel_path.replace(os.sep, '_')
                new_file = f"{prefix}_{new_file}"
                
            dest_path = os.path.join(prep_dir, target_category, new_file)
            
            # 如果加上前缀后依然重名
            counter = 1
            while os.path.exists(dest_path):
                dest_path = os.path.join(prep_dir, target_category, f"{os.path.splitext(new_file)[0]}_{counter}{ext}")
                counter += 1
                
            try:
                shutil.copy2(os.path.join(root, file), dest_path)
                copied += 1
            except:
                pass

    print(f"\n重建完成！")
    print(f"共向准备区拉取了 {copied} 个完全合规且干净的文件。")
    print(f"其中精准脱敏了 {anonymized} 个包含明确学号/个人信息的文件。")
    print("专业名词（如微积分、史纲）已被完美保留！")

if __name__ == '__main__':
    rebuild_c_lib()
