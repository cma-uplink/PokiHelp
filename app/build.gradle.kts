plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.roborazzi) // screenshot tests only (JVM, Robolectric); adds nothing to the APK
}

// Bump this to publish an update; the release tag must be "v" + this value.
val appVersionName = "0.62.0"
// Debug-only update test hook: -PupdateTestBase=http://127.0.0.1:8765/ (the emulator reaches it through adb reverse).
val updateTestBase: String = providers.gradleProperty("updateTestBase").orNull.orEmpty()
val appVersionCode = appVersionName.split(".").map(String::toInt).let { (a, b, c) ->
    require(b in 0..99 && c in 0..99) { "minor and patch must be 0..99" }
    a * 10000 + b * 100 + c
}

android {
    namespace = "app.pokihelp"
    // API 37.1 is required by Compose BOM 2026.12.00 and Coil 3.7.0; CI installs the platform in app.yml.
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "app.pokihelp"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String", "DATA_URL",
            "\"https://raw.githubusercontent.com/cma-uplink/PokiHelp/main/data/champions.json\""
        )
        buildConfigField(
            "String", "RELEASES_URL",
            "\"https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest\""
        )
        buildConfigField(
            "String", "UPDATE_JSON_URL",
            "\"https://github.com/cma-uplink/PokiHelp/releases/latest/download/update.json\""
        )
    }
    val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) create("release") {
            storeFile = file(keystorePath)
            storeType = "pkcs12"
            storePassword = System.getenv("SIGNING_STORE_PASSWORD")
            keyAlias = System.getenv("SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
        }
    }
    buildTypes {
        debug {
            // Off, unless the update test base is given: then the whole in-app update can be tried on the emulator.
            buildConfigField("boolean", "UPDATER_ENABLED", (updateTestBase.isNotEmpty()).toString())
            buildConfigField("String", "UPDATE_TEST_BASE", "\"$updateTestBase\"")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "UPDATER_ENABLED", "true")
            buildConfigField("String", "UPDATE_TEST_BASE", "\"\"") // release builds have no test hook
            // Unsigned when no key is provided (CI test builds); the release workflow always provides one.
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Robolectric (screenshot tests) reads the merged resources: fonts, strings, drawables.
    testOptions { unitTests.isIncludeAndroidResources = true }
}

// Screenshot tests (app/src/test/java/app/pokihelp/screenshots) lock the look in PNGs under src/test/screenshots:
//   ./gradlew recordRoborazziDebug   rewrites the goldens after an intended change
//   ./gradlew verifyRoborazziDebug   fails when a screen no longer matches its golden (diffs in build/outputs/roborazzi)
// They start Robolectric, so the plain testDebugUnitTest run leaves them out and stays fast; any *Roborazzi* task brings them in.
roborazzi { outputDir.set(layout.projectDirectory.dir("src/test/screenshots")) }
val screenshotRun = gradle.startParameter.taskNames.any { "Roborazzi" in it }
tasks.withType<Test>().configureEach {
    if (!screenshotRun) filter { excludeTestsMatching("app.pokihelp.screenshots.*"); isFailOnNoMatchingTests = false }
    // Pictures of the design 0.51 boards (app.pokihelp.boards) for tools/boards/boards.py: only with -Pboards, into build/boards, no goldens.
    if (!providers.gradleProperty("boards").isPresent) filter { excludeTestsMatching("app.pokihelp.boards.*"); isFailOnNoMatchingTests = false }
    // Test JVMs side by side: half the cores, at most 4 (12 threads: 4 forks; a 4-core CI runner: 2). -PtestForks=N overrides.
    maxParallelForks = providers.gradleProperty("testForks").orNull?.toIntOrNull()
        ?: (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
    // Gradle's default is 512 MB; one test JVM holds about nine team brains with their caches at once, the app one.
    maxHeapSize = "768m"
}

// The release APK carries a baseline profile (assets/dexopt/baseline.prof) and profileinstaller compiles it on sideloaded
// installs too. The rules come from src/main/baseline-prof.txt and, once generated on a device, src/release/generated/
// baselineProfiles (see baselineprofile/README.md). A normal build never generates: it needs no device.
baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
}

// What's new (Home's bell): the root CHANGELOG.md ships in the APK as the asset "changelog.md". The task writes it into a
// generated folder that the variant API adds to every variant's assets, so mergeAssets depends on it and src/main/assets stays
// untouched.
abstract class BundleChangelog : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        changelog.get().asFile.copyTo(out.resolve("changelog.md"), overwrite = true)
    }
}

val bundleChangelog = tasks.register<BundleChangelog>("bundleChangelog") {
    changelog.set(layout.projectDirectory.file("../CHANGELOG.md"))
    outputDir.set(layout.buildDirectory.dir("generated/changelog"))
}

// The sounds and the music. Their files may not be in this public repository, so they come from a folder beside it (or WARDEKO_AUDIO_DIR)
// into the release build's assets/audio; a debug build takes them only with -Paudio. Without the folder the app builds and stays silent.
abstract class BundleAudio : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val from: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        from.get().asFile.listFiles().orEmpty().filter { it.extension == "wav" || it.extension == "ogg" }.forEach { it.copyTo(out.resolve("audio/${it.name}")) }
    }
}

val audioDir: File = providers.environmentVariable("WARDEKO_AUDIO_DIR").orNull?.let(::File) ?: rootDir.resolveSibling("wardeko-audio/app")
val bundleAudio = tasks.register<BundleAudio>("bundleAudio") {
    from.set(audioDir)
    outputDir.set(layout.buildDirectory.dir("generated/audio"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundleChangelog, BundleChangelog::outputDir)
        if (audioDir.isDirectory && (variant.buildType == "release" || providers.gradleProperty("audio").isPresent)) variant.sources.assets?.addGeneratedSourceDirectory(bundleAudio, BundleAudio::outputDir)
    }
}

// ./gradlew testDebugUnitTest -PregenIcons rewrites the generated launcher and splash drawables (IconXmlTest).
tasks.withType<Test>().configureEach { systemProperty("regenIcons", providers.gradleProperty("regenIcons").isPresent) }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.datastore.preferences)
    implementation(libs.play.services.code.scanner) // approved: QR scanning without the camera permission
    implementation(libs.glance.appwidget) // approved: the home-screen widget
    implementation(libs.profileinstaller) // approved (0.20): installs the baseline profile on sideloaded APKs
    implementation(libs.work.runtime) // not new: Glance's own WorkManager, declared for PokiHelpApp's on-demand setup
    baselineProfile(project(":baselineprofile"))
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Screenshot and accessibility tests on the JVM (owner approved, 0.39); test classpath only.
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.roborazzi.accessibility.check)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
}
