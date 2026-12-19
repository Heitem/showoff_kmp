import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.HttpURLConnection
import java.net.URI

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.sqldelight)
}

val appVersion = providers.gradleProperty("showoff.version").get()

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
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        // The KMP Android library plugin defaults android resource/asset processing
        // to OFF (it's ON for plain com.android.library). Compose Multiplatform ships
        // its resources (composeResources/) as Android assets, so without this they're
        // never packaged into the consuming app's APK and fail at runtime with
        // MissingResourceException (e.g. drawable/logo_mark.xml).
        androidResources.enable = true

        compilations.configureEach {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
    }

    jvm {
        // Pin to 17: the bundled JBR 21 runtime can't load newer bytecode, whatever JDK Gradle uses.
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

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
                implementation(libs.compose.desktop)
                implementation(libs.kotlinx.coroutinesSwing)
                implementation(libs.sqldelight.sqlite.driver)
                implementation(libs.ktor.client.cio)
                implementation(libs.compose.uiTooling)
                // JetBrains Runtime API — custom window decorations (title bar).
                // Degrades gracefully (JBR.isAvailable() == false) on other JDKs.
                implementation("org.jetbrains.runtime:jbr-api:1.12.0")
            }
        }
        wasmJsMain {
            dependencies {
                implementation(libs.ktor.client.js)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// JBR SDK provisioning. The macOS-style custom title bar uses JetBrains Runtime
// window decorations, which only activate when the app *runs* on a JBR. Packaging
// also needs jpackage, and the stripped JBR bundled with Android Studio lacks it.
// A full JBR *SDK* has both, so we auto-download the one matching this host's
// OS/arch and bundle it. Override with -Pjbrsdk.home=<path> or JBRSDK_HOME; on
// unsupported platforms we fall back to Adoptium (packaged apps then use the
// custom-drawn chrome fallback instead of native decorations).
// ---------------------------------------------------------------------------
val jbrVersion = "21.0.11"
val jbrBuild = "b1163.116"
val jbrOs = System.getProperty("os.name").lowercase().let {
    when {
        it.contains("win") -> "windows"
        it.contains("mac") || it.contains("darwin") -> "osx"
        it.contains("nux") || it.contains("nix") || it.contains("aix") -> "linux"
        else -> null
    }
}
val jbrArch = System.getProperty("os.arch").lowercase().let {
    when {
        it.contains("aarch64") || it.contains("arm64") -> "aarch64"
        it.contains("amd64") || it.contains("x86_64") || it.endsWith("x64") -> "x64"
        else -> null
    }
}
val jpackageExe = if (jbrOs == "windows") "jpackage.exe" else "jpackage"
val suppliedJbrSdk = (project.findProperty("jbrsdk.home") as String?) ?: System.getenv("JBRSDK_HOME")
val canAutoProvisionJbr = jbrOs != null && jbrArch != null && suppliedJbrSdk == null

val jbrName = "jbrsdk-$jbrVersion-$jbrOs-$jbrArch-$jbrBuild"
val jbrCacheRoot = File(gradle.gradleUserHomeDir, "jbrsdk")
val jbrTarball = File(jbrCacheRoot, "$jbrName.tar.gz")
// The archive extracts to a single top-level dir named exactly $jbrName, with
// bin/ directly inside (macOS nests the JDK under Contents/Home).
val jbrTop = File(jbrCacheRoot, jbrName)
val jbrHome = if (jbrOs == "osx") File(jbrTop, "Contents/Home") else jbrTop
val jbrUrl = "https://cache-redirector.jetbrains.com/intellij-jbr/$jbrName.tar.gz"

val provisionJbrSdk = if (canAutoProvisionJbr) {
    val downloadJbrSdk = tasks.register("downloadJbrSdk") {
        description = "Downloads the JetBrains Runtime SDK ($jbrName)."
        val dest = jbrTarball
        val src = jbrUrl
        outputs.file(dest)
        onlyIf { !dest.exists() }
        doLast {
            dest.parentFile.mkdirs()
            logger.lifecycle("Downloading JBR SDK from $src")
            var current = src
            var hops = 0
            var done = false
            while (!done && hops < 6) {
                val conn = URI(current).toURL().openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 30_000
                conn.readTimeout = 180_000
                val code = conn.responseCode
                when {
                    code in 300..399 -> {
                        current = conn.getHeaderField("Location") ?: error("Redirect missing Location header")
                        conn.disconnect()
                        hops++
                    }
                    code == 200 -> {
                        conn.inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
                        done = true
                    }
                    else -> error("Failed to download JBR SDK (HTTP $code) from $current")
                }
            }
            if (!done) error("Too many redirects downloading $src")
        }
    }
    tasks.register<Copy>("provisionJbrSdk") {
        description = "Unpacks the JetBrains Runtime SDK under $jbrCacheRoot."
        dependsOn(downloadJbrSdk)
        val markerHome = jbrHome
        val pkg = jpackageExe
        onlyIf { !File(markerHome, "bin/$pkg").exists() }
        from(tarTree(resources.gzip(jbrTarball)))
        into(jbrCacheRoot)
    }
} else null

compose.desktop {
    application {
        mainClass = "com.heitemol.showoff.MainKt"

        // Resolved from the JBR-SDK provisioning above:
        //   supplied JBR SDK > auto-downloaded JBR SDK (jbrHome) > Adoptium fallback.
        javaHome = when {
            suppliedJbrSdk != null &&
                file(suppliedJbrSdk).resolve("bin").resolve(jpackageExe).exists() -> suppliedJbrSdk
            canAutoProvisionJbr -> jbrHome.absolutePath
            else -> javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(21))
                vendor.set(JvmVendorSpec.ADOPTIUM)
            }.get().metadata.installationPath.asFile.absolutePath
        }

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

// Desktop run/package tasks need the bundled runtime present first.
provisionJbrSdk?.let { provision ->
    tasks.matching { t ->
        t.name == "run" || t.name == "runDistributable" ||
            t.name.contains("Runtime") || t.name.contains("Distributable") ||
            t.name.startsWith("package")
    }.configureEach { dependsOn(provision) }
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
