# -*- coding: utf-8 -*-
import os
import openai
import json
from question import get_question1,get_question2
from data import get_data

os.environ["http_proxy"] = "http://127.0.0.1:7890"
os.environ["https_proxy"] = "http://127.0.0.1:7890"
script_path = os.path.abspath(__file__)
parent_directory = os.path.dirname(script_path)
base_path=parent_directory+"/data/"
experiments =["实验一", "实验二", "实验三", "实验四", "实验五", "实验六", "实验七", "实验八", "实验九", "实验十", "实验十一", "实验十二", "实验十三", "实验十四", "实验十五"]

base_path=parent_directory+"/data/"
openai.api_key = 'sk-proj-ky7szbrpEKmT-Y3Wn_5nONUCMjAzge53XZAu26fnljD7_-9FgoEa9FsULT3BlbkFJrKp7ZXMPKvAm4H163ZGMiObe_HkrIRadmtNR02BNI80C14xeGjB9qbcNBFUDJaSELyywHfA_MA'
# This API key is only for demo, please use your own API key
prompt_style = "VISPROG"

# You can choose different prompt here
# visual_programm_prompt: VISPROG style prompt
# full_prompt_i2a: VISPROG + ViperGPT style prompt


def get_responce(data, question,prompt_content):
    user_content = "讨论题：\n" + question + "\n" + "资料：" + data
    #print(user_content)
    messages = [{"role": "system", "content": f"你是一个有用的助手，我将给你提供一些物理实验的资料，你将帮我完成物理实验的{prompt_content}"+"回答格式为：\n 问题1: {}\n 回答1:{}\n 问题2:{} \n 回答2:{}\n 注意：画图请省略"}]                   
        
    messages.append({"role": "user", "content": user_content})
        # the response could be incomplete, so we need to run it multiple times
   
    response = openai.chat.completions.create(
            model="gpt-4o",
            messages=messages,
            temperature=0.99,
            max_tokens=1024,
            n=1,
            
        )


    result = response.choices[0].message.content
    print(response.choices[0].message.content)

    return result

def save1 (i,data,question,responce):
    data={"name":experiments[i],"question":question,"responce":responce,"data":data}
    with open(base_path+"data1.json", 'a') as fp:
        json.dump(data, fp)
        fp.write('\n')  # 每次保存数据后换行

def save2 (i,data,question,responce):
    data={"name":experiments[i],"question":question,"responce":responce,"data":data}
    with open(base_path+"data2.json", 'a') as fp:
        json.dump(data, fp)
        fp.write('\n')  # 每次保存数据后换行

data=get_data()
question1=get_question1()
question2=get_question2()
for i in range(14):
    data_txt="".join(data[i])
    question1_txt="".join(question1[i])
    question2_txt="".join(question2[i])
    response1=get_responce(data_txt,question1_txt,"预习部分")
    response2=get_responce(data_txt,question2_txt,"讨论题")
    save1(i,data_txt,question1_txt,response1)
    save2(i,data_txt,question1_txt,response2)



