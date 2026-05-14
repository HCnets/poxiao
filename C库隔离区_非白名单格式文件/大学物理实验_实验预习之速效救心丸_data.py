import PyPDF2
import re
import os

experiments =["实验一", "实验二", "实验三", "实验四", "实验五", "实验六", "实验七", "实验八", "实验九", "实验十", "实验十一", "实验十二", "实验十三", "实验十四", "实验十五"]
script_path = os.path.abspath(__file__)
parent_directory = os.path.dirname(script_path)
base_path=parent_directory+"/data/"
experiments_with_pages=[]
def get_pdf_page_count(pdf_reader):
    # 获取 PDF 文件的总页数
    return len(pdf_reader.pages)

def find_lines_with_character(pdf_reader, target_char):
    lines_with_char = []
    # 获取总页数
    total_pages = get_pdf_page_count(pdf_reader)
    #print(f"Total pages: {total_pages}")

    for page_number in range(total_pages):
        page = pdf_reader.pages[page_number]
        page_text = page.extract_text()

        # 按行拆分页面文本
        lines = page_text.splitlines()

        for line_number, line in enumerate(lines):
            # 检查行文本中是否包含目标字符
            if target_char in line:
                lines_with_char.append((page_number, line_number, line))
                return lines_with_char    
           
    print("no found")  
    

def extract_numbers_from_column(column):  
    match = re.search(r'\d+', column)
    if match:
        # 将找到的数字串转换为整数
        page_number = int(match.group())
        return page_number
    return None  # 如果没有找到数字，返回None

def split_pdf_by_pages(input_pdf_path, output_pdf_base_path, start_page,end_page):
    # 打开 PDF 文件
    with open(input_pdf_path, "rb") as pdf_file:
        pdf_reader = PyPDF2.PdfReader(pdf_file)
        total_pages = len(pdf_reader.pages)

        print(f"Total pages in the original PDF: {total_pages}") 
        # 添加页到新的PDF文件
        pdf_writer = PyPDF2.PdfWriter()
        for page_number in range(start_page, end_page):
            pdf_writer.add_page(pdf_reader.pages[page_number])
        
        # 保存分割后的PDF文件
        output_pdf_path =base_path+ f"{output_pdf_base_path}.pdf"
        with open(output_pdf_path, "wb") as output_pdf_file:
            pdf_writer.write(output_pdf_file)
        
        print(f"Saved: {output_pdf_path}")


def split():
    with open(parent_directory+"\data1.pdf", "rb") as pdf_file:
        pdf_reader = PyPDF2.PdfReader(pdf_file)
        
        for experiment in experiments:
          print(experiment)
          lines_char = find_lines_with_character(pdf_reader, experiment)
          for page, line_num, line_text in lines_char:
             print(f"Page {page}, Line {line_num}: {line_text}")
             origin_page=extract_numbers_from_column(line_text)
             print(origin_page)
             experiments_with_pages.append({"name": experiment, "origin_page":origin_page+1})
    
    print(experiments_with_pages)
    for i, experiment in enumerate(experiments_with_pages):
        if i != len(experiments_with_pages) - 1:  # 如果不是最后一个实验
            split_pdf_by_pages(
                parent_directory+"\data1.pdf",
                experiment["name"],
                experiment["origin_page"],
                experiments_with_pages[i + 1]["origin_page"] - 1
            )
        else:  # 最后一个实验
            split_pdf_by_pages(
                parent_directory+"\data1.pdf",
                experiment["name"],
                experiment["origin_page"],
                len(pdf_reader.pages)
            )

def get_data():
    answer=[]
    for experiment in experiments:
        file_path = base_path + f"{experiment}.pdf"
        print(f"Processing file: {file_path}")

        try:
            with open(file_path, "rb") as pdf_file:
                pdf_reader = PyPDF2.PdfReader(pdf_file)

                # 获取总页数
                total_pages = get_pdf_page_count(pdf_reader)
                all_cleaned_text = []  # 用于存储所有页面的清理文本

                for page_number in range(total_pages):
                    page = pdf_reader.pages[page_number]
                    page_text = page.extract_text() or ""  # 防止 NoneType 错误

                    # 按行拆分页面文本并清理
                    lines = page_text.splitlines()
                

                    cleaned_lines = [line.strip() for line in lines if line.strip() and len(line.strip()) >= 9]
                    
                    #将清理后的行合并为一个文本块
                    cleaned_txt = "\n".join(cleaned_lines)
                    all_cleaned_text.append(cleaned_txt)  # 添加到所有文本列表
                answer.append(all_cleaned_text)
                
        except Exception as e:
            print(f"An error occurred while processing {file_path}: {e}")
    #print(answer[13])
    return answer
#get_data()