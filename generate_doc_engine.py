import sys
import argparse
from generate_docx import generate_word_from_markdown
from generate_pptx import generate_ppt_from_markdown

def main():
    parser = argparse.ArgumentParser(description="南工破晓 - 文档自动化生成引擎")
    parser.add_argument("--type", choices=['word', 'ppt', 'both'], required=True, help="生成的文件类型")
    parser.add_argument("--title", required=True, help="文档大标题")
    parser.add_argument("--input", required=True, help="输入的 Markdown 文本或文件路径")
    parser.add_argument("--outdir", default=".", help="输出目录")
    
    args = parser.parse_args()
    
    # 尝试作为文件读取，如果不是文件则视为纯文本
    try:
        with open(args.input, 'r', encoding='utf-8') as f:
            md_content = f.read()
    except OSError:
        md_content = args.input

    base_name = args.title.replace(' ', '_')
    
    if args.type in ['word', 'both']:
        word_path = f"{args.outdir}/{base_name}.docx"
        generate_word_from_markdown(args.title, md_content, word_path)
        
    if args.type in ['ppt', 'both']:
        ppt_path = f"{args.outdir}/{base_name}.pptx"
        generate_ppt_from_markdown(args.title, md_content, ppt_path)

if __name__ == "__main__":
    main()