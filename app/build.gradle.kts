plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.io.FileInputStream

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}

fun projectSecret(name: String, default: String): String {
    return localProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: (findProperty(name) as String?)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: default
}

fun String.asBuildConfigValue(): String {
    return "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""
}

android {
    namespace = "com.poxiao.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.poxiao.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 50
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "SPARK_ASSISTANT_APP_ID", projectSecret("SPARK_ASSISTANT_APP_ID", "").asBuildConfigValue())
        buildConfigField(
            "String",
            "ASSISTANT_PROVIDER",
            projectSecret("ASSISTANT_PROVIDER", "SPARK").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "SPARK_ASSISTANT_URL",
            projectSecret(
                "SPARK_ASSISTANT_URL",
                "wss://spark-openapi.cn-huabei-1.xf-yun.com/v1/assistants/asgz28mpmxpo_v1",
            ).asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "SPARK_ASSISTANT_API_KEY",
            projectSecret("SPARK_ASSISTANT_API_KEY", "").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "SPARK_ASSISTANT_API_SECRET",
            projectSecret("SPARK_ASSISTANT_API_SECRET", "").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "SPARK_ASSISTANT_DOMAIN",
            projectSecret("SPARK_ASSISTANT_DOMAIN", "generalv3").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "DEEPSEEK_BASE_URL",
            projectSecret("DEEPSEEK_BASE_URL", "https://api.deepseek.com/v1/chat/completions").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "DEEPSEEK_API_KEY",
            projectSecret("DEEPSEEK_API_KEY", "").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "DEEPSEEK_MODEL",
            projectSecret("DEEPSEEK_MODEL", "deepseek-v4-pro").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "VOLCENGINE_BASE_URL",
            projectSecret("VOLCENGINE_BASE_URL", "https://agent.hit.edu.cn/api/proxy/api/v1").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "VOLCENGINE_API_KEY",
            projectSecret("VOLCENGINE_API_KEY", "").asBuildConfigValue(),
        )
        buildConfigField(
            "String",
            "VOLCENGINE_BOT_ID",
            projectSecret("VOLCENGINE_BOT_ID", "").asBuildConfigValue(),
        )
    }

    flavorDimensions += "edition"
    productFlavors {
        create("hitsz") {
            dimension = "edition"
            buildConfigField("String", "APP_EDITION", "\"hitsz\"")
            buildConfigField("boolean", "ENABLE_ACADEMIC", "true")
            buildConfigField("boolean", "ENABLE_CAMPUS_SERVICES", "true")
            buildConfigField("boolean", "ENABLE_CAMPUS_MAP", "true")
            buildConfigField("boolean", "ENABLE_GRADE_SEARCH", "true")
            resValue("string", "app_name", "南工破晓")
        }
        create("academic") {
            dimension = "edition"
            applicationIdSuffix = ".academic"
            versionNameSuffix = "-academic"
            buildConfigField("String", "APP_EDITION", "\"academic\"")
            buildConfigField("boolean", "ENABLE_ACADEMIC", "true")
            buildConfigField("boolean", "ENABLE_CAMPUS_SERVICES", "false")
            buildConfigField("boolean", "ENABLE_CAMPUS_MAP", "false")
            buildConfigField("boolean", "ENABLE_GRADE_SEARCH", "true")
            resValue("string", "app_name", "南工破晓 (Academic)")
        }
        create("lite") {
            dimension = "edition"
            applicationIdSuffix = ".lite"
            versionNameSuffix = "-lite"
            buildConfigField("String", "APP_EDITION", "\"lite\"")
            buildConfigField("boolean", "ENABLE_ACADEMIC", "false")
            buildConfigField("boolean", "ENABLE_CAMPUS_SERVICES", "false")
            buildConfigField("boolean", "ENABLE_CAMPUS_MAP", "false")
            buildConfigField("boolean", "ENABLE_GRADE_SEARCH", "false")
            resValue("string", "app_name", "南工破晓 (Lite)")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // 现代 Android 12+ 设备与 MuMu x86_64 都只需 64 位 ABI；
            // 去掉 x86/armeabi-v7a 的重复 OCR 原生库，控制发布包体积。
            ndk {
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
            // 启用 R8 优化（在 release 模式下极致内联和死代码消除）
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // 发布包不内嵌任何模型密钥：AI 能力在运行时由用户配置或走代理。
            buildConfigField("String", "SPARK_ASSISTANT_APP_ID", "\"\"")
            buildConfigField("String", "SPARK_ASSISTANT_API_KEY", "\"\"")
            buildConfigField("String", "SPARK_ASSISTANT_API_SECRET", "\"\"")
            buildConfigField("String", "DEEPSEEK_API_KEY", "\"\"")
            buildConfigField("String", "VOLCENGINE_API_KEY", "\"\"")
            signingConfig = signingConfigs.getByName("debug")
            
            // 可选：启用基准配置文件 (Baseline Profiles) 的编译策略
            // 如果后续你添加了 baseline-prof.txt，R8 会自动利用它进行 AOT 提前编译，
            // 这将使冷启动速度和列表首次滚动流畅度提升 30% - 40%。
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
            excludes += "/META-INF/services/**"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.02.01")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.github.kyant0:backdrop:1.0.6")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("io.coil-kt:coil-compose:2.5.0")

    // Apache POI - Office 文档生成
    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")
    implementation("org.apache.xmlbeans:xmlbeans:5.2.0")

    // 真题导入：PDF 文本层 + 端侧中文 OCR（离线模型）
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")

    // Room - 笔记闯关系统数据底座 (v1.31.0 Forge)
    val roomVersion = "2.7.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")

    debugImplementation(composeBom)
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
