import os
import shutil

def enforce_strict_whitelist():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    isolation_dir = r"c:\Users\HCnets\Desktop\AI\C库隔离区_非白名单格式文件"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    os.makedirs(isolation_dir, exist_ok=True)
    
    # 用户指定的严格白名单（转换为小写）
    whitelist_exts = {
        '.doc', '.docx', '.html', '.htm', '.txt', 
        '.pdf', '.png', '.jpg', '.jpeg', '.ppt', 
        '.pptx', '.json', '.md', '.csv', '.xls', '.xlsx'
    }
    
    removed_count = 0
    removed_files = []

    print(f"开始执行严格白名单过滤...")
    print(f"允许的格式: {', '.join(whitelist_exts)}\n")

    for root, dirs, files in os.walk(input_dir, topdown=False):
        for file in files:
            file_lower = file.lower()
            ext = os.path.splitext(file_lower)[1]
            
            # 严格检查：如果扩展名不在白名单中，就移出
            if ext not in whitelist_exts:
                src_path = os.path.join(root, file)
                dest_path = os.path.join(isolation_dir, file)
                
                # 避免同名覆盖
                if os.path.exists(dest_path):
                    prefix = os.path.basename(root)
                    dest_path = os.path.join(isolation_dir, f"{prefix}_{file}")
                    
                try:
                    shutil.move(src_path, dest_path)
                    removed_count += 1
                    removed_files.append((ext, file))
                except Exception as e:
                    print(f"移动失败: {src_path}".encode('gbk', 'replace').decode('gbk'), e)

        # 顺手清理因移走文件而变空的文件夹
        if not os.listdir(root):
            try:
                os.rmdir(root)
            except:
                pass

    print(f"\n清理完成！")
    print(f"共移出了 {removed_count} 个不符合白名单格式的文件。")
    print(f"这些文件已被安全转移至：{isolation_dir}")
    
    # 统计一下移出了哪些奇怪的格式
    if removed_files:
        print("\n移出的格式统计:")
        ext_counts = {}
        for ext, _ in removed_files:
            ext_counts[ext] = ext_counts.get(ext, 0) + 1
        
        for ext, count in ext_counts.items():
            print(f"  {ext if ext else '(无后缀)'}: {count} 个")

if __name__ == '__main__':
    enforce_strict_whitelist()
