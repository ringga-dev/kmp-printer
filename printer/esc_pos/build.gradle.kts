import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    id("maven-publish")
    id("signing")
    alias(libs.plugins.dokka)
}

extra["kmpRootArtifactId"] = "kmp_printer-esc_pos"
extra["kmpVariantPrefix"] = "kmp_printer_esc_pos"
extra["kmpPomName"] = "KmpPrinterEscPos"
extra["kmpPomDescription"] = "KmpPrinterEscPos: ESC/POS receipt builder, POS templates, NV logo caching, PDF/image printing, and virtual preview."

base {
    archivesName = "kmp_printer-esc_pos"
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
        publishLibraryVariants("release")
    }

    val xcf = XCFramework("KmpPrinterEscPos")
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "KmpPrinterEscPos"
            isStatic = true
            freeCompilerArgs += listOf("-Xbinary=bundleId=io.github.ringga_dev.kmp_printer_esc_pos")
            xcf.add(this)
        }
        iosTarget.mavenPublication {
            artifactId = "kmp_printer_esc_pos-" + iosTarget.name.lowercase()
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    js(IR) {
        browser()
    }

    targets.configureEach {
        compilations.configureEach {
            compileTaskProvider.configure {
                compilerOptions {
                    freeCompilerArgs.add("-Xexpect-actual-classes")
                }
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":printer:core"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
        }

        jvmMain.dependencies {
            implementation("org.apache.pdfbox:pdfbox:3.0.1")
            implementation("com.github.weisj:jsvg:2.2.0")
        }

        // SVG rasterization on Android is provided by AndroidSVG.
        androidMain.dependencies {
            implementation("com.caverock:androidsvg-aar:1.4")
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
    }
}

android {
    namespace = "ngga.ring.printer.escpos"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable.add("MissingPermission")
    }
}

apply(from = rootProject.file("gradle/kmp-publishing.gradle.kts"))
