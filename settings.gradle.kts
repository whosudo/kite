// CI（GitHub Actions 的海外 runner）设 USE_CN_MIRRORS=0 时改走官方源；
// 本地不设该变量，行为与历史上完全一致（国内镜像优先）。
// 注意：pluginManagement 块先于脚本主体编译，看不到本文件的顶层声明，所以它内部自带一份镜像清单。

pluginManagement {
    repositories {
        if (System.getenv("USE_CN_MIRRORS") != "0") {
            // 阿里云镜像（覆盖 Maven Central、Google、JCenter 等
            maven { setUrl("https://maven.aliyun.com/repository/public/") }
            maven { setUrl("https://maven.aliyun.com/repository/google/") }
            maven { setUrl("https://maven.aliyun.com/repository/jcenter/") }
            maven { setUrl("https://maven.aliyun.com/repository/gradle-plugin/") }
            // 华为云镜像
            maven { setUrl("https://repo.huaweicloud.com/repository/maven/") }
            // 腾讯云镜像
            maven { setUrl("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
            // 网易镜像
            maven { setUrl("https://mirrors.163.com/maven/repository/maven-public/") }
        }

        // AGP 的插件标记工件只在 Google Maven 上，gradlePluginPortal 拉不到，官方源三件套缺一不可
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

fun org.gradle.api.artifacts.dsl.RepositoryHandler.cnMirrors() {
    // 阿里云镜像（覆盖 Maven Central、Google、JCenter 等
    maven { setUrl("https://maven.aliyun.com/repository/public/") }
    maven { setUrl("https://maven.aliyun.com/repository/google/") }
    maven { setUrl("https://maven.aliyun.com/repository/jcenter/") }
    maven { setUrl("https://maven.aliyun.com/repository/gradle-plugin/") }
    // 华为云镜像
    maven { setUrl("https://repo.huaweicloud.com/repository/maven/") }
    // 腾讯云镜像
    maven { setUrl("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
    // 网易镜像
    maven { setUrl("https://mirrors.163.com/maven/repository/maven-public/") }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (System.getenv("USE_CN_MIRRORS") != "0") {
            cnMirrors()
        } else {
            google()
            mavenCentral()
        }
    }
}

rootProject.name = "My app"
include(":app")
