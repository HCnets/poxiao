import os
import glob
import json
import re
import fitz  # PyMuPDF
from docx import Document

def extract_text_from_pdf(pdf_path):
    text = ""
    try:
        doc = fitz.open(pdf_path)
        for page in doc:
            text += page.get_text()
    except Exception as e:
        print(f"Error reading PDF {pdf_path}: {e}")
    return text

def extract_text_from_docx(docx_path):
    text = ""
    try:
        doc = Document(docx_path)
        for para in doc.paragraphs:
            text += para.text + "\n"
    except Exception as e:
        print(f"Error reading DOCX {docx_path}: {e}")
    return text

def parse_course_syllabi():
    syllabi_dir = r"c:\Users\HCnets\Desktop\AI\信息爬取工程\downloads"
    output_file = r"c:\Users\HCnets\Desktop\AI\课程大纲清洗库.md"
    
    files = glob.glob(os.path.join(syllabi_dir, "**", "*.*"), recursive=True)
    
    with open(output_file, 'w', encoding='utf-8') as f:
        f.write("# 哈尔滨工业大学（深圳）课程大纲库\n\n")
        f.write("> 此文档由破晓自动生成，包含各专业核心课程的学分、学时与考核方式。\n\n")
        
        for file in files:
            if file.endswith('.pdf'):
                content = extract_text_from_pdf(file)
            elif file.endswith('.docx'):
                content = extract_text_from_docx(file)
            else:
                continue
                
            if not content.strip():
                continue
                
            filename = os.path.basename(file)
            # Try to extract course name and code from filename
            # E.g., AACR1002_《敦煌艺术赏析》课程简介202510.pdf
            match = re.search(r'([A-Z0-9]+)_.*?《(.*?)》', filename)
            course_code = match.group(1) if match else "未知代码"
            course_name = match.group(2) if match else filename.replace('.pdf', '').replace('.docx', '')
            
            # Extract basic info using simple regex (can be improved based on actual document structure)
            credit_match = re.search(r'学分[：:]\s*([\d.]+)', content)
            credit = credit_match.group(1) if credit_match else "未知"
            
            hours_match = re.search(r'学时[：:]\s*(\d+)', content)
            hours = hours_match.group(1) if hours_match else "未知"
            
            f.write(f"## {course_name} ({course_code})\n")
            f.write(f"- **学分**: {credit}\n")
            f.write(f"- **学时**: {hours}\n")
            f.write(f"- **源文件**: {filename}\n")
            f.write(f"- **内容摘要**:\n")
            
            # Just take the first 300 characters as a summary to avoid bloated files
            # In a real scenario, we'd look for specific sections like "课程简介" or "考核方式"
            clean_content = re.sub(r'\s+', ' ', content[:300]).strip()
            f.write(f"  {clean_content}...\n\n")
            
            print(f"Processed: {filename}")

if __name__ == "__main__":
    parse_course_syllabi()
