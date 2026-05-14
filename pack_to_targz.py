import os
import tarfile

def create_tar_gz(source_dir, output_filename):
    print(f"开始打包: {source_dir} -> {output_filename}")
    with tarfile.open(output_filename, "w:gz") as tar:
        for root, _, files in os.walk(source_dir):
            for file in files:
                file_path = os.path.join(root, file)
                # 保持相对路径结构
                arcname = os.path.relpath(file_path, source_dir)
                tar.add(file_path, arcname=arcname)
    print(f"打包成功: {output_filename}")

def pack_all():
    base_dir = r"c:\Users\HCnets\Desktop\AI"
    
    # 1. 打包 B 库的 OCR 原文件
    b_ocr_dir = os.path.join(base_dir, "上传准备区_需平台OCR解析的原文件")
    if os.path.exists(b_ocr_dir):
        create_tar_gz(b_ocr_dir, os.path.join(base_dir, "B库_行政规章OCR原文件.tar.gz"))
        
    # 2. 打包 C 库的分类文件夹
    c_base_dir = os.path.join(base_dir, "上传准备区_C库")
    if os.path.exists(c_base_dir):
        for folder_name in os.listdir(c_base_dir):
            folder_path = os.path.join(c_base_dir, folder_name)
            if os.path.isdir(folder_path):
                out_name = os.path.join(base_dir, f"C库_{folder_name}.tar.gz")
                create_tar_gz(folder_path, out_name)

if __name__ == "__main__":
    pack_all()