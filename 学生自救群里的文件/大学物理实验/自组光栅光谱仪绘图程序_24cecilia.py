import pandas as pd
import matplotlib.pyplot as plt

plt.rcParams['font.sans-serif'] = ['Microsoft YaHei']

# 请去掉 CSV 文件中的表头,将标定后的 CSV 文件改名为 spectrum，同时新建一个文件夹，将该 python 程序与 CSV 文件放置在同一文件夹中
df = pd.read_csv("spectrum.csv", header=None)
df.columns = ["wavelength", "intensity"]

# 作图
plt.figure(figsize=(10, 6))
plt.plot(df["wavelength"], df["intensity"], color='deepskyblue', linewidth=1.5)

# 设置标题和坐标轴
plt.title("泵灯光谱图", fontsize=14)

plt.xlabel("波长λ/nm", fontsize=12)

plt.ylabel("相对强度", fontsize=12)

# 网格
plt.grid(True, linestyle="--", alpha=0.6)

# 显示图像
plt.show()
