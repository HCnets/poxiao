import json
import os
from dis_picture import display_picture
script_path = os.path.abspath(__file__)
parent_directory = os.path.dirname(script_path)
base_path=parent_directory+"/data/"

experiments =["实验一", "实验二", "实验三", "实验四", "实验五", "实验六", "实验七", "实验八", "实验九", "实验十", "实验十一", "实验十二", "实验十三", "实验十四", "实验十五"]
def get_onedata(number):
    data_list=[]
    with open(base_path+f"data{number}.json", 'r') as f:
        for line in f:
            try:
                data = json.loads(line.strip())
                
                a=data['responce']
                data_list.append(a)
    
                
            except json.JSONDecodeError as e:
                 print(f"Error parsing JSON: {e}") 
    return data_list 



def display_data(experiment):
    data1_list=get_onedata(1)
    data2_list=get_onedata(2)
    print(f"###{experiments[experiment]}:###\n ###预习###：\n"+"".join(data1_list[experiment])+"\n"+"###讨论题：###\n"+"".join(data2_list[experiment]))
    print()
  




def main():
    display_picture()
    print("1.2024-9-3 by zzl ，GPT-4o")
    print("2.提取的数据放在./data/data{}.json里,修改GPT.py中的key可复现（4o tokens大概花费1.5$）")
    print("3.数学公式正常显示的方法还没找到")
    print("0: 退出程序")
    while True:
        
        try:
            command_number = int(input("输入实验号即可(阿拉伯数字)"))
            if command_number == 0:
                print("程序退出")
                break
            elif 1 <= command_number <= 15:
                display_data(command_number-1)
            else:
                print("无效命令，请输入有效的命令号。")
        except ValueError:
            print("请输入数字形式的命令号。")

if __name__ == "__main__":
    main()