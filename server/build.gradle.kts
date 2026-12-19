import org.gradle.api.tasks.bundling.Zip
import org.gradle.language.jvm.tasks.ProcessResources

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.ktor)
    application
}

group = "com.heitemol.showoff"
version = providers.gradleProperty("showoff.version").get()

application {
    mainClass.set("com.heitemol.showoff.backend.ApplicationKt")
    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

kotlin {
    jvmToolchain(17)
}

ktor {
    fatJar {
        archiveFileName.set("imdb-scraper.jar")
    }
}

// Package the Firefox extension into the server's resources so /extension/* works
// on a deployed jar without copying browserExtension/firefox alongside it.
// Produces a forward-slash .xpi (Gradle's Zip always uses '/'), plus the raw
// manifest and icon for the other routes. See ExtensionBundle's classpath fallback.
val extensionSrc = rootProject.layout.projectDirectory.dir("browserExtension/firefox")

val packExtensionXpi = tasks.register<Zip>("packExtensionXpi") {
    archiveFileName.set("showoff-imdb.xpi")
    destinationDirectory.set(layout.buildDirectory.dir("extension-bundle"))
    from(extensionSrc) {
        exclude("README.md", "install/**", "dist/**")
    }
}

tasks.named<ProcessResources>("processResources") {
    from(packExtensionXpi) { into("extension") }
    from(extensionSrc.file("manifest.json")) { into("extension") }
    from(extensionSrc.file("icons/icon-96.svg")) { into("extension") }
}

dependencies {
    implementation(projects.shared)

    implementation(libs.logback)

    // Ktor server plugins
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    implementation(libs.ktor.serverContentNegotiation)
    implementation(libs.ktor.serverStatusPages)
    implementation(libs.ktor.serverCallLogging)
    implementation(libs.ktor.serverDefaultHeaders)
    implementation(libs.ktor.serverCors)
    implementation(libs.ktor.serverAuth)
    implementation(libs.ktor.serverAuthJwt)
    implementation(libs.ktor.serialization.kotlinx.json)

    // TMDB lookup
    implementation(libs.jsoup)
    implementation(libs.caffeine)

    // Persistence
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.sqliteJdbc)

    // Auth
    implementation(libs.bcrypt)

    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
}
