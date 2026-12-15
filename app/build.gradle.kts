import com.android.build.api.artifact.SingleArtifact
import com.android.compose.screenshot.tasks.PreviewScreenshotValidationTask
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.kover.gradle.plugin.dsl.GroupingEntityType

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.screenshot)
    alias(libs.plugins.kover)
}

/** Lines, in percent. They only go up. */
val wholeAppCovered = 76
val eachPartCovered = 45

val keystore: Properties? = rootProject.file("key.properties").takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use(::load) }
}

android {
    namespace = "com.khovakrishnapilato.pixelpaper"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.khovakrishnapilato.plico"
        minSdk = 36
        targetSdk = 37
        // The date of the build and its number that day: always rising, as Play wants.
        versionCode = 26121501
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Every test on a phone starts from an app that was just installed.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        buildConfigField("boolean", "SAMPLES", "false")
    }

    androidResources {
        localeFilters += listOf("en", "it")
    }

    signingConfigs {
        keystore?.let { props ->
            create("release") {
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
                storeFile = props.getProperty("storeFile")?.let(::file)
                storePassword = props.getProperty("storePassword")
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Lives next to the Play Store app instead of fighting it over the signature.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // Every phone with Android 16 is 64-bit.
            ndk.abiFilters += "arm64-v8a"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The ready app opens on a table with sample sheets, to try at once.
            buildConfigField("boolean", "SAMPLES", "true")
        }
        // The release build to look at: same code, same shrinking, installed next to the real app.
        create("preview") {
            initWith(getByName("release"))
            // The emulator too.
            ndk.abiFilters += "x86_64"
            applicationIdSuffix = ".preview"
            matchingFallbacks += "release"
        }
        // To show around: the preview build with sample sheets already on the table.
        create("demo") {
            initWith(getByName("preview"))
            applicationIdSuffix = ".demo"
            matchingFallbacks += "release"
        }
        // The builds the benchmark plugin adds must never be installed over the real app either.
        configureEach {
            if (name.startsWith("benchmark") || name.startsWith("nonMinified")) {
                // Measured on the table the ready app opens on: sample sheets to scroll.
                ndk.abiFilters += "x86_64"
            }
        }
    }

    // The sheets of the web guide: drawn by a program, not photographs of real documents.
    sourceSets.matching { it.name in listOf("release", "preview", "demo") || it.name.contains("Release") }
        .configureEach { assets.directories.add("../site/public/sheets") }

    // The same tests of the screens run twice: on the computer at every change, and on a phone for real.
    sourceSets.matching { it.name in listOf("test", "androidTest") }
        .configureEach { kotlin.directories.add("src/sharedTest/kotlin") }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkAllWarnings = true
        checkTestSources = true
        // Dependencies are pinned on purpose: a new release must not break an old commit.
        disable += listOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
    }

    packaging {
        resources.excludes +=
            setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/kotlin/**", "DebugProbesKt.bin")
    }

    // Pictures of the screens kept in the repository: a change that moves a pixel shows in the test.
    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
        unitTests.isIncludeAndroidResources = true
        // The tests open SQLite through its own native library.
        unitTests.all { it.jvmArgs("--enable-native-access=ALL-UNNAMED") }
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

// A bundle exists only to be uploaded: refuse to sign one with the debug key.
if (keystore == null) {
    tasks.matching { it.name == "bundleRelease" }.configureEach {
        doFirst { throw GradleException("key.properties is missing: Play would reject this bundle.") }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

// How much of the app the tests on the computer go through. The camera and what is drawn by hand are tried on a phone.
kover {
    reports {
        filters.excludes {
            androidGeneratedClasses()
            annotatedBy("androidx.compose.ui.tooling.preview.Preview")
            classes("*_Impl", "*_Impl$*", "*LibraryDatabaseConstructor*", "*ComposableSingletons*")
            packages(
                "com.khovakrishnapilato.pixelpaper.ui.camera",
                "com.khovakrishnapilato.pixelpaper.ui.editor",
            )
        }
        verify {
            rule("The whole app") { minBound(wholeAppCovered) }
            rule("No part of it left out") {
                groupBy = GroupingEntityType.PACKAGE
                minBound(eachPartCovered)
            }
        }
        // The tests run on one build: measuring the others would only compile them all.
        total.verify.onCheck = false
        variant("debug") { verify.onCheck = true }
    }
}

// Letters have slightly other edges on Linux and on Windows: that is not a change.
tasks.withType<PreviewScreenshotValidationTask>().configureEach { testEngineInput.threshold = 0.01f }

// One command says whether this can be released: what is not tied to "check" is sooner or later forgotten.
tasks.named("check") { dependsOn("validateDebugScreenshotTest") }

baselineProfile {
    saveInSrc = true
    dexLayoutOptimization = true
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.browser)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.room.runtime)
    implementation(libs.room.paging)
    implementation(libs.sqlite.framework)
    implementation(libs.paging.runtime)
    implementation(libs.paging.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.compose)
    implementation(libs.camera.lifecycle)
    implementation(libs.exifinterface)
    implementation(libs.ink.brush)
    implementation(libs.ink.rendering)
    implementation(libs.ink.strokes)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.core)
    implementation(libs.profileinstaller)
    ksp(libs.room.compiler)
    lintChecks(libs.compose.lints)
    baselineProfile(project(":benchmark"))

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.sqlite.bundled.jvm)
    testImplementation(libs.robolectric)
    testImplementation(libs.paging.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.paging.testing)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.uiautomator)
    androidTestUtil(libs.androidx.test.orchestrator)

    screenshotTestImplementation(platform(libs.compose.bom))
    screenshotTestImplementation(libs.screenshot.validation.api)
    screenshotTestImplementation(libs.compose.ui.tooling)
    screenshotTestImplementation(libs.compose.ui.tooling.preview)
}

/** What the finished app may weigh, ask for and expose. Anything more fails the build. */
abstract class CheckBudgets : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apks: DirectoryProperty

    @get:Input
    abstract val maxApkBytes: Property<Long>

    @get:Input
    abstract val permissions: SetProperty<String>

    @get:Input
    abstract val exported: SetProperty<String>

    @get:OutputFile
    abstract val marker: RegularFileProperty

    @TaskAction
    fun check() {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val root = factory.newDocumentBuilder().parse(manifest.get().asFile).documentElement

        fun names(vararg tags: String) = tags.flatMap { tag ->
            val nodes = root.getElementsByTagName(tag)
            List(nodes.length) { nodes.item(it) as org.w3c.dom.Element }
        }

        val asked = names("uses-permission", "uses-permission-sdk-23").map { it.getAttributeNS(ANDROID, "name") }
        val open = names("activity", "activity-alias", "service", "receiver", "provider")
            .filter { it.getAttributeNS(ANDROID, "exported") == "true" }
            .map { it.getAttributeNS(ANDROID, "name") }
        val problems = buildList {
            (asked - permissions.get()).forEach { add("permission not allowed: $it") }
            (open - exported.get()).forEach { add("component open to other apps: $it") }
            apks.get().asFileTree.matching { include("**/*.apk") }.forEach {
                if (it.length() >
                    maxApkBytes.get()
                ) {
                    add("${it.name} is ${it.length()} bytes, over ${maxApkBytes.get()}")
                }
            }
        }
        if (problems.isNotEmpty()) throw GradleException("Over budget:\n" + problems.joinToString("\n"))
        marker.get().asFile.writeText("ok\n")
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}

androidComponents {
    // The benchmark plugin makes its build types from release after the DSL has run, so the suffix set there is lost:
    // set here, on the variant, it holds, and a measured build never lands on top of the real app.
    onVariants { variant ->
        val type = variant.buildType.orEmpty()
        if (type.startsWith("benchmark") || type.startsWith("nonMinified")) {
            variant.applicationId.set("com.khovakrishnapilato.plico.measured")
        }
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val check = tasks.register<CheckBudgets>("checkBudgets") {
            group = "verification"
            description = "Fails when the release APK is too large, asks for too much or exposes too much."
            manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            apks = variant.artifacts.get(SingleArtifact.APK)
            // Six megabytes of app and two of sample sheets, on the table at first launch.
            maxApkBytes = 9L * 1024 * 1024
            permissions = setOf(
                "android.permission.CAMERA",
                "com.khovakrishnapilato.plico.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            )
            exported = setOf(
                "com.khovakrishnapilato.pixelpaper.MainActivity",
                // Guarded by DUMP: only the system and adb can reach it, to install the baseline profile.
                "androidx.profileinstaller.ProfileInstallReceiver",
            )
            marker = layout.buildDirectory.file("budgets/passed")
        }
        tasks.named("check") { dependsOn(check) }
    }
}
