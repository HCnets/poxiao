import os

def clean_system_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    # 需要直接删除的无用系统文件或隐藏文件特征
    system_file_names = {'.ds_store', 'thumbs.db', 'desktop.ini'}
    
    removed_count = 0

    print("开始清理 macOS/Windows 产生的无用系统隐藏文件...")

    for root, _, files in os.walk(input_dir):
        for file in files:
            filename_lower = file.lower()
            
            # 检查是否是 .DS_Store 或其他系统文件
            # 有时解压后可能会带上前缀，比如 "xxx_.DS_Store"，所以用 endswith 或 in 判断
            if any(sys_file in filename_lower for sys_file in system_file_names):
                file_path = os.path.join(root, file)
                try:
                    os.remove(file_path)
                    removed_count += 1
                    print(f"已删除系统隐藏文件: {file_path}")
                except Exception as e:
                    print(f"无法删除文件 {file_path}: {e}")

    print(f"\n清理完成！共删除了 {removed_count} 个系统隐藏文件。")

if __name__ == '__main__':
    clean_system_files()
