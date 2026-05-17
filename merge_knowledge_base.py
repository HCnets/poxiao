import os
import re

# 配置输入和输出目录
INPUT_DIR = "knowledge_base_raw"
OUTPUT_DIR = "knowledge_base_merged"

# 建立输出目录
os.makedirs(OUTPUT_DIR, exist_ok=True)

# 12维文件与3大合并文件的映射关系
# 注意：这要求你本地整理好的文件名包含以下关键字
MERGE_MAP = {
    "A_教务政策红头文件_最终版.md": [
        "01_政策_通用_本科生手册.md",
        "02_政策_保研_综测细则.md",
        "03_政策_选课_排雷指南.md",
        "04_政策_考勤_请假流程.md"
    ],
    "B_课程大纲与评价_最终版.md": [
        "05_大纲_数学类_大一合集.md",
        "06_大纲_计算机类_核心课.md",
        "07_大纲_通识课_水课红榜.md",
        "08_大纲_实验课_操作规范.md",
        "09_大纲_选修课_学长评价.md"
    ],
    "C_学长经验与自救_最终版.md": [
        "10_自救_复习_重点速查.md",
        "11_自救_工具_常用模板.md",
        "12_自救_经验_生存哲学.md"
    ]
}

def create_toc_and_merge(output_filename, input_files):
    output_path = os.path.join(OUTPUT_DIR, output_filename)
    
    merged_content = []
    toc_lines = [f"# {output_filename.replace('.md', '')} - 全局目录\n"]
    
    for filename in input_files:
        file_path = os.path.join(INPUT_DIR, filename)
        
        # 提取友好的标题名称
        section_title = re.sub(r'^\d+_', '', filename).replace('.md', '')
        
        # 构建目录链接 (Markdown 锚点通常是小写且空格转连字符)
        anchor = section_title.lower().replace(" ", "-").replace("_", "")
        toc_lines.append(f"- [{section_title}](#{anchor})")
        
        # 如果文件存在，读取内容
        if os.path.exists(file_path):
            with open(file_path, 'r', encoding='utf-8') as f:
                content = f.read().strip()
            
            # 添加分割线和一级标题
            merged_content.append(f"\n\n---\n\n# {section_title}\n\n")
            
            # 将原文件中的顶级标题(#)降级为二级(##)，避免破坏结构
            content = re.sub(r'^# ', '## ', content, flags=re.MULTILINE)
            merged_content.append(content)
        else:
            print(f"⚠️ 警告: 找不到源文件 {file_path}，将跳过合并。")
            merged_content.append(f"\n\n---\n\n# {section_title}\n\n> [内容暂缺，待补充]\n\n")

    # 写入最终的合并文件
    with open(output_path, 'w', encoding='utf-8') as out_f:
        out_f.write("\n".join(toc_lines))
        out_f.write("\n")
        out_f.write("".join(merged_content))
    
    print(f"✅ 成功生成: {output_path}")

if __name__ == "__main__":
    print("🚀 开始执行知识库结构化合并...")
    
    # 自动创建输入文件夹的占位文件（供用户测试用）
    os.makedirs(INPUT_DIR, exist_ok=True)
    for group in MERGE_MAP.values():
        for f in group:
            dummy_path = os.path.join(INPUT_DIR, f)
            if not os.path.exists(dummy_path):
                with open(dummy_path, 'w', encoding='utf-8') as df:
                    df.write(f"这是 {f} 的测试内容。\n这里可以写具体的细则。")
    
    # 执行合并
    for output_file, input_files in MERGE_MAP.items():
        create_toc_and_merge(output_file, input_files)
        
    print("\n🎉 全部完成！请将 `knowledge_base_merged` 目录下的 3 个文件上传至火山 HiAgent 平台。")