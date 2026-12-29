import com.xuncorp.spw.workshop.gradle.PluginPermission
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("java-library")
    alias(libs.plugins.jetbrains.kotlin.kapt)
    alias(libs.plugins.jetbrains.kotlin.jvm)
    id("com.xuncorp.spw.workshop") version "0.1.0-dev22"
}

group = "com.azzz.spw.listenbrainz"
version = "1.0.1"

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

kotlin {
    jvmToolchain(25)

    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
        freeCompilerArgs.add("-Xjvm-default=all")
    }
}

dependencies {
    // Kotlin 标准库由宿主提供，只在编译期使用
    compileOnly(kotlin("stdlib"))

    // SPW Workshop API，kapt 用于生成 PF4J 扩展索引
    compileOnly(libs.spw.workshop.api)
    kapt(libs.spw.workshop.api)
}

spmod {
    PluginClass = "com.azzz.spw.listenbrainz.MainPlugin"
    PluginId = "com.azzz.spw.listenbrainz"
    PluginName = "ListenBrainz Scrobbler"
    PluginDescription = "把椒盐音乐 Windows 版的播放记录同步到 ListenBrainz"
    PluginVersion = "1.0.1"
    PluginProvider = "azzz"
    PluginHasConfig = true
    PluginPermissions = listOf(PluginPermission.LIBRARY_READ)
    PluginOpenSourceUrl = "https://github.com/AKIRACW/spw-listenbrainz"
}
