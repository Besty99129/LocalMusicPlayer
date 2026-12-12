pluginManagement {
    repositories {
        // 国内镜像放最前：阿里云代理了 Google Maven 和 Maven Central，国内直连比官方仓库快很多；
        // 镜像没有的构件会自动落到下面的官方仓库。
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        google()
        mavenCentral()
    }
}

rootProject.name = "LocalMusicPlayer"
include(":app")
