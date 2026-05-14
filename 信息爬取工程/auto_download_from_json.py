
#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
自动化课程文档下载器
从 course_ids.json 文件读取课程ID并批量下载.doc文档
"""

import os
import json
import sys
from urllib.parse import urlencode
from urllib.request import Request, build_opener, HTTPCookieProcessor
from http.cookiejar import CookieJar
import http.cookiejar

CATEGORY_RULES = [
    ('数学', ['数学', '高等数学', '线性代数', '微积分', '数理统计', '概率', '复变', '数学分析', '数分', '高等代数', '高代', '离散数学', '代数']),
    ('物理', ['物理', '大学物理', '力学', '电磁学', '热学', '光学', '原子', '量子']),
    ('计算机', ['计算机', '程序', '软件', '算法', '数据结构', '人工智能', 'AI', '机器学习', '深度学习', '网络', '操作系统', '编译', '数据库', '信息', '计算']),
    ('化学', ['化学', '无机', '有机', '分析', '物化', '材料', '化工']),
    ('生物', ['生物', '生命', '医学', '医药']),
    ('英语', ['英语', '英文', '商务', '翻译', '听力', '口语', '阅读']),
    ('体育', ['体育', '运动', '健身', '游泳', '球']),
    ('政治', ['政治', '思政', '马克思', '毛泽东', '邓小平', '理论', '思想', '纲要', '近代史']),
    ('经济', ['经济', '金融', '会计', '财务', '管理', '市场', '营销']),
    ('法律', ['法律', '法学', '法治', '宪法', '民法', '刑法']),
    ('能源', ['能源', '动力', '工程热', '热力', '锅炉']),
    ('机械', ['机械', '设计', '制造', '工程图', '制图']),
    ('电子', ['电子', '电路', '信号', '通信', '微电子']),
    ('人文', ['文学', '历史', '哲学', '艺术', '音乐', '美术', '文化', '国学']),
    ('其他', [])
]

def get_category(course_name):
    """根据课程名称获取分类"""
    course_name_lower = course_name.lower()
    for category, keywords in CATEGORY_RULES:
        if category == '其他':
            return category
        for keyword in keywords:
            if keyword.lower() in course_name_lower:
                return category
    return '其他'


class AutoCourseDocCrawler:
    def __init__(self, cookies_file='cookies.json', course_ids_file='course_ids.json'):
        self.script_dir = os.path.dirname(os.path.abspath(__file__))
        self.cookies_file = os.path.join(self.script_dir, cookies_file)
        self.course_ids_file = os.path.join(self.script_dir, course_ids_file)
        self.cookie_jar = None
        self.base_url = 'https://jw.hitsz.edu.cn'
        self.download_dir = os.path.join(self.script_dir, 'downloads')
        
        if not os.path.exists(self.download_dir):
            os.makedirs(self.download_dir)
    
    def load_cookies(self):
        """从JSON文件加载cookies"""
        self.cookie_jar = CookieJar()
        try:
            with open(self.cookies_file, 'r', encoding='utf-8') as f:
                cookies_data = json.load(f)
            
            if isinstance(cookies_data, list):
                for cookie in cookies_data:
                    if 'name' in cookie and 'value' in cookie:
                        c = http.cookiejar.Cookie(
                            version=0,
                            name=cookie['name'],
                            value=cookie['value'],
                            port=None,
                            port_specified=False,
                            domain=cookie.get('domain', '.hitsz.edu.cn'),
                            domain_specified=True,
                            domain_initial_dot=False,
                            path=cookie.get('path', '/'),
                            path_specified=True,
                            secure=cookie.get('secure', False),
                            expires=cookie.get('expirationDate', None),
                            discard=False,
                            comment=None,
                            comment_url=None,
                            rest={},
                            rfc2109=False
                        )
                        self.cookie_jar.set_cookie(c)
            
            print(f"[OK] 成功加载 {len(self.cookie_jar)} 个 cookies")
            return True
            
        except FileNotFoundError:
            print(f"[ERROR] 找不到 cookies 文件: {self.cookies_file}")
            print("请先按照使用说明获取浏览器 cookies")
            return False
        except Exception as e:
            print(f"[ERROR] 加载 cookies 失败: {e}")
            return False
    
    def load_course_ids(self):
        """从多个JSON文件或单个文件中合并加载课程ID列表"""
        all_courses = []
        
        # 查找当前目录下所有符合 course_ids*.json 模式的文件
        import glob
        import os
        json_files = glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'course_ids*.json'))
        
        if not json_files:
            print(f"[ERROR] 找不到任何课程ID文件 (匹配模式: course_ids*.json)")
            print("请先使用浏览器控制台脚本收集课程ID")
            return []
            
        print(f"[INFO] 找到 {len(json_files)} 个数据源文件，开始合并解析...")
        
        for file_path in json_files:
            try:
                with open(file_path, 'r', encoding='utf-8') as f:
                    data = json.load(f)
                
                if isinstance(data, dict) and 'courses' in data:
                    courses = data['courses']
                    all_courses.extend(courses)
                    print(f"  - {file_path}: 成功加载 {len(courses)} 个课程ID")
                elif isinstance(data, list):
                    all_courses.extend(data)
                    print(f"  - {file_path}: 成功加载 {len(data)} 个课程ID")
                else:
                    print(f"  - [WARNING] {file_path} 格式不正确，已跳过")
                    
            except Exception as e:
                print(f"  - [ERROR] 解析 {file_path} 失败: {e}")
        
        # 根据 kcid 去重，防止跨学期爬取到完全相同的重复任务
        unique_courses = []
        seen_kcids = set()
        for course in all_courses:
            kcid = course.get('kcid')
            if kcid and kcid not in seen_kcids:
                seen_kcids.add(kcid)
                unique_courses.append(course)
                
        print(f"[OK] 合并并去重完毕，共准备处理 {len(unique_courses)} 个独立课程")
        return unique_courses
    
    def make_request(self, url, method='GET', data=None, content_type='application/x-www-form-urlencoded'):
        """发送HTTP请求"""
        headers = {
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Safari/537.36 Edg/146.0.0.0',
            'Accept': '*/*',
            'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8,en-GB;q=0.7,en-US;q=0.6',
            'Connection': 'keep-alive',
            'Origin': self.base_url,
            'Referer': f'{self.base_url}/Xsxk/query/1',
            'RoleCode': '01',
            'X-Requested-With': 'XMLHttpRequest',
            'Content-Type': content_type
        }
        
        opener = build_opener(HTTPCookieProcessor(self.cookie_jar))
        
        try:
            request = Request(url, headers=headers)
            
            if method == 'POST' and data:
                request.data = data.encode('utf-8')
            
            with opener.open(request, timeout=30) as response:
                content = response.read()
                try:
                    return content.decode('utf-8', errors='ignore')
                except:
                    return content.decode('gbk', errors='ignore')
                    
        except Exception as e:
            print(f"[ERROR] 请求失败: {url}")
            print(f"错误: {e}")
            return None
    
    def get_course_detail(self, kcid, kcsqid='', rwh=''):
        """获取课程详情"""
        url = f'{self.base_url}/kck/kcxxwh/xsckViewByxk'
        data = f'kcid={kcid}&kcsqid={kcsqid}&rwh={rwh}'
        
        print(f"\n[INFO] 获取课程详情: kcid={kcid}")
        response = self.make_request(url, method='POST', data=data)
        
        if response:
            try:
                return json.loads(response)
            except Exception as e:
                print(f"[WARNING] JSON解析失败: {e}")
        return None
    
    def download_course_intro(self, sname, fname, category='其他', term_folder='未知学期'):
        """下载课程简介文档"""
        params = {
            'sname': sname,
            'fname': fname
        }
        url = f'{self.base_url}/kck/kcxxwh/downkcjjFj?{urlencode(params)}'
        
        print(f"[INFO] 下载文档: {fname} (学期: {term_folder}, 分类: {category})")
        
        headers = {
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Safari/537.36 Edg/146.0.0.0',
            'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7',
            'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8,en-GB;q=0.7,en-US;q=0.6',
            'Connection': 'keep-alive',
            'Referer': f'{self.base_url}/Xsxk/query/1',
            'Sec-Fetch-Dest': 'iframe',
            'Sec-Fetch-Mode': 'navigate',
            'Sec-Fetch-Site': 'same-origin',
            'Upgrade-Insecure-Requests': '1'
        }
        
        opener = build_opener(HTTPCookieProcessor(self.cookie_jar))
        
        try:
            request = Request(url, headers=headers)
            with opener.open(request, timeout=30) as response:
                content = response.read()
                
                if len(content) < 1000 and b'<!DOCTYPE html>' in content[:1000]:
                    print(f"[WARNING] 下载到的可能是HTML页面（未登录或认证失败）")
                    return False
                
                safe_filename = fname.replace('/', '_').replace('\\', '_')
                base_name, ext = os.path.splitext(safe_filename)
                
                # 按照 学期 -> 分类 的层级结构创建文件夹
                term_dir = os.path.join(self.download_dir, term_folder)
                category_dir = os.path.join(term_dir, category)
                if not os.path.exists(category_dir):
                    os.makedirs(category_dir)
                
                save_path = os.path.join(category_dir, safe_filename)
                
                # 如果文件已经存在，直接跳过，不覆盖，不下载
                if os.path.exists(save_path):
                    print(f"[SKIP] 文件已存在，跳过下载: {save_path}")
                    return True
                
                # 下载逻辑
                with open(save_path, 'wb') as f:
                    f.write(content)
                
                print(f"[OK] 下载成功: {save_path} ({len(content)} 字节)")
                return True
                
        except Exception as e:
            print(f"[ERROR] 下载失败: {fname}")
            print(f"错误: {e}")
            return False
    
    def process_course(self, course):
        """处理单个课程"""
        kcid = course.get('kcid')
        kcsqid = course.get('kcsqid', '')
        rwh = course.get('rwh', '')
        kcmc = course.get('kcmc', '未知课程')
        kcdm = course.get('kcdm', '未知代码')
        
        # 尝试从 rwh (任务号) 中提取学期信息，例如 "2025-2026-2-0900951102-001" -> "2025-2026-2"
        term_folder = '未知学期'
        if rwh:
            parts = rwh.split('-')
            if len(parts) >= 3:
                term_folder = f"{parts[0]}-{parts[1]}学年第{parts[2]}学期"
        
        category = get_category(kcmc)
        
        print(f"\n{'=' * 60}")
        print(f"处理课程: {kcmc} ({kcdm}) [学期: {term_folder}] [分类: {category}]")
        print(f"{'=' * 60}")
        
        course_detail = self.get_course_detail(kcid, kcsqid, rwh)
        
        if not course_detail or course_detail.get('code') != 200:
            print(f"[ERROR] 获取课程详情失败")
            return 0
        
        content = course_detail.get('content', {})
        kcxxbgb = content.get('kcxxbgbEntity', {})
        
        kcmc_detail = kcxxbgb.get('kcmc', kcmc)
        kcdm_detail = kcxxbgb.get('kcdm', kcdm)
        print(f"[INFO] 课程详情: {kcmc_detail} ({kcdm_detail})")
        
        download_count = 0
        
        kcjjsname = kcxxbgb.get('kcjjsname')
        kcjjfname = kcxxbgb.get('kcjjfname')
        
        if kcjjsname and kcjjfname:
            if self.download_course_intro(kcjjsname, kcjjfname, category, term_folder):
                download_count += 1
        else:
            print(f"[INFO] 该课程没有可下载的文档")
        
        return download_count
    
    def run(self):
        """运行爬虫"""
        print("=" * 70)
        print("自动化课程文档批量下载器")
        print("=" * 70)
        
        import glob
        import os
        if not glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'course_ids*.json')):
            print(f"\n[ERROR] 找不到任何课程ID文件 (如 course_ids.json, course_ids_fall.json 等)")
            print("\n使用步骤：")
            print("1. 在浏览器中登录教务系统并进入选课页面")
            print("2. 打开开发者工具（F12），切换到Console标签")
            print("3. 复制 auto_collect_course_ids.js 的内容并粘贴到控制台执行")
            print("4. 将生成的 JSON 数据保存为 course_ids.json")
            print("5. 确保 cookies.json 文件存在（从浏览器导出）")
            print("6. 再次运行本脚本")
            return
        
        course_list = self.load_course_ids()
        if not course_list:
            return
        
        if not self.load_cookies():
            return
        
        print(f"\n开始处理 {len(course_list)} 个课程...")
        
        total_downloaded = 0
        success_count = 0
        skip_count = 0
        
        for i, course in enumerate(course_list, 1):
            print(f"\n[进度] {i}/{len(course_list)}")
            try:
                count = self.process_course(course)
                if count > 0:
                    total_downloaded += count
                    success_count += 1
                else:
                    skip_count += 1
            except Exception as e:
                print(f"[ERROR] 处理课程时出错: {e}")
                import traceback
                traceback.print_exc()
        
        print("\n" + "=" * 70)
        print(f"下载完成！")
        print(f"  - 总课程数: {len(course_list)}")
        print(f"  - 成功: {success_count}")
        print(f"  - 无文档: {skip_count}")
        print(f"  - 下载文档数: {total_downloaded}")
        print(f"  - 保存位置: {os.path.abspath(self.download_dir)}")
        print("=" * 70)


def main():
    crawler = AutoCourseDocCrawler()
    crawler.run()


if __name__ == "__main__":
    main()
