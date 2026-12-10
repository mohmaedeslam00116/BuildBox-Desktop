import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

group = "com.buildbox.desktop"
version = "2.2.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.okhttp)
    implementation(libs.org.json)
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.buildbox.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "BuildBox"
            packageVersion = "2.2.0"
            description = "BuildBox Desktop - Build Android APKs, Windows Apps & GitHub Pages"
            vendor = "BuildBox"

            modules(
                "java.desktop",
                "java.logging",
                "java.naming",
                "java.net.http",
                "jdk.crypto.ec"
            )

            windows {
                iconFile.set(project.file("src/main/resources/buildbox.ico"))
                menuGroup = "BuildBox"
                upgradeUuid = "8f4b7e3a-2d9c-4b5e-9a1f-6c3d8e7a9b01"
                perUserInstall = true
            }
        }
    }
}


val generatedConfigDir = layout.buildDirectory.dir("generated/source/buildbox/main")
val generateDesktopConfig by tasks.registering {
    val outDir = generatedConfigDir
    val clientId = System.getenv("GITHUB_OAUTH_CLIENT_ID").orEmpty().trim()
    val runNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
    val appVersion = "2.2.$runNum"
    inputs.property("clientId", clientId)
    inputs.property("appVersion", appVersion)
    outputs.dir(outDir)
    doLast {
        val pkgDir = outDir.get().asFile.resolve("com/buildbox/desktop")
        pkgDir.mkdirs()
        val escaped = clientId.replace("\r", "").replace("\n", "").replace("\\", "\\\\").replace("\"", "\\\"")
        pkgDir.resolve("BuildDesktopConfig.kt").writeText(
            """package com.buildbox.desktop

object BuildDesktopConfig {
    const val OAUTH_CLIENT_ID: String = "$escaped"
    const val APP_VERSION: String = "$appVersion"
    const val UPDATE_REPO: String = "mohmaedeslam00116/BuildBox-Desktop"
}
""",
            Charsets.UTF_8
        )
    }
}

sourceSets.named("main") {
    kotlin.srcDir(generatedConfigDir)
}

tasks.named("compileKotlin") {
    dependsOn(generateDesktopConfig)
}
