import os
import shutil

def categorize_and_filter_survival_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\学生自救群里的文件"
    output_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    # 每次运行前清理准备区
    if os.path.exists(output_dir):
        shutil.rmtree(output_dir)
    os.makedirs(output_dir)

    # 1. 允许的文件后缀（放宽限制，允许图片等其他可能有用的格式，只要平台支持或可以做 OCR）
    # 去除视频、执行文件、极大型压缩包等绝对无用的格式
    excluded_extensions = {'.mp4', '.avi', '.mkv', '.exe', '.msi', '.iso', '.dmg', '.apk'}
    
    # 2. 单文件大小上限放宽到 50MB (平台一般知识库单文件上限)
    max_file_size = 50 * 1024 * 1024

    # 3. 智能分类字典
    categories = {
        "1_历年真题与试卷": ['真题', '试卷', '期末', '期中', '往年', '回忆版', '卷'],
        "2_复习提纲与总结": ['总结', '提纲', '重点', '复习', '笔记', '速成', '知识点'],
        "3_作业与实验参考": ['作业', '实验', '报告', '答案', '解答', '上机', '大作业', '项目'],
        "4_课件与教案资料": ['课件', 'ppt', '教案', '讲义', 'slide'],
        "5_民间经验与攻略": ['攻略', '指南', '经验', '避坑', '红黑榜', '给分']
    }
    
    # 在输出目录下创建分类文件夹
    for cat in categories.keys():
        os.makedirs(os.path.join(output_dir, cat))
    # 兜底文件夹
    os.makedirs(os.path.join(output_dir, "6_其他高价值资料"))

    total_files = 0
    copied_files = 0
    skipped_by_size = 0
    skipped_by_ext = 0

    print("开始进行 C库（自救群秘籍）精细化分拣...")

    for root, _, files in os.walk(input_dir):
        for file in files:
            total_files += 1
            file_path = os.path.join(root, file)
            filename = file.lower()
            
            # 1. 过滤掉绝对无用的后缀
            ext = os.path.splitext(filename)[1]
            if ext in excluded_extensions:
                skipped_by_ext += 1
                continue

            # 2. 过滤掉体积过大的文件
            try:
                if os.path.getsize(file_path) > max_file_size:
                    skipped_by_size += 1
                    continue
            except Exception:
                continue

            # 3. 智能多级分类路由
            target_category = "6_其他高价值资料" # 默认兜底
            
            for cat_name, keywords in categories.items():
                if any(kw in filename for kw in keywords):
                    target_category = cat_name
                    break # 命中高优分类，跳出
            
            # 4. 拷贝到对应分类目录
            # 同样加入路径前缀防止同名文件覆盖
            rel_path = os.path.relpath(root, input_dir)
            if rel_path == '.':
                safe_filename = file
            else:
                prefix = rel_path.replace(os.sep, '_')
                safe_filename = f"{prefix}_{file}"
                
            dest_path = os.path.join(output_dir, target_category, safe_filename)
            
            try:
                shutil.copy2(file_path, dest_path)
                copied_files += 1
            except Exception as e:
                pass

    print("\n分拣完成！数据统计：")
    print(f"扫描总文件数：{total_files}")
    print(f"剔除无用格式(视频/软件等)：{skipped_by_ext}")
    print(f"剔除超大文件(>50MB)：{skipped_by_size}")
    print(f"成功保留并分类文件：{copied_files} 份")
    print(f"分类结果存放在：{output_dir}")
    print("现在你可以按分类有条理地在平台上建立多个知识集了！")

if __name__ == '__main__':
    categorize_and_filter_survival_files()