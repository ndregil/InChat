plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "com.ndregil.inchat.uicomponents"
  compileSdk = 35

  defaultConfig {
    minSdk = 24
    consumerProguardFiles("consumer-rules.pro")
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  kotlinOptions {
    jvmTarget = "11"
    freeCompilerArgs += listOf("-Xbackend-threads=2")
  }
  buildFeatures {
    compose = true
  }
}

dependencies {
  api(project(":i18n"))
  api(project(":core"))
  api(platform(libs.androidx.compose.bom))
  api(libs.androidx.activity.compose)
  api(libs.androidx.compose.material.icons.core)
  api(libs.androidx.compose.material.icons.extended)
  api(libs.androidx.compose.material3)
  api(libs.androidx.compose.ui)
  api(libs.androidx.compose.ui.graphics)
  api(libs.androidx.compose.ui.tooling.preview)
  api(libs.androidx.lifecycle.runtime.compose)
  api(libs.coil.compose)
  api(libs.coil.gif)
  api(libs.coil.svg)
  implementation(libs.okhttp)
  implementation(libs.smack.extensions) {
    exclude(group = "xpp3", module = "xpp3")
  }
  debugImplementation(libs.androidx.compose.ui.tooling)
}

configurations.configureEach {
  exclude(group = "com.google.protobuf", module = "protobuf-java")
}
