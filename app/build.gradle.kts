import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Supabase credentials.
 *
 * Resolution order:
 *   1. local.properties     — per-developer override, gitignored
 *   2. supabase.properties  — shared defaults, committed, so a fresh clone runs
 *
 * The anon key is a public client key (it ships inside the APK) and every table
 * is protected by Row Level Security. See supabase.properties for details.
 */
fun readProps(name: String): Properties = Properties().apply {
    val f = rootProject.file(name)
    if (f.exists()) f.inputStream().use { load(it) }
}

val localProps = readProps("local.properties")
val sharedProps = readProps("supabase.properties")

fun credential(key: String): String =
    localProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
        ?: sharedProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""

val supabaseUrl = credential("SUPABASE_URL")
val supabaseAnonKey = credential("SUPABASE_ANON_KEY")

// Fail here rather than at runtime. Empty credentials reach BuildConfig as "",
// the Supabase client then throws UnknownHostException, and the UI reports
// "Connection lost" — which looks like a network fault and wastes hours.
if (supabaseUrl.isEmpty() || supabaseAnonKey.isEmpty()) {
    throw GradleException(
        """
        Missing Supabase credentials.

        Set them in local.properties (gitignored) or supabase.properties (shared):

          SUPABASE_URL=https://<project-ref>.supabase.co
          SUPABASE_ANON_KEY=<anon key>

        See local.properties.example.
        """.trimIndent()
    )
}

android {
    namespace = "com.example.librarysystem"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.librarysystem"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String", "SUPABASE_URL",
            "\"$supabaseUrl\""
        )
        buildConfigField(
            "String", "SUPABASE_ANON_KEY",
            "\"$supabaseAnonKey\""
        )
    }

    buildTypes {
        release {
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Supabase
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.zxing.core)
    implementation(libs.mlkit.barcode)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
