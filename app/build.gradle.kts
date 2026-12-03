import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// -PversionName=1.2.3 sets the name; the code is major*10000 + minor*100 + patch.
// An explicit -PversionName must be MAJOR.MINOR.PATCH with an optional -suffix
// ("1.2.3", "1.2.3-rc1"); anything else fails the build. Major has 1-3 digits, minor and
// patch 1-2, so the code stays unique (1.100.0 would otherwise collide with 2.0.0). Only the
// unset default "0.0.0-dev" gets the fallback code 1.
val versionPattern = Regex("^([0-9]{1,3})\\.([0-9]{1,2})\\.([0-9]{1,2})(-[0-9A-Za-z.]+)?$")
val explicitVersionName: String? = findProperty("versionName") as String?
val appVersionName: String = explicitVersionName ?: "0.0.0-dev"
val appVersionCode: Int = run {
    val match = versionPattern.find(appVersionName)
    if (explicitVersionName != null && match == null) {
        throw GradleException(
            "-PversionName=\"$explicitVersionName\" is not MAJOR.MINOR.PATCH with an optional " +
                "-suffix (for example 1.2.3 or 1.2.3-rc1), with major up to 3 digits and minor " +
                "and patch up to 2. Drop any leading \"v\".",
        )
    }
    if (match == null) {
        1
    } else {
        val (major, minor, patch) = match.groupValues.subList(1, 4).map { it.toInt() }
        (major * 10000 + minor * 100 + patch).coerceAtLeast(1)
    }
}

// Release signing: environment variables first, then keystore.properties at the repo root.
// When none of the four is present the release build stays unsigned; a partial set fails.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(propName)?.takeIf { it.isNotBlank() }

val signingFile = signingValue("KEYSTORE_FILE", "KEYSTORE_FILE")
val signingStorePassword = signingValue("KEYSTORE_PASSWORD", "KEYSTORE_PASSWORD")
val signingKeyAlias = signingValue("KEY_ALIAS", "KEY_ALIAS")
val signingKeyPassword = signingValue("KEY_PASSWORD", "KEY_PASSWORD")
val signingValues = mapOf(
    "KEYSTORE_FILE" to signingFile,
    "KEYSTORE_PASSWORD" to signingStorePassword,
    "KEY_ALIAS" to signingKeyAlias,
    "KEY_PASSWORD" to signingKeyPassword,
)
val missingSigningKeys = signingValues.filterValues { it == null }.keys
val hasReleaseSigning = missingSigningKeys.isEmpty()

// A partial set is a mistake, not "unsigned on purpose". Checked in a task graph
// callback so debug builds and unit tests never trip it; only a requested release
// task fails.
gradle.taskGraph.whenReady {
    // Any task whose name contains "Release" counts, build and test aggregates included, on purpose.
    val releaseRequested = allTasks.any { it.project == project && it.name.contains("Release") }
    if (releaseRequested && missingSigningKeys.isNotEmpty() && missingSigningKeys.size < signingValues.size) {
        throw GradleException(
            "Release signing is partly configured. Missing: ${missingSigningKeys.joinToString(", ")}. " +
                "Set all four (KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) " +
                "or none for an unsigned build.",
        )
    }
}

android {
    namespace = "io.github.dickofn.otpaste"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.dickofn.otpaste"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(signingFile!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
