package com.poxiao.app.ui.food

data class FoodItem(
    val name: String,
    val category: String,
    val tags: List<String>,
    val price: String,
    val location: String,
)

data class FoodRecommendation(
    val item: FoodItem,
    val reason: String,
)

internal object CampusFoodData {

    val foods = listOf(
        // 早餐
        FoodItem("豆浆油条套餐", "早餐", listOf("经典", "清淡"), "5元", "荔园一食堂"),
        FoodItem("鸡蛋灌饼", "早餐", listOf("快手", "管饱"), "6元", "荔园一食堂"),
        FoodItem("小笼包", "早餐", listOf("鲜香"), "8元", "荔园四食堂"),
        FoodItem("皮蛋瘦肉粥", "早餐", listOf("清淡", "暖胃"), "6元", "综合楼食堂"),
        FoodItem("煎饼果子", "早餐", listOf("快手", "经典"), "7元", "荔园一食堂"),
        FoodItem("肠粉", "早餐", listOf("广式", "清淡"), "8元", "荔园四食堂"),

        // 饭类
        FoodItem("黄焖鸡米饭", "饭类", listOf("肉", "下饭"), "15元", "荔园一食堂"),
        FoodItem("番茄牛腩饭", "饭类", listOf("肉", "酸甜"), "16元", "综合楼食堂"),
        FoodItem("卤肉饭", "饭类", listOf("肉", "台式"), "13元", "荔园四食堂"),
        FoodItem("咖喱鸡排饭", "饭类", listOf("肉", "微辣"), "15元", "荔园一食堂"),
        FoodItem("烧鸭饭", "饭类", listOf("肉", "广式"), "16元", "荔园四食堂"),
        FoodItem("麻辣香锅", "饭类", listOf("辣", "重口"), "18元", "综合楼食堂"),
        FoodItem("铁板饭", "饭类", listOf("肉", "下饭"), "14元", "荔园一食堂"),
        FoodItem("煲仔饭", "饭类", listOf("广式", "锅巴"), "16元", "荔园四食堂"),

        // 面食
        FoodItem("兰州拉面", "面食", listOf("清真", "牛肉"), "12元", "荔园一食堂"),
        FoodItem("重庆小面", "面食", listOf("辣", "麻辣"), "12元", "综合楼食堂"),
        FoodItem("刀削面", "面食", listOf("面食", "管饱"), "13元", "荔园一食堂"),
        FoodItem("炸酱面", "面食", listOf("北方", "经典"), "12元", "荔园四食堂"),
        FoodItem("酸辣粉", "面食", listOf("辣", "酸爽"), "10元", "综合楼食堂"),
        FoodItem("螺蛳粉", "面食", listOf("辣", "重口"), "15元", "荔园四食堂"),

        // 小炒
        FoodItem("鱼香肉丝", "小炒", listOf("肉", "下饭"), "14元", "综合楼食堂"),
        FoodItem("宫保鸡丁", "小炒", listOf("肉", "微辣"), "15元", "荔园一食堂"),
        FoodItem("干煸四季豆", "小炒", listOf("素", "下饭"), "10元", "综合楼食堂"),
        FoodItem("水煮牛肉", "小炒", listOf("肉", "辣"), "18元", "荔园一食堂"),
        FoodItem("回锅肉", "小炒", listOf("肉", "川菜"), "15元", "综合楼食堂"),
        FoodItem("蒜蓉西兰花", "小炒", listOf("素", "清淡"), "8元", "荔园四食堂"),

        // 小吃 / 轻食
        FoodItem("手抓饼", "小吃", listOf("快手", "便宜"), "6元", "荔园一食堂"),
        FoodItem("烤冷面", "小吃", listOf("东北", "酸甜"), "8元", "荔园一食堂"),
        FoodItem("关东煮", "小吃", listOf("暖胃", "多样"), "10元", "综合楼食堂"),
        FoodItem("水果捞", "小吃", listOf("健康", "甜"), "12元", "荔园四食堂"),
        FoodItem("鸡排", "小吃", listOf("炸物", "肉"), "10元", "荔园一食堂"),
        FoodItem("煎饺", "小吃", listOf("经典", "管饱"), "8元", "综合楼食堂"),

        // 夜宵
        FoodItem("烧烤拼盘", "夜宵", listOf("肉", "重口"), "20元", "荔园四食堂"),
        FoodItem("炒粉", "夜宵", listOf("快手", "管饱"), "10元", "荔园一食堂"),
        FoodItem("麻辣烫", "夜宵", listOf("辣", "多样"), "15元", "综合楼食堂"),
        FoodItem("馄饨", "夜宵", listOf("清淡", "暖胃"), "8元", "荔园一食堂"),
        FoodItem("烤红薯", "夜宵", listOf("甜", "暖胃"), "5元", "荔园四食堂"),
    )

    fun byCategory(category: String): List<FoodItem> = foods.filter { it.category == category }

    fun categoriesForHour(hour: Int): List<String> = when {
        hour in 7..9 -> listOf("早餐")
        hour in 11..13 -> listOf("饭类", "面食", "小炒")
        hour in 17..19 -> listOf("饭类", "面食", "小炒", "小吃")
        hour >= 21 || hour < 2 -> listOf("夜宵", "小吃")
        else -> listOf("饭类", "面食", "小炒", "小吃")
    }

    fun reasonForHour(hour: Int): String = when {
        hour in 7..9 -> "早餐来一份"
        hour in 11..13 -> "午餐推荐"
        hour in 17..19 -> "晚餐好选择"
        hour >= 21 || hour < 2 -> "夜宵时光"
        else -> "来一份"
    }
}
