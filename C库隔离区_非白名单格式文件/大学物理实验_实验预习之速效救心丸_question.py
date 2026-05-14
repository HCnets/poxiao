import docx
import re
import os
#experiment_data ={"question":question,"answer":answer}
experiments =["实验1", "实验2", "实验3", "实验4", "实验5", "实验6", "实验7", "实验8", "实验9", "实验10", "实验11", "实验12", "实验13", "实验14", "实验15"]
script_path = os.path.abspath(__file__)
parent_directory = os.path.dirname(script_path)
base_path=parent_directory+"/data/"

def complete_filename(directory, filename):
    # 定义文件名的特征，比如以某种模式命名
    pattern = r'^(实验\d+)(.*)(\.docx)$'  # 例如：实验1_数据.pdf

    # 检查目录下所有文件
    for file in os.listdir(directory):
        match = re.match(pattern, file)
        if match:
            base_name, additional_info, ext = match.groups()
            if base_name == filename:  # 如果基础名称匹配
                # 生成新的完整文件名
                completed_filename = f"{base_name}{additional_info}{ext}"
                return completed_filename
    return None

def find_lines_with_character(doc, target_char):
    lines_with_char = []

    # 遍历文档的每一段
    for para_num, para in enumerate(doc.paragraphs):
        line_text = para.text
        #print(line_text)
        # 检查段落文本中是否包含目标字符
        if target_char in line_text :
            if not "预习成绩" in line_text:
               lines_with_char.append((para_num, line_text))  # 添加段落号和文本
               return lines_with_char
    if not lines_with_char:
        print(f"{target_char}No found")
        
    

def extract_data_from_line(doc, para_num,dead_num):
    # 提取从指定段落开始的所有文本
    if para_num < len(doc.paragraphs):
        return [para.text for para in doc.paragraphs[para_num:dead_num]]
    return []

def get_docx_paragraph_count(doc):
    # 获取 .docx 文件的总段落数
    return len(doc.paragraphs)


def search_question2_in_docx(file_path,target_char1):
    
    # 打开 .docx 文件
    doc = docx.Document(file_path)
    # 查找包含目标字符的段落
    matching_lines1 = find_lines_with_character(doc, target_char1)
    
    quesion_lines=extract_data_from_line(doc, matching_lines1[0][0]+1,get_docx_paragraph_count(doc))
    cleaned_data_lines = [line for line in quesion_lines if line]  # 过滤掉空行
    combined_text = "\n".join(cleaned_data_lines)  # 用换行符连
    return combined_text

def search_question1_in_docx(file_path,target_char1, target_char2):
    
    # 打开 .docx 文件
    doc = docx.Document(file_path)
    # 查找包含目标字符的段落
    matching_lines1 = find_lines_with_character(doc, target_char1)
    matching_lines2 = find_lines_with_character(doc, target_char2)
    quesion_lines=extract_data_from_line(doc, matching_lines1[0][0]+1,matching_lines2[0][0])
    cleaned_data_lines = [line for line in quesion_lines if line]  # 过滤掉空行
    combined_text = "\n".join(cleaned_data_lines)  # 用换行符连
    return combined_text

def get_question1():
    quesions=[]
    target_char1="预习"
    target_char2="数据"
    for experiment in experiments:
       filename=complete_filename(base_path,experiment)
       file_path=base_path+filename
       print(file_path)
       # 使用示例
       
       # 调用函数进行搜索
       quesion=search_question1_in_docx(file_path,target_char1,target_char2)
       quesions.append(quesion)
       print(quesions)
    return quesions

def get_question2():
    quesions=[]
    target_char1="讨论"

    for experiment in experiments:
       filename=complete_filename(base_path,experiment)
       file_path=base_path+filename
       print(file_path)
       # 使用示例
       
       # 调用函数进行搜索
       quesion=search_question2_in_docx(file_path,target_char1)
       quesions.append(quesion)
       print(quesions)
    return quesions

