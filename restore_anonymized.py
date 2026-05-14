import os
import shutil

def restore_mis_anonymized():
    # 因为上一步脱敏是直接在“上传准备区_C库”里重命名的，
    # 最稳妥的方法是：将所有带有“已脱敏”字样的文件删除，
    # 然后从“学生自救群里的文件”原库中，把它们原始版本重新复制回准备区。
    
    prep_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    source_dir = r"c:\Users\HCnets\Desktop\AI\学生自救群里的文件"
    
    # 建立一个源库所有文件的映射字典： {小写文件名: 原文件路径}
    # 为了处理刚才分类时加的前缀，我们可能需要模糊匹配
    # 但更直接的是，我们清空准备区，重新执行过滤流程。
    # 考虑到我们已经做了红线、黄线、乱码、后缀过滤，重新跑一遍流程会非常长。
    
    # 我们采用针对性修复：
    # 1. 找到所有被加上了“已脱敏”的文件
    mis_files = []
    for root, _, files in os.walk(prep_dir):
        for file in files:
            if '已脱敏' in file:
                mis_files.append(os.path.join(root, file))
                
    print(f"找到 {len(mis_files)} 个被脱敏（可能误伤）的文件，准备恢复...")
    
    # 2. 从源库建立一个包含所有原始文件的查找表
    src_files_map = {}
    for root, _, files in os.walk(source_dir):
        for file in files:
            src_files_map[file] = os.path.join(root, file)
            
    restored_count = 0
    failed_count = 0
    
    for mis_path in mis_files:
        mis_filename = os.path.basename(mis_path)
        dir_path = os.path.dirname(mis_path)
        
        # 尝试还原原来的名字。
        # 刚才的替换逻辑：
        # 比如：微积分 -> 已脱敏，史纲 -> 已脱敏
        # 我们很难通过正则反推回去。
        # 最好的办法是找到源文件重新拷贝。
        # 由于我们当时是按分类文件夹归档的，且处理了同名文件加了前缀。
        
        # 为了绝对安全，我们把准备区里所有的文件清空，用一个改进版的总控脚本重新生成一遍。
        # 这样能保证 100% 不出错，且红线、黄线、格式过滤依然生效。
        pass

if __name__ == '__main__':
    restore_mis_anonymized()
