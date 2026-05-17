import re
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor

def generate_ppt_from_markdown(title, markdown_content, output_path):
    """
    将 Markdown 内容解析并生成精美的 PPT 演示文稿
    """
    prs = Presentation()
    
    # 定义一些主题色 (破晓绿 / 商务深蓝)
    primary_color = RGBColor(34, 153, 84) # Forest Green
    text_color = RGBColor(44, 62, 80) # Dark Blue Grey
    
    # 添加封面页
    title_slide_layout = prs.slide_layouts[0]
    slide = prs.slides.add_slide(title_slide_layout)
    slide.shapes.title.text = title
    slide.shapes.placeholders[1].text = "由 南工破晓 全域伴读智能体 自动生成"
    
    # 修改封面字体
    for shape in slide.shapes:
        if not shape.has_text_frame:
            continue
        for paragraph in shape.text_frame.paragraphs:
            for run in paragraph.runs:
                run.font.name = 'Microsoft YaHei'
                run.font.color.rgb = text_color
    
    # 简易 Markdown 状态机
    lines = markdown_content.split('\n')
    current_slide = None
    current_tf = None
    
    for line in lines:
        line = line.strip()
        if not line:
            continue
            
        # 遇到一级标题或二级标题，创建新幻灯片
        if line.startswith('# ') or line.startswith('## '):
            slide_title = line.replace('#', '').strip()
            bullet_slide_layout = prs.slide_layouts[1] # 标题+内容 布局
            current_slide = prs.slides.add_slide(bullet_slide_layout)
            
            # 设置标题
            title_shape = current_slide.shapes.title
            title_shape.text = slide_title
            title_shape.text_frame.paragraphs[0].runs[0].font.name = 'Microsoft YaHei'
            title_shape.text_frame.paragraphs[0].runs[0].font.color.rgb = primary_color
            
            # 获取内容框
            current_tf = current_slide.placeholders[1].text_frame
            current_tf.clear() # 清空默认内容
            
        # 处理列表项 (作为 PPT 的 Bullet Points)
        elif line.startswith('- ') or line.startswith('* ') or re.match(r'^\d+\.\s', line):
            if current_tf is None:
                continue # 还没有创建幻灯片，忽略游离内容
                
            text = re.sub(r'^(-\s|\*\s|\d+\.\s)', '', line)
            
            # 简易去除 markdown 加粗符号用于显示
            clean_text = text.replace('**', '')
            
            p = current_tf.add_paragraph()
            p.text = clean_text
            p.level = 0
            p.font.name = 'Microsoft YaHei'
            p.font.size = Pt(24)
            p.font.color.rgb = text_color
            
        # 处理子列表
        elif line.startswith('  - ') or line.startswith('  * '):
            if current_tf is None:
                continue
            text = line.strip()[2:]
            clean_text = text.replace('**', '')
            p = current_tf.add_paragraph()
            p.text = clean_text
            p.level = 1
            p.font.name = 'Microsoft YaHei'
            p.font.size = Pt(20)
            
        # 普通正文 (在 PPT 中也当做 Bullet 处理，或者如果太长则截断)
        else:
            if current_tf is None:
                continue
            # 去除引用符号
            if line.startswith('> '):
                line = line[2:]
            
            clean_text = line.replace('**', '')
            p = current_tf.add_paragraph()
            p.text = clean_text
            p.level = 0
            p.font.name = 'Microsoft YaHei'
            p.font.size = Pt(22)

    prs.save(output_path)
    print(f"✅ PPT 演示文稿生成成功: {output_path}")

if __name__ == "__main__":
    sample_md = """
## 1. 项目架构概述
- **前端技术栈**：Jetpack Compose
- **核心模式**：MVI 架构设计
  - 单向数据流 (UDF)
  - 零重组优化 (Zero-Recomposition)

## 2. 智能体云端协同
- 挂载火山引擎 HiAgent
- 支持动态 Python 脚本生成
- 支持长期记忆沙盒 (Long-term Memory)

## 3. 未来展望
> 我们将继续优化端云渲染，冲击极客天花板。
    """
    generate_ppt_from_markdown("南工破晓答辩大纲", sample_md, "test_output.pptx")