import os
import glob
import re
import fitz
from docx import Document

def extract_text_from_pdf(pdf_path):
    text = ""
    try:
        doc = fitz.open(pdf_path)
        for page in doc:
            text += page.get_text()
    except Exception:
        pass
    return text

def extract_text_from_docx(docx_path):
    text = ""
    try:
        doc = Document(docx_path)
        for para in doc.paragraphs:
            if para.text.strip():
                text += para.text.strip() + "\n"
        for table in doc.tables:
            for row in table.rows:
                row_data = [cell.text.strip() for cell in row.cells if cell.text and cell.text.strip()]
                if row_data:
                    text += " | ".join(row_data) + "\n"
    except Exception:
        pass
    return text

def parse_curriculums():
    curriculum_dir = r"c:\Users\HCnets\Desktop\AI\培养方案保研综测"
    files = glob.glob(os.path.join(curriculum_dir, "*培养方案*.pdf")) + \
            glob.glob(os.path.join(curriculum_dir, "*培养方案*.doc*"))

    curriculum_data = {}
    for file in files:
        filename = os.path.basename(file)
        match = re.search(r'(.*?专业)本科生培养方案', filename)
        if not match:
            match = re.search(r'-(.*?)本科生培养方案', filename)
            if not match:
                match = re.search(r'(.*?专业)培养方案', filename)
        major_name = match.group(1).replace('-', '') if match else filename.split('.')[0]

        content = extract_text_from_pdf(file) if file.endswith('.pdf') else extract_text_from_docx(file)
        courses = []
        if file.endswith('.pdf'):
            lines = content.split('\n')
            for i in range(len(lines)):
                line = lines[i].strip()
                if re.match(r'^[A-Z]{3,4}\d{4}[A-Z]?$', line):
                    course_info = line
                    for j in range(1, 5):
                        if i + j < len(lines):
                            next_line = lines[i + j].strip()
                            if next_line and not re.match(r'^[A-Z]{3,4}\d{4}[A-Z]?$', next_line):
                                course_info += " | " + next_line
                                if re.match(r'^\d+\.\d+$', next_line):
                                    break
                    courses.append(course_info)
        else:
            for line in content.split('\n'):
                if " | " in line and re.search(r'[A-Z]{3,4}\d{4}[A-Z]?', line):
                    courses.append(line.strip())
        curriculum_data[major_name] = courses
    return curriculum_data

def extract_field(text, keywords):
    """Finds the first matching keyword and extracts text until the next major heading."""
    # We allow optional spaces before the next heading.
    pattern = r'(?:' + '|'.join(keywords) + r')\s*(?:：|:)?\s*(.*?)(?=\n\s*(?:[一二三四五六七八九十][、．.\)]|[A-Z]\.|课程简介|教学目标|课程目标|教学内容|课程内容|教学安排|主要内容|教学方式|考核方式|成绩评定|参考教材|参考书|推荐阅读|教材|大纲执笔人|撰写人|审核人|$))'
    match = re.search(pattern, text, re.IGNORECASE | re.DOTALL)
    if match:
        extracted = match.group(1).strip()
        # If it's too short, it might just be empty or caught the header itself.
        if len(extracted) > 5:
            return re.sub(r'\s+', ' ', extracted)
    return None

def build_knowledge_base():
    curriculum_data = parse_curriculums()
    syllabi_dir = r"c:\Users\HCnets\Desktop\AI\信息爬取工程\downloads"
    files = glob.glob(os.path.join(syllabi_dir, "**", "*.*"), recursive=True)
    output_file = r"c:\Users\HCnets\Desktop\AI\哈工大深圳_培养方案与课程库_Clean.md"

    with open(output_file, 'w', encoding='utf-8') as f:
        f.write("# 哈尔滨工业大学（深圳）本科生培养方案与课程大纲知识库\n\n")
        f.write("## 第一部分：各专业培养方案与课程映射\n\n")
        for major, courses in curriculum_data.items():
            f.write(f"### {major}\n")
            if courses:
                seen = set()
                for course in courses[:50]:
                    clean_course = re.sub(r'\s+', ' ', course)
                    if clean_course not in seen:
                        f.write(f"- {clean_course}\n")
                        seen.add(clean_course)
            else:
                f.write("（课程列表解析提取中）\n")
            f.write("\n")

        f.write("---\n\n## 第二部分：详细课程大纲库\n\n")
        success_count = 0
        for file in files:
            if not (file.endswith('.pdf') or file.endswith('.docx')): continue
            content = extract_text_from_pdf(file) if file.endswith('.pdf') else extract_text_from_docx(file)
            if not content.strip(): continue

            filename = os.path.basename(file)
            match = re.search(r'([A-Z0-9]+)_.*?《(.*?)》', filename)
            course_code = match.group(1) if match else (re.search(r'[A-Z]{3,4}\d{4}[A-Z]?', content).group(0) if re.search(r'[A-Z]{3,4}\d{4}[A-Z]?', content) else "未知代码")
            course_name = match.group(2) if match else filename.replace('.pdf', '').replace('.docx', '').split('_')[-1]

            credit_match = re.search(r'(?:学分|Credit[s]?)\s*[：:\(（\s]*([\d.]+)', content, re.IGNORECASE) or re.search(r'([\d.]+)\s*学分', content)
            credit = credit_match.group(1) if credit_match else "未知"
            hours_match = re.search(r'(?:总学时|学时|Hours)\s*[：:\(（\s]*(\d+)', content, re.IGNORECASE)
            hours = hours_match.group(1) if hours_match else "未知"

            # Use dotall extraction
            summary = extract_field(content, ['课程简介', '内容简介', '课程描述', 'Course Introduction', 'Description'])
            if not summary or len(summary) < 10:
                summary = re.sub(r'\s+', ' ', content[:300]).strip() + "..."
            
            target_text = extract_field(content, ['教学目标', '课程目标', 'Course Objectives', '目标']) or "原大纲未提供独立教学目标"
            content_text = extract_field(content, ['教学内容及要求', '教学内容', '课程内容', '教学安排', '主要内容', 'Course Content']) or "原大纲未提供具体教学安排"
            book_text = extract_field(content, ['教材', '参考书', '推荐阅读', 'Textbook', 'Reference', '教学用书']) or "原大纲未指定参考教材"
            exam_text = extract_field(content, ['考核方式', '考核方法', '成绩评定', 'Assessment', '考核标准', '成绩考核']) or "原大纲未提供考核方式"

            # clean up noise
            summary = re.sub(r'(?:撰写人|审核人|日期|Author|Reviewer|Date)[\s：:]+[^\n。]*[。]?', '', summary, flags=re.IGNORECASE).strip()

            # truncate
            target_text = target_text[:500] + '...' if len(target_text) > 500 else target_text
            content_text = content_text[:800] + '...' if len(content_text) > 800 else content_text
            book_text = book_text[:300] + '...' if len(book_text) > 300 else book_text
            exam_text = exam_text[:300] + '...' if len(exam_text) > 300 else exam_text

            f.write(f"### 课程：{course_name} (代码: {course_code})\n")
            f.write(f"- **学分**: {credit} | **学时**: {hours}\n")
            f.write(f"- **课程简介**: {summary}\n")
            f.write(f"- **教学目标**: {target_text}\n")
            f.write(f"- **教学安排**: {content_text}\n")
            f.write(f"- **考核方式**: {exam_text}\n")
            f.write(f"- **参考教材**: {book_text}\n\n")
            success_count += 1

if __name__ == "__main__":
    build_knowledge_base()