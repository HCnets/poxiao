import os
import re

def is_likely_name_or_id(part):
    # 1. 匹配常见的学号（哈工深学号通常为 20、21、22 等开头的 9 位或 10 位纯数字，或者含有字母的本硕博学号）
    # 例如：200110101, 22B903001, 1190000000 等等
    # 为了保险，任何长度大于等于 8 位的连续数字/带字母数字序列都嫌疑很大
    if re.match(r'^20\d{7,10}$', part) or re.match(r'^\d{8,12}$', part) or re.match(r'^\d{2}[A-Za-z]\d{6,8}$', part):
        return True
        
    # 2. 匹配可能的人名
    # 特征：2-3 个汉字组成，且在刚才的排查中，经常有如下划线或括号包裹
    # 这里我们只脱敏那些非常典型的孤立出来的 2-4 个汉字片段（不含专业词汇）
    # 但为了防止误伤“物理”、“期末”等正常词汇，我们尽量用常见的百家姓起头，或者结合特定上下文（比如连着学号）
    # 由于纯正则容易误伤，我们先针对包含“姓名”或“学号”周围的模式，以及拼音名
    
    # 匹配英文拼音名 (比如 ZhangSan, LiSi) 
    # 或者特定的百家姓+1-2字 (粗略匹配)
    common_surnames = '赵钱孙李周吴郑王冯陈褚卫蒋沈韩杨朱秦尤许何吕施张孔曹严华金魏陶姜戚谢邹喻柏水窦章云苏潘葛奚范彭郎鲁韦昌马苗凤花方俞任袁柳酆鲍史唐费廉岑薛雷贺倪汤滕殷罗毕郝邬安常乐于时傅皮卞齐康伍余元卜顾孟平黄和穆萧尹姚邵湛汪祁毛禹狄米贝明臧计伏成戴谈宋茅庞熊纪舒屈项祝董梁杜阮蓝闵席季麻强贾路娄危江童颜郭梅盛林刁钟徐邱骆高夏蔡田樊胡凌霍虞万支柯昝管卢莫经房裘缪干解应宗丁宣贲邓郁单杭洪包诸左石崔吉钮龚程嵇邢滑裴陆荣翁荀羊於惠甄曲家封芮羿储靳汲邴糜松井段富巫乌焦巴弓牧隗山谷车侯宓蓬全郗班仰秋仲伊宫宁仇栾暴甘钭厉戎祖武符刘景詹束龙叶幸司韶郜黎蓟薄印宿白怀蒲邰从鄂索咸籍赖卓蔺屠蒙池乔阴鬱胥能苍双闻莘党翟谭贡劳逄姬申扶堵冉宰郦雍卻璩桑桂濮牛寿通边扈燕冀郏浦尚农温别庄晏柴瞿阎充慕连茹习宦艾鱼容向古易慎戈廖庾终暨居衡步都耿满弘匡国文寇广禄阙东欧殳沃利蔚越夔隆师巩厍聂晁勾敖融冷訾辛阚那简饶空曾毋沙乜养鞠须丰巢关蒯相查后荆红游竺权逯盖益桓公万俟司马上官欧阳夏侯诸葛闻人东方赫连皇甫尉迟公羊澹台公冶宗政濮阳淳于单于太叔申屠公孙仲孙轩辕令狐钟离宇文长孙慕容鲜卑闾丘司徒司空丌官司寇伋督子车颛孙端木巫马公西漆雕乐正壤驷公良拓跋夹谷宰父谷梁晋楚闫法汝鄢涂钦段干百里东郭南门呼延归海羊舌微生岳帅缑亢况郈有琴梁丘左丘东门西门商牟佘佴伯赏南宫墨哈谯笪年爱阳佟第五言福'
    
    if len(part) in [2, 3, 4] and all('\u4e00' <= c <= '\u9fff' for c in part):
        if part[0] in common_surnames:
            # 过滤掉一些常见的非人名词语
            whitelist_words = ['期中', '期末', '实验', '作业', '答案', '重点', '复习', '提纲', '指南', '经验', '速成', '笔记', '真题', '试卷', '大纲', '课件', '讲义', '教程', '教材', '指导', '报告', '代码', '源码', '大作业', '项目', '总结']
            if any(w in part for w in whitelist_words):
                return False
            return True
            
    return False

def anonymize_files():
    input_dir = r"c:\Users\HCnets\Desktop\AI\上传准备区_C库"
    
    if not os.path.exists(input_dir):
        print(f"找不到目录：{input_dir}")
        return

    renamed_count = 0
    
    print("开始扫描并脱敏文件名中的学号和人名...")

    # 我们通过分割文件名来寻找特征片段
    for root, _, files in os.walk(input_dir):
        for file in files:
            name, ext = os.path.splitext(file)
            
            # 用常见的连接符分割：下划线、空格、减号
            parts = re.split(r'[_\s\-()（）【】\[\]]+', name)
            
            new_name = name
            modified = False
            
            for part in parts:
                if not part: continue
                
                # 检查是否包含明确的 "学号xxxx" 或 "姓名xxx" 结构
                if re.search(r'学号[:：]?\s*\d{8,12}', new_name):
                    new_name = re.sub(r'学号[:：]?\s*\d{8,12}', '学号_已脱敏', new_name)
                    modified = True
                if re.search(r'姓名[:：]?\s*[\u4e00-\u9fa5]{2,4}', new_name):
                    new_name = re.sub(r'姓名[:：]?\s*[\u4e00-\u9fa5]{2,4}', '姓名_已脱敏', new_name)
                    modified = True
                
                # 检查独立片段是否是学号或人名
                if is_likely_name_or_id(part):
                    new_name = new_name.replace(part, '已脱敏')
                    modified = True
            
            # 特定针对刚才在解压中看到的带有拼音名字的，例如 cecilia
            if re.search(r'[a-zA-Z]{5,}', new_name):
                # 如果包含非专业英文的拼音词汇，简单替换
                # 这里比较危险，可能会误伤专业词汇，我们保守一点，只替换确定的个人标记
                pass
            
            # 处理刚才日志里看到的 cecilia
            if 'cecilia' in new_name.lower():
                new_name = re.sub(r'(?i)cecilia', '已脱敏', new_name)
                modified = True
            
            # 清理可能产生的多余符号
            if modified:
                # 确保脱敏后名字干净
                new_name = new_name.replace('已脱敏已脱敏', '已脱敏')
                new_file = new_name + ext
                
                src_path = os.path.join(root, file)
                dest_path = os.path.join(root, new_file)
                
                # 如果重命名后名字冲突，加上自增编号
                if os.path.exists(dest_path) and src_path != dest_path:
                    counter = 1
                    while os.path.exists(dest_path):
                        new_file = f"{new_name}_{counter}{ext}"
                        dest_path = os.path.join(root, new_file)
                        counter += 1
                
                try:
                    os.rename(src_path, dest_path)
                    renamed_count += 1
                    print(f"原名: {file}".encode('gbk', 'replace').decode('gbk'))
                    print(f" -> 脱敏: {new_file}".encode('gbk', 'replace').decode('gbk'))
                except Exception as e:
                    print(f"重命名失败 {file}: {e}".encode('gbk', 'replace').decode('gbk'))

    print(f"\n脱敏完成！共移除了 {renamed_count} 个文件中的个人信息。")

if __name__ == '__main__':
    anonymize_files()
