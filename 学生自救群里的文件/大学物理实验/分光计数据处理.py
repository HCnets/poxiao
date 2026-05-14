import math
import numpy as np


def atr(angle_str: str):
    # 分割字符串，获取度数和分数
    degrees, minutes = map(float, angle_str.split())

    # 将度数和分数转换为总度数
    total_degrees = degrees + minutes / 60

    # 将总度数转换为弧度
    radians = math.radians(total_degrees)

    return radians


def atrl(angles_str: str):
    # 分割字符串，获取多个角度值
    angle_list = angles_str.split(',')

    # 转换每个角度值为弧度
    radians_list = [atr(angle) for angle in angle_list]

    return radians_list


def rta(radian: float):
    # 将弧度转换为度数
    degrees = math.degrees(radian)

    # 分解度数为整数部分和小数部分
    int_degrees = int(degrees)
    minutes = (degrees - int_degrees) * 60

    # 保留整数分钟
    int_minutes = int(minutes)

    # 构造结果字符串
    result_str = f"{int_degrees} {int_minutes}"

    return result_str


# 免责声明：代码仅供参考，数据异常概不负责
# 以下数据仅供参考，请替换为实际值

# 表1 用衍射光栅测定光的波长实验数据
# 注意横向填写，313˚40ʹ写成313 40或者313.5 10都可以，不要误删逗号
data_1 = [
    "313.5 10, 323.0 14, 333.0 6, 314.0 16, 324.0 19, 334.5 27, 314.0 18, 324.0 27, 335.0 0",
    "133.0 15, 145.0 19, 153.0 12, 134.0 18, 144.0 26, 154.5 29, 134.0 20, 145.0 0, 155.0 0",
    "294.0 15, 284.5 16, 273.5 22, 294.0 12, 283.5 2, 271.5 19, 294.0 11, 283.5 0, 271.5 17",
    "114.5 21, 104.5 20, 93.5 26, 114.0 15, 103.5 5, 91.5 25, 114.0 14, 103.5 2, 91.5 21",
]

# 表2 测三棱镜材料折射率实验数据
data_2 = [
    "269.5 17, 89.5 20, 329.5 13, 149.5 20",
    "280.0 22, 100.0 26, 226.0 22, 46.0 25",
]

d = 1 / 300 / 1000
k = np.array([1, 2, 3, 1, 2, 3, 1, 2, 3])
theta = [np.array(atrl(data_1[i])) for i in range(4)]
phi = ((theta[0] - theta[2]) + (theta[1] - theta[3])) / 4
data_2_1, data_2_2 = atrl(data_2[0]), atrl(data_2[1])
A = (abs(data_2_1[2] - data_2_1[0]) + abs(data_2_1[3] - data_2_1[1])) / 2
B = (abs(data_2_2[2] - data_2_2[0]) + abs(data_2_2[3] - data_2_2[1])) / 2

# 打开下面的注释计算对应数据

# 一、计算ψk (rad)
# for i in phi:
#     print(f"{i:.04f}")

# 二、计算波长
# for i in d * np.sin(phi) / k * 1e9:
#     print(f"{i:.02f}")

# 三、计算角色散率Dk (1/mm)
# for i in (k / d / np.cos(phi) * 1e-3)[3:]:
#     print(f"{i:.02f}")

# 四、计算三棱镜顶角
# print(rta(A))

# 五、计算三棱镜材料最小偏向角
# print(rta(B))

# 六、计算三棱镜材料折射率
# print(f"{np.sin((A + B) / 2) / np.sin(A / 2):.02f}")
