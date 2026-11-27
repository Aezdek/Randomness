import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing comes from CI secrets or ~/.gradle/gradle.properties, so every build is signed with the
// same key and installs as an update over the last one.
fun signing(env: String, prop: String): String? = System.getenv(env) ?: providers.gradleProperty(prop).orNull
val keystorePath = signing("LOCKIN_KEYSTORE_PATH", "lockin.keystore")
val keystorePassword = signing("LOCKIN_KEYSTORE_PASSWORD", "lockin.storePassword")
val keyAliasName = signing("LOCKIN_KEY_ALIAS", "lockin.keyAlias")
val keyPasswordValue = signing("LOCKIN_KEY_PASSWORD", "lockin.keyPassword")
val hasReleaseSigning = listOf(keystorePath, keystorePassword, keyAliasName, keyPasswordValue).all { !it.isNullOrBlank() }
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: providers.gradleProperty("lockin.buildNumber").orNull ?: "1").toInt()

android {
    namespace = "xyz.aezdek.lockin"
    compileSdk = 37

    defaultConfig {
        applicationId = "xyz.aezdek.lockin"
        minSdk = 26
        targetSdk = 36
        versionCode = 100 + buildNumber
        versionName = "2.0.$buildNumber"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:today"))
    implementation(project(":feature:plan"))
    implementation(project(":feature:todo"))
    implementation(project(":feature:topics"))
    implementation(project(":feature:sync"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("screens.dark").orNull?.let { systemProperty("screens.dark", "true") }
    providers.gradleProperty("robolectric.repoUrl").orNull?.let { systemProperty("robolectric.dependency.repo.url", it) }
}
