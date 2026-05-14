import os
import re
import fitz
from docx import Document

def clean_pdf_text(text):
    """粘合被 PDF 物理排版打断的半句话，并强化章节标题"""
    # 1. 把“行尾不是标点符号”的换行去掉，粘合长句
    text = re.sub(r'(?<![。！？；：:.,;!?])\n(?!\s*(?:第[一二三四五六七八九十百]+[章条部节]|一、|二、|三、|四、|五、|六、|七、|八、|九、|十、|\d+\.))', '', text)
    
    # 2. 强化章节标题 (第一章, 第一条, 一、等)，加上 Markdown 的 ### 标签
    text = re.sub(r'^\s*(第[一二三四五六七八九十百]+[章条部节][\s、])', r'\n### \1', text, flags=re.MULTILINE)
    text = re.sub(r'^\s*([一二三四五六七八九十]+、)', r'\n#### \1', text, flags=re.MULTILINE)
    
    # 3. 清理多余空行
    text = re.sub(r'\n{3,}', '\n\n', text)
    return text

def extract_text_from_pdf(pdf_path):
    text = ""
    try:
        doc = fitz.open(pdf_path)
        for page in doc:
            text += page.get_text()
    except Exception:
        pass
    return clean_pdf_text(text)

def extract_text_from_docx(docx_path):
    text = ""
    try:
        doc = Document(docx_path)
        # 提取段落
        for para in doc.paragraphs:
            p_text = para.text.strip()
            if not p_text:
                continue
                
            # 强化章节标题
            if re.match(r'^(第[一二三四五六七八九十百]+[章条部节][\s、])', p_text):
                text += f"\n### {p_text}\n\n"
            elif re.match(r'^([一二三四五六七八九十]+、)', p_text):
                text += f"\n#### {p_text}\n\n"
            else:
                text += p_text + "\n\n"
                
        # 提取表格并加上标准的 Markdown 表头分隔线
        for table in doc.tables:
            text += "\n"
            is_first_row = True
            for row in table.rows:
                row_data = [cell.text.strip().replace('\n', ' ') for cell in row.cells]
                # 简单过滤空行
                if not any(row_data):
                    continue
                    
                text += "| " + " | ".join(row_data) + " |\n"
                
                # 如果是第一行，补上表头分隔线 |---|---|
                if is_first_row:
                    text += "|" + "|".join(["---"] * len(row_data)) + "|\n"
                    is_first_row = False
            text += "\n"
            
    except Exception:
        pass
        
    # 清理多余空行
    text = re.sub(r'\n{3,}', '\n\n', text)
    return text

def build_rules_kb():
    input_dir = r"c:\Users\HCnets\Desktop\AI\官方年级群里的文件"
    output_file = r"c:\Users\HCnets\Desktop\AI\哈工大深圳_学生手册与规章制度_Clean.md"
    
    files = []
    for root, _, fs in os.walk(input_dir):
        for f in fs:
            if f.lower().endswith(('.pdf', '.docx', '.doc')):
                files.append(os.path.join(root, f))
                
    print(f"Found {len(files)} potential documents.")
    
    with open(output_file, 'w', encoding='utf-8') as f:
        f.write("# 哈尔滨工业大学（深圳）学生手册与规章制度知识库\n\n")
        f.write("> 本知识库汇集了官方年级群内的各类通知、规章制度、综测细则、办理指引等行政文件。用于大模型解答学生关于校园生活、评优评奖、保研综测等方面的咨询。\n\n")
        
        success_count = 0
        for file in files:
            filename = os.path.basename(file)
            ext = filename.split('.')[-1].lower()
            
            content = ""
            if ext == 'pdf':
                content = extract_text_from_pdf(file)
            elif ext in ['docx', 'doc']:
                content = extract_text_from_docx(file)
            
            if not content.strip():
                continue
            
            f.write(f"## {filename}\n\n")
            f.write(f"{content.strip()}\n\n")
            f.write("---\n\n")
            success_count += 1
            
    print(f"Successfully processed {success_count} files into {output_file}")

if __name__ == '__main__':
    build_rules_kb()