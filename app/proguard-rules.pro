# 南工破晓 R8 规则
#
# Apache POI / XMLBeans 只在桌面 JVM 上提供完整能力，Android 端只用文档解析的子集。
# 它们引用的 AWT/StAX/Saxon/OSGi 类在 Android 上不存在，显式忽略，避免 R8 报错。
-dontwarn java.awt.**
-dontwarn javax.xml.stream.**
-dontwarn net.sf.saxon.**
-dontwarn org.osgi.**
-dontwarn org.apache.poi.**
-dontwarn org.apache.xmlbeans.**
-dontwarn org.openxmlformats.**
-dontwarn org.apache.logging.log4j.**

# PDFBox 的 JPEG2000 分支依赖桌面端 gemalto 解码器；Android 端没有该库，
# 也不会走 JPX 解码路径，忽略缺失类即可。
-dontwarn com.gemalto.jp2.**

# 保留 Room 实体与 DAO 的泛型签名（Room 生成代码需要）。
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
