import os
import shutil
import zipfile
import tempfile

def clean_and_extract_c_lib():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    # 定义要直接删除的不支持文件后缀
    unsupported_extensions = {'.apk', '.exe', '.msi', '.dmg', '.iso', '.bat', '.sh'}
    
    removed_files = 0
    extracted_zips = 0

    print("开始清理不支持的文件和解压压缩包...")

    # 使用列表存储需要处理的 zip 文件，避免在遍历时修改目录结构导致问题
    zip_files_to_process = []

    for root, _, files in os.walk(input_dir):
        for file in files:
            file_path = os.path.join(root, file)
            filename_lower = file.lower()
            ext = os.path.splitext(filename_lower)[1]
            
            # 1. 删除不支持的文件
            if ext in unsupported_extensions:
                try:
                    os.remove(file_path)
                    removed_files += 1
                    print(f"已删除不支持的文件: {file_path}")
                except Exception as e:
                    print(f"无法删除文件 {file_path}: {e}")
            
            # 2. 收集 zip 文件准备解压
            elif ext == '.zip':
                zip_files_to_process.append(file_path)

    # 3. 处理 zip 文件解压
    for zip_path in zip_files_to_process:
        try:
            # 创建一个临时目录用于解压
            with tempfile.TemporaryDirectory() as temp_dir:
                # 尝试使用密码解压（密码为哈工大校训首字母小写：ggzzdqcx）
                pwd = b'ggzzdqcx'
                try:
                    with zipfile.ZipFile(zip_path, 'r') as zip_ref:
                        zip_ref.extractall(temp_dir, pwd=pwd)
                except RuntimeError as e:
                    if 'password' in str(e).lower() or 'bad password' in str(e).lower():
                        print(f"密码错误或未提供密码，跳过: {zip_path}")
                        continue
                    else:
                        raise e
                
                # 获取 zip 文件所在目录和不带后缀的名称
                zip_dir = os.path.dirname(zip_path)
                zip_basename = os.path.splitext(os.path.basename(zip_path))[0]
                
                # 将临时目录中的文件移动到原 zip 文件所在的目录
                for temp_root, _, temp_files in os.walk(temp_dir):
                    for temp_file in temp_files:
                        temp_file_path = os.path.join(temp_root, temp_file)
                        # 为了避免重名，将原 zip 文件名作为前缀
                        new_filename = f"{zip_basename}_{temp_file}"
                        new_file_path = os.path.join(zip_dir, new_filename)
                        
                        # 移动并重命名文件
                        try:
                            shutil.move(temp_file_path, new_file_path)
                            # 使用 encode/decode 处理可能的特殊字符打印问题
                            print(f"已解压并重命名: {new_file_path}".encode('gbk', 'replace').decode('gbk'))
                        except Exception as e:
                            print(f"移动文件 {temp_file_path} 时出错: {e}")
            
            # 解压完成后删除原 zip 文件
            os.remove(zip_path)
            extracted_zips += 1
            print(f"已处理压缩包: {zip_path}")
            
        except Exception as e:
            print(f"处理压缩包 {zip_path} 时出错: {e}")

    print("\n清理和解压完成！")
    print(f"共删除了 {removed_files} 个不支持的文件 (apk, exe 等)。")
    print(f"共解压了 {extracted_zips} 个 zip 压缩包。")

if __name__ == '__main__':
    clean_and_extract_c_lib()
