import java.util.zip.GZIPInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val telegramApiId = providers.gradleProperty("TELEGRAM_API_ID")
    .orElse(providers.environmentVariable("TELEGRAM_API_ID")).orElse("0").get()
val telegramApiHash = providers.gradleProperty("TELEGRAM_API_HASH")
    .orElse(providers.environmentVariable("TELEGRAM_API_HASH")).orElse("").get()

val keystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
val keyAliasValue = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
val keyPasswordValue = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
val storePasswordValue = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
val hasReleaseSigning = listOf(keystorePath, keyAliasValue, keyPasswordValue, storePasswordValue).all { !it.isNullOrBlank() }


val minecraftFontArchive = layout.projectDirectory.file("src/main/font-assets/minecraft_regular.ttf.gz")
val generatedMinecraftFontResDir = layout.buildDirectory.dir("generated/res/minecraftFont")
val generateMinecraftFont by tasks.registering {
    inputs.file(minecraftFontArchive)
    outputs.file(generatedMinecraftFontResDir.map { it.file("font/minecraft_regular.ttf") })
    doLast {
        val output = generatedMinecraftFontResDir.get().file("font/minecraft_regular.ttf").asFile
        output.parentFile.mkdirs()
        GZIPInputStream(minecraftFontArchive.asFile.inputStream()).use { gzip ->
            output.outputStream().use { stream -> gzip.copyTo(stream) }
        }
    }
}

android {
    namespace = "app.winkgram"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.winkgram"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "TELEGRAM_API_ID", "\"$telegramApiId\"")
        buildConfigField("String", "TELEGRAM_API_HASH", "\"$telegramApiHash\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = false } }
    lint { abortOnError = true; checkReleaseBuilds = true }
}

android.sourceSets.getByName("main").res.srcDir(generatedMinecraftFontResDir)
tasks.named("preBuild").configure { dependsOn(generateMinecraftFont) }
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("Resources")) dependsOn(generateMinecraftFont)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.9.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")

    // Prebuilt TDLib Java bindings and JNI libraries; no native source build in CI.
    implementation("io.github.tdlib-android:core:0.1.6")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
