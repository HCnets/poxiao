import os
import shutil
import re

def is_garbled(text):
    # 启发式规则判断乱码
    # 1. 包含大量不可打印字符或特殊符号（非中英文、数字、常见标点）
    # 在刚才解压日志中看到的乱码如：?╖?σ?│, Φ?òσì╖, ∩╝êτ╛?uτ?ê∩╝?
    # 我们匹配常见的乱码字符集
    garbled_pattern = re.compile(r'[\u2500-\u257F\u0370-\u03FF\u03B1-\u03C9\u222B\u2211\u221E\u220F\u2210\u2206\u2207\u2208\u2209\u220B\u220C\u2229\u222A\u222B\u222C\u222D\u222E\u222F\u2230\u2231\u2232\u2233\u2500-\u257F\u25A0-\u25FF\u2600-\u26FF\u2700-\u27BF\u2800-\u28FF\u2900-\u297F\u2B00-\u2BFF\u2C60-\u2C7F\u2E00-\u2E7F\u3000-\u303F\u3100-\u312F\u3130-\u318F\u3190-\u319F\u31A0-\u31BF\u31C0-\u31EF\u31F0-\u31FF\u3200-\u32FF\u3300-\u33FF\u3400-\u34DF\u4DC0-\u4DFF\uA4D0-\uA4FF\uA800-\uA82F\uA830-\uA83F\uA840-\uA87F\uA880-\uA8DF\uA8E0-\uA8FF\uA900-\uA92F\uA930-\uA95F\uA960-\uA97F\uA980-\uA9DF\uA9E0-\uA9FF\uAA00-\uAA5F\uAA60-\uAA7F\uAA80-\uAADF\uAAE0-\uAAFF\uAB00-\uAB2F\uAB30-\uAB6F\uAB70-\uABBF\uABC0-\uABFF\uFB00-\uFB4F\uFB50-\uFDFF\uFE00-\uFE0F\uFE10-\uFE1F\uFE20-\uFE2F\uFE30-\uFE4F\uFE50-\uFE6F\uFE70-\uFEFF\uFF00-\uFFEF\uFFF0-\uFFFF\u00A1-\u00FF\u0100-\u017F\u0180-\u024F\u0250-\u02AF\u02B0-\u02FF\u0300-\u036F\u1DC0-\u1DFF\u1E00-\u1EFF\u1F00-\u1FFF\u2000-\u206F\u2070-\u209F\u20A0-\u20CF\u20D0-\u20FF\u2100-\u214F\u2150-\u218F\u2190-\u21FF\u2200-\u22FF\u2300-\u23FF\u2400-\u243F\u2440-\u245F\u2460-\u24FF\u2A00-\u2AFF\u2C00-\u2C5F\u2C80-\u2CFF\u2D00-\u2D2F\u2D30-\u2D7F\u2D80-\u2DDF\u2DE0-\u2DFF\u2E80-\u2EFF\u2F00-\u2FDF\u2FF0-\u2FFF\uA000-\uA014\uA015-\uA48C\uA490-\uA4C6\uFB00-\uFB06\uFB13-\uFB17\uFB1D-\uFB28\uFB2A-\uFB36\uFB38-\uFB3C\uFB3E\uFB40-\uFB41\uFB43-\uFB44\uFB46-\uFB4F\uFB50-\uFBB1\uFBD3-\uFD3D\uFD50-\uFD8F\uFD92-\uFDC7\uFDF0-\uFDFD\uFE70-\uFE74\uFE76-\uFEFC]')
    
    # 查找特定乱码特征，例如制表符组合，特殊西文扩展等
    # 刚才日志中出现的如： ∩╝ê, Φ?ò, τ???íê, ╕?╡╚╩
    bad_chars = ['∩', '╝', 'ê', 'Φ', 'ò', 'τ', 'í', '╕', '╡', '╚', '╩', '╤', '╞', '┌', '─', '╘', '╠', 'Γ', '╜', '┤', '╒', '┬', '╫', '╙', 'δ', '┐', '╖', 'σ', '│', '╢', '■', '╥', '╗', '╦', '─', '╬', 'σ', '┤', '╖', 'ó', '╞', '≈']
    
    for char in bad_chars:
        if char in text:
            return True
            
    # 如果含有大量连续的问号也视为乱码
    if '???' in text:
        return True

    return False

def check_and_isolate_garbled_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    isolation_dir = r"c:\Users\HCnets\Desktop\AI\C库隔离区_乱码文件"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    os.makedirs(isolation_dir, exist_ok=True)
    
    garbled_count = 0
    garbled_files = []

    print("开始扫描 C库准备区 中的乱码文件...")

    for root, _, files in os.walk(input_dir):
        for file in files:
            if is_garbled(file):
                garbled_files.append((root, file))

    if not garbled_files:
        print("扫描完成：C库中未发现乱码文件。")
        return

    print(f"发现 {len(garbled_files)} 个疑似乱码的文件，正在将其移至隔离区...")

    for root, file in garbled_files:
        src_path = os.path.join(root, file)
        dest_path = os.path.join(isolation_dir, file)
        
        # 避免同名覆盖
        if os.path.exists(dest_path):
            prefix = os.path.basename(root)
            dest_path = os.path.join(isolation_dir, f"{prefix}_{file}")
            
        try:
            shutil.move(src_path, dest_path)
            garbled_count += 1
            print(f"已隔离乱码文件: {file}".encode('gbk', 'replace').decode('gbk'))
        except Exception as e:
            print(f"移动失败: {src_path}".encode('gbk', 'replace').decode('gbk'), e)

    print(f"\n清理完成！")
    print(f"共隔离了 {garbled_count} 个乱码文件。")
    print(f"乱码文件存放于：{isolation_dir}")

if __name__ == '__main__':
    check_and_isolate_garbled_files()
