import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// La clé de signature reste hors du dépôt : la variable NOCTIS_SIGNATURE donne le chemin
// d'un fichier signature.properties (storeFile, storePassword, keyAlias, keyPassword).
val signature = System.getenv("NOCTIS_SIGNATURE")?.let { path ->
    Properties().apply { file(path).inputStream().use { load(it) } } to file(path).parentFile
}

android {
    namespace = "nc.kasup.noctis.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "nc.kasup.noctis"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("noctis.versionCode").get().toInt()
        versionName = providers.gradleProperty("noctis.versionName").get()
        buildConfigField("String", "UPDATE_HOST", "\"https://api.github.com\"")
    }

    signingConfigs {
        if (signature != null) create("release") {
            val (values, folder) = signature
            storeFile = folder.resolve(values.getProperty("storeFile"))
            storePassword = values.getProperty("storePassword")
            keyAlias = values.getProperty("keyAlias")
            keyPassword = values.getProperty("keyPassword")
        }
    }

    // La version d'essai et la version publique s'installent côte à côte, sans rien partager.
    flavorDimensions += "canal"
    productFlavors {
        create("essai") {
            dimension = "canal"
            applicationIdSuffix = ".essai"
            buildConfigField("boolean", "TRIAL", "true")
        }
        create("publique") {
            dimension = "canal"
            buildConfigField("boolean", "TRIAL", "false")
        }
    }

    buildTypes {
        debug {
            // Pour essayer une mise à jour complète avec un faux GitHub (scripts/faux-github.py).
            providers.gradleProperty("noctis.updateHost").orNull?.let { buildConfigField("String", "UPDATE_HOST", "\"$it\"") }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":shared"))
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
}
