import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// -PversionName=1.2.3 sets the name; the code is major*10000 + minor*100 + patch.
// A non-numeric suffix ("-dev", "-rc1") is ignored; anything unparseable gives 1.
val appVersionName: String = (findProperty("versionName") as String?) ?: "0.0.0-dev"
val appVersionCode: Int = run {
    val match = Regex("^([0-9]+)\\.([0-9]+)\\.([0-9]+)").find(appVersionName)
    val parts = match?.groupValues?.drop(1)?.map { it.toIntOrNull() }
    if (parts == null || parts.any { it == null }) {
        1
    } else {
        val (major, minor, patch) = parts.map { it!! }
        (major * 10000 + minor * 100 + patch).coerceAtLeast(1)
    }
}

// Release signing: environment variables first, then keystore.properties at the repo root.
// When neither is present the release build stays unsigned.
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
val hasReleaseSigning = signingFile != null && signingStorePassword != null &&
    signingKeyAlias != null && signingKeyPassword != null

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
