import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    // En AGP 9.x el soporte de Kotlin viene integrado; ya no se aplica org.jetbrains.kotlin.android
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePropsFile: File? = rootProject.file("keystore.properties").takeIf { it.isFile }
val keystoreProps = Properties().apply {
    keystorePropsFile?.inputStream()?.use { load(it) }
}
val rawKeystorePath: String? = keystoreProps.getProperty("storeFile")?.trim()?.takeIf { it.isNotEmpty() }
val releaseKeystoreFile: File? = rawKeystorePath?.let { path ->
    val f = File(path)
    if (f.isAbsolute) f else (keystorePropsFile?.parentFile ?: rootProject.projectDir).resolve(f)
}?.takeIf { it.isFile }
val releaseStorePassword: String? = keystoreProps.getProperty("storePassword")?.takeIf { it.isNotEmpty() }
val releaseKeyAlias: String? = keystoreProps.getProperty("keyAlias")?.takeIf { it.isNotEmpty() }
val releaseKeyPassword: String? = keystoreProps.getProperty("keyPassword")?.takeIf { it.isNotEmpty() }

android {
    namespace = "ar.carpincho.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "ar.carpincho.launcher"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    signingConfigs {
        if (releaseKeystoreFile != null &&
            !releaseStorePassword.isNullOrEmpty() &&
            !releaseKeyAlias.isNullOrEmpty() &&
            !releaseKeyPassword.isNullOrEmpty()
        ) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    // Jetpack Compose for TV
    implementation("androidx.tv:tv-material:1.0.0")

    // Carga de imágenes (Wallhaven + Drawables de apps)
    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
