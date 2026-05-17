import os
import re
from docx import Document
from docx.shared import Pt, Inches, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn

def generate_word_from_markdown(title, markdown_content, output_path):
    """
    将 Markdown 内容解析并生成排版精美的 Word 文档
    """
    doc = Document()
    
    # 页面设置 (A4)
    sections = doc.sections
    for section in sections:
        section.top_margin = Inches(1)
        section.bottom_margin = Inches(1)
        section.left_margin = Inches(1.2)
        section.right_margin = Inches(1.2)

    # 设置默认字体为微软雅黑
    doc.styles['Normal'].font.name = 'Microsoft YaHei'
    doc.styles['Normal']._element.rPr.rFonts.set(qn('w:eastAsia'), 'Microsoft YaHei')
    
    # 添加主标题
    title_para = doc.add_heading(title, level=0)
    title_para.alignment = WD_ALIGN_PARAGRAPH.CENTER
    for run in title_para.runs:
        run.font.name = 'Microsoft YaHei'
        run._element.rPr.rFonts.set(qn('w:eastAsia'), 'Microsoft YaHei')
        run.font.color.rgb = RGBColor(44, 62, 80) # 深蓝灰色

    doc.add_paragraph() # 空行

    # 简易 Markdown 解析器
    lines = markdown_content.split('\n')
    for line in lines:
        line = line.strip()
        if not line:
            continue

        # 解析标题
        if line.startswith('# '):
            p = doc.add_heading(line[2:], level=1)
            p.runs[0].font.color.rgb = RGBColor(34, 153, 84) # 破晓绿 (PineInk/ForestGreen)
        elif line.startswith('## '):
            p = doc.add_heading(line[3:], level=2)
            p.runs[0].font.color.rgb = RGBColor(52, 73, 94)
        elif line.startswith('### '):
            doc.add_heading(line[4:], level=3)
            
        # 解析列表
        elif line.startswith('- ') or line.startswith('* '):
            text = line[2:]
            p = doc.add_paragraph(style='List Bullet')
            _parse_inline_formatting(p, text)
            
        elif re.match(r'^\d+\.\s', line):
            text = re.sub(r'^\d+\.\s', '', line)
            p = doc.add_paragraph(style='List Number')
            _parse_inline_formatting(p, text)
            
        # 解析引用
        elif line.startswith('> '):
            p = doc.add_paragraph()
            p.paragraph_format.left_indent = Inches(0.5)
            run = p.add_run(line[2:])
            run.font.color.rgb = RGBColor(127, 140, 141)
            run.italic = True
            
        # 普通正文
        else:
            p = doc.add_paragraph()
            _parse_inline_formatting(p, line)

    # 保存
    doc.save(output_path)
    print(f"✅ Word 文档生成成功: {output_path}")

def _parse_inline_formatting(paragraph, text):
    """解析加粗和斜体"""
    # 简易切分加粗 **text**
    parts = re.split(r'(\*\*.*?\*\*)', text)
    for part in parts:
        if part.startswith('**') and part.endswith('**'):
            run = paragraph.add_run(part[2:-2])
            run.bold = True
        else:
            # 简易切分斜体 *text*
            sub_parts = re.split(r'(\*.*?\*)', part)
            for sub_part in sub_parts:
                if sub_part.startswith('*') and sub_part.endswith('*'):
                    run = paragraph.add_run(sub_part[1:-1])
                    run.italic = True
                else:
                    paragraph.add_run(sub_part)

if __name__ == "__main__":
    # 测试代码
    sample_md = """
## 1. 项目背景
本项目旨在为哈工深学子提供全域伴读体验。
- **智能化**：引入大模型引擎。
- **自动化**：一键生成报告。

## 2. 核心架构
> 这是基于 Jetpack Compose 构建的原生应用。
    """
    generate_word_from_markdown("南工破晓答辩大纲", sample_md, "test_output.docx")