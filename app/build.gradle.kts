plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.autospanish.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.autospanish.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    val ksPath = System.getenv("ANDROID_KEYSTORE_PATH")
    if (!ksPath.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                enableV1Signing = true
                enableV2Signing = true
                storeFile = file(ksPath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            val relSign = signingConfigs.findByName("release")
            if (relSign != null && relSign.storeFile?.exists() == true) {
                signingConfig = relSign
            }
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            ndk {
                abiFilters += if (project.hasProperty("smokeX86_64")) {
                    listOf("arm64-v8a", "armeabi-v7a", "x86_64")
                } else {
                    listOf("arm64-v8a", "armeabi-v7a")
                }
            }
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
        }
        create("foss") {
            dimension = "distribution"
            versionNameSuffix = "-foss"
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets {
        getByName("main") {
            kotlin.directories.add("build/generated/source/uniffi/main/kotlin")
            jniLibs.directories.add("build/generated/jniLibs/main")
        }
    }
}



dependencies {
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("com.google.code.gson:gson:2.15.0")
    implementation("net.java.dev.jna:jna:5.19.1@aar")

    "fullImplementation"("com.google.mlkit:translate:17.0.3")
    "fullImplementation"("com.google.mlkit:language-id:17.0.6")
    "fullImplementation"("com.google.mlkit:text-recognition:16.0.1")
    "fullImplementation"("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("net.java.dev.jna:jna:5.19.1")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test.ext:junit:1.1.5")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
}

android {
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

val isWindowsHost = System.getProperty("os.name").lowercase().contains("windows")
val hostUniffiLibName = when {
    isWindowsHost -> "spanish_uniffi.dll"
    System.getProperty("os.name").lowercase().contains("mac") -> "libspanish_uniffi.dylib"
    else -> "libspanish_uniffi.so"
}
val rustHostDebugDir = rootProject.file("target/debug")
val rustHostTargetDir = rootProject.file("target/release")
val uniffiGeneratedKotlinDir = layout.buildDirectory.dir("generated/source/uniffi/main/kotlin")
val uniffiGeneratedJniDir = layout.buildDirectory.dir("generated/jniLibs/main")

val buildRustHostUniffi = tasks.register<Exec>("buildRustHostUniffi") {
    workingDir = rootProject.projectDir
    commandLine("cargo", "build", "--release", "-p", "spanish-uniffi")
}

val buildRustDebugUniffi = tasks.register<Exec>("buildRustDebugUniffi") {
    workingDir = rootProject.projectDir
    commandLine("cargo", "build", "-p", "spanish-uniffi")
}

val generateUniffiKotlinBindings = tasks.register<Exec>("generateUniffiKotlinBindings") {
    dependsOn(buildRustDebugUniffi)
    workingDir = rootProject.projectDir
    val libFile = File(rustHostDebugDir, hostUniffiLibName)
    val outDir = uniffiGeneratedKotlinDir.get().asFile
    doFirst { outDir.mkdirs() }
    commandLine(
        "cargo", "run", "-p", "spanish-uniffi", "--bin", "uniffi-bindgen", "--",
        "generate", "--library", libFile.absolutePath, "--language", "kotlin", "--out-dir", outDir.absolutePath,
    )
}

val buildRustAndroidJniLibs = tasks.register<Exec>("buildRustAndroidJniLibs") {
    workingDir = rootProject.projectDir
    val outDir = uniffiGeneratedJniDir.get().asFile
    val ndkHome = System.getenv("ANDROID_NDK_HOME")
        ?: listOf(
            "${System.getenv("ANDROID_HOME") ?: ""}/ndk",
            "${System.getenv("LOCALAPPDATA") ?: ""}/Android/Sdk/ndk",
        ).mapNotNull { dir -> File(dir).takeIf { it.isDirectory }?.listFiles()?.maxByOrNull { it.name }?.absolutePath }
            .firstOrNull()
    doFirst { outDir.mkdirs() }
    if (!ndkHome.isNullOrBlank()) {
        environment("ANDROID_NDK_HOME", ndkHome)
    }
    commandLine(
        "cargo", "ndk",
        "-t", "arm64-v8a",
        "-t", "armeabi-v7a",
        "-t", "x86_64",
        "-o", outDir.absolutePath,
        "build", "--release", "-p", "spanish-uniffi",
    )
}

tasks.configureEach {
    if ((name.startsWith("compile") || name.startsWith("ksp")) && name.endsWith("Kotlin")) {
        dependsOn(generateUniffiKotlinBindings)
    }
    if (name.startsWith("merge") && name.endsWith("JniLibFolders")) {
        dependsOn(buildRustAndroidJniLibs)
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(buildRustHostUniffi, generateUniffiKotlinBindings)
    systemProperty("jna.library.path", rustHostTargetDir.absolutePath)
    maxHeapSize = "2048m"
    if (!project.hasProperty("screenshots")) {
        exclude("**/ComposeScreenshotTest*")
    }
}
