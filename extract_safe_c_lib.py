import os
import shutil

def extract_safe_c_lib():
    src_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    dest_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库_非课程安全版"
    
    if os.path.exists(dest_dir):
        shutil.rmtree(dest_dir)
    os.makedirs(dest_dir)
    
    # 课程与考试相关敏感词黑名单（为了安全起见，尽可能涵盖所有科目和考试词汇）
    course_keywords = [
        '微积分', '高数', '高等数学', '线性代数', '线代', '物理', 
        '史纲', '近现代史', '近代史', '程序设计', 'c语言', 'python', 
        '化学', '生物', '思政', '习概', '马克思', '电路', '电子学', 
        '数电', '模电', '计导', '计算思维', '代数', '英语', '真题', 
        '试卷', '期末', '期中', '复习', '答案', '作业', '实验', '测试', 
        '小测', '考前', '力学', '电磁', '静电场', '运动和力', '机械振动',
        '机械波', '相对论', '刚体', '流体', '训练题'
    ]
    
    # 明确排查那些已经分类为课程资料的文件夹
    course_folders = [
        "1_历年真题与试卷", 
        "2_复习提纲与总结", 
        "3_作业与实验参考", 
        "4_课件与教案资料"
    ]
    
    copied_files = []
    
    print("开始从准备区提取非课程的安全子集...")
    
    for root, _, files in os.walk(src_dir):
        # 1. 如果属于前四个明确的课程文件夹，直接跳过整个文件夹的文件
        folder_name = os.path.basename(root)
        if any(cf in root for cf in course_folders):
            continue
            
        for file in files:
            file_lower = file.lower()
            
            # 2. 检查文件名是否包含任何学科/考试词汇（双保险）
            if any(kw in file_lower for kw in course_keywords):
                continue
                
            # 3. 剩下的文件，视为安全（如培养方案、VI标识、保研规定、琐事等）
            src_path = os.path.join(root, file)
            
            # 保持同样的子目录结构
            rel_path = os.path.relpath(root, src_dir)
            dest_sub_dir = os.path.join(dest_dir, rel_path)
            os.makedirs(dest_sub_dir, exist_ok=True)
            
            dest_path = os.path.join(dest_sub_dir, file)
            shutil.copy2(src_path, dest_path)
            copied_files.append(file)
            
    print(f"\n提取完成！共安全复制了 {len(copied_files)} 个纯行政/经验/规章类的非课程文件。")
    print(f"安全子集已存放至：{dest_dir}")
    print("\n保留的文件样例：")
    for f in copied_files[:15]:
        print(f"  - {f}".encode('gbk', 'replace').decode('gbk'))
        
if __name__ == '__main__':
    extract_safe_c_lib()
