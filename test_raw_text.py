import os
import fitz
from docx import Document

download_dir = 'c:/Users/HCnets/Desktop/AI/信息爬取工程/downloads'

def get_raw_text(file_path):
    text = ''
    try:
        if file_path.endswith('.pdf'):
            doc = fitz.open(file_path)
            for page in doc:
                text += page.get_text()
        elif file_path.endswith('.docx'):
            doc = Document(file_path)
            text = '\n'.join([p.text for p in doc.paragraphs])
            for table in doc.tables:
                for row in table.rows:
                    text += " ".join([c.text for c in row.cells]) + "\n"
    except Exception:
        pass
    return text

files = []
for root, _, fs in os.walk(download_dir):
    for f in fs:
        if f.endswith('.pdf') or f.endswith('.docx'):
            files.append(os.path.join(root, f))

stats = {'total': 0, 'has_target': 0, 'has_exam': 0, 'has_book': 0, 'has_content': 0}

for f in files:
    raw_text = get_raw_text(f)
    if not raw_text.strip(): continue
    stats['total'] += 1
    
    if '目标' in raw_text or '要求' in raw_text: stats['has_target'] += 1
    if '考核' in raw_text or '成绩' in raw_text: stats['has_exam'] += 1
    if '教材' in raw_text or '参考' in raw_text: stats['has_book'] += 1
    if '内容' in raw_text or '安排' in raw_text: stats['has_content'] += 1

print('--- 原始文本全盘扫描结果 ---')
print(f"有效文件总数: {stats['total']}")
print(f"包含'目标/要求'关键字的文件数: {stats['has_target']}")
print(f"包含'内容/安排'关键字的文件数: {stats['has_content']}")
print(f"包含'考核/成绩'关键字的文件数: {stats['has_exam']}")
print(f"包含'教材/参考'关键字的文件数: {stats['has_book']}")

print("\n--- Let's look at one file that HAS '考核' but was missed ---")
for f in files:
    raw_text = get_raw_text(f)
    if '考核' in raw_text and '教材' in raw_text:
        print(f"File: {f}")
        print(raw_text[:1500])
        break
