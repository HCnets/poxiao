import os
import shutil

def isolate_redline_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    # 创建一个隔离区文件夹，放置那些不宜上传的敏感文件
    isolation_dir = r"c:\Users\HCnets\Desktop\AI\C库隔离区_违规与敏感文件"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    if not os.path.exists(isolation_dir):
        os.makedirs(isolation_dir)

    # 建立隔离区内的红线和黄线子目录
    red_dir = os.path.join(isolation_dir, "红线_严重违规")
    yellow_dir = os.path.join(isolation_dir, "黄线_敏感待定")
    
    os.makedirs(red_dir, exist_ok=True)
    os.makedirs(yellow_dir, exist_ok=True)

    # 定义红线关键词（严重违规）
    red_keywords = [
        '作弊', '小抄', '缩印', '速成表', '直接抄', '直接交', 
        '代写', '实验数据', '数据捏造', '满分源码', '祖传', 
        '摸鱼', '抄作业', '作弊纸', '水课'
    ]
    
    # 定义黄线关键词（敏感）
    yellow_keywords = [
        '答案', '解答', '源码', '代码', '速成', '历年考题'
    ]

    red_count = 0
    yellow_count = 0

    for root, _, files in os.walk(input_dir):
        for file in files:
            filename_lower = file.lower()
            file_path = os.path.join(root, file)
            
            # 检查红线
            matched_red = [kw for kw in red_keywords if kw in filename_lower]
            if matched_red:
                dest_path = os.path.join(red_dir, file)
                # 遇到同名文件，在文件名前加上原文件夹名作为前缀以防覆盖
                if os.path.exists(dest_path):
                    prefix = os.path.basename(root)
                    dest_path = os.path.join(red_dir, f"{prefix}_{file}")
                
                shutil.move(file_path, dest_path)
                red_count += 1
                continue  # 如果命中红线，不再检查黄线
                
            # 检查黄线
            matched_yellow = [kw for kw in yellow_keywords if kw in filename_lower]
            if matched_yellow:
                dest_path = os.path.join(yellow_dir, file)
                # 防止覆盖
                if os.path.exists(dest_path):
                    prefix = os.path.basename(root)
                    dest_path = os.path.join(yellow_dir, f"{prefix}_{file}")
                    
                shutil.move(file_path, dest_path)
                yellow_count += 1

    print(f"隔离完成！")
    print(f"已将 {red_count} 份红线文件剪切至：{red_dir}")
    print(f"已将 {yellow_count} 份黄线文件剪切至：{yellow_dir}")
    print(f"原 C库准备区 ({input_dir}) 中的不合规文件已被完全清空。")

if __name__ == '__main__':
    isolate_redline_files()
