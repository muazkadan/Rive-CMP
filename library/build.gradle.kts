@file:OptIn(ExperimentalSpmForKmpFeature::class, ExperimentalWasmDsl::class)

import io.github.frankois944.spmForKmp.swiftPackageConfig
import io.github.frankois944.spmForKmp.utils.ExperimentalSpmForKmpFeature
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.vanniktech.mavenPublish)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.spmForKmp)
    alias(libs.plugins.dokka)
}

group = providers.gradleProperty("GROUP").get()
version = providers.gradleProperty("VERSION_NAME").get()
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-opt-in=kotlin.concurrent.atomics.ExperimentalAtomicApi")
    }

    androidLibrary {
        namespace = "dev.muazkadan.rivecmp"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach {
        it.binaries.framework {
            baseName = "RiveCMP"
            isStatic = true
        }
        it.swiftPackageConfig(cinteropName = "nativeIosShared") {
            minIos = "14.0"
            spmWorkingPath =
                "${projectDir.resolve("SPM")}" // change the Swift Package Manager working Dir
            exportedPackageSettings { includeProduct = listOf("RiveRuntime") }
            dependency {
                remotePackageVersion(
                    url = uri("https://github.com/rive-app/rive-ios.git"),
                    version = libs.versions.rive.ios.get(),
                    products = {
                        add("RiveRuntime", exportToKotlin = true)
                    },
                )
            }
        }
    }

    js {
        browser()
        binaries.library()
    }

    wasmJs {
        browser()
    }

    jvm {
        attributes {
            attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 11)
        }
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
            // Compile against the JDK 11 API too, so newer JDK APIs fail the build instead of at runtime
            freeCompilerArgs.add("-Xjdk-release=11")
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(compose.preview)
            implementation(libs.rive.android)
            api(libs.androidx.startup)
        }

        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.uiToolingPreview)
        }
        val commonTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
            }
        }

        iosMain.dependencies {
//            implementation(libs.snizzors)
        }

        jsMain.dependencies {
            implementation(npm("@rive-app/canvas", libs.versions.rive.canvas.get()))
        }

        wasmJsMain.dependencies {
            implementation(npm("@rive-app/canvas", libs.versions.rive.canvas.get()))
        }

        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            // Every platform's native runtime, so the published library runs wherever it is
            // resolved; NativeLoader loads the one for the host.
            runtimeOnly(project(":runtime-macos-arm64"))
            runtimeOnly(project(":runtime-macos-x64"))
            runtimeOnly(project(":runtime-linux-x64"))
            runtimeOnly(project(":runtime-linux-arm64"))
            runtimeOnly(project(":runtime-windows-x64"))
            runtimeOnly(project(":runtime-windows-arm64"))
        }

        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}

// Print a failed test's exception with its stack trace, not just its type and line, so a failure
// on CI can be traced without the reports.
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}

mavenPublishing {
    publishToMavenCentral()

    signAllPublications()

    // groupId and version come from GROUP / VERSION_NAME in gradle.properties
        coordinates(artifactId = "rive-cmp")

    pom {
        name = "Rive CMP"
        description =
            "A Compose Multiplatform wrapper library for integrating Rive animations, providing a unified API to use rive-android, rive-ios, @rive-app/canvas, and a JNI bridge to rive-runtime seamlessly across Android, iOS, Web, and Desktop platforms."
        inceptionYear = "2025"
        url = "https://github.com/muazkadan/Rive-CMP"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "http://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }
        developers {
            developer {
                id = "muazkadan"
                name = "Muaz KADAN"
                url = "https://muazkadan.dev/"
                email = "muaz.kadan@gmail.com"
            }
        }
        scm {
            url = "https://github.com/muazkadan/Rive-CMP"
            connection = "scm:git:git://github.com/muazkadan/Rive-CMP.git"
            developerConnection = "scm:git:ssh://github.com/muazkadan/Rive-CMP.git"
        }
    }
}

dependencies {
    androidRuntimeClasspath(compose.uiTooling)
}
