import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.sqldelight)
}

val appVersion = "1.0.0"

abstract class GenerateBuildConfigTask : DefaultTask() {
    @get:Input
    abstract val version: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val file = outputDir.get().file("com/heitemol/showoff/BuildConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.heitemol.showoff
            |
            |object BuildConfig {
            |    const val VERSION: String = "${version.get()}"
            |}
            |
            """.trimMargin()
        )
    }
}

val generateDesktopBuildConfig = tasks.register<GenerateBuildConfigTask>("generateDesktopBuildConfig") {
    version.set(appVersion)
    outputDir.set(layout.buildDirectory.dir("generated/buildconfig/jvmMain/kotlin"))
}

kotlin {
    android {
        namespace = "com.heitemol.showoff.client"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilations.configureEach {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
    }

    jvm()

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("composeApp")
        browser {
            commonWebpackConfig {
                outputFileName = "composeApp.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.shared)
            api(libs.ktor.client.core)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.animation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.iconsExtended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.sqldelight.android.driver)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.compose.uiTooling)
        }
        jvmMain {
            kotlin.srcDir(generateDesktopBuildConfig)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutinesSwing)
                implementation(libs.sqldelight.sqlite.driver)
                implementation(libs.ktor.client.cio)
                implementation(libs.compose.uiTooling)
            }
        }
        val wasmJsMain by getting {
            dependencies {
                implementation(libs.ktor.client.js)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.heitemol.showoff.MainKt"

        // Android Studio's bundled JBR strips out jpackage, so packageDistribution
        // tasks fail with "jpackage.exe is missing". Pin an Adoptium (Temurin) JDK
        // so the foojay resolver downloads a full OpenJDK instead of reusing the JBR.
        javaHome = javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
            vendor.set(JvmVendorSpec.ADOPTIUM)
        }.get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ShowOff"
            packageVersion = appVersion
            description = "Track the movies, shows, anime, and games you've watched, played, or want to."
            copyright = "© 2026 Heitem Moliner. All rights reserved."
            vendor = "Heitem Moliner"

            macOS {
                iconFile.set(project.file("icons/icon-macos.icns"))
                // Required so macOS treats new DMGs as upgrades of the same app
                // rather than a separate install.
                bundleID = "com.heitemol.showoff"
                dockName = "ShowOff"
                appCategory = "public.app-category.entertainment"
            }
            windows {
                iconFile.set(project.file("icons/icon-windows.ico"))
                // Stable across releases — changing this would make each new MSI
                // install side-by-side instead of upgrading the previous version.
                upgradeUuid = "03557d36-a364-47df-870c-c307b09c1ca1"
                menuGroup = "ShowOff"
                shortcut = true
                perUserInstall = true
            }
            linux {
                iconFile.set(project.file("icons/icon-linux.png"))
                // Debian requires the package name to be lowercase.
                packageName = "showoff"
                menuGroup = "AudioVideo"
                appCategory = "AudioVideo"
                debMaintainer = "heitemol@gmail.com"
            }
        }
    }
}

sqldelight {
    databases {
        create("ShowOffDatabase") {
            packageName.set("com.heitemol.showoff.db")
        }
    }
}

compose.resources {
    packageOfResClass = "com.heitemol.showoff.resources"
    generateResClass = org.jetbrains.compose.resources.ResourcesExtension.ResourceClassGeneration.Always
}
