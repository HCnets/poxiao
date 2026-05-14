import os
import shutil

def recover_zips_and_exes():
    input_dir = r"c:\Users\HCnets\Desktop\AI\学生自救群里的文件"
    isolation_dir = r"c:\Users\HCnets\Desktop\AI\C库隔离区_压缩包与可执行文件"
    
    os.makedirs(isolation_dir, exist_ok=True)
    
    # 我们要找回的后缀
    target_exts = {'.zip', '.exe', '.apk', '.msi', '.dmg', '.iso', '.bat', '.sh'}
    recovered_count = 0
    
    for root, _, files in os.walk(input_dir):
        for file in files:
            ext = os.path.splitext(file.lower())[1]
            if ext in target_exts:
                # 复制到隔离区
                src_path = os.path.join(root, file)
                dest_path = os.path.join(isolation_dir, file)
                
                # 避免同名覆盖
                if os.path.exists(dest_path):
                    prefix = os.path.basename(root)
                    dest_path = os.path.join(isolation_dir, f"{prefix}_{file}")
                    
                try:
                    shutil.copy2(src_path, dest_path)
                    recovered_count += 1
                except Exception as e:
                    print(f"恢复失败: {src_path}, {e}")
                    
    print(f"成功从原素材库找回并移出了 {recovered_count} 个压缩包和可执行文件！")
    print(f"存放路径：{isolation_dir}")

if __name__ == '__main__':
    recover_zips_and_exes()
