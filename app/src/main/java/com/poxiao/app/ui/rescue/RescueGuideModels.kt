package com.poxiao.app.ui.rescue

data class RescueCourse(
    val id: String,
    val name: String,
    val department: String,
    val difficulty: Int,          // 1-5
    val keyTopics: List<String>,
    val examFormat: String,
    val crashTip: String,
    val pastExamYears: List<Int>,
)

object RescueCourseSeed {

    val courses = listOf(
        // 理学院
        RescueCourse(
            "math_a", "高等数学 A", "理学院", 5,
            listOf("极限与连续", "一元微分学", "一元积分学", "微分方程", "多元微积分"),
            "闭卷：选择 10 题 + 填空 5 题 + 大题 5 题，共 150 分钟",
            "极限和积分占 60% 分值。优先刷课后习题第三章和第五章，大题套路固定。",
            listOf(2022, 2023, 2024),
        ),
        RescueCourse(
            "math_b", "高等数学 B", "理学院", 4,
            listOf("极限", "导数", "不定积分", "定积分应用"),
            "闭卷：选择 + 填空 + 计算",
            "比 A 简一档，但积分计算量大，建议背熟基本积分表。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "linear_algebra", "线性代数", "理学院", 4,
            listOf("行列式", "矩阵运算", "线性方程组", "特征值与特征向量", "二次型"),
            "闭卷：选择 + 填空 + 证明/计算",
            "特征值和二次型是必考大题，矩阵相似对角化要熟练。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "probability", "概率论与数理统计", "理学院", 4,
            listOf("随机事件与概率", "随机变量", "数字特征", "大数定律", "参数估计"),
            "闭卷：选择 + 填空 + 计算",
            "二维随机变量的分布函数和期望方差计算是重点，参数估计必考一道大题。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "physics", "大学物理", "理学院", 4,
            listOf("力学", "电磁学", "光学", "热学", "近代物理"),
            "闭卷：选择 + 填空 + 计算",
            "电磁学大题必考（安培环路/法拉第定律），背公式优先，力学送分要拿满。",
            listOf(2022, 2023, 2024),
        ),
        RescueCourse(
            "physics_exp", "大学物理实验", "理学院", 2,
            listOf("误差理论", "数据处理", "基本实验"),
            "实验报告 + 操作考试",
            "误差传递公式必考，实验报告模板化即可。",
            listOf(2023, 2024),
        ),

        // 计算机科学与技术学院
        RescueCourse(
            "data_structure", "数据结构", "计算机学院", 4,
            listOf("线性表", "栈与队列", "树与二叉树", "图", "排序", "查找"),
            "闭卷：选择 + 算法设计 + 分析",
            "二叉树遍历和图的 BFS/DFS 必考，排序算法时间复杂度要滚瓜烂熟。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "discrete_math", "离散数学", "计算机学院", 4,
            listOf("命题逻辑", "谓词逻辑", "集合论", "图论", "代数结构"),
            "闭卷：选择 + 证明 + 计算",
            "逻辑推理和图论是重点，证明题套路要背熟。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "os", "操作系统", "计算机学院", 4,
            listOf("进程管理", "内存管理", "文件系统", "I/O", "死锁"),
            "闭卷：选择 + 简答 + 计算",
            "PV 操作必考大题，页面置换算法要会手算，银行家算法也要练。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "computer_network", "计算机网络", "计算机学院", 3,
            listOf("TCP/IP", "HTTP", "路由算法", "子网划分", "拥塞控制"),
            "闭卷：选择 + 简答 + 计算",
            "子网划分和 TCP 滑动窗口必考，HTTP 状态码要背。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "database", "数据库系统", "计算机学院", 3,
            listOf("关系代数", "SQL", "范式", "事务", "索引"),
            "闭卷：选择 + SQL 写法 + 设计题",
            "SQL 查询必考 3-4 道，范式判断和 ER 图设计是大题。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "compiling", "编译原理", "计算机学院", 5,
            listOf("词法分析", "语法分析", "语义分析", "代码优化", "目标代码生成"),
            "闭卷：选择 + 分析题",
            "LL/LR 分析表构造必考，正则转 NFA/DFA 要熟练，这是最硬的课之一。",
            listOf(2023, 2024),
        ),

        // 电子与信息工程学院
        RescueCourse(
            "circuit", "电路原理", "电信学院", 4,
            listOf("基尔霍夫定律", "戴维南定理", "叠加定理", "交流电路", "三相电路"),
            "闭卷：选择 + 计算",
            "戴维南等效和交流电路阻抗计算是必考大题，公式要背牢。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "signals", "信号与系统", "电信学院", 4,
            listOf("傅里叶变换", "拉普拉斯变换", "Z 变换", "系统函数", "频率响应"),
            "闭卷：选择 + 计算",
            "傅里叶变换和拉普拉斯变换必考，卷积计算要练 10 道以上。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "digital_logic", "数字逻辑", "电信学院", 3,
            listOf("布尔代数", "组合逻辑", "时序逻辑", "触发器", "计数器"),
            "闭卷：选择 + 设计",
            "卡诺图化简和时序逻辑电路分析是重点，设计题套路固定。",
            listOf(2023, 2024),
        ),

        // 机械工程与自动化学院
        RescueCourse(
            "theoretical_mechanics", "理论力学", "机械学院", 4,
            listOf("静力学", "运动学", "动力学", "达朗贝尔原理", "虚位移原理"),
            "闭卷：选择 + 计算",
            "动力学三大定理（动量/动量矩/动能）必考大题，受力分析要熟练。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "materials_mechanics", "材料力学", "机械学院", 4,
            listOf("轴向拉压", "扭转", "弯曲", "应力状态", "组合变形", "压杆稳定"),
            "闭卷：选择 + 计算",
            "弯曲应力和变形是核心，弯矩图要会画，强度理论大题必考。",
            listOf(2023, 2024),
        ),

        // 经济管理学院
        RescueCourse(
            "macro_economics", "宏观经济学", "经管学院", 3,
            listOf("GDP", "IS-LM 模型", "AD-AS 模型", "通货膨胀", "货币政策", "财政政策"),
            "闭卷：选择 + 简答 + 计算",
            "IS-LM 模型推导必考，货币政策和财政政策效果分析是大题。",
            listOf(2023, 2024),
        ),
        RescueCourse(
            "micro_economics", "微观经济学", "经管学院", 3,
            listOf("供需理论", "消费者理论", "生产者理论", "市场结构", "博弈论"),
            "闭卷：选择 + 简答 + 计算",
            "消费者均衡和生产者均衡计算必考，博弈论纳什均衡要会找。",
            listOf(2023, 2024),
        ),
    )

    fun byId(id: String): RescueCourse? = courses.find { it.id == id }

    fun search(keyword: String): List<RescueCourse> {
        if (keyword.isBlank()) return emptyList()
        return courses.filter {
            it.name.contains(keyword, ignoreCase = true) ||
            it.department.contains(keyword, ignoreCase = true) ||
            it.keyTopics.any { t -> t.contains(keyword, ignoreCase = true) }
        }
    }

    fun departments(): List<String> = courses.map { it.department }.distinct()
}
