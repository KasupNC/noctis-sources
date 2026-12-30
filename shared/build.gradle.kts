import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    android {
        namespace = "nc.kasup.noctis.shared"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 26
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        androidResources { enable = true }
    }
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.material3)
            api(libs.compose.ui)
            implementation(libs.compose.resources)
            implementation(libs.compose.icons)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            api(libs.coroutines.core)
            implementation(libs.serialization.json)
            api(libs.datetime)
        }
        androidMain.dependencies {
            implementation(libs.activity.compose)
            implementation(libs.coroutines.android)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(compose.desktop.currentOs)
            implementation(libs.compose.uiTest)
            implementation(libs.coroutines.swing)
        }
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspJvm", libs.room.compiler)
}

room { schemaDirectory("$projectDir/schemas") }

compose.resources { packageOfResClass = "nc.kasup.noctis.resources" }
