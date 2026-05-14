% 读取Excel表格数据
data = xlsread('data.xlsx');

% 将数据分为五组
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

% 给定的常数值及其不确定度（假定为0）
rho = 7.80e3;
rho_o = 0.95e3;
g = 9.78;
D = 2e-2;

% 读取Excel表格数据
data2 = xlsread('data2.xlsx');

% 提取t和温度数据
t_values = data2(:, 1); % 第一列为t值（单位：s）
temperature = data2(:, 2); % 第二列为温度

% 时间的不确定度（单位：s）
delta_t = 0.2;

% d_i 的不确定度
delta_d_i = 0.01; % 假设不确定度为 0.01

% 初始化存储η值的数组
eta_values = zeros(length(t_values), 1);

% 初始化存储相对不确定度的数组
relative_delta_eta_values = zeros(length(t_values), 1);

% 循环计算每个温度下的η值和相对不确定度
for i = 1:length(t_values)
    t = t_values(i);
    
    % 计算d_i（使用之前的d_avg数组）
    d_i = d_avg(i); % 使用对应于温度的d_i
    
    % 考虑d_i的不确定度
    d_i_upper = d_i + delta_d_i;
    d_i_lower = d_i - delta_d_i;
    
    % 使用公式计算η值的上下限
    eta_upper = ((rho - rho_o) * g * (t + delta_t) * (d_i_upper*1e-3)^2) / (18 * 0.2 * (1 + 2.4 * (d_i_upper*1e-3) / D));
    eta_lower = ((rho - rho_o) * g * (t - delta_t) * (d_i_lower*1e-3)^2) / (18 * 0.2 * (1 + 2.4 * (d_i_lower*1e-3) / D));
    
    % 存储η值到对应位置
    eta_values(i) = (eta_upper + eta_lower) / 2; % 计算上下限的均值
    
    % 计算相对不确定度（考虑 t 变量的不确定度）
    relative_delta_eta = abs((eta_upper - eta_lower) / ((eta_upper + eta_lower) / 2));
    
    % 存储相对不确定度到对应位置
    relative_delta_eta_values(i) = relative_delta_eta;
end

% 绘制 η 和温度的图像以及相对不确定度的误差条
errorbar(temperature, eta_values, eta_values .* relative_delta_eta_values, 'b.-');
xlabel('温度');
ylabel('\eta');
title('η 和温度关系图，带有相对不确定度误差条');

% 可选：添加网格线
grid on;

% 在图表中添加 η 和相对不确定度的值（字号较小）
for i = 1:length(t_values)
    text(temperature(i), eta_values(i), sprintf('η = %.4f', eta_values(i)), 'VerticalAlignment', 'bottom', 'FontSize', 8);
    text(temperature(i), eta_values(i), sprintf('相对不确定度 = %.2f%%', relative_delta_eta_values(i) * 100), 'VerticalAlignment', 'top', 'FontSize', 8);
end
