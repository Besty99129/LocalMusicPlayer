import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

// 签名信息：GitHub Actions 上用环境变量（来自仓库 Secrets），本机用 keystore.properties（不提交）
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(propKey: String, envKey: String): String? =
    System.getenv(envKey)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(propKey)

android {
    namespace = "com.example.music"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.music"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("app.versionCode").get().toInt()
        versionName = providers.gradleProperty("app.versionName").get()

        buildConfigField("String", "GITHUB_REPO", "\"${providers.gradleProperty("app.githubRepo").getOrElse("")}\"")
        buildConfigField(
            "String",
            "UPDATE_MANIFEST_URL",
            "\"${providers.gradleProperty("app.updateManifestUrl").getOrElse("")}\"",
        )
    }

    signingConfigs {
        create("release") {
            signingValue("storeFile", "SIGNING_STORE_FILE")?.let { path ->
                storeFile = file(path)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // 有正式签名就用正式签名；没有（例如别人 fork 后直接编译）就退回调试签名
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        // 新版 lifecycle 2.9.4 自带的这个检测器与 AGP 8.7.3 的 lint 不兼容（发布构建的 lintVital 会抛
        // IncompatibleClassChangeError），关掉这一项，其余检查照常运行
        disable += "NullSafeMutableLiveData"
    }

    testOptions {
        unitTests {
            // 截图测试（Robolectric）要用到 App 的资源和字体
            isIncludeAndroidResources = true
            all { test ->
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // Robolectric 运行时还要下载系统镜像：本地走阿里云，CI 上走官方源
                if (System.getenv("GITHUB_ACTIONS") != "true") {
                    test.systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
                    test.systemProperty("robolectric.dependency.repo.id", "aliyun")
                }
            }
        }
    }
}

// 截图测试只在执行 Roborazzi 任务（recordRoborazziDebug / verifyRoborazziDebug 等）时运行，
// 普通的 testDebugUnitTest（包括 GitHub 发版时跑的那次）不跑，不拖慢也不影响发布。
val runScreenshotTests = gradle.startParameter.taskNames.any { it.contains("Roborazzi", ignoreCase = true) }
tasks.withType<Test>().configureEach {
    if (!runScreenshotTests) {
        filter { excludeTestsMatching("com.example.music.screenshot.*") }
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.androidx.palette)
    implementation(libs.haze)
    implementation(libs.reorderable)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.guava)

    testImplementation(libs.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}
