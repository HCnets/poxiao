import os

def sniff_redline_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    report_path = r"c:\Users\HCnets\Desktop\AI\C库合规审查报告.md"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    # 定义红线关键词（严重违规，建议删除）
    red_keywords = [
        '作弊', '小抄', '缩印', '速成表', '直接抄', '直接交', 
        '代写', '实验数据', '数据捏造', '满分源码', '祖传', 
        '摸鱼', '抄作业', '作弊纸', '水课'
    ]
    
    # 定义黄线关键词（敏感，建议人工审核）
    yellow_keywords = [
        '答案', '解答', '源码', '代码', '速成', '历年考题'
    ]

    red_files = []
    yellow_files = []

    for root, _, files in os.walk(input_dir):
        for file in files:
            filename_lower = file.lower()
            
            # 检查红线
            matched_red = [kw for kw in red_keywords if kw in filename_lower]
            if matched_red:
                red_files.append((file, root, matched_red))
                continue  # 如果命中红线，不再检查黄线
                
            # 检查黄线
            matched_yellow = [kw for kw in yellow_keywords if kw in filename_lower]
            if matched_yellow:
                yellow_files.append((file, root, matched_yellow))

    # 生成 Markdown 报告
    with open(report_path, 'w', encoding='utf-8') as f:
        f.write("# C库（自救群文件）合规审查预警报告\n\n")
        f.write("> **声明**：本报告仅进行文件扫描预警，**未对任何文件执行删除操作**。请用户核对后，再决定后续处理。\n\n")
        
        f.write(f"## 🔴 红线预警文件（命中违规关键词，强烈建议剔除） - 共 {len(red_files)} 份\n\n")
        if not red_files:
            f.write("暂未发现红线文件。\n\n")
        else:
            for file, root, kws in red_files:
                f.write(f"- **文件名**: `{file}`\n")
                f.write(f"  - **命中关键词**: {', '.join(kws)}\n")
                f.write(f"  - **相对路径**: `{os.path.relpath(root, input_dir)}`\n\n")
                
        f.write(f"## 🟡 黄线待审文件（命中敏感关键词，建议人工判断） - 共 {len(yellow_files)} 份\n\n")
        if not yellow_files:
            f.write("暂未发现黄线文件。\n\n")
        else:
            for file, root, kws in yellow_files:
                f.write(f"- **文件名**: `{file}`\n")
                f.write(f"  - **命中关键词**: {', '.join(kws)}\n")
                f.write(f"  - **相对路径**: `{os.path.relpath(root, input_dir)}`\n\n")

    print(f"审查完成！发现红线文件 {len(red_files)} 份，黄线文件 {len(yellow_files)} 份。")
    print(f"报告已生成至：{report_path}")

if __name__ == '__main__':
    sniff_redline_files()
