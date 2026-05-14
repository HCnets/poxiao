% 读取Excel表格数据
data = xlsread('data.xlsx');

% 将数据分 为五组
numGroups = 5;
groupSize = size(data, 1) / numGroups;

% 初始化存储平均值的数组
d_avg = zeros(numGroups, 1);

% 计算每组的d的平均值
for i = 1:numGroups
    startIndex = (i - 1) * groupSize + 1;
    endIndex = i * groupSize;
    
    % 提取每组的x1和x2数据
    x1 = data(startIndex:endIndex, 1);
    x2 = data(startIndex:endIndex, 2);
    
    % 计算每组的d
    d = abs(x1 - x2);
    
    % 计算每组的d的平均值
    d_avg(i) = mean(d);
end

% 读取Excel表格数据
data2 = xlsread('data2.xlsx');

% 提取t和温度数据
t_values = data2(:, 1); % 第一列为t值
temperature = data2(:, 2); % 第二列为温度

% 给定的常数值
rho = 7.80e3;
rho_o = 0.95e3;
g = 9.78;
D = 2e-2;

% 初始化存储η值的数组
eta_values = zeros(length(t_values), 1);

% 循环计算每个温度下的η值
for i = 1:length(t_values)
    t = t_values(i);
    
    % 计算d_i（使用之前的d_avg数组）
    d_i = d_avg;
    
    % 使用公式计算η值
    eta = ((rho - rho_o) * g * t *(d_i * 1e-3).^2) ./ (18 * 0.20 * (1 + 2.4 * (d_i * 1e-3) / D));
    
    % 存储η值到对应位置
    eta_values(i) = mean(eta); % 计算每组的d的平均值
end

% 创建平滑曲线
smoothed_eta = smooth(temperature, eta_values, 0.1, 'rloess');

% 绘制平滑曲线
plot(temperature, smoothed_eta, 'b-');
xlabel('温度');
ylabel('\eta');
title('\eta 和温度关系图');