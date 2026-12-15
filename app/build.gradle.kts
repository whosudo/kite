plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    alias(libs.plugins.detekt)
}

// detekt：只卡"新增"的坏味道，存量问题登记在 detekt-baseline.xml。
// 目的是让新代码不再继续堆积，而不是一上来就要求 1.8 万行历史代码全绿。
// 刷新 baseline 用 wsl_detekt_baseline.sh（只在主动清理历史问题后才跑）。
//
// 刻意**不**引 detekt-formatting：那插件报的是 ArgumentListWrapping / AnnotationOnSeparateLine
// 这类纯排版问题（存量 1100+ 条），既淹没有意义的信号，也让 baseline 文件膨胀到 200KB+。
// 排版统一交给 .editorconfig + IDE 的 Reformat Code。
detekt {
    buildUponDefaultConfig = true
    baseline = file("detekt-baseline.xml")
    config.setFrom(files("../config/detekt/detekt.yml"))
}

android {
    namespace = "com.example.myapp"
    compileSdk = 33

    defaultConfig {
        applicationId = "com.example.myapp"
        minSdk = 26
        targetSdk = 33
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        resourceConfigurations += listOf("zh", "en")
    }

    // 签名信息来自本机 ~/.gradle/gradle.properties 或环境变量，绝不入库。
    // 未配置时跳过 release 签名（产物为未签名 APK，仍可构建）。
    signingConfigs {
        create("release") {
            val ksPath = providers.gradleProperty("KITE_KEYSTORE_FILE").orNull
                ?: System.getenv("KITE_KEYSTORE_FILE")
            val ksStorePassword = providers.gradleProperty("KITE_STORE_PASSWORD").orNull
                ?: System.getenv("KITE_STORE_PASSWORD")
            val ksAlias = providers.gradleProperty("KITE_KEY_ALIAS").orNull
                ?: System.getenv("KITE_KEY_ALIAS")
            val ksKeyPassword = providers.gradleProperty("KITE_KEY_PASSWORD").orNull
                ?: System.getenv("KITE_KEY_PASSWORD")
            if (ksPath != null && ksStorePassword != null && ksAlias != null && ksKeyPassword != null) {
                storeFile = rootProject.file(ksPath)
                storePassword = ksStorePassword
                keyAlias = ksAlias
                keyPassword = ksKeyPassword
            }
        }
    }

    buildTypes {
        release {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.4.3"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE*"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/NOTICE*"
            excludes += "/META-INF/MANIFEST.MF"
            excludes += "/META-INF/versions/**"
        }
    }

    testOptions {
        unitTests {
            // 让 JVM 单测能加载 android.* 类型（本项目只传 null，不调用其方法）
            isReturnDefaultValues = true
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.markwon.core)
    implementation(libs.markwon.ext.strikethrough)
    implementation(libs.markwon.linkify)
    implementation(libs.markwon.ext.latex)
    implementation(libs.markwon.inline.parser)
    implementation(libs.markwon.ext.tables)
    implementation(libs.jsoup)
    // Apache POI - Office文档解析 (docx/xlsx/pptx，已移除 poi-scratchpad 精简体积)
    implementation(libs.poi)
    implementation(libs.poi.ooxml)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // MockWebServer：让 SSE 解析 / 错误码透传 / 空流回退能在 JVM 单测里真跑一遍
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
