// 国内镜像只在本地构建时使用。
// GitHub Actions 的 runner 在境外：阿里云 Maven 对境外 IP 会返回硬错误（不是 404），
// Gradle 收到后直接终止插件解析、不会回落到官方仓库，所以 CI 上必须走官方源。
// 腾讯云的 Gradle 发行包镜像在 CI 上是通的（见 gradle-wrapper.properties），所以那处保留。
pluginManagement {
    repositories {
        if (System.getenv("GITHUB_ACTIONS") != "true") {
            maven("https://maven.aliyun.com/repository/gradle-plugin")
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (System.getenv("GITHUB_ACTIONS") != "true") {
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "LocalMusicPlayer"
include(":app")
